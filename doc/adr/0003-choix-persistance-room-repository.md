# ADR-003 : Choix d'une persistance locale avec Room et architecture Repository

* **Statut** : Accepté
* **Date** : 2026-07-07
* **Auteur** : Antigravity / USER

---

## 1. Contexte et Problématique
Dans le cadre de la construction du moteur de géolocalisation natif Android (Sprint 3), nous avons besoin d'une base de données locale. L'objectif de ce moteur est de capturer continuellement les positions GPS (et les événements de log) en arrière-plan.

Les données doivent être persistées **avant** même d'envisager une quelconque synchronisation réseau vers un backend (et la base PostGIS finale). Nous devions définir :
1. Quelle technologie de base de données locale Android utiliser.
2. Quelle architecture de code adopter pour ne pas coupler trop fortement le moteur à cette technologie.
3. Comment anticiper la gestion des synchronisations futures.

---

## 2. Décisions

### 2.1 Choix de Room plutôt que SQLite brut
Nous avons choisi d'utiliser **Room** (via Kotlin Symbol Processing - KSP) comme ORM officiel d'Android, plutôt que de manipuler directement des requêtes SQL brutes (`SQLiteOpenHelper`).

### 2.2 Introduction de l'architecture Repository
Nous avons ajouté une couche Repository (`LocationRepository`, `EventRepository`, `PendingSyncRepository`) entre le processeur principal (`LocationProcessor`) et la base de données.

### 2.3 Principe retenu (Persistance avant synchronisation)
**Toute donnée produite par le moteur doit être persistée localement avant toute tentative de communication réseau.**
Chaque donnée acquise (`LocationEntity`, `EventEntity`, `TrackingSessionEntity`) est d'abord écrite en base locale avec un statut de synchronisation initial (`syncState = PENDING`). C'est le principe fondamental de l'approche Offline-first adoptée ici.

---

## 3. Justifications

1. **La sécurité et la maintenabilité via Room** : Room est devenu le standard de l'industrie sur Android, garantissant robustesse, lisibilité et intégration fluide avec les coroutines Kotlin.
2. **Indépendance du moteur (Clean Architecture)** : Le `LocationProcessor` n'a pas à connaître Room. Si demain nous choisissons de migrer vers SQLDelight, Realm ou de synchroniser les données d'une autre manière, seule la couche Repository changera. Le moteur reste pur et agnostique vis-à-vis du stockage.
3. **Best-effort local persistence** : Visant à minimiser les pertes de données et à assurer la conservation des positions dans les scénarios de panne les plus courants (fermeture de l'application, perte réseau, suspension de Flutter, etc.). Aucune architecture ne peut garantir zéro perte absolue (ex: coupure d'alimentation au moment exact de l'écriture disque), mais Room nous permet le meilleur effort possible.
4. **Anticipation du moteur de synchronisation** : L'ajout explicite du champ `syncState` (PENDING, SYNCED, FAILED) et du `PendingSyncRepository` nous prépare déjà aux prochains sprints. Le backend s'appuyant sur PostGIS aura besoin d'ingérer toutes ces données sans doublons et avec un historique clair des sessions (`sessionId`).

---

## 4. Alternatives Étudiées

### Alternative A : SQLiteOpenHelper (API native)
* **Pourquoi rejeté ?**
  - Nécessite beaucoup de code SQL "boilerplate" (curseurs, `ContentValues`).
  - Les migrations de schéma sont complexes et propices aux erreurs.
  - Aucune sécurité de compilation (vérification syntaxique des requêtes SQL au runtime et non au build).

### Alternative B : SQLDelight
* **Pourquoi rejeté ?**
  - C'est un excellent outil (notamment pour le Kotlin Multiplatform), mais il ajoute une courbe d'apprentissage et une complexité inutiles pour ce PoC spécifiquement ciblé Android natif.
  - Room est beaucoup plus standard et répandu dans l'écosystème Android classique.

### Alternative C : Realm
* **Pourquoi rejeté ?**
  - Dépendance externe importante.
  - Modèle orienté objet très différent du modèle relationnel classique (SQLite).
  - Moins adapté à notre objectif de démonstration qui finira par se synchroniser avec une base relationnelle / spatiale comme PostGIS.

---

## 5. Diagramme d'Architecture Cible

```text
                    GPS
                     │
                     ▼
          FusedLocationProvider
                     │
                     ▼
            LocationProcessor
                     │
                     ▼
           LocationRepository
                     │
                     ▼
                  Room
                     │
         syncState=PENDING
                     │
               (Sprint futur)
                     ▼
            Synchronisation
                     │
                     ▼
                 PostGIS
```

---

## 6. Conséquences

- **Ajout de Room et KSP** : La configuration Gradle s'est alourdie de ces deux dépendances majeures.
- **Ajout de couches** : L'architecture a plus de classes (Entity, Dao, Repository) pour une tâche simple (insérer des données).
- **Migrations obligatoires** : Toute évolution du schéma Room (ajout de colonnes, modification de tables) devra être accompagnée d'une stratégie de migration explicite afin de préserver les données déjà enregistrées. Un moteur GPS peut accumuler beaucoup d'historique, une perte de données locale sur mise à jour est inacceptable.

---

## 7. Évolutions Prévues

Cette base solide prépare directement l'implémentation des futurs modules :
- **Synchronisation** : Lecture des éléments `PENDING` et traitement asynchrone.
- **PostGIS** : Modèle relationnel prêt pour un export structuré et optimisé.
- **Gestion des sessions (TrackingSession)** : Agrégation logique des points dans le temps.
- **Gestion des conflits** : Réévaluation et retry des états `FAILED`.
- **Compression éventuelle** : Agrégation des points si la base locale grandit trop vite.

---

## 8. Hors Périmètre

Cet ADR ne traite **pas** :
- De la stratégie de synchronisation.
- De la résolution des conflits réseau.
- De l'architecture PostGIS (Backend).
- De la politique de rétention et de purge des données locales.

Ces sujets feront l'objet d'ADR dédiés le moment venu.
