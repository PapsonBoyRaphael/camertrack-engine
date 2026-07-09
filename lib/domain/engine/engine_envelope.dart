import 'engine_event_type.dart';

/// Enveloppe standardisée de communication entre le moteur natif Android et Flutter.
///
/// Version du protocole : 1
/// Documentation complète : doc/protocol/001-engine-envelope-v1.md
class EngineEnvelope {
  final String id;
  final String? correlationId;
  final int version;
  final int payloadVersion;
  final EngineEventType type;
  final int timestamp;
  final String source;
  final String? engineSessionId;
  final String severity;
  final dynamic payload;

  EngineEnvelope({
    required this.id,
    this.correlationId,
    required this.version,
    required this.payloadVersion,
    required this.type,
    required this.timestamp,
    required this.source,
    this.engineSessionId,
    required this.severity,
    this.payload,
  });

  factory EngineEnvelope.fromMap(Map<String, dynamic> map) {
    return EngineEnvelope(
      id: map['id'] ?? '',
      correlationId: map['correlationId'],
      version: map['version'] ?? 1,
      payloadVersion: map['payloadVersion'] ?? 1,
      type: EngineEventType.fromString(map['type']),
      timestamp: map['timestamp'] ?? 0,
      source: map['source'] ?? '',
      engineSessionId: map['engineSessionId'],
      severity: map['severity'] ?? 'INFO',
      payload: map['payload'],
    );
  }

  /// Retourne le payload comme une Map typée, ou null si non applicable.
  Map<String, dynamic>? get payloadAsMap {
    if (payload is Map) {
      return Map<String, dynamic>.from(payload as Map);
    }
    return null;
  }
}
