# ADR-005 : Architecture Offline-First et Moteur de Synchronisation

* **Statut** : Accepté
* **Date** : 2026-07-07
* **Sprint** : 5
* **Auteur** : Antigravity / USER

---

## 1. Contexte et Problématique

À l'issue du Sprint 4B, le moteur GPS collecte, traite et persiste les positions en Room avec `syncState = PENDING`. Aucune donnée ne quitte encore l'appareil.

Ce sprint introduit le composant responsable de l'envoi de ces données vers un backend REST/PostGIS, tout en garantissant qu'aucune perte de données n'est possible, même en cas de réseau instable.

---

## 2. Les Règles Fondamentales (Offline-First)

Ces règles sont non négociables et s'appliquent à tous les sprints futurs.

### Règle 1 — Persistance locale avant réseau

Toute donnée est écrite en Room **avant** toute tentative réseau. Si Room échoue, le producteur log l'erreur et continue. L'acquisition ne s'arrête jamais pour une raison réseau.

### Règle 2 — La synchronisation ne doit jamais bloquer l'acquisition GPS

**C'est la règle la plus importante.** Le `SynchronizationEngine` tourne dans son propre `CoroutineScope` indépendant. Il ne partage aucune ressource de thread avec le `LocationProcessor`.

```
BackgroundLocationService
        │
        ├── LocationProcessor  [Dispatchers.IO — scope A]  ← GPS écrit ici
        │
        └── SynchronizationEngine  [Dispatchers.IO — scope B]  ← Sync tourne ici
```

Si Internet est HS, le scope B attend ou boucle en backoff. Le scope A continue de recevoir du GPS. Les deux sont orthogonaux.

### Règle 3 — Envoi par lots (batch)

Jamais un point par requête. Taille de lot par défaut : **50 positions**. Réduit la consommation réseau et la pression sur le serveur.

### Règle 4 — ACK granulaire (jamais de roll-back total)

Si un batch de 50 positions obtient une réponse avec 48 succès et 2 échecs :
- 48 passent à `SYNCED`
- 2 passent à `FAILED`
- Jamais les 50 en `FAILED`

Le DTO de réponse (`SyncAcknowledgement`) porte explicitement les listes `synced` et `failed`.

### Règle 5 — Idempotence et Identifiant Immuable

L'identifiant (`id`) est généré localement avant toute synchronisation et reste immuable durant tout le cycle de vie de la donnée. Le serveur est responsable de la déduplication par `id`. Le client peut renvoyer la même donnée plusieurs fois sans risque de doublon côté backend. Cela simplifie considérablement la gestion des retries.

### Règle 6 — Non-garantie de l'ordre d'arrivée

Le moteur de synchronisation ne garantit pas que les batchs arrivent dans l'ordre exact de leur acquisition (par exemple, si un batch échoue temporairement, le suivant peut être tenté et réussir, puis le premier être renvoyé). Le backend doit donc s'appuyer sur le `timestamp`, le `sessionId` et l'`id` pour reconstituer la chronologie, et non sur l'ordre de réception HTTP.

### Règle 7 — Annulation propre (Cancellation)

Toute synchronisation en cours doit pouvoir être annulée proprement lors de l'arrêt du service. L'appel à `stop()` annule la coroutine de synchronisation en cours et réinitialise de manière transactionnelle l'état de toutes les lignes `IN_PROGRESS` vers `PENDING`. Cela évite que des données ne restent bloquées indéfiniment dans un état intermédiaire après un arrêt du service.

### Règle 8 — Multi-producteurs

Le `SynchronizationEngine` est conçu pour synchroniser des unités de données produites par plusieurs composants indépendants (GPS, événements système, sessions de tracking). Il n'est pas "GPS-centric" et s'appuie sur des abstractions permettant d'étendre la logique de sync à d'autres entités.

---

## 3. Décisions Techniques

### 3.1 SyncState enrichi et Machine à États

Quatre états au lieu de trois :

