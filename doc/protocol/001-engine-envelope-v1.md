# Protocole Engine Envelope — Version 1

## Contexte

Ce document décrit la structure du message de communication entre le moteur natif Android et le client Flutter.
Le moteur Android produit les événements, Flutter les consomme. Flutter est un **client**, pas un moteur.

Le transit se fait via un `EventChannel` Flutter/Android.

---

## Structure de l'enveloppe (Version 1)

```json
{
  "id": "uuid-v4",
  "correlationId": "uuid-v4 | null",
  "version": 1,
  "payloadVersion": 1,
  "type": "LOCATION_RECEIVED",
  "timestamp": 1688000000000,
  "source": "LocationProcessor",
  "engineSessionId": "session_1688000000000",
  "severity": "INFO",
  "payload": { ... }
}
```

### Champs obligatoires (Version 1)

| Champ            | Type      | Description                                                    |
|------------------|-----------|----------------------------------------------------------------|
| `id`             | `String`  | Identifiant unique de l'événement (UUID v4)                    |
| `timestamp`      | `Long`    | Epoch en millisecondes (UTC) au moment de la création          |
| `source`         | `String`  | Composant émetteur (ex: `LocationProcessor`, `BackgroundLocationService`) |
| `type`           | `String`  | Type d'événement (voir tableau ci-dessous)                     |
| `payload`        | `Any?`    | Données métier associées (peut être `null`)                    |

### Champs optionnels (Version 1)

| Champ            | Type      | Description                                                    |
|------------------|-----------|----------------------------------------------------------------|
| `correlationId`  | `String?` | ID de la requête Flutter déclencheuse (traçabilité)            |
| `version`        | `Int`     | Version du protocole enveloppe (actuellement `1`)              |
| `payloadVersion` | `Int`     | Version du schéma du `payload` (actuellement `1`)              |
| `engineSessionId`| `String?` | ID de la session de tracking en cours                          |
| `severity`       | `String`  | Niveau de criticité : `INFO`, `WARNING`, `ERROR`               |

---

## Types d'événements (EngineEventType)

| Type                   | Source                       | Severity  | Description                                            |
|------------------------|------------------------------|-----------|--------------------------------------------------------|
| `SERVICE_STARTED`      | `BackgroundLocationService`  | `INFO`    | Le service de localisation a démarré avec succès       |
| `SERVICE_STOPPED`      | `BackgroundLocationService`  | `INFO`    | Le service de localisation s'est arrêté                |
| `ENGINE_STATE_CHANGED` | `LocationEngineState`        | `INFO`    | L'état global du moteur a changé (RUNNING/STOPPED)     |
| `LOCATION_RECEIVED`    | `LocationProcessor`          | `INFO`    | Nouvelle position GPS reçue du FusedLocationProvider   |
| `LOCATION_PERSISTED`   | `LocationProcessor`          | `INFO`    | Position persistée avec succès dans Room (SQLite)      |
| `WARNING`              | `LocationEngineLogger`       | `WARNING` | Avertissement non-bloquant                             |
| `ERROR`                | `LocationEngineLogger`       | `ERROR`   | Erreur (peut être bloquante)                           |
| `SYNC_STARTED`         | (futur)                      | `INFO`    | Début de synchronisation vers le backend               |
| `SYNC_COMPLETED`       | (futur)                      | `INFO`    | Fin de synchronisation vers le backend                 |

---

## Payloads par type d'événement

### LOCATION_RECEIVED
```json
{
  "latitude": 3.8602266,
  "longitude": 11.5150657,
  "accuracy": 16.583,
  "speed": 0.0
}
```

### LOCATION_PERSISTED
```json
{
  "locationId": 154,
  "sessionId": "session_1688000000000"
}
```

### ERROR / WARNING
```json
{
  "message": "Description lisible de l'erreur",
  "error": "Message de la Throwable (si applicable)"
}
```

---

## Note sur les identifiants d'événements (Evolution future)

**Version 1** : Utilise des **UUID v4** générés côté Android. Le tri chronologique nécessite le champ `timestamp`.

**Version 2 (prévu)** : Migration vers des **ULID** (Universally Unique Lexicographically Sortable Identifier).  
Un ULID encode le timestamp dans sa structure, ce qui permettra un tri naturel et chronologique de tous les événements, ce qui sera très utile lors de la phase de synchronisation réseau avec le backend PostGIS.

Format ULID : `01ARZ3NDEKTSV4RRFFQ69G5FAV` (26 caractères, triable lexicographiquement)

---

## Règles d'évolution du protocole

- **Ajout de champ** : Compatible ascendant. Flutter `fromMap` ignore les champs inconnus.
- **Suppression de champ** : Incrémente `version`. Flutter doit gérer `null`.
- **Changement du schéma `payload`** : Incrémente `payloadVersion`. Le `type` détermine quel schéma lire.
- **Ne jamais renommer** un `type` existant : Ajouter un nouveau type et déprécier l'ancien.
