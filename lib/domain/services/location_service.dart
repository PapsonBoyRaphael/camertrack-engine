import '../entities/location_point.dart';
import '../entities/tracking_status.dart';

/// Contrat du service de géolocalisation.
///
/// Définit l'API de contrôle du moteur de localisation en arrière-plan
/// pour démarrer, arrêter et écouter les changements de position.
abstract class LocationService {
  /// Démarre le service de localisation en arrière-plan.
  Future<void> start();

  /// Arrête proprement le service de localisation en arrière-plan.
  Future<void> stop();

  /// Flux continu de diffusion des coordonnées GPS capturées.
  Stream<LocationPoint> get locationStream;

  /// État actuel du suivi de géolocalisation.
  TrackingStatus get status;
}
