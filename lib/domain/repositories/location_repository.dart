import '../entities/location_point.dart';

/// Contrat définissant les opérations de persistance pour les points de géolocalisation.
abstract class LocationRepository {
  /// Enregistre un point de géolocalisation dans le stockage local.
  Future<void> saveLocation(LocationPoint location);

  /// Récupère tous les points enregistrés en base.
  Future<List<LocationPoint>> getAllLocations();

  /// Supprime tous les points de la base locale.
  Future<void> clearAllLocations();
}
