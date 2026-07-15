import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../../data/engine/location_engine_client.dart';
import '../../domain/engine/engine_envelope.dart';
import '../../domain/engine/engine_event_type.dart';
import '../../domain/engine/engine_status.dart';

/// Dashboard de validation technique du moteur de localisation natif Android.
///
/// Permet de visualiser en temps réel :
/// - Le statut du service (RUNNING / STOPPED)
/// - La session en cours (ID)
/// - La dernière position GPS reçue
/// - Le nombre de positions persistées et en attente de sync
/// - Les derniers événements du moteur (console de logs)
class EngineDashboardPage extends StatefulWidget {
  const EngineDashboardPage({super.key});

  @override
  State<EngineDashboardPage> createState() => _EngineDashboardPageState();
}

class _EngineDashboardPageState extends State<EngineDashboardPage>
    with TickerProviderStateMixin {
  final _client = LocationEngineClient();
  final List<EngineEnvelope> _events = [];
  final ScrollController _logScrollController = ScrollController();

  EngineStatus _status = EngineStatus.stopped;
  String? _sessionId;
  double? _lastLat;
  double? _lastLng;
  double? _lastAccuracy;
  bool _isLoading = false;

  // Statistiques de synchronisation
  int _pendingCount = 0;
  int _inProgressCount = 0;
  int _syncedCount = 0;
  int _failedCount = 0;
  int _batchesSentCount = 0;
  String? _lastSyncTime;
  bool _isNetworkOnline = false;
  int? _oldestPendingTimestamp;
  int? _oldestPendingAgeMs;

  bool _isGpsEnabled = true;
  bool _hasPermissions = true;

  // Observabilité Sprint 10
  int _sosPendingCount = 0;
  int _sosSyncedCount = 0;
  int _sosFailedCount = 0;
  int _sosInProgressCount = 0;
  int _averageSyncTimeMs = 0;
  double _averageBatchSize = 0.0;
  int _totalRetries = 0;
  int _tokenRefreshCount = 0;

  // Statuts des composants
  String _gpsComponentStatus = "STOPPED";
  String _sosComponentStatus = "STOPPED";
  String _syncComponentStatus = "STOPPED";
  String _authComponentStatus = "UNAUTHENTICATED";
  String _networkComponentStatus = "OFFLINE";
  String _dbComponentStatus = "HEALTHY";

  String? _lastErrorMessage;

  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  static const _maxLogLines = 100;

  @override
  void initState() {
    super.initState();
    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 1),
    )..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 0.5, end: 1.0).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );

    _checkStatus();
    _listenToEvents();
  }

  @override
  void dispose() {
    _pulseController.dispose();
    _logScrollController.dispose();
    super.dispose();
  }

  Future<void> _checkStatus() async {
    final response = await _client.status();
    setState(() {
      _status = response.status;
    });
  }

  void _listenToEvents() {
    _client.events.listen((envelope) {
      setState(() {
        if (envelope.type != EngineEventType.syncStatsUpdated) {
          _events.insert(0, envelope);
          if (_events.length > _maxLogLines) {
            _events.removeLast();
          }
        }

        // Extraction des données métier
        final payload = envelope.payloadAsMap;

        switch (envelope.type) {
          case EngineEventType.serviceStarted:
          case EngineEventType.engineRestarted:
            _status = EngineStatus.running;
            _sessionId = envelope.engineSessionId;
            _hasPermissions = true; // On assume que si le service démarre, on a les permissions
            break;
          case EngineEventType.serviceStopped:
            _status = EngineStatus.stopped;
            break;
          case EngineEventType.gpsEnabled:
            _isGpsEnabled = true;
            break;
          case EngineEventType.gpsDisabled:
            _isGpsEnabled = false;
            _client.requestGpsActivation();
            break;
          case EngineEventType.networkAvailable:
            _isNetworkOnline = true;
            break;
          case EngineEventType.networkLost:
            _isNetworkOnline = false;
            break;
          case EngineEventType.permissionRevoked:
            _hasPermissions = false;
            _status = EngineStatus.degraded;
            break;
          case EngineEventType.locationReceived:
            if (payload != null) {
              _lastLat = (payload['latitude'] as num?)?.toDouble();
              _lastLng = (payload['longitude'] as num?)?.toDouble();
              _lastAccuracy = (payload['accuracy'] as num?)?.toDouble();
            }
            break;
          case EngineEventType.locationPersisted:
            break;
          case EngineEventType.syncStatsUpdated:
            if (payload != null) {
              _pendingCount = (payload['pending'] as num?)?.toInt() ?? 0;
              _inProgressCount = (payload['inProgress'] as num?)?.toInt() ?? 0;
              _syncedCount = (payload['synced'] as num?)?.toInt() ?? 0;
              _failedCount = (payload['failed'] as num?)?.toInt() ?? 0;
              _batchesSentCount = (payload['batchesSent'] as num?)?.toInt() ?? 0;
              _isNetworkOnline = payload['networkOnline'] as bool? ?? false;
              _oldestPendingTimestamp = (payload['oldestPendingTimestamp'] as num?)?.toInt();
              _oldestPendingAgeMs = (payload['oldestPendingAgeMs'] as num?)?.toInt();
              
              _sosPendingCount = (payload['sosPending'] as num?)?.toInt() ?? 0;
              _sosSyncedCount = (payload['sosSynced'] as num?)?.toInt() ?? 0;
              _sosFailedCount = (payload['sosFailed'] as num?)?.toInt() ?? 0;
              _sosInProgressCount = (payload['sosInProgress'] as num?)?.toInt() ?? 0;
              _averageSyncTimeMs = (payload['averageSyncTimeMs'] as num?)?.toInt() ?? 0;
              _averageBatchSize = (payload['averageBatchSize'] as num?)?.toDouble() ?? 0.0;
              _totalRetries = (payload['totalRetries'] as num?)?.toInt() ?? 0;
              _tokenRefreshCount = (payload['tokenRefreshCount'] as num?)?.toInt() ?? _tokenRefreshCount;
              
              _gpsComponentStatus = payload['gpsStatus'] as String? ?? "STOPPED";
              _sosComponentStatus = payload['sosStatus'] as String? ?? "STOPPED";
              _syncComponentStatus = payload['syncStatus'] as String? ?? "STOPPED";
              _authComponentStatus = payload['authStatus'] as String? ?? "UNAUTHENTICATED";
              _networkComponentStatus = _isNetworkOnline ? "CONNECTED" : "OFFLINE";
              _dbComponentStatus = payload['dbStatus'] as String? ?? "HEALTHY";
              _lastErrorMessage = payload['lastErrorMessage'] as String?;

              final timestamp = payload['lastSyncTimestamp'] as num?;
              if (timestamp != null && timestamp > 0) {
                final dt = DateTime.fromMillisecondsSinceEpoch(timestamp.toInt());
                _lastSyncTime = "${dt.hour.toString().padLeft(2, '0')}:${dt.minute.toString().padLeft(2, '0')}:${dt.second.toString().padLeft(2, '0')}";
              }
            }
            break;
          case EngineEventType.securityStatsUpdated:
            if (payload != null) {
              final auth = payload['authenticated'] as bool? ?? false;
              _authComponentStatus = auth ? "AUTHENTICATED" : "UNAUTHENTICATED";
              _tokenRefreshCount = (payload['refreshCount'] as num?)?.toInt() ?? _tokenRefreshCount;
            }
            break;
          default:
            break;
        }
      });
    }, onError: (error) {
      debugPrint('EngineEvent Stream Error: $error');
    });
  }

  Future<void> _startEngine() async {
    setState(() => _isLoading = true);
    final response = await _client.start(correlationId: 'dashboard_start_btn');
    setState(() {
      _status = response.status;
      if (response.success) {
        _lastLat = null;
        _lastLng = null;
        _lastAccuracy = null;
      }
      _isLoading = false;
    });

    // Interprétation des codes d'erreur du preflight
    if (!response.success) {
      _handleStartError(response.errorCode, response.message);
    }
  }

  void _handleStartError(String? errorCode, String message) {
    switch (errorCode) {
      case 'PERMISSIONS_DENIED':
        _showBanner(
          icon: Icons.security_rounded,
          color: const Color(0xFFD29922),
          title: 'Permissions manquantes',
          body: 'Autorisez la localisation dans les réglages de l\'application.',
        );
        break;
      case 'LOCATION_DISABLED':
        // La boîte système est déjà ouverte par Android — pas de message supplémentaire
        _showBanner(
          icon: Icons.gps_off_rounded,
          color: const Color(0xFF58A6FF),
          title: 'Activation du GPS demandée',
          body: 'Répondez à la boîte de dialogue système.',
        );
        break;
      case 'GPS_DIALOG_DISMISSED':
        _showBanner(
          icon: Icons.gps_off_rounded,
          color: const Color(0xFFF85149),
          title: 'Localisation désactivée',
          body: 'Le GPS est nécessaire pour démarrer le moteur.',
        );
        break;
      case 'LOCATION_NOT_RESOLVABLE':
        _showBanner(
          icon: Icons.location_disabled_rounded,
          color: const Color(0xFFF85149),
          title: 'GPS non disponible',
          body: 'La localisation ne peut pas être activée sur cet appareil.',
        );
        break;
      default:
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
          content: Text(message),
          behavior: SnackBarBehavior.floating,
          backgroundColor: const Color(0xFF30363D),
        ));
    }
  }

  void _showBanner({
    required IconData icon,
    required Color color,
    required String title,
    required String body,
  }) {
    ScaffoldMessenger.of(context).showMaterialBanner(
      MaterialBanner(
        backgroundColor: const Color(0xFF161B22),
        dividerColor: Colors.transparent,
        leading: Icon(icon, color: color),
        content: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(title,
                style: TextStyle(
                    color: color,
                    fontWeight: FontWeight.w700,
                    fontSize: 13)),
            Text(body,
                style: const TextStyle(
                    color: Color(0xFF8B949E), fontSize: 12)),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () =>
                ScaffoldMessenger.of(context).hideCurrentMaterialBanner(),
            child: const Text('OK',
                style: TextStyle(color: Color(0xFF58A6FF))),
          ),
        ],
      ),
    );
  }

  Future<void> _stopEngine() async {
    setState(() => _isLoading = true);
    final response = await _client.stop(correlationId: 'dashboard_stop_btn');
    setState(() {
      _status = response.status;
      _isLoading = false;
    });
    debugPrint('Stop Result: ${response.message}');
  }

  Future<void> _triggerSos() async {
    final response = await _client.triggerSos();
    if (!mounted) return;
    if (!response.success) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(response.message),
        behavior: SnackBarBehavior.floating,
        backgroundColor: const Color(0xFFDA3633),
      ));
    }
  }

  // ─── UI ─────────────────────────────────────────────────────────────────────

  @override
  Widget build(BuildContext context) {
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: SystemUiOverlayStyle.light,
      child: Scaffold(
        backgroundColor: const Color(0xFF0D1117),
        body: SafeArea(
          child: Column(
            children: [
              _buildHeader(),
              Expanded(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  child: Column(
                    children: [
                      const SizedBox(height: 16),
                      _buildStatusCard(),
                      const SizedBox(height: 12),
                      _buildGpsCard(),
                      const SizedBox(height: 12),
                      _buildStatsRow(),
                      const SizedBox(height: 12),
                      _buildTimeline(),
                      const SizedBox(height: 24),
                    ],
                  ),
                ),
              ),
              _buildControlBar(),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildHeader() {
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 16, 8, 12),
      child: Row(
        children: [
          // Icône radar
          Container(
            padding: const EdgeInsets.all(8),
            decoration: BoxDecoration(
              color: const Color(0xFF1E2A3A),
              borderRadius: BorderRadius.circular(10),
            ),
            child: const Icon(Icons.radar, color: Color(0xFF58A6FF), size: 20),
          ),
          const SizedBox(width: 10),
          // Titre : Expanded + FittedBox → se contracte automatiquement sur écran étroit
          Expanded(
            child: FittedBox(
              fit: BoxFit.scaleDown,
              alignment: Alignment.centerLeft,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: const [
                  Text(
                    'CamerTrack Engine',
                    style: TextStyle(
                      color: Color(0xFFE6EDF3),
                      fontSize: 17,
                      fontWeight: FontWeight.w700,
                      letterSpacing: -0.3,
                    ),
                  ),
                  Text(
                    'Technical Dashboard',
                    style: TextStyle(
                      color: Color(0xFF8B949E),
                      fontSize: 11,
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(width: 8),
          // Tableau de bord technique (Badges)
          Expanded(
            child: SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              reverse: true,
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  _buildMiniBadge('Service', _status == EngineStatus.running),
                  const SizedBox(width: 4),
                  GestureDetector(
                    onTap: () {
                      if (!_isGpsEnabled) {
                        _client.requestGpsActivation();
                      }
                    },
                    child: _buildMiniBadge('GPS', _isGpsEnabled),
                  ),
                  const SizedBox(width: 4),
                  _buildMiniBadge('Net', _isNetworkOnline),
                  const SizedBox(width: 4),
                  _buildMiniBadge('Room', _status == EngineStatus.running),
                  const SizedBox(width: 4),
                  _buildMiniBadge('Sync', _status == EngineStatus.running && _isNetworkOnline),
                  const SizedBox(width: 4),
                  _buildMiniBadge('SOS', _status == EngineStatus.running),
                  const SizedBox(width: 4),
                  _buildMiniBadge('Perm', _hasPermissions),
                ],
              ),
            ),
          ),
          const SizedBox(width: 8),
          // Bouton refresh — padding réduit pour écrans étroits
          IconButton(
            icon: const Icon(Icons.refresh_rounded, color: Color(0xFF8B949E), size: 18),
            tooltip: 'Rafraîchir le statut',
            visualDensity: VisualDensity.compact,
            onPressed: _checkStatus,
          ),
        ],
      ),
    );
  }

  Widget _buildStatusCard() {
    final isRunning = _status == EngineStatus.running;
    final statusColor = isRunning ? const Color(0xFF3FB950) : const Color(0xFF8B949E);
    final statusLabel = _status.name.toUpperCase();

    return _Card(
      child: Row(
        children: [
          AnimatedBuilder(
            animation: _pulseAnimation,
            builder: (context, child) {
              return Container(
                width: 12,
                height: 12,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: isRunning
                      ? statusColor.withValues(alpha: _pulseAnimation.value)
                      : const Color(0xFF484F58),
                  boxShadow: isRunning
                      ? [
                          BoxShadow(
                            color: statusColor.withValues(alpha: _pulseAnimation.value * 0.6),
                            blurRadius: 8,
                            spreadRadius: 2,
                          )
                        ]
                      : null,
                ),
              );
            },
          ),
          const SizedBox(width: 12),
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'Engine Status',
                style: TextStyle(color: Color(0xFF8B949E), fontSize: 11),
              ),
              Text(
                statusLabel,
                style: TextStyle(
                  color: statusColor,
                  fontSize: 18,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 1.2,
                ),
              ),
            ],
          ),
          const Spacer(),
          if (_sessionId != null) ...[
            Column(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                const Text(
                  'Session',
                  style: TextStyle(color: Color(0xFF8B949E), fontSize: 11),
                ),
                GestureDetector(
                  onTap: () {
                    Clipboard.setData(ClipboardData(text: _sessionId!));
                    ScaffoldMessenger.of(context).showSnackBar(
                      const SnackBar(
                        content: Text('Session ID copié'),
                        duration: Duration(seconds: 1),
                        behavior: SnackBarBehavior.floating,
                      ),
                    );
                  },
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                    decoration: BoxDecoration(
                      color: const Color(0xFF1E2A3A),
                      borderRadius: BorderRadius.circular(6),
                    ),
                    child: Text(
                      '${_sessionId!.substring(0, 14)}...',
                      style: const TextStyle(
                        color: Color(0xFF58A6FF),
                        fontSize: 11,
                        fontFamily: 'monospace',
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildGpsCard() {
    final hasGps = _lastLat != null && _lastLng != null;
    return _Card(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(Icons.gps_fixed, color: Color(0xFF58A6FF), size: 16),
              const SizedBox(width: 8),
              const Text(
                'Last GPS Fix',
                style: TextStyle(
                  color: Color(0xFF8B949E),
                  fontSize: 12,
                  fontWeight: FontWeight.w600,
                  letterSpacing: 0.5,
                ),
              ),
              const Spacer(),
              if (hasGps)
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                  decoration: BoxDecoration(
                    color: const Color(0xFF0D2B1A),
                    borderRadius: BorderRadius.circular(4),
                  ),
                  child: Text(
                    '±${_lastAccuracy?.toStringAsFixed(1) ?? '?'} m',
                    style: const TextStyle(color: Color(0xFF3FB950), fontSize: 11),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 12),
          if (hasGps) ...[
            Row(
              children: [
                _CoordTile(label: 'LAT', value: _lastLat!.toStringAsFixed(7)),
                const SizedBox(width: 12),
                _CoordTile(label: 'LNG', value: _lastLng!.toStringAsFixed(7)),
              ],
            ),
          ] else ...[
            const Center(
              child: Padding(
                padding: EdgeInsets.symmetric(vertical: 8),
                child: Text(
                  'En attente du fix GPS…',
                  style: TextStyle(color: Color(0xFF484F58), fontSize: 13),
                ),
              ),
            ),
          ],
        ],
      ),
    );
  }

  String _formatOldestPendingAge() {
    if (_pendingCount == 0) return 'Aucun';
    // Préférer la valeur pré-calculée par Android
    final diffMs = _oldestPendingAgeMs ??
        (_oldestPendingTimestamp != null
            ? DateTime.now().millisecondsSinceEpoch - _oldestPendingTimestamp!
            : null);
    if (diffMs == null || diffMs < 0) return '0 s';
    final diffSec = diffMs ~/ 1000;
    if (diffSec < 60) return '$diffSec s';
    final diffMin = diffSec ~/ 60;
    if (diffMin < 60) return '$diffMin min';
    final diffHour = diffMin ~/ 60;
    if (diffHour < 24) return '$diffHour h';
    final diffDay = diffHour ~/ 24;
    return '$diffDay j';
  }

  Widget _buildStatsRow() {
    final gpsCollected = _pendingCount + _inProgressCount + _syncedCount + _failedCount;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Padding(
          padding: EdgeInsets.only(left: 4, bottom: 8),
          child: Text(
            'ENGINE COMPONENTS',
            style: TextStyle(
              color: Color(0xFF8B949E),
              fontSize: 12,
              fontWeight: FontWeight.w700,
              letterSpacing: 0.5,
            ),
          ),
        ),
        GridView.count(
          crossAxisCount: 2,
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          crossAxisSpacing: 12,
          mainAxisSpacing: 12,
          childAspectRatio: 2.8,
          children: [
            _buildComponentStatusTile('GPS', _gpsComponentStatus, Icons.gps_fixed),
            _buildComponentStatusTile('SOS', _sosComponentStatus, Icons.emergency_rounded),
            _buildComponentStatusTile('SYNC', _syncComponentStatus, Icons.sync_rounded),
            _buildComponentStatusTile('AUTH', _authComponentStatus, Icons.lock_open_rounded),
            _buildComponentStatusTile('NETWORK', _networkComponentStatus, Icons.wifi),
            _buildComponentStatusTile('DATABASE', _dbComponentStatus, Icons.storage_rounded),
          ],
        ),
        const SizedBox(height: 20),
        const Padding(
          padding: EdgeInsets.only(left: 4, bottom: 8),
          child: Text(
            'STATISTICS',
            style: TextStyle(
              color: Color(0xFF8B949E),
              fontSize: 12,
              fontWeight: FontWeight.w700,
              letterSpacing: 0.5,
            ),
          ),
        ),
        _Card(
          child: Column(
            children: [
              _buildStatRow('GPS collected', '$gpsCollected'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('GPS synced', '$_syncedCount', valueColor: const Color(0xFF3FB950)),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Pending GPS', '$_pendingCount', valueColor: _pendingCount > 0 ? const Color(0xFFD29922) : null),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('SOS sent', '$_sosSyncedCount', valueColor: _sosSyncedCount > 0 ? const Color(0xFFF85149) : null),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('SOS pending', '$_sosPendingCount', valueColor: _sosPendingCount > 0 ? const Color(0xFFD29922) : null),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('SOS failed', '$_sosFailedCount', valueColor: _sosFailedCount > 0 ? const Color(0xFFF85149) : null),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('SOS in progress', '$_sosInProgressCount'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Average sync', '$_averageSyncTimeMs ms'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Average batch size', '${_averageBatchSize.toStringAsFixed(1)} items'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Retry count', '$_totalRetries', valueColor: _totalRetries > 0 ? const Color(0xFFD29922) : null),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Token refresh', '$_tokenRefreshCount'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Current batch', '$_batchesSentCount'),
              const Divider(color: Color(0xFF21262D)),
              _buildStatRow('Network', _isNetworkOnline ? 'ONLINE' : 'OFFLINE', 
                valueColor: _isNetworkOnline ? const Color(0xFF3FB950) : const Color(0xFFF85149),
                fontWeight: FontWeight.bold,
              ),
            ],
          ),
        ),
        if (_lastErrorMessage != null && _lastErrorMessage!.isNotEmpty) ...[
          const SizedBox(height: 12),
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: const Color(0xFF2D1A1A),
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: const Color(0xFFF85149)),
            ),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Icon(Icons.error_outline_rounded, color: Color(0xFFF85149), size: 18),
                const SizedBox(width: 8),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      const Text(
                        'Dernière erreur de synchronisation',
                        style: TextStyle(
                          color: Color(0xFFF85149),
                          fontSize: 11,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        _lastErrorMessage!,
                        style: const TextStyle(
                          color: Color(0xFFE6EDF3),
                          fontSize: 11,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ],
        const SizedBox(height: 10),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 4),
          child: Column(
            children: [
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text(
                    'Last Sync: ${_lastSyncTime ?? "Jamais"}',
                    style: const TextStyle(color: Color(0xFF8B949E), fontSize: 11),
                  ),
                  Text(
                    'Oldest Pending: ${_formatOldestPendingAge()}',
                    style: const TextStyle(color: Color(0xFF8B949E), fontSize: 11),
                  ),
                ],
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildComponentStatusTile(String name, String status, IconData icon) {
    Color color;
    IconData statusIcon;

    if (status == 'RUNNING' || status == 'AUTHENTICATED' || status == 'CONNECTED' || status == 'HEALTHY') {
      color = const Color(0xFF3FB950); // Green
      statusIcon = Icons.check_circle_outline_rounded;
    } else if (status.startsWith('DEGRADED') || status == 'REFRESHING' || status == 'WARNING' || status == 'STARTING') {
      color = const Color(0xFFD29922); // Orange
      statusIcon = Icons.warning_amber_rounded;
    } else {
      color = const Color(0xFFF85149); // Red
      statusIcon = Icons.error_outline_rounded;
    }

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
      decoration: BoxDecoration(
        color: const Color(0xFF161B22),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: const Color(0xFF21262D)),
      ),
      child: Row(
        children: [
          Icon(icon, color: color, size: 16),
          const SizedBox(width: 6),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Text(
                  name,
                  style: const TextStyle(
                    color: Color(0xFFE6EDF3),
                    fontSize: 11,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                Text(
                  status,
                  style: TextStyle(
                    color: color.withValues(alpha: 0.85),
                    fontSize: 9,
                    fontWeight: FontWeight.w600,
                  ),
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          Icon(statusIcon, color: color, size: 12),
        ],
      ),
    );
  }

  Widget _buildStatRow(String label, String value, {Color? valueColor, FontWeight? fontWeight}) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            label,
            style: const TextStyle(
              color: Color(0xFF8B949E),
              fontSize: 13,
            ),
          ),
          Text(
            value,
            style: TextStyle(
              color: valueColor ?? const Color(0xFFE6EDF3),
              fontSize: 13,
              fontWeight: fontWeight ?? FontWeight.w600,
              fontFamily: 'monospace',
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildTimeline() {
    return _Card(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(Icons.timeline_rounded, color: Color(0xFF58A6FF), size: 16),
              const SizedBox(width: 8),
              const Text(
                'Event Timeline',
                style: TextStyle(
                  color: Color(0xFF8B949E),
                  fontSize: 12,
                  fontWeight: FontWeight.w600,
                  letterSpacing: 0.5,
                ),
              ),
              const Spacer(),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 3),
                decoration: BoxDecoration(
                  color: const Color(0xFF21262D),
                  borderRadius: BorderRadius.circular(6),
                ),
                child: Text(
                  '${_events.length} events',
                  style: const TextStyle(color: Color(0xFF484F58), fontSize: 10),
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
          Container(
            height: 300,
            decoration: BoxDecoration(
              color: const Color(0xFF0D1117),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: const Color(0xFF21262D)),
            ),
            child: _events.isEmpty
                ? const Center(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(Icons.timeline_rounded, color: Color(0xFF21262D), size: 36),
                        SizedBox(height: 8),
                        Text(
                          'Démarrez le moteur pour voir la timeline',
                          style: TextStyle(color: Color(0xFF484F58), fontSize: 12),
                        ),
                      ],
                    ),
                  )
                : ListView.builder(
                    controller: _logScrollController,
                    padding: const EdgeInsets.symmetric(vertical: 8),
                    itemCount: _events.length,
                    itemBuilder: (context, index) {
                      return _TimelineItem(
                        envelope: _events[index],
                        isLast: index == _events.length - 1,
                      );
                    },
                  ),
          ),
        ],
      ),
    );
  }

  Widget _buildControlBar() {
    final isRunning = _status == EngineStatus.running;
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
      decoration: const BoxDecoration(
        color: Color(0xFF161B22),
        border: Border(top: BorderSide(color: Color(0xFF21262D))),
      ),
      child: Column(
        children: [
          _ActionButton(
            label: '🔴 SOS',
            icon: Icons.emergency_rounded,
            color: const Color(0xFFDA3633),
            textColor: Colors.white,
            enabled: isRunning && !_isLoading,
            onPressed: _triggerSos,
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: _ActionButton(
                  label: 'START',
                  icon: Icons.play_arrow_rounded,
                  color: const Color(0xFF238636),
                  textColor: Colors.white,
                  enabled: !isRunning && !_isLoading,
                  onPressed: _startEngine,
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: _ActionButton(
                  label: 'STOP',
                  icon: Icons.stop_rounded,
                  color: const Color(0xFF8B949E), // Changed STOP color to gray to make SOS pop
                  textColor: Colors.white,
                  enabled: isRunning && !_isLoading,
                  onPressed: _stopEngine,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

// ─── Composants réutilisables ────────────────────────────────────────────────

  Widget _buildMiniBadge(String label, bool isOk) {
    final color = isOk ? const Color(0xFF3FB950) : const Color(0xFFF85149);
    final bgColor = isOk ? const Color(0xFF0D2B1A) : const Color(0xFF2D1A1A);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 3),
      decoration: BoxDecoration(
        color: bgColor,
        borderRadius: BorderRadius.circular(4),
        border: Border.all(color: color, width: 1),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: color,
            ),
          ),
          const SizedBox(width: 4),
          Text(
            label,
            style: TextStyle(
              color: color,
              fontSize: 9,
              fontWeight: FontWeight.w700,
            ),
          ),
        ],
      ),
    );
  }

class _Card extends StatelessWidget {
  final Widget child;
  const _Card({required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: const Color(0xFF161B22),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: const Color(0xFF21262D)),
      ),
      child: child,
    );
  }
}

class _CoordTile extends StatelessWidget {
  final String label;
  final String value;
  const _CoordTile({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
        decoration: BoxDecoration(
          color: const Color(0xFF0D1117),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: const Color(0xFF21262D)),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label,
                style: const TextStyle(color: Color(0xFF8B949E), fontSize: 10)),
            const SizedBox(height: 2),
            Text(
              value,
              style: const TextStyle(
                color: Color(0xFFE6EDF3),
                fontSize: 14,
                fontWeight: FontWeight.w600,
                fontFamily: 'monospace',
              ),
            ),
          ],
        ),
      ),
    );
  }
}



