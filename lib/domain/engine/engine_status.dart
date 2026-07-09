enum EngineStatus {
  stopped,
  starting,
  running,
  stopping,
  error,
  degraded;

  factory EngineStatus.fromString(String value) {
    return EngineStatus.values.firstWhere(
      (e) => e.name.toUpperCase() == value.toUpperCase(),
      orElse: () => EngineStatus.error,
    );
  }
}
