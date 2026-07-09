# Guide : Comment Kotlin et Flutter communiquent

> **Objectif** : Comprendre, en lisant le code réel du projet, comment le moteur natif Android (Kotlin) et le tableau de bord (Flutter/Dart) échangent des données.
>
> **Voir aussi** : [`CHANNEL_PROTOCOL.md`](../CHANNEL_PROTOCOL.md) pour le contrat formel, [`adr/0004-communication-flutter-android.md`](../adr/0004-communication-flutter-android.md) pour la décision d'architecture.

---

## La règle fondamentale

Kotlin et Dart tournent dans deux machines virtuelles séparées. Ils ne peuvent pas s'appeler directement. Android fournit deux "tuyaux" standardisés appelés **Channels**. Ces canaux ne transportent que des types primitifs : `String`, `Int`, `Map`, `List`, `bool`.

```
[ Android / Kotlin ]  ←──── Channels ────→  [ Flutter / Dart ]
     (Moteur)                                   (Tableau de bord)
```

---

## Les deux canaux du projet

Les deux canaux sont **enregistrés dans `MainActivity.kt`** au démarrage de l'application :

```kotlin
// Canal de commandes : Flutter → Kotlin (requête/réponse)
MethodChannel(binaryMessenger, "com.camertrack.location/control")
    .setMethodCallHandler(LocationEngineMethodHandler(this))

// Canal d'événements : Kotlin → Flutter (flux continu)
EventChannel(binaryMessenger, "com.camertrack.location/events")
    .setStreamHandler(LocationEngineEventHandler())
```

Le nom en chaîne (`"com.camertrack.location/control"`) est le seul lien entre les deux mondes.
Le même nom doit être utilisé exactement côté Dart.

```dart
// Côté Dart — LocationEngineClient
static const MethodChannel _methodChannel =
    MethodChannel('com.camertrack.location/control');

static const EventChannel _eventChannel =
    EventChannel('com.camertrack.location/events');
```

---

## Canal 1 — `MethodChannel` : Flutter commande Kotlin

**Sens** : Flutter → Kotlin (avec réponse synchrone)  
**Usage** : `start`, `stop`, `status`

### Côté Flutter (Dart) — l'émetteur de commandes

```dart
// lib/data/engine/location_engine_client.dart
Future<EngineResponse> start({String? correlationId}) async {
  final result = await _methodChannel.invokeMapMethod<String, dynamic>(
    'start',
    {'correlationId': correlationId},
  );
  return EngineResponse.fromMap(result ?? {});
}
```

### Côté Kotlin — le récepteur de commandes

```kotlin
// bridge/LocationEngineMethodHandler.kt
override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
    when (call.method) {
        "start"  -> handleStart(call, result)
        "stop"   -> handleStop(call, result)
        "status" -> handleStatus(call, result)
        else     -> result.notImplemented()
    }
}

private fun handleStart(call: MethodCall, result: MethodChannel.Result) {
    // Lance le BackgroundLocationService
    context.startForegroundService(intent)
    // Répond à Flutter
    result.success(EngineMappers.toMap(response))
}
```

**Ce qui se passe :** Flutter appelle `invokeMethod("start")` → Kotlin reçoit dans `onMethodCall()`, lance le service GPS et répond via `result.success(...)` → Flutter reçoit la `Map` et la convertit en `EngineResponse`.

---

## Canal 2 — `EventChannel` : Kotlin informe Flutter

**Sens** : Kotlin → Flutter (flux unidirectionnel, temps réel)  
**Usage** : positions GPS, logs, changements d'état

### Côté Kotlin — le producteur d'événements

```kotlin
// bridge/LocationEngineEventHandler.kt
override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
    eventJob = scope.launch {
        // Écoute le flux interne du moteur Kotlin (SharedFlow)
        LocationEngineState.events.collect { envelope ->
            // Convertit l'objet Kotlin en Map primitive lisible par Dart
            events?.success(EngineMappers.toMap(envelope))
        }
    }
}
```

