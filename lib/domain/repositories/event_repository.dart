import '../entities/system_event.dart';

/// Contrat définissant les opérations de persistance pour les événements système (logs).
abstract class EventRepository {
  /// Enregistre un événement système dans le stockage local.
  Future<void> saveEvent(SystemEvent event);

  /// Récupère l'ensemble des événements enregistrés.
  Future<List<SystemEvent>> getAllEvents();

  /// Supprime tous les événements enregistrés.
  Future<void> clearAllEvents();
}