| État | Signification |
|---|---|
| `PENDING` | Jamais tenté, ou en attente après échec réseau temporaire. |
| `IN_PROGRESS` | Actuellement inclus dans un batch en cours d'envoi. Verrou optimiste. |
| `SYNCED` | ACK reçu du serveur. Donnée confirmée. |
| `FAILED` | Rejet non récupérable selon la politique métier. |

#### Diagramme des transitions d'état
```
          +-----------+
          |  PENDING  | ◄─────────────────────────+
          +-----------+                           │
                │                                 │
                │ (Départ du batch)               │ (Erreur réseau/Timeout / Rollback)
                v                                 │
         +--------------+                         │
         | IN_PROGRESS  | ────────────────────────+
         +--------------+
          |          |
          |          | (ACK : succès partiel/total)
          |          +────────────────────────+
          │ (ACK : rejet irrécupérable)       │
          v                                   v
     +---------+                         +---------+
     | FAILED  |                         | SYNCED  |
     +---------+                         +---------+
```

> **Important** : Les erreurs réseau (timeout, 5xx, pas de connexion) ne produisent **jamais** `FAILED`. Elles laissent l'état en `PENDING` (après rollback de `IN_PROGRESS`) et déclenchent un retry avec backoff exponentiel.
>
> `FAILED` est strictement réservé aux erreurs non récupérables selon la politique métier (ex: payload corrompu, format rejeté définitivement par le schéma). Les erreurs récupérables (authentification expirée/401 après renouvellement, limitation de débit/429, indisponibilité temporaire) restent en `PENDING` ou retournent en `PENDING` pour être retentées.

### 3.2 retryCount dans LocationEntity

Deux champs ajoutés à `LocationEntity` :
- `retryCount: Int = 0` — incrémenté à chaque retry réseau
- `lastRetryAt: Long? = null` — timestamp du dernier essai

Si `retryCount > RETRY_WARNING_THRESHOLD (50)`, un événement `WARNING` est émis vers Flutter. Cela signale une anomalie persistante (le serveur ou le réseau rejette systématiquement les données).

### 3.3 Client HTTP : OkHttp + Moshi

- **OkHttp** pour le transport HTTP (timeouts explicites, intercepteurs de log) :
  * `connectTimeout` : **10 secondes**
  * `readTimeout` : **30 secondes**
  * `writeTimeout` : **30 secondes**
- **Moshi** pour la sérialisation/désérialisation JSON (type-safe, rapide, Kotlin-first)
- `HttpClientProvider` est une **classe injectée** (pas un `object` singleton) pour permettre le mock dans les tests.

### 3.4 Endpoint REST et Enveloppe de Requête

Pour anticiper les évolutions futures du payload sans casser la rétrocompatibilité, les requêtes ne sont pas des tableaux bruts, mais des objets JSON structurés contenant une version de schéma.

```
POST /api/v1/location/sync
Content-Type: application/json

{
  "schemaVersion": 1,
  "locations": [
    { "id": 1, "sessionId": "...", "latitude": ..., ... }
  ]
}
```

Le préfixe `/api/v1/` anticipe le versionnement de l'API. Le chemin `location/sync` (et non `/locations/batch`) décrit le rôle fonctionnel (synchronisation) plutôt que la ressource seule, et laisse de la place pour `/api/v1/event/sync` et `/api/v1/session/sync` dans les sprints suivants.

### 3.5 Backoff exponentiel

```
delay = min(BASE_DELAY * 2^retryCount, MAX_DELAY)
BASE_DELAY = 1 000 ms
MAX_DELAY  = 300 000 ms (5 min)
```

Séquence : 1s → 2s → 4s → 8s → 16s → 32s → 64s → 128s → 256s → 300s (plafonné)

### 3.6 Nouveaux événements du moteur (avec Batch ID)

Enrichissement des types d'événements pour un debugging et dashboard plus précis. Chaque lot envoyé génère un `batchId` unique et immuable (ex: `batch_8f413a9d`) attaché aux logs :

