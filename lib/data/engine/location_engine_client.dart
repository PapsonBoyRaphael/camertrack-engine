import 'package:flutter/services.dart';
import '../../domain/engine/engine_envelope.dart';
import '../../domain/engine/engine_response.dart';
import '../../domain/engine/engine_status.dart';

class LocationEngineClient {
  static const MethodChannel _methodChannel = MethodChannel('com.camertrack.location/control');
  static const EventChannel _eventChannel = EventChannel('com.camertrack.location/events');

  Future<EngineResponse> start({String? correlationId}) async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('start', {
        if (correlationId != null) 'correlationId': correlationId,
      });
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> stop({String? correlationId}) async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('stop', {
        if (correlationId != null) 'correlationId': correlationId,
      });
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> status() async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('status');
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> triggerSos() async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('triggerSos');
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> requestGpsActivation() async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('requestGpsActivation');
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> getActivationState() async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('getActivationState');
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> startProvisioning() async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('startProvisioning');
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Future<EngineResponse> mockProvisioningSuccess({String? accessToken, String? refreshToken}) async {
    try {
      final result = await _methodChannel.invokeMapMethod<String, dynamic>('mockProvisioningSuccess', {
        if (accessToken != null) 'accessToken': accessToken,
        if (refreshToken != null) 'refreshToken': refreshToken,
      });
      return EngineResponse.fromMap(result ?? {});
    } on PlatformException catch (e) {
      return EngineResponse(
        success: false,
        status: EngineStatus.error,
        engineVersion: 'unknown',
        message: e.message ?? 'Unknown error',
        errorCode: e.code,
        capabilities: {},
      );
    }
  }

  Stream<EngineEnvelope> get events {
    return _eventChannel.receiveBroadcastStream().map((dynamic event) {
      final map = Map<String, dynamic>.from(event);
      return EngineEnvelope.fromMap(map);
    });
  }
}