// ─── Timeline item ──────────────────────────────────────────────────────────────

class _TimelineItem extends StatelessWidget {
  final EngineEnvelope envelope;
  final bool isLast;
  const _TimelineItem({required this.envelope, required this.isLast});

  static Color _colorFor(EngineEventType type) {
    switch (type) {
      case EngineEventType.serviceStarted:   return const Color(0xFF3FB950);
      case EngineEventType.serviceStopped:   return const Color(0xFFF78166);
      case EngineEventType.locationReceived: return const Color(0xFF58A6FF);
      case EngineEventType.locationPersisted:return const Color(0xFFD2A8FF);
      case EngineEventType.syncStarted:      return const Color(0xFF58A6FF);
      case EngineEventType.batchSent:        return const Color(0xFF33B5E5);
      case EngineEventType.batchAcknowledged:return const Color(0xFF238636);
      case EngineEventType.syncCompleted:    return const Color(0xFF3FB950);
      case EngineEventType.syncFailed:       return const Color(0xFFDA3633);
      case EngineEventType.sosTriggered:     return const Color(0xFFFF5252);
      case EngineEventType.sosSent:          return const Color(0xFFFF8A80);
      case EngineEventType.sosAcknowledged:  return const Color(0xFFFF1744);
      case EngineEventType.sosFailed:        return const Color(0xFFB71C1C);
      case EngineEventType.error:            return const Color(0xFFF85149);
      case EngineEventType.warning:          return const Color(0xFFD29922);
      case EngineEventType.engineRestarted:  return const Color(0xFF3FB950);
      case EngineEventType.engineRecovered:  return const Color(0xFF3FB950);
      case EngineEventType.gpsEnabled:       return const Color(0xFF3FB950);
      case EngineEventType.gpsDisabled:      return const Color(0xFFF85149);
      case EngineEventType.networkAvailable: return const Color(0xFF3FB950);
      case EngineEventType.networkLost:      return const Color(0xFFF85149);
      case EngineEventType.permissionRevoked:return const Color(0xFFF85149);
      default:                               return const Color(0xFF8B949E);
    }
  }

