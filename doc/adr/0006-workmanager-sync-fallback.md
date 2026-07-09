# ADR-0006 — Stratégie de reprise de synchronisation avec WorkManager

| Champ         | Valeur                                          |
|---------------|-------------------------------------------------|
| **Statut**    | Proposé                                         |
| **Date**      | 2026-07-07                                      |
| **Auteurs**   | Équipe CamerTrack                               |
| **Contexte**  | Sprint 5+ — Moteur de synchronisation Offline-First |

---

## Contexte

Le moteur de synchronisation actuel (`SynchronizationEngine`) s'exécute exclusivement
à l'intérieur d'un `ForegroundService` (`BackgroundLocationService`).

Cette architecture fonctionne bien **tant que le service est actif**, mais présente
une lacune identifiée :

```
ForegroundService arrêté (force-stop, ANR, contrainte mémoire OS)
        ↓
SynchronizationEngine.stop() appelé
        ↓
Rollback des IN_PROGRESS → PENDING  ✅
        ↓
Positions PENDING en base          ✅
        ↓
MAIS : aucun mécanisme ne relance la sync
       si le service reste arrêté et que
       l'application n'est pas réouverte.
```

Si l'utilisateur n'ouvre pas l'application, des données GPS peuvent rester
bloquées en état `PENDING` pendant des heures, voire des jours.

---

## Décision

À partir d'un sprint ultérieur (Sprint 8 ou 9, à planifier), introduire
**WorkManager** comme filet de sécurité de synchronisation en tâche de fond.

### Architecture cible

```
┌─────────────────────────────────────────────────────────────────┐
│  Chemin principal (aujourd'hui)                                 │
│                                                                 │
│  ForegroundService running                                      │
│       └─▶  SynchronizationEngine  ──▶  API                     │
│                 (temps réel, batch continu)                     │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│  Filet de sécurité (cible)                                      │
│                                                                 │
│  ForegroundService arrêté                                       │
│       └─▶  WorkManager (PeriodicWorkRequest)                    │
│                 contrainte : networkConnected = true            │
│                 intervalle : 15 min (minimum Android)           │
│                 └─▶  SyncWorker.doWork()                        │
│                           └─▶  PendingSyncRepository           │
│                                     └─▶  API                   │
└─────────────────────────────────────────────────────────────────┘
```

### Règles de coexistence

| Situation                            | Acteur responsable de la sync  |
|--------------------------------------|--------------------------------|
| Service RUNNING + réseau OK          | `SynchronizationEngine` (temps réel) |
| Service STOPPED + réseau OK          | `WorkManager` (SyncWorker)     |
| Service RUNNING + WorkManager actif  | `SynchronizationEngine` **uniquement** — WorkManager doit détecter que le service tourne et céder la place (via un flag SharedPreferences ou un check du statut du service) |
| Pas de réseau (quelle que soit la situation) | Personne — Room garde les PENDING |

> **Règle d'or** : Les deux acteurs ne doivent JAMAIS écrire en même temps sur la même
> ligne. La transaction atomique `claimPendingBatch` (ADR-0005, implémentée en
> `LocationDao.claimPendingBatch`) garantit déjà cette exclusion mutuelle au niveau SQL.
> Aucun changement de DAO n'est nécessaire.

---

## SyncWorker — Interface prévue

```kotlin
/**
 * Worker de secours déclenché par WorkManager lorsque le ForegroundService
 * n'est pas actif. Utilise le même PendingSyncRepository et la même
 * claimPendingBatch() que SynchronizationEngine.
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // 1. Vérifier si le ForegroundService est déjà actif
        if (BackgroundLocationService.isRunning()) return Result.success()

        // 2. Récupérer les dépendances (DB, API)
        val db = DatabaseProvider.getDatabase(applicationContext)
        val repository = PendingSyncRepository(db.locationDao(), db.eventDao())
        val httpClient = HttpClientProvider(SyncConfig.API_BASE_URL)
        val apiService = LocationApiServiceImpl(httpClient.createClient(), SyncConfig.API_BASE_URL)

        // 3. Synchroniser par lots jusqu'à épuisement ou erreur
        var batchesSent = 0
        while (true) {
            val batch = repository.claimPendingBatch(SyncConfig.BATCH_SIZE)
            if (batch.isEmpty()) break

            val result = apiService.syncBatch(batch.map { it.toPayload() })
            result.fold(
                onSuccess = { ack ->
                    repository.markLocationsAsSynced(ack.synced)
                    repository.markLocationsAsFailed(ack.failed)
                    batchesSent++
                },
                onFailure = {
                    repository.rollbackToPending(batch.map { it.id })
                    return Result.retry()   // WorkManager gère le backoff
                }
            )
        }

        return Result.success()
    }
}
```

### Enregistrement (à faire dans BackgroundLocationService.onDestroy)

```kotlin
// Planifier WorkManager dès l'arrêt du ForegroundService
val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
    .setConstraints(
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    )
    .build()

WorkManager.getInstance(context).enqueueUniquePeriodicWork(
    "sync_fallback",
    ExistingPeriodicWorkPolicy.KEEP,
    syncRequest
)
```

### Annulation (à faire dans BackgroundLocationService.onStartCommand)

```kotlin
// Le ForegroundService prend le relais : annuler le Worker
WorkManager.getInstance(context).cancelUniqueWork("sync_fallback")
```

---

## Conséquences

### Positives
- Les données GPS ne restent jamais bloquées indéfiniment en `PENDING`
- Aucun changement de schéma DB nécessaire (`claimPendingBatch` déjà prêt)
- WorkManager respecte les contraintes batterie/réseau d'Android
- Testable via `TestListenableWorkerBuilder` sans Device physique

### Négatives / Risques
- Latence de 15 min minimum (contrainte OS Android pour les `PeriodicWorkRequest`)
- Complexité accrue : il faut gérer la coexistence Service ↔ Worker
- Le Worker n'émet pas d'événements vers Flutter (pas de `MethodChannel` disponible en arrière-plan complet)
  → À documenter clairement : le dashboard ne reflétera pas la sync WorkManager en temps réel

---

## Alternatives rejetées

| Alternative | Raison du rejet |
|-------------|-----------------|
| `AlarmManager` | Déprécié pour ce cas d'usage, réveille le device inutilement |
| `JobScheduler` | WorkManager est son API de haut niveau, plus pratique |
| Relancer le `ForegroundService` automatiquement | Trop agressif, Android 8+ limite les relances en arrière-plan |

---

## Références

- [ADR-0001 — Choix ForegroundService](./0001-choix-foreground-service.md)
- [ADR-0005 — Synchronisation Offline-First](./0005-offline-first-synchronisation.md)
- [WorkManager docs](https://developer.android.com/topic/libraries/architecture/workmanager)
- [CoroutineWorker](https://developer.android.com/reference/androidx/work/CoroutineWorker)
