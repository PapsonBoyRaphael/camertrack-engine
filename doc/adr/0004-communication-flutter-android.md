# ADR-004 : Architecture de Communication Flutter ↔ Android (Bridge)

* **Statut** : Accepté
* **Date** : 2026-07-07
* **Auteur** : Antigravity / USER

---

## 1. Contexte et Problématique
À l'issue du Sprint 3, le moteur de géolocalisation Android fonctionne de manière totalement autonome (Foreground Service, GPS, Room). Cependant, l'application Flutter est actuellement aveugle et muette vis-à-vis de ce moteur.

Nous devons permettre à l'application Flutter (le client) de démarrer, arrêter et monitorer l'état du moteur sans jamais interagir avec la persistance.

---

## 2. Décisions

### 2.1 Approche Hybride : MethodChannel + EventChannel
- **MethodChannel** (`com.camertrack.location/control`) : Dédié aux commandes (`start`, `stop`, `status`). 
- **EventChannel** (`com.camertrack.location/events`) : Dédié au flux unidirectionnel pour le monitoring.

### 2.2 Protocole d'Événements (Enveloppe riche)
Chaque événement émis utilise une enveloppe de traçabilité stricte avec `correlationId`, `severity`, `version`, `payloadVersion`, et `engineSessionId`. Cela garantit un debug puissant et une grande évolutivité.
Types d'événements formels : `ENGINE_STATE_CHANGED`, `LOCATION_PERSISTED`, etc.

### 2.3 Distinction StateFlow / SharedFlow en Kotlin
- `StateFlow<EngineStatus>` : Conserve l'état courant.
- `SharedFlow<EngineEnvelope>` : Distribue les événements à consommer (Location, Warnings).

### 2.4 Le Bridge comme couche d'adaptation uniquement (Mappers)
Le moteur natif manipulera exclusivement des objets Kotlin fortement typés (`EngineEnvelope`, `EngineResponse`).
La conversion vers des objets transitifs `Map<String, Any>` se fera uniquement dans le bridge (`LocationEngineEventHandler`, `LocationEngineMethodHandler`) via des Mappers.

---

## 3. Justifications

- **Indépendance absolue du moteur** : Flutter ne connaît pas l'implémentation du moteur. La conversion en Map est isolée aux frontières du système.
- **Réponses structurées (JSON)** : Les commandes retournent un objet riche (`EngineResponse`) avec `capabilities`, `status`, et `success` plutôt qu'un simple booléen, gérant les erreurs futures élégamment.

---

## 4. Conséquences

- Création du `CHANNEL_PROTOCOL.md` pour fixer les interfaces.
- Ajout de multiples classes de domaine natives (`EngineEnvelope`, `EngineResponse`) et leurs équivalents Dart.

---

## 5. Hors Périmètre

Cet ADR traite uniquement de la communication temps réel. Il ne traite pas :
- Du design de l'interface graphique Flutter.
- De la synchronisation réseau.
