import 'package:flutter/material.dart';
import 'presentation/pages/provisioning_screen.dart';

void main() {
  runApp(const MyApp());
}

/// Classe principale de l'application Flutter.
class MyApp extends StatelessWidget {
  /// Constructeur standard.
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'CamerTrack Engine',
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: const Color(0xFF58A6FF),
          brightness: Brightness.dark,
        ),
        useMaterial3: true,
      ),
      home: const ProvisioningScreen(),
      debugShowCheckedModeBanner: false,
    );
  }
}
