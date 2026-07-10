import 'dart:io';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:qr_flutter/qr_flutter.dart';
import '../../core/config/app_config.dart';
import '../../data/engine/location_engine_client.dart';
import '../../domain/engine/engine_envelope.dart';
import '../../domain/engine/engine_event_type.dart';
import 'engine_dashboard_page.dart';

class ProvisioningScreen extends StatefulWidget {
  const ProvisioningScreen({super.key});

  @override
  State<ProvisioningScreen> createState() => _ProvisioningScreenState();
}

class _ProvisioningScreenState extends State<ProvisioningScreen> {
  final _client = LocationEngineClient();
  String _currentState = 'Unknown';
  String? _identifiantUnique;
  bool _isLoading = true;

  @override
  void initState() {
    super.initState();
    _checkInitialState();
    _listenToEvents();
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
    setState(() {
      _isLoading = true;
    });
    try {
      final url = Uri.parse('${AppConfig.apiBaseUrl}/api/bracelets/status/$_identifiantUnique');
      final request = await HttpClient().getUrl(url);
      final response = await request.close();
      final responseBody = await response.transform(utf8.decoder).join();
      final data = json.decode(responseBody);

      if (data['status'] == 'ASSOCIATED') {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('Succès : Statut ASSOCIATED !')),
          );
        }
        await _client.mockProvisioningSuccess(
          accessToken: data['accessToken'] as String?,
          refreshToken: data['refreshToken'] as String?,
        );
      } else {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text('Statut actuel : ${data['status']}')),
          );
        }
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Erreur : $e')),
        );
      }
    } finally {
      if (mounted) {
        setState(() {
          _isLoading = false;
        });
      }
    }
  }

  Future<void> _startProvisioning() async {
    setState(() {
      _isLoading = true;
    });
    await _client.startProvisioning();
    // L'état sera mis à jour via les événements
  }

  void _listenToEvents() {
    _client.events.listen((EngineEnvelope envelope) {
      if (envelope.type == EngineEventType.braceletIdentifierGenerated || 
          envelope.type == EngineEventType.qrDisplayed) {
        setState(() {
          _currentState = 'WaitingForParentScan';
          _identifiantUnique = envelope.payloadAsMap?['identifiant_unique'] as String?;
          _isLoading = false;
        });
      } else if (envelope.type == EngineEventType.parentAssociated) {
        setState(() {
          _currentState = 'ParentLinked';
        });
      } else if (envelope.type == EngineEventType.provisioningCompleted) {
        setState(() {
          _currentState = 'ProvisioningSuccess';
        });
        _navigateToDashboard();
      }
    });
  }

  void _navigateToDashboard() {
    Navigator.of(context).pushReplacement(
      MaterialPageRoute(builder: (_) => const EngineDashboardPage()),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0D1117),
      appBar: AppBar(
        title: const Text('Enrôlement Bracelet'),
        backgroundColor: const Color(0xFF161B22),
        elevation: 0,
      ),
      body: Center(
        child: _buildBody(),
      ),
    );
  }

  Widget _buildBody() {
    if (_isLoading) {
      return const CircularProgressIndicator(color: Color(0xFF58A6FF));
    }

    if (_currentState == 'WaitingForParentScan' && _identifiantUnique != null) {
      return Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Text(
            'Scannez ce QR Code avec l\'application Parent',
            style: TextStyle(color: Color(0xFFE6EDF3), fontSize: 16),
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 30),
          Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(12),
            ),
            child: QrImageView(
              data: _identifiantUnique!,
              version: QrVersions.auto,
              size: 200.0,
            ),
          ),
          const SizedBox(height: 20),
          Text(
            'ID: $_identifiantUnique',
            style: const TextStyle(color: Color(0xFF8B949E), fontSize: 12, fontFamily: 'monospace'),
          ),
          const SizedBox(height: 50),
          ElevatedButton(
            onPressed: () async {
              setState(() {
                _isLoading = true;
              });
              await _client.mockProvisioningSuccess();
            },
            style: ElevatedButton.styleFrom(
              backgroundColor: const Color(0xFF238636),
              foregroundColor: Colors.white,
            ),
            child: const Text('SIMULER LE SCAN PARENT'),
          ),
          const SizedBox(height: 20),
          ElevatedButton(
            onPressed: _checkStatusFromApi,
            style: ElevatedButton.styleFrom(
              backgroundColor: const Color(0xFF1F6FEB),
              foregroundColor: Colors.white,
            ),
            child: const Text('VÉRIFIER LE STATUT DE VALIDATION'),
          ),
        ],
      );
    }

    if (_currentState == 'ParentLinked') {
      return Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: const [
          CircularProgressIndicator(color: Color(0xFF3FB950)),
          SizedBox(height: 20),
          Text(
            'Parent associé !\nCréation sécurisée des tokens...',
            style: TextStyle(color: Color(0xFFE6EDF3), fontSize: 16),
            textAlign: TextAlign.center,
          ),
        ],
      );
    }

    return Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        const Icon(Icons.error_outline, color: Color(0xFFF85149), size: 48),
        const SizedBox(height: 16),
        Text(
          'Erreur d\'état : $_currentState',
          style: const TextStyle(color: Color(0xFFE6EDF3)),
        ),
        const SizedBox(height: 16),
        ElevatedButton(
          onPressed: _startProvisioning,
          child: const Text('Réessayer'),
        )
      ],
    );
  }
}
