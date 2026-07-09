# Architecture Globale - Moteur de Géolocalisation CamerTrack

Ce document sert de cartographie générale du projet. Les décisions techniques spécifiques justifiant chaque brique sont détaillées dans les [ADR (Architecture Decision Records)](adr/).

## Vue d'Ensemble du Pipeline de Données

Le moteur de géolocalisation est pensé comme un pipeline "Offline-first", robuste et agnostique, conçu de manière native sous Android. L'application Flutter agit uniquement comme un client permettant de contrôler et visualiser l'état de ce moteur.

```text
Moteur de Géolocalisation Natif (Android)
│
├── Foreground Service (Point d'entrée du système Android)
│
├── Providers (Acquisition des données GPS via FusedLocationProvider)
│
├── Processor (Logique métier, traitement et routage)
│
├── Repository (Abstraction de la donnée)
│
├── Room / SQLite (Persistance locale Offline-first)
│
├── Synchronisation (Gestionnaire de file d'attente, PendingSyncRepository)
│
├── Flutter Bridge (MethodChannel / EventChannel - Contrôle et Visualisation)
│
└── Backend / PostGIS (Destination finale des données)
```

## Description des Couches

1. **Foreground Service** : Maintient le moteur en vie avec la priorité maximale (notification persistante) même lorsque l'application Flutter est en arrière-plan ou fermée, respectant les contraintes strictes d'Android 14+.
2. **Providers** : Abstraction de la source matérielle. Actuellement implémenté via `FusedLocationProviderClient` de Google Play Services pour un meilleur compromis précision/batterie.
3. **Processor (`LocationProcessor`)** : Reçoit les données brutes, applique les règles métier (futurs filtres de précision/distance) et les transmet à la couche Repository sans se soucier du stockage sous-jacent.
4. **Repository** : Isole le `LocationProcessor` des détails d'implémentation de la base de données (Room). Il prépare également les futures requêtes de synchronisation.
5. **Room (SQLite)** : La base de données locale sécurise les positions (`LocationEntity`), les sessions (`TrackingSessionEntity`) et les événements système (`EventEntity`) dès leur acquisition pour garantir un fonctionnement "Best-effort local persistence" sans faille hors ligne.
6. **Synchronisation** : (À venir) Responsable de lire les données locales marquées comme `PENDING` et de les expédier vers le serveur en lots optimisés.
7. **Flutter Bridge** : (À venir) La couche de communication. Flutter n'est qu'un "client" qui ordonne le démarrage/arrêt du moteur et s'abonne aux flux de données (EventChannel) pour l'affichage UI. L'indépendance du moteur natif est strictement préservée.
8. **Backend & PostGIS** : (À venir) Architecture serveur chargée de l'ingestion massive des points géospatiaux et de la conservation de l'historique des sessions.

## Registre des Décisions (ADR)

- [ADR-001 : Choix d'un Foreground Service](adr/0001-choix-foreground-service.md)
- [ADR-002 : Choix du FusedLocationProviderClient](adr/0002-choix-fused-location-provider.md)
- [ADR-003 : Choix d'une persistance locale avec Room et architecture Repository](adr/0003-choix-persistance-room-repository.md)