| Type | Moment | Métadonnées associées |
|---|---|---|
| `SYNC_STARTED` | Début d'un cycle de synchronisation | |
| `BATCH_SENT` | Un lot de N positions envoyé à l'API | `batchId`, `batchSize` |
| `BATCH_ACKNOWLEDGED` | ACK reçu, états mis à jour de manière granulaire | `batchId`, `syncedCount`, `failedCount` |
| `SYNC_COMPLETED` | Cycle terminé, aucune position PENDING restante | |
| `SYNC_FAILED` | Échec de la tentative (erreur réseau ou serveur temporaire) | `error` |

### 3.7 SyncStatistics

Objet `SyncStatistics` maintenu en mémoire par le `SynchronizationEngine` et exposé via un `StateFlow` dans `LocationEngineState`. Mis à jour après chaque batch pour que le dashboard Flutter puisse afficher des métriques temps réel sans requêtes supplémentaires.

Métriques clés :
- `pending` : nombre de lignes restées en PENDING.
- `inProgress` : nombre de lignes en cours de transfert (IN_PROGRESS).
- `synced` : nombre cumulé de positions synchronisées.
- `failed` : nombre de lignes rejetées définitivement par la politique métier.
- `oldestPendingTimestamp` : timestamp de la position PENDING la plus ancienne en base. Permet de déduire l'âge de la position la plus ancienne non synchronisée (ex: "12 minutes").

---

## 4. Composants introduits

```
sync/
  ├── SynchronizationEngine.kt   ← Cœur du moteur de sync
  ├── ConnectivityObserver.kt    ← Flow<Boolean> réseau
  ├── SyncConfig.kt              ← Constantes (batch size, backoff, URL)
  └── SyncStatistics.kt          ← Métriques temps réel

data/remote/
  ├── api/
  │   ├── LocationApiService.kt      ← Interface
  │   └── LocationApiServiceImpl.kt  ← Implémentation OkHttp + Moshi
  ├── dto/
  │   ├── LocationSyncRequest.kt     ← DTO enveloppe avec schemaVersion et positions
  │   ├── LocationPayload.kt         ← DTO envoyé au serveur
  │   └── SyncAcknowledgement.kt     ← DTO réponse du serveur
  └── HttpClientProvider.kt          ← Constructeur du client HTTP (injectable)
```

---

## 5. Conséquences

- **Migration Room nécessaire** : L'ajout de `retryCount` et `lastRetryAt` dans `LocationEntity` nécessite de passer `AppDatabase` en `version = 2` avec une migration explicite.
- **Nouvelles dépendances** : OkHttp 4.12 et Moshi 1.15 dans `build.gradle.kts`.
- **Aucune modification de l'architecture existante** : `LocationProcessor`, `FusedLocationProvider`, `BackgroundLocationService` et le bridge Flutter restent inchangés dans leurs responsabilités.

---

## 6. Contraintes

Le moteur de synchronisation doit impérativement respecter les contraintes suivantes :
- **Pas de blocage du thread principal** : Toutes les opérations I/O (réseau, base de données) s'exécutent sur `Dispatchers.IO`.
- **Aucune dépendance directe à Flutter** : Le moteur natif fonctionne de manière totalement autonome.
- **Aucune dépendance directe au GPS** : Il se contente de consommer les données déjà écrites en base locale.
- **Aucune dépendance à PostGIS** : Le format de transport est du JSON standard indépendant de la base cible.
- **Cycle de vie indépendant** : Le moteur continue de tourner même si l'interface utilisateur Flutter est détruite.
- **Reprise par WorkManager (Amélioration future)** : En cas d'arrêt prolongé du service de premier plan, une tâche périodique ou ponctuelle `WorkManager` doit être capable de reprendre la synchronisation des données en veille profonde si le réseau est disponible.
- **Résilience réseau** : Reprise et exécution automatique des files d'attente dès la détection de la reconnexion internet.

---

## 7. Hors Périmètre

- Synchronisation des `EventEntity` et `TrackingSessionEntity` (Sprint 6)
- Authentification de l'API (tokens, certificats) (Sprint 6 ou 7)
- Compression des payloads (gzip)
- Backend PostGIS (Sprint 9)
- **La résolution métier des données rejetées (FAILED)** n'est pas traitée ici.
