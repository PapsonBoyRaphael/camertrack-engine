import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../../data/engine/location_engine_client.dart';
import '../../domain/engine/engine_event_type.dart';
import '../../domain/engine/engine_status.dart';

/// Un Dashboard optimisé pour montre connectée (écran rond ou carré de petite taille).
/// Met en valeur le bouton SOS au centre entouré d'indicateurs d'état épurés.
class WatchDashboardPage extends StatefulWidget {
  const WatchDashboardPage({super.key});

  @override
  State<WatchDashboardPage> createState() => _WatchDashboardPageState();
}

class _WatchDashboardPageState extends State<WatchDashboardPage>
    with TickerProviderStateMixin {
  final _client = LocationEngineClient();

  EngineStatus _status = EngineStatus.stopped;
  bool _isGpsEnabled = true;
  bool _isNetworkOnline = false;
  bool _isLoading = false;

  // Statistiques et états internes
  int _pendingCount = 0;

  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  late AnimationController _sosController;
  late Animation<double> _sosScale;

  @override
  void initState() {
    super.initState();

    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 2),
    )..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 0.3, end: 1.0).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );

    _sosController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 150),
    );
    _sosScale = Tween<double>(begin: 1.0, end: 0.90).animate(
      CurvedAnimation(parent: _sosController, curve: Curves.easeOut),
    );

    _listenToEvents();
    _autoStart();
  }

  @override
  void dispose() {
    _pulseController.dispose();
    _sosController.dispose();
    super.dispose();
  }

  Future<void> _autoStart() async {
    final response = await _client.status();
    if (response.status != EngineStatus.running) {
      await _startEngine();
    } else {
      setState(() {
        _status = EngineStatus.running;
      });
    }
  }

  Future<void> _startEngine() async {
    setState(() => _isLoading = true);
    final response = await _client.start(correlationId: 'watch_auto_start');
    setState(() {
      _status = response.status;
      _isLoading = false;
    });
    if (!response.success) {
      _handleStartError(response.errorCode, response.message);
    }
  }

  void _handleStartError(String? errorCode, String message) {
    final snack = switch (errorCode) {
      'PERMISSIONS_DENIED' => 'GPS: Permissions requises',
      'LOCATION_DISABLED' => 'Veuillez activer le GPS',
      'GPS_DIALOG_DISMISSED' => 'GPS obligatoire',
      'LOCATION_NOT_RESOLVABLE' => 'GPS non disponible',
      _ => message,
    };
    if (mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(snack, style: const TextStyle(fontSize: 12)),
        behavior: SnackBarBehavior.floating,
        margin: const EdgeInsets.all(8),
        backgroundColor: const Color(0xFF21262D),
      ));
    }
  }

  void _listenToEvents() {
    _client.events.listen((envelope) {
      if (!mounted) return;
      setState(() {
        final payload = envelope.payloadAsMap;
        switch (envelope.type) {
          case EngineEventType.serviceStarted:
          case EngineEventType.engineRestarted:
            _status = EngineStatus.running;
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
            _status = EngineStatus.degraded;
            break;
          case EngineEventType.syncStatsUpdated:
            if (payload != null) {
              _pendingCount = (payload['pending'] as num?)?.toInt() ?? 0;
              _isNetworkOnline = payload['networkOnline'] as bool? ?? false;
            }
            break;
          default:
            break;
        }
      });
    }, onError: (error) {
      debugPrint('WatchDashboard Stream Error: $error');
    });
  }

  Future<void> _triggerSos() async {
    await _sosController.forward();
    await _sosController.reverse();
    final response = await _client.triggerSos();
    if (!mounted) return;
    if (!response.success) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(response.message, style: const TextStyle(fontSize: 12)),
        behavior: SnackBarBehavior.floating,
        margin: const EdgeInsets.all(8),
        backgroundColor: const Color(0xFFDA3633),
      ));
    }
  }

  @override
  Widget build(BuildContext context) {
    final isRunning = _status == EngineStatus.running;

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: SystemUiOverlayStyle.light,
      child: Scaffold(
        backgroundColor: const Color(0xFF070A13), // Noir spatial très profond
        body: SafeArea(
          child: LayoutBuilder(
            builder: (context, constraints) {
              // On s'adapte à un écran rond de montre
              final size = constraints.maxWidth < constraints.maxHeight
                  ? constraints.maxWidth
                  : constraints.maxHeight;

              return Center(
                child: SizedBox(
                  width: size,
                  height: size,
                  child: Padding(
                    padding: const EdgeInsets.all(12.0),
                    child: Stack(
                      alignment: Alignment.center,
                      children: [
                        // ── Cercle d'arrière-plan de statut (pulse)
                        if (isRunning)
                          AnimatedBuilder(
                            animation: _pulseAnimation,
                            builder: (context, child) {
                              return Container(
                                width: size * 0.72 + (_pulseAnimation.value * 12),
                                height: size * 0.72 + (_pulseAnimation.value * 12),
                                decoration: BoxDecoration(
                                  shape: BoxShape.circle,
                                  border: Border.all(
                                    color: _isGpsEnabled
                                        ? const Color(0xFF3FB950).withValues(alpha: 0.15 * _pulseAnimation.value)
                                        : const Color(0xFFDA3633).withValues(alpha: 0.15 * _pulseAnimation.value),
                                    width: 4,
                                  ),
                                ),
                              );
                            },
                          ),

                        // ── Contenu principal centré
                        Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            // ── Indicateurs compacts supérieurs
                            Row(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                GestureDetector(
                                  onTap: () {
                                    if (!_isGpsEnabled) {
                                      _client.requestGpsActivation();
                                    }
                                  },
                                  child: _buildMiniIndicator(
                                    icon: _isGpsEnabled ? Icons.gps_fixed : Icons.gps_off,
                                    active: _isGpsEnabled,
                                    activeColor: const Color(0xFF58A6FF), // Bleu pour GPS
                                  ),
                                ),
                                const SizedBox(width: 8),
                                _buildStatusDot(isRunning),
                                const SizedBox(width: 8),
                                _buildMiniIndicator(
                                  icon: _isNetworkOnline ? Icons.wifi : Icons.wifi_off,
                                  active: _isNetworkOnline,
                                  activeColor: const Color(0xFF3FB950), // Vert pour Online
                                ),
                              ],
                            ),
                            const SizedBox(height: 10),

                            // ── Bouton SOS
                            _buildSosButton(isRunning, size),

                            const SizedBox(height: 8),
                            // ── Indicateur de synchronisation/envoi (Trame en attente)
                            if (isRunning && _pendingCount > 0)
                              Row(
                                mainAxisAlignment: MainAxisAlignment.center,
                                children: [
                                  const SizedBox(
                                    width: 8,
                                    height: 8,
                                    child: CircularProgressIndicator(
                                      strokeWidth: 1,
                                      color: Color(0xFF58A6FF),
                                    ),
                                  ),
                                  const SizedBox(width: 5),
                                  Text(
                                    'Sync: $_pendingCount',
                                    style: const TextStyle(
                                      color: Color(0xFF8B949E),
                                      fontSize: 9,
                                      fontWeight: FontWeight.w500,
                                    ),
                                  ),
                                ],
                              )
                            else
                              Text(
                                isRunning ? 'GPS ACTIF' : 'MOTEUR ARRÊTÉ',
                                style: TextStyle(
                                  color: isRunning
                                      ? const Color(0xFF3FB950)
                                      : const Color(0xFF8B949E),
                                  fontSize: 8,
                                  fontWeight: FontWeight.w700,
                                  letterSpacing: 0.5,
                                ),
                              ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              );
            },
          ),
        ),
      ),
    );
  }

  Widget _buildMiniIndicator({
    required IconData icon,
    required bool active,
    required Color activeColor,
  }) {
    return AnimatedContainer(
      duration: const Duration(milliseconds: 300),
      padding: const EdgeInsets.all(5),
      decoration: BoxDecoration(
        color: active
            ? activeColor.withValues(alpha: 0.12)
            : const Color(0xFF161B22),
        shape: BoxShape.circle,
        border: Border.all(
          color: active
              ? activeColor.withValues(alpha: 0.35)
              : const Color(0xFF21262D),
          width: 1,
        ),
      ),
      child: Icon(
        icon,
        color: active ? activeColor : const Color(0xFF484F58),
        size: 14,
      ),
    );
  }

  Widget _buildStatusDot(bool isRunning) {
    final color = isRunning ? const Color(0xFF3FB950) : const Color(0xFFDA3633);
    return Container(
      width: 6,
      height: 6,
      decoration: BoxDecoration(
        color: color,
        shape: BoxShape.circle,
        boxShadow: [
          BoxShadow(
            color: color.withValues(alpha: 0.5),
            blurRadius: 4,
            spreadRadius: 1,
          ),
        ],
      ),
    );
  }

  Widget _buildSosButton(bool isRunning, double outerSize) {
    final enabled = isRunning && !_isLoading;
    final buttonSize = outerSize * 0.42; // Taille proportionnelle pour la montre

    return GestureDetector(
      onTap: enabled ? _triggerSos : null,
      child: AnimatedBuilder(
        animation: _sosScale,
        builder: (_, child) => Transform.scale(
          scale: _sosScale.value,
          child: child,
        ),
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 300),
          width: buttonSize,
          height: buttonSize,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            gradient: enabled
                ? const RadialGradient(
                    colors: [
                      Color(0xFFF85149),
                      Color(0xFFDA3633),
                    ],
                    center: Alignment.topLeft,
                    radius: 0.85,
                  )
                : const RadialGradient(
                    colors: [
                      Color(0xFF2D1A1A),
                      Color(0xFF1F1212),
                    ],
                  ),
            border: Border.all(
              color: enabled ? const Color(0xFFF85149) : const Color(0xFF3D1A1A),
              width: 2.5,
            ),
            boxShadow: enabled
                ? [
                    BoxShadow(
                      color: const Color(0xFFDA3633).withValues(alpha: 0.4),
                      blurRadius: 16,
                      spreadRadius: 2,
                    ),
                  ]
                : null,
          ),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(
                Icons.emergency_rounded,
                color: enabled ? Colors.white : const Color(0xFF8B949E).withValues(alpha: 0.5),
                size: buttonSize * 0.28,
              ),
              const SizedBox(height: 2),
              Text(
                'SOS',
                style: TextStyle(
                  color: enabled ? Colors.white : const Color(0xFF8B949E).withValues(alpha: 0.5),
                  fontSize: buttonSize * 0.16,
                  fontWeight: FontWeight.w900,
                  letterSpacing: 1.5,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
