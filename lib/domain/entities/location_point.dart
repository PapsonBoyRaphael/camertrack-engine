/// Entité immuable représentant un point de géolocalisation capturé.
class LocationPoint {
  /// Latitude en degrés.
  final double latitude;

  /// Longitude en degrés.
  final double longitude;

  /// Précision horizontale en mètres.
  final double accuracy;

  /// Altitude au-dessus du niveau de la mer en mètres.
  final double altitude;

  /// Vitesse en mètres par seconde.
  final double speed;

  /// Cap/Direction en degrés (0.0 - 360.0).
  final double bearing;

  /// Date et heure précises de la capture.
  final DateTime timestamp;

  /// Constructeur standard.
  const LocationPoint({
    required this.latitude,
    required this.longitude,
    required this.accuracy,
    required this.altitude,
    required this.speed,
    required this.bearing,
    required this.timestamp,
  });

  /// Crée une copie de cette instance en remplaçant sélectivement certaines propriétés.
  LocationPoint copyWith({
    double? latitude,
    double? longitude,
    double? accuracy,
    double? altitude,
    double? speed,
    double? bearing,
    DateTime? timestamp,
  }) {
    return LocationPoint(
      latitude: latitude ?? this.latitude,
      longitude: longitude ?? this.longitude,
      accuracy: accuracy ?? this.accuracy,
      altitude: altitude ?? this.altitude,
      speed: speed ?? this.speed,
      bearing: bearing ?? this.bearing,
      timestamp: timestamp ?? this.timestamp,
    );
  }

  /// Sérialise l'entité en JSON.
  Map<String, dynamic> toJson() {
    return {
      'latitude': latitude,
      'longitude': longitude,
      'accuracy': accuracy,
      'altitude': altitude,
      'speed': speed,
      'bearing': bearing,
      'timestamp': timestamp.toIso8601String(),
    };
  }

  /// Désérialise l'entité depuis un format JSON.
  factory LocationPoint.fromJson(Map<String, dynamic> json) {
    return LocationPoint(
      latitude: (json['latitude'] as num).toDouble(),
      longitude: (json['longitude'] as num).toDouble(),
      accuracy: (json['accuracy'] as num).toDouble(),
      altitude: (json['altitude'] as num).toDouble(),
      speed: (json['speed'] as num).toDouble(),
      bearing: (json['bearing'] as num).toDouble(),
      timestamp: DateTime.parse(json['timestamp'] as String),
    );
  }

  @override
  String toString() {
    return 'LocationPoint(lat: $latitude, lon: $longitude, acc: $accuracy, alt: $altitude, spd: $speed, brg: $bearing, time: $timestamp)';
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;

    return other is LocationPoint &&
        other.latitude == latitude &&
        other.longitude == longitude &&
        other.accuracy == accuracy &&
        other.altitude == altitude &&
        other.speed == speed &&
        other.bearing == bearing &&
        other.timestamp == timestamp;
  }

  @override
  int get hashCode {
    return latitude.hashCode ^
        longitude.hashCode ^
        accuracy.hashCode ^
        altitude.hashCode ^
        speed.hashCode ^
        bearing.hashCode ^
        timestamp.hashCode;
  }
}
