/// Source de vérité pour les types d'événements émis par le moteur natif Android.
///
/// Cette enum doit rester strictement synchronisée avec son équivalent Kotlin :
/// `com.camertrack.location_engine_poc.engine.domain.EngineEventType`
///
/// Règle : ne jamais renommer une valeur existante. Ajouter une nouvelle valeur
/// et déprécier l'ancienne si besoin.
enum EngineEventType {
  engineStateChanged,
  serviceStarted,
  serviceStopped,
  serviceCreated,
  serviceDestroyed,
  locationReceived,
  locationPersisted,
  warning,
  error,
  syncStarted,
  batchSent,
  batchAcknowledged,
  syncCompleted,
  syncFailed,
  syncStatsUpdated,
  // Sprint 6: SOS events
  sosTriggered,
  sosSent,
  sosAcknowledged,
  sosFailed,
  // Sprint 7: Resilience events
  engineRestarted,
  engineRecovered,
  gpsEnabled,
  gpsDisabled,
  networkAvailable,
  networkLost,
  permissionRevoked,
  // Sprint 8: Security events
  authenticationRequired,
  tokenRefreshStarted,
  tokenRefreshSuccess,
  tokenRefreshFailed,
  authorizationFailed,
  securityStatsUpdated,
  // Sprint 9: Provisioning
  braceletIdentifierGenerated,
  qrDisplayed,
  parentAssociated,
  provisioningCompleted,
  provisioningFailed,
  
  unknown;

  /// Construit un [EngineEventType] depuis la chaîne de caractères envoyée
  /// par le canal natif Android (ex: "LOCATION_RECEIVED").
  static EngineEventType fromString(String? value) {
    switch (value) {
      case 'ENGINE_STATE_CHANGED':
        return EngineEventType.engineStateChanged;
      case 'SERVICE_STARTED':
        return EngineEventType.serviceStarted;
      case 'SERVICE_STOPPED':
        return EngineEventType.serviceStopped;
      case 'SERVICE_CREATED':
        return EngineEventType.serviceCreated;
      case 'SERVICE_DESTROYED':
        return EngineEventType.serviceDestroyed;
      case 'LOCATION_RECEIVED':
        return EngineEventType.locationReceived;
      case 'LOCATION_PERSISTED':
        return EngineEventType.locationPersisted;
      case 'WARNING':
        return EngineEventType.warning;
      case 'ERROR':
        return EngineEventType.error;
      case 'SYNC_STARTED':
        return EngineEventType.syncStarted;
      case 'BATCH_SENT':
        return EngineEventType.batchSent;
      case 'BATCH_ACKNOWLEDGED':
        return EngineEventType.batchAcknowledged;
      case 'SYNC_COMPLETED':
        return EngineEventType.syncCompleted;
      case 'SYNC_FAILED':
        return EngineEventType.syncFailed;
      case 'SYNC_STATS_UPDATED':
        return EngineEventType.syncStatsUpdated;
      case 'SOS_TRIGGERED':
        return EngineEventType.sosTriggered;
      case 'SOS_SENT':
        return EngineEventType.sosSent;
      case 'SOS_ACKNOWLEDGED':
        return EngineEventType.sosAcknowledged;
      case 'SOS_FAILED':
        return EngineEventType.sosFailed;
      case 'ENGINE_RESTARTED':
        return EngineEventType.engineRestarted;
      case 'ENGINE_RECOVERED':
        return EngineEventType.engineRecovered;
      case 'GPS_ENABLED':
        return EngineEventType.gpsEnabled;
      case 'GPS_DISABLED':
        return EngineEventType.gpsDisabled;
      case 'NETWORK_AVAILABLE':
        return EngineEventType.networkAvailable;
      case 'NETWORK_LOST':
        return EngineEventType.networkLost;
      case 'PERMISSION_REVOKED':
        return EngineEventType.permissionRevoked;
      case 'AUTHENTICATION_REQUIRED':
        return EngineEventType.authenticationRequired;
      case 'TOKEN_REFRESH_STARTED':
        return EngineEventType.tokenRefreshStarted;
      case 'TOKEN_REFRESH_SUCCESS':
        return EngineEventType.tokenRefreshSuccess;
      case 'TOKEN_REFRESH_FAILED':
        return EngineEventType.tokenRefreshFailed;
      case 'AUTHORIZATION_FAILED':
        return EngineEventType.authorizationFailed;
      case 'SECURITY_STATS_UPDATED':
        return EngineEventType.securityStatsUpdated;
      case 'BRACELET_IDENTIFIER_GENERATED':
        return EngineEventType.braceletIdentifierGenerated;
      case 'QR_DISPLAYED':
        return EngineEventType.qrDisplayed;
      case 'PARENT_ASSOCIATED':
        return EngineEventType.parentAssociated;
      case 'PROVISIONING_COMPLETED':
        return EngineEventType.provisioningCompleted;
      case 'PROVISIONING_FAILED':
        return EngineEventType.provisioningFailed;
      default:
        return EngineEventType.unknown;
    }
  }