  static IconData _iconFor(EngineEventType type) {
    switch (type) {
      case EngineEventType.serviceStarted:   return Icons.play_circle_outline_rounded;
      case EngineEventType.serviceStopped:   return Icons.stop_circle_outlined;
      case EngineEventType.locationReceived: return Icons.gps_fixed;
      case EngineEventType.locationPersisted:return Icons.save_rounded;
      case EngineEventType.syncStarted:      return Icons.sync_rounded;
      case EngineEventType.batchSent:        return Icons.upload_rounded;
      case EngineEventType.batchAcknowledged:return Icons.check_circle_outline_rounded;
      case EngineEventType.syncCompleted:    return Icons.cloud_done_outlined;
      case EngineEventType.syncFailed:       return Icons.cloud_off_rounded;
      case EngineEventType.sosTriggered:     return Icons.emergency_rounded;
      case EngineEventType.sosSent:          return Icons.upload_rounded;
      case EngineEventType.sosAcknowledged:  return Icons.check_circle_outline_rounded;
      case EngineEventType.sosFailed:        return Icons.error_rounded;
      case EngineEventType.error:            return Icons.error_outline_rounded;
      case EngineEventType.warning:          return Icons.warning_amber_rounded;
      case EngineEventType.engineRestarted:  return Icons.restart_alt_rounded;
      case EngineEventType.engineRecovered:  return Icons.healing_rounded;
      case EngineEventType.gpsEnabled:       return Icons.gps_fixed;
      case EngineEventType.gpsDisabled:      return Icons.gps_off;
      case EngineEventType.networkAvailable: return Icons.wifi;
      case EngineEventType.networkLost:      return Icons.wifi_off;
      case EngineEventType.permissionRevoked:return Icons.security_outlined;
      default:                               return Icons.circle_outlined;
    }
  }