Chaque fois que le GPS produit une position (`LocationProcessor.processLocation()`), l'événement remonte via `LocationEngineState.emitEvent()`, est collecté ici et poussé vers Flutter.

### Côté Flutter (Dart) — le consommateur d'événements

```dart
// lib/data/engine/location_engine_client.dart
Stream<EngineEnvelope> get events {
  return _eventChannel.receiveBroadcastStream().map((dynamic event) {
    final map = Map<String, dynamic>.from(event);
    return EngineEnvelope.fromMap(map); // reconstruction de l'objet Dart
  });
}

// lib/presentation/pages/engine_dashboard_page.dart
_client.events.listen((envelope) {
  switch (envelope.type) {
    case EngineEventType.locationReceived:
      setState(() { _lastLat = payload['latitude']; ... });
    case EngineEventType.locationPersisted:
      setState(() { _persistedCount++; });
    ...
  }
});
```

---

## Le traducteur — `EngineMappers`

Kotlin et Dart ne partagent pas les mêmes types d'objets. `EngineMappers` est la "douane" : il convertit les objets Kotlin fortement typés en `Map<String, Any?>` que le Channel peut transporter.

```kotlin
// bridge/EngineMappers.kt
fun toMap(envelope: EngineEnvelope): Map<String, Any?> {
    return mapOf(
        "id"              to envelope.id,
        "type"            to envelope.type.name,   // enum → String
        "timestamp"       to envelope.timestamp,
        "source"          to envelope.source,
        "engineSessionId" to envelope.engineSessionId,
        "severity"        to envelope.severity.name, // enum → String
        "payload"         to envelope.payload
    )
}
```

Côté Dart, `EngineEnvelope.fromMap()` fait l'opération inverse :

```dart
// lib/domain/engine/engine_envelope.dart
factory EngineEnvelope.fromMap(Map<String, dynamic> map) {
  return EngineEnvelope(
    id:              map['id'] ?? '',
    type:            EngineEventType.fromString(map['type']), // String → enum
    timestamp:       map['timestamp'] ?? 0,
    source:          map['source'] ?? '',
    engineSessionId: map['engineSessionId'],
    severity:        map['severity'] ?? 'INFO',
    payload:         map['payload'],
  );
}
```

---

## Schéma récapitulatif complet

```
GPS (Android)
    │
    ▼
LocationProcessor.processLocation()
    │  crée un EngineEnvelope Kotlin
    ▼
LocationEngineState.emitEvent(envelope)
    │  SharedFlow interne au moteur Kotlin
    ▼
LocationEngineEventHandler.onListen()
    │  collecte le SharedFlow
    │  EngineMappers.toMap(envelope) → Map<String, Any?>
    ▼
EventChannel ("com.camertrack.location/events")
    │  transport Android natif (primitifs uniquement)
    ▼
LocationEngineClient.events (Stream Dart)
    │  EngineEnvelope.fromMap(map) → EngineEnvelope Dart
    ▼
EngineDashboardPage._listenToEvents()
    │  switch(envelope.type) { ... }
    ▼
setState() → Affichage mis à jour sur l'écran
```

---

## Fichiers clés à retenir

| Rôle | Fichier |
|---|---|
| Enregistrement des canaux | `android/.../MainActivity.kt` |
| Réception des commandes (Kotlin) | `bridge/LocationEngineMethodHandler.kt` |
| Émission des événements (Kotlin) | `bridge/LocationEngineEventHandler.kt` |
| Traducteur Kotlin ↔ Map | `bridge/EngineMappers.kt` |
| Envoi des commandes (Dart) | `lib/data/engine/location_engine_client.dart` |
| Désérialisation des événements (Dart) | `lib/domain/engine/engine_envelope.dart` |
| Typage des événements (Dart) | `lib/domain/engine/engine_event_type.dart` |
| Affichage temps réel (Dart) | `lib/presentation/pages/engine_dashboard_page.dart` |
