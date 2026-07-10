/// Configuration globale de l'application Flutter.
///
/// Ces constantes doivent rester synchronisées avec leur équivalent natif
/// Android défini dans [SyncConfig.kt].
class AppConfig {
  AppConfig._(); // Classe non instanciable

  /// URL de base de l'API backend.
  ///
  /// Doit correspondre à [SyncConfig.API_BASE_URL] côté Kotlin.
  /// Modifier cette valeur pour changer d'environnement (dev / staging / prod).
  static const String apiBaseUrl = 'http://192.168.50.69:3000';
}
