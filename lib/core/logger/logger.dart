import 'dart:developer' as developer;

/// Niveau de gravité des logs.
enum LogLevel {
  debug,
  info,
  warning,
  error,
}

/// Contrat abstrait pour la journalisation dans l'application.
///
/// Toutes les classes de l'application doivent passer par ce logger
/// pour assurer la traçabilité sans utiliser directement [print].
abstract class Logger {
  /// Log de débogage pour le développement.
  void debug(String message, {Object? error, StackTrace? stackTrace, String? tag});

  /// Log d'information générale.
  void info(String message, {String? tag});

  /// Log d'avertissement pour des situations anormales mais non bloquantes.
  void warning(String message, {Object? error, StackTrace? stackTrace, String? tag});

  /// Log d'erreur critique.
  void error(String message, {required Object error, StackTrace? stackTrace, String? tag});
}

/// Implémentation par défaut du [Logger] écrivant dans la console de développement.
///
/// Utilise [developer.log] pour une meilleure intégration avec les outils
/// de débogage Flutter (DevTools) sans polluer la sortie de production standard.
class ConsoleLogger implements Logger {
  const ConsoleLogger();

  @override
  void debug(String message, {Object? error, StackTrace? stackTrace, String? tag}) {
    _log(LogLevel.debug, message, error: error, stackTrace: stackTrace, tag: tag);
  }

  @override
  void info(String message, {String? tag}) {
    _log(LogLevel.info, message, tag: tag);
  }

  @override
  void warning(String message, {Object? error, StackTrace? stackTrace, String? tag}) {
    _log(LogLevel.warning, message, error: error, stackTrace: stackTrace, tag: tag);
  }

  @override
  void error(String message, {required Object error, StackTrace? stackTrace, String? tag}) {
    _log(LogLevel.error, message, error: error, stackTrace: stackTrace, tag: tag);
  }

  void _log(
    LogLevel level,
    String message, {
    Object? error,
    StackTrace? stackTrace,
    String? tag,
  }) {
    final logTag = tag ?? 'LocationEngine';
    final levelName = level.name.toUpperCase();
    final formattedMessage = '[$levelName] $message';

    developer.log(
      formattedMessage,
      name: logTag,
      error: error,
      stackTrace: stackTrace,
      level: _getSeverityLevel(level),
    );
  }

  int _getSeverityLevel(LogLevel level) {
    switch (level) {
      case LogLevel.debug:
        return 500;
      case LogLevel.info:
        return 800;
      case LogLevel.warning:
        return 900;
      case LogLevel.error:
        return 1000;
    }
  }
}
