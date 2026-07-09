# Protocole de Communication Bridge (Flutter ↔ Android)

Ce document décrit le contrat d'interface formel entre le client Flutter et le moteur natif Android. Toute modification de la structure des messages doit être reportée ici.

## 1. Canaux de Communication (Channels)

- **MethodChannel** : `com.camertrack.location/control` (Commandes impératives)
- **EventChannel** : `com.camertrack.location/events` (Flux d'événements continu)

---

## 2. Commandes (MethodChannel)

Toutes les commandes retournent un objet `Map<String, dynamic>` (généré depuis `EngineResponse`) pour une extensibilité maximale.

### Format Standard de Réponse (`EngineResponse`)
```json
{
  "success": true,
  "status": "RUNNING",
  "engineVersion": "1.0.0",
  "message": "Opération réussie.",
  "error_code": null,
  "capabilities": {
    "gps": true,
    "storage": true,
    "sync": false
  }
}
```

### 2.1 `start`
- **Arguments** : `correlationId` (optionnel)
- **Retour** : L'état `STARTING` (ou `RUNNING` si déjà démarré). 

### 2.2 `stop`
- **Arguments** : `correlationId` (optionnel)
- **Retour** : L'état `STOPPING` (ou `STOPPED`).

### 2.3 `status`
- **Arguments** : Aucun
- **Retour** : L'état complet avec les `capabilities` et éventuellement des infos de session (`engineSessionId`).

---

## 3. Flux d'Événements (EventChannel)

Le flux émet des "Enveloppes" strictes et standardisées générées depuis la classe Kotlin `EngineEnvelope`.

### 3.1 Structure de l'Enveloppe (Envelope)
Chaque événement respecte ce format racine :
```json
{
  "id": "evt_9c4f2b8a-1111...",
  "correlationId": "cmd_54_start",
  "version": 1,
  "payloadVersion": 1,
  "type": "LOCATION_PERSISTED",
  "timestamp": 1678900000,
  "source": "BackgroundLocationService",
  "engineSessionId": "trk-20260707-001",
  "severity": "INFO",
  "payload": { ... }
}
```
- `id` : Identifiant unique de l'événement (UUID).
- `correlationId` : Optionnel. Permet de lier l'événement à une commande spécifique pour le traçage.
- `version` : Version du schéma de l'enveloppe.
- `payloadVersion` : Version du schéma du payload pour anticiper les évolutions.
- `type` : Chaîne discriminant le type d'événement (issu du contrat).
- `timestamp` : Epoch en millisecondes.
- `source` : Le composant natif ayant émis l'événement.
- `engineSessionId` : L'ID de session actuel pour contextualiser l'événement.
- `severity` : Niveau de criticité (`INFO`, `WARNING`, `ERROR`, `CRITICAL`).
- `payload` : Objet dynamique optionnel.

### 3.2 Types d'Événements (Contrat Officiel)

- `ENGINE_STATE_CHANGED` : État global du moteur modifié.
- `SERVICE_STARTED` : Confirmation du lancement du Foreground Service.
- `SERVICE_STOPPED` : Arrêt du Foreground Service.
- `LOCATION_RECEIVED` : Acquisition depuis le GPS.
- `LOCATION_PERSISTED` : Écriture réussie dans Room.
- `WARNING` : Alerte non bloquante.
- `ERROR` : Erreur nécessitant l'attention.
- `SYNC_STARTED` : (Sprint 5)
- `SYNC_COMPLETED` : (Sprint 5)

---

## 4. États du Moteur (EngineStatus)

Enumération stricte représentant le cycle de vie du moteur natif :
- `STOPPED` : Moteur inactif.
- `STARTING` : Initialisation en cours.
- `RUNNING` : Moteur actif.
- `STOPPING` : Extinction en cours.
- `ERROR` : Arrêt non nominal.
