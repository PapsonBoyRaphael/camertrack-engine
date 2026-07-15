import 'dart:io';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:qr_flutter/qr_flutter.dart';
import 'watch_dashboard_page.dart';
import '../../core/config/app_config.dart';
import '../../data/engine/location_engine_client.dart';
import '../../domain/engine/engine_envelope.dart';
import '../../domain/engine/engine_event_type.dart';

class ProvisioningScreen extends StatefulWidget {
  const ProvisioningScreen({super.key});

  @override
  State<ProvisioningScreen> createState() => _ProvisioningScreenState();
}

class _ProvisioningScreenState extends State<ProvisioningScreen>
    with SingleTickerProviderStateMixin {
  final _client = LocationEngineClient();
  String _currentState = 'Unknown';
  String? _identifiantUnique;
  bool _isLoading = true;

  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  @override
  void initState() {
    super.initState();
    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 2),
    )..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 0.4, end: 1.0).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );

    _checkInitialState();
    _listenToEvents();
  }

  @override
  void dispose() {
    _pulseController.dispose();
    super.dispose();
  }

  Future<void> _checkInitialState() async {
    final response = await _client.getActivationState();
    if (response.success && response.payload != null) {
      final stateStr = response.payload!['state'] as String?;

      setState(() {
        _currentState = stateStr ?? 'Unknown';
        if (_currentState == 'WaitingForParentScan') {
          _identifiantUnique = response.payload!['identifiantUnique'] as String?;
        }
        _isLoading = false;
      });

      if (_currentState == 'FirstOpen' || _currentState == 'Unknown') {
        _startProvisioning();
      } else if (_currentState == 'ProvisioningSuccess') {
        _navigateToDashboard();
      }
    } else {
      setState(() {
        _isLoading = false;
      });
    }
  }

  Future<void> _checkStatusFromApi() async {
    setState(() => _isLoading = true);
    try {
      final url = Uri.parse(
          '${AppConfig.apiBaseUrl}/api/bracelets/status/$_identifiantUnique');
      final request = await HttpClient().getUrl(url);
      final response = await request.close();
      final responseBody = await response.transform(utf8.decoder).join();
      final data = json.decode(responseBody);

      if (data['status'] == 'ASSOCIATED') {
        await _client.mockProvisioningSuccess(
          accessToken: data['accessToken'] as String?,
          refreshToken: data['refreshToken'] as String?,
        );
        // La navigation sera déclenchée par l'événement provisioningCompleted
      } else {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(
              content: Text('Statut : ${data['status']}'),
              backgroundColor: const Color(0xFF30363D),
              behavior: SnackBarBehavior.floating,
            ),
          );
        }
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Erreur : $e'),
            backgroundColor: const Color(0xFF30363D),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    } finally {
      if (mounted) {
        setState(() => _isLoading = false);
      }
    }
  }

  Future<void> _startProvisioning() async {
    setState(() => _isLoading = true);
    await _client.startProvisioning();
  }

  void _listenToEvents() {
    _client.events.listen((EngineEnvelope envelope) {
      if (envelope.type == EngineEventType.braceletIdentifierGenerated ||
          envelope.type == EngineEventType.qrDisplayed) {
        setState(() {
          _currentState = 'WaitingForParentScan';
          _identifiantUnique =
              envelope.payloadAsMap?['identifiant_unique'] as String?;
          _isLoading = false;
        });
      } else if (envelope.type == EngineEventType.parentAssociated) {
        setState(() {
          _currentState = 'ParentLinked';
        });
      } else if (envelope.type == EngineEventType.provisioningCompleted) {
        if (!mounted) return;
        setState(() {
          _currentState = 'ProvisioningSuccess';
        });
        // Délai court pour laisser le setState se propager avant navigation
        Future.delayed(const Duration(milliseconds: 300), () {
          if (mounted) _navigateToDashboard();
        });
      }
    });
  }

  void _navigateToDashboard() {
    Navigator.of(context).pushReplacement(
      MaterialPageRoute(builder: (_) => const WatchDashboardPage()),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0D1117),
      body: SafeArea(
        child: Center(
          child: _buildBody(),
        ),
      ),
    );
  }

  Widget _buildBody() {
    // ── Chargement ──────────────────────────────────────────────────────────
    if (_isLoading) {
      return Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          AnimatedBuilder(
            animation: _pulseAnimation,
            builder: (_, __) => Opacity(
              opacity: _pulseAnimation.value,
              child: const Icon(Icons.radar, color: Color(0xFF58A6FF), size: 36),
            ),
          ),
          const SizedBox(height: 12),
          const Text(
            'Initialisation…',
            style: TextStyle(color: Color(0xFF8B949E), fontSize: 11),
          ),
        ],
      );
    }

    // ── QR Code en attente du scan parent ───────────────────────────────────
    if (_currentState == 'WaitingForParentScan' && _identifiantUnique != null) {
      return SingleChildScrollView(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            // QR code
            Container(
              padding: const EdgeInsets.all(6),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(12),
                boxShadow: [
                  BoxShadow(
                    color: const Color(0xFF58A6FF).withValues(alpha: 0.25),
                    blurRadius: 10,
                    spreadRadius: 2,
                  ),
                ],
              ),
              child: QrImageView(
                data: _identifiantUnique!,
                version: QrVersions.auto,
                errorCorrectionLevel: QrErrorCorrectLevel.L,
                size: 110.0,
                backgroundColor: Colors.white,
              ),
            ),
            const SizedBox(height: 6),
            // ID sous le QR
            Text(
              _identifiantUnique!,
              style: const TextStyle(
                color: Color(0xFF8B949E),
                fontSize: 9,
                fontFamily: 'monospace',
                letterSpacing: 0.5,
              ),
              textAlign: TextAlign.center,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
            const SizedBox(height: 10),
            // Bouton icône de validation
            GestureDetector(
              onTap: _checkStatusFromApi,
              child: Container(
                width: 36,
                height: 36,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: const Color(0xFF1F6FEB).withValues(alpha: 0.15),
                  border: Border.all(color: const Color(0xFF1F6FEB), width: 1.5),
                  boxShadow: [
                    BoxShadow(
                      color: const Color(0xFF1F6FEB).withValues(alpha: 0.2),
                      blurRadius: 6,
                      spreadRadius: 1,
                    ),
                  ],
                ),
                child: const Icon(
                  Icons.check_rounded,
                  color: Color(0xFF58A6FF),
                  size: 20,
                ),
              ),
            ),
          ],
        ),
      );
    }

    // ── Parent associé — en cours de finalisation ────────────────────────────
    if (_currentState == 'ParentLinked') {
      return Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: const [
          CircularProgressIndicator(color: Color(0xFF3FB950), strokeWidth: 2),
          SizedBox(height: 12),
          Text(
            'Association en cours…',
            style: TextStyle(color: Color(0xFFE6EDF3), fontSize: 11),
            textAlign: TextAlign.center,
          ),
        ],
      );
    }

    // ── Succès — transition vers le dashboard ────────────────────────────────
    if (_currentState == 'ProvisioningSuccess') {
      return Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: const [
          Icon(Icons.check_circle_outline_rounded,
              color: Color(0xFF3FB950), size: 40),
          SizedBox(height: 10),
          Text(
            'Associé !',
            style: TextStyle(
              color: Color(0xFF3FB950),
              fontSize: 13,
              fontWeight: FontWeight.w600,
            ),
          ),
          SizedBox(height: 8),
          SizedBox(
            width: 16,
            height: 16,
            child: CircularProgressIndicator(
              color: Color(0xFF3FB950),
              strokeWidth: 1.5,
            ),
          ),
        ],
      );
    }

    // ── État inconnu / erreur ────────────────────────────────────────────────
    return Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        const Icon(Icons.error_outline, color: Color(0xFFF85149), size: 36),
        const SizedBox(height: 10),
        Text(
          'Erreur : $_currentState',
          style: const TextStyle(color: Color(0xFFE6EDF3), fontSize: 11),
          textAlign: TextAlign.center,
        ),
        const SizedBox(height: 12),
        GestureDetector(
          onTap: _startProvisioning,
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
            decoration: BoxDecoration(
              color: const Color(0xFF238636).withValues(alpha: 0.15),
              borderRadius: BorderRadius.circular(20),
              border: Border.all(color: const Color(0xFF238636), width: 1),
            ),
            child: const Text(
              'Réessayer',
              style: TextStyle(color: Color(0xFF3FB950), fontSize: 11),
            ),
          ),
        ),
      ],
    );
  }
}
