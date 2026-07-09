import 'engine_status.dart';

class EngineResponse {
  final bool success;
  final EngineStatus status;
  final String engineVersion;
  final String message;
  final String? errorCode;
  final Map<String, dynamic> capabilities;
  final String? engineSessionId;
  final int? pendingLocations;
  final Map<String, dynamic>? payload;

  EngineResponse({
    required this.success,
    required this.status,
    required this.engineVersion,
    required this.message,
    this.errorCode,
    required this.capabilities,
    this.engineSessionId,
    this.pendingLocations,
    this.payload,
  });

  factory EngineResponse.fromMap(Map<String, dynamic> map) {
    return EngineResponse(
      success: map['success'] ?? false,
      status: EngineStatus.fromString(map['status'] ?? 'ERROR'),
      engineVersion: map['engineVersion'] ?? '1.0.0',
      message: map['message'] ?? '',
      errorCode: map['error_code'],
      capabilities: Map<String, dynamic>.from(map['capabilities'] ?? {}),
      engineSessionId: map['engineSessionId'],
      pendingLocations: map['pendingLocations'],
      payload: map['payload'] != null ? Map<String, dynamic>.from(map['payload']) : null,
    );
  }
}
