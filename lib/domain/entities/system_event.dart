/// Entité immuable représentant un événement système ou un log d'activité.
class SystemEvent {
  /// Date et heure de l'événement.
  final DateTime timestamp;

  /// Niveau de gravité ou de verbosité (ex: DEBUG, INFO, WARNING, ERROR).
  final String level;

  /// Description textuelle de l'événement.
  final String message;

  /// Composant ou service à l'origine de l'événement (ex: KotlinService, Sqlite, UI).
  final String source;

  /// Constructeur standard.
  const SystemEvent({
    required this.timestamp,
    required this.level,
    required this.message,
    required this.source,
  });

  /// Crée une copie de cette instance en remplaçant sélectivement certaines propriétés.
  SystemEvent copyWith({
    DateTime? timestamp,
    String? level,
    String? message,
    String? source,
  }) {
    return SystemEvent(
      timestamp: timestamp ?? this.timestamp,
      level: level ?? this.level,
      message: message ?? this.message,
      source: source ?? this.source,
    );
  }

  /// Sérialise l'entité en JSON.
  Map<String, dynamic> toJson() {
    return {
      'timestamp': timestamp.toIso8601String(),
      'level': level,
      'message': message,
      'source': source,
    };
  }

  /// Désérialise l'entité depuis un format JSON.
  factory SystemEvent.fromJson(Map<String, dynamic> json) {
    return SystemEvent(
      timestamp: DateTime.parse(json['timestamp'] as String),
      level: json['level'] as String,
      message: json['message'] as String,
      source: json['source'] as String,
    );
  }

  @override
  String toString() {
    return 'SystemEvent(time: $timestamp, lvl: $level, src: $source, msg: $message)';
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;

    return other is SystemEvent &&
        other.timestamp == timestamp &&
        other.level == level &&
        other.message == message &&
        other.source == source;
  }

  @override
  int get hashCode {
    return timestamp.hashCode ^ level.hashCode ^ message.hashCode ^ source.hashCode;
  }
}