  String _formatTime(int ts) {
    final dt = DateTime.fromMillisecondsSinceEpoch(ts);
    return '${dt.hour.toString().padLeft(2,'0')}:'
           '${dt.minute.toString().padLeft(2,'0')}:'
           '${dt.second.toString().padLeft(2,'0')}';
  }

  /// Formate les entrées les plus utiles du payload pour l'affichage.
  String? _formatPayload(Map<String, dynamic>? p) {
    if (p == null || p.isEmpty) return null;
    // Clés à afficher en priorité
    const priority = ['batchId', 'batchSize', 'synced', 'failed',
                      'pendingCount', 'pending', 'inProgress', 'batchesSent', 'error'];
    final parts = <String>[];
    for (final k in priority) {
      if (p.containsKey(k)) parts.add('$k: ${p[k]}');
    }
    return parts.isEmpty ? null : parts.join('  •  ');
  }

  @override
  Widget build(BuildContext context) {
    final color   = _colorFor(envelope.type);
    final icon    = _iconFor(envelope.type);
    final payload = _formatPayload(envelope.payloadAsMap);

    return IntrinsicHeight(
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          // ─ Rail vertical + dot ──────────────────────────────────────
          SizedBox(
            width: 36,
            child: Column(
              children: [
                // ligne supérieure (absente pour le premier élément)
                Expanded(
                  child: Center(
                    child: Container(
                      width: 1,
                      color: const Color(0xFF21262D),
                    ),
                  ),
                ),
                // dot coloré
                Container(
                  width: 8,
                  height: 8,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: color,
                    boxShadow: [
                      BoxShadow(color: color.withValues(alpha: 0.4), blurRadius: 6, spreadRadius: 1),
                    ],
                  ),
                ),
                // ligne inférieure (absente pour le dernier élément)
                if (!isLast)
                  Expanded(
                    child: Center(
                      child: Container(
                        width: 1,
                        color: const Color(0xFF21262D),
                      ),
                    ),
                  )
                else
                  const Expanded(child: SizedBox()),
              ],
            ),
          ),
          // ─ Contenu de l'événement ─────────────────────────────────
          Expanded(
            child: Padding(
              padding: const EdgeInsets.symmetric(vertical: 6, horizontal: 8),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  // timestamp
                  Text(
                    _formatTime(envelope.timestamp),
                    style: const TextStyle(
                      color: Color(0xFF484F58),
                      fontSize: 10,
                      fontFamily: 'monospace',
                    ),
                  ),
                  const SizedBox(width: 8),
                  // icône
                  Icon(icon, color: color, size: 14),
                  const SizedBox(width: 6),
                  // badge type + payload
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          envelope.type.label,
                          style: TextStyle(
                            color: color,
                            fontSize: 11,
                            fontFamily: 'monospace',
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        if (payload != null) ...[
                          const SizedBox(height: 2),
                          Text(
                            payload,
                            style: const TextStyle(
                              color: Color(0xFF8B949E),
                              fontSize: 10,
                              fontFamily: 'monospace',
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _ActionButton extends StatelessWidget {
  final String label;
  final IconData icon;
  final Color color;
  final Color textColor;
  final bool enabled;
  final VoidCallback onPressed;

  const _ActionButton({
    required this.label,
    required this.icon,
    required this.color,
    required this.textColor,
    required this.enabled,
    required this.onPressed,
  });

  @override
  Widget build(BuildContext context) {
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 200),
      opacity: enabled ? 1.0 : 0.35,
      child: Material(
        color: enabled ? color : const Color(0xFF21262D),
        borderRadius: BorderRadius.circular(10),
        child: InkWell(
          onTap: enabled ? onPressed : null,
          borderRadius: BorderRadius.circular(10),
          child: Padding(
            padding: const EdgeInsets.symmetric(vertical: 14),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(icon, color: textColor, size: 18),
                const SizedBox(width: 6),
                Text(
                  label,
                  style: TextStyle(
                    color: textColor,
                    fontSize: 14,
                    fontWeight: FontWeight.w700,
                    letterSpacing: 1.5,
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