  /// Représentation lisible pour l'affichage dans le dashboard.
  String get label {
    switch (this) {
      case EngineEventType.engineStateChanged:
        return 'ENGINE_STATE_CHANGED';
      case EngineEventType.serviceStarted:
        return 'SERVICE_STARTED';
      case EngineEventType.serviceStopped:
        return 'SERVICE_STOPPED';
      case EngineEventType.serviceCreated:
        return 'SERVICE_CREATED';
      case EngineEventType.serviceDestroyed:
        return 'SERVICE_DESTROYED';
      case EngineEventType.locationReceived:
        return 'LOCATION_RECEIVED';
      case EngineEventType.locationPersisted:
        return 'LOCATION_PERSISTED';
      case EngineEventType.warning:
        return 'WARNING';
      case EngineEventType.error:
        return 'ERROR';
      case EngineEventType.syncStarted:
        return 'SYNC_STARTED';
      case EngineEventType.batchSent:
        return 'BATCH_SENT';
      case EngineEventType.batchAcknowledged:
        return 'BATCH_ACKNOWLEDGED';
      case EngineEventType.syncCompleted:    return "SYNC_COMPLETED";
      case EngineEventType.syncFailed:       return "SYNC_FAILED";
      case EngineEventType.syncStatsUpdated: return "SYNC_STATS_UPDATED";
      case EngineEventType.sosTriggered:     return "SOS_TRIGGERED";
      case EngineEventType.sosSent:          return "SOS_SENT";
      case EngineEventType.sosAcknowledged:  return "SOS_ACKNOWLEDGED";
      case EngineEventType.sosFailed:        return "SOS_FAILED";
      case EngineEventType.engineRestarted:  return "ENGINE_RESTARTED";
      case EngineEventType.engineRecovered:  return "ENGINE_RECOVERED";
      case EngineEventType.gpsEnabled:       return "GPS_ENABLED";
      case EngineEventType.gpsDisabled:      return "GPS_DISABLED";
      case EngineEventType.networkAvailable: return "NETWORK_AVAILABLE";
      case EngineEventType.networkLost:      return "NETWORK_LOST";
      case EngineEventType.permissionRevoked:return "PERMISSION_REVOKED";
      case EngineEventType.authenticationRequired: return "AUTHENTICATION_REQUIRED";
      case EngineEventType.tokenRefreshStarted:    return "TOKEN_REFRESH_STARTED";
      case EngineEventType.tokenRefreshSuccess:    return "TOKEN_REFRESH_SUCCESS";
      case EngineEventType.tokenRefreshFailed:     return "TOKEN_REFRESH_FAILED";
      case EngineEventType.authorizationFailed:    return "AUTHORIZATION_FAILED";
      case EngineEventType.securityStatsUpdated:   return "SECURITY_STATS_UPDATED";
      case EngineEventType.braceletIdentifierGenerated: return "BRACELET_IDENTIFIER_GENERATED";
      case EngineEventType.qrDisplayed:            return "QR_DISPLAYED";
      case EngineEventType.parentAssociated:       return "PARENT_ASSOCIATED";
      case EngineEventType.provisioningCompleted:  return "PROVISIONING_COMPLETED";
      case EngineEventType.provisioningFailed:     return "PROVISIONING_FAILED";
      case EngineEventType.unknown:          return "UNKNOWN";
    }
  }
}
