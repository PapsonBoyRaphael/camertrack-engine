# ADR-0007 — Architecture de Résilience et d'Auto-récupération du moteur

| Champ         | Valeur                                          |
|---------------|-------------------------------------------------|
| **Statut**    | Approuvé                                        |
| **Date**      | 2026-07-08                                      |
| **Auteurs**   | Équipe CamerTrack                               |
| **Contexte**  | Sprint 7 — Résilience et Auto-récupération      |

---

## Contexte

Le moteur de localisation fonctionne actuellement dans un `ForegroundService` (BackgroundLocationService). Il accomplit ses tâches (GPS, persistance, SOS, synchronisation) avec succès. Cependant, sur un appareil mobile, des coupures ou perturbations matérielles/système surviennent très fréquemment :
- Perte ou instabilité du réseau.
- L'utilisateur coupe la géolocalisation ou révoque les permissions de l'application pendant qu'elle tourne.
- Le système redémarre (reboot matériel ou crash logiciel).
- Android détruit l'application pour libérer de la mémoire ou pour économiser la batterie (Low Memory Killer).

L'enjeu de l'architecture est de se recentrer strictement sur la **Résilience** (reboot, restart, recovery, rollback, permissions, gps) sans dériver vers de l'observabilité système (stockage, mémoire, batterie). Le moteur doit être **totalement autonome** pour accomplir ses deux seules missions :
1. Collecter les positions GPS.
2. Déclencher et transmettre les alertes SOS.

## Décisions et Principes Architecturaux

1. **Le Foreground Service comme Orchestrateur Principal**
   - Une fois l'appel `start()` initial fait par l'UI (Flutter), le `BackgroundLocationService` prend le rôle de "Maître".
   - Il utilise `START_STICKY` pour demander à Android de relancer le processus si nécessaire. 
*Note : `START_STICKY` est une demande adressée au système Android et non une garantie de redémarrage immédiat. Selon la version d'Android, les politiques d'économie d'énergie (Doze, restrictions constructeur, etc.) peuvent retarder ou empêcher ce redémarrage. Le `BootCompletedReceiver` complète cette stratégie en restaurant le moteur après un redémarrage de l'appareil.*

2. **Reprise automatique au démarrage (BootCompletedReceiver & EngineRuntimeState)**
   - Implémentation d'un `BootCompletedReceiver` écoutant l'action `BOOT_COMPLETED`.
   - L'état d'exécution (`EngineRuntimeState` contenant `running`, `sessionId`, `startedAt`, `trackingMode`) est sauvegardé dans les `SharedPreferences`. Ainsi, après redémarrage, le service reprend exactement là où il s'était arrêté.

3. **RecoveryManager et nettoyage d'état (Rollback)**
   - Si le moteur crash pendant une synchronisation, des positions peuvent rester bloquées à l'état `IN_PROGRESS`.
   - Au démarrage (dans le `onCreate` du service), le `RecoveryManager` est appelé pour exécuter un `rollbackAllInProgressToPending()`, assurant que la boucle de synchronisation reprenne proprement.

4. **Dégradation Gracieuse (Monitors dédiés)**
   - `GpsStateMonitor` : Émet `GPS_DISABLED` ou `GPS_ENABLED`. Le moteur se met en attente sans planter.
   - `PermissionMonitor` : Si la permission `ACCESS_FINE_LOCATION` est retirée, le moteur arrête le tracking et émet `PERMISSION_REVOKED`, mais le service n'est pas détruit.
   - `NetworkMonitor` : Détecte `NETWORK_LOST` et `NETWORK_AVAILABLE` pour renseigner le moteur et l'interface.

5. **Simplicité et Isolation**
   - `SupervisorJob()` est utilisé dans les coroutines (`SynchronizationEngine`, `SosEngine`) pour qu'un crash ne propage pas l'exception au `ForegroundService`.
   - Aucun `EngineWatchdog` ou `EngineHealthMonitor` n'est ajouté : le framework Android et Kotlin Coroutines gèrent déjà la robustesse requise.

## Conséquences

- **Positif :** L'architecture reste centrée sur son objectif principal sans devenir un framework Android généraliste.
- **Positif :** La fiabilité est garantie face aux kills système, reboots, et erreurs réseau.
- **Positif :** L'intégrité de la base de données est garantie au redémarrage via le nettoyage des états `IN_PROGRESS`.

---
