/// Représente les différents états possibles du moteur de géolocalisation.
enum TrackingStatus {
  /// Le service est arrêté et ne consomme pas de ressources GPS.
  stopped,

  /// Le service est en cours d'initialisation ou d'acquisition du premier fix.
  starting,

  /// Le service fonctionne activement et collecte les coordonnées.
  running,

  /// Le service est temporairement suspendu.
  paused,

  /// Le service a rencontré une erreur critique (ex: permissions manquantes, GPS désactivé).
  error,
}
