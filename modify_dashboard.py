import re

with open('lib/presentation/pages/engine_dashboard_page.dart', 'r') as f:
    content = f.read()

# We want to replace the `build` method and remove everything after it, then insert our simple UI.
# Find the build method
build_start = content.find('  @override\n  Widget build(BuildContext context) {')
if build_start == -1:
    print("Could not find build method")
    exit(1)

# Keep the imports, the class, the state, the logic
new_content = content[:build_start]

# Add our new UI
new_ui = """  @override
  Widget build(BuildContext context) {
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: SystemUiOverlayStyle.light,
      child: Scaffold(
        backgroundColor: const Color(0xFF0D1117),
        body: SafeArea(
          child: Column(
            mainAxisAlignment: MainAxisAlignment.spaceEvenly,
            children: [
              // Top badges
              Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  _buildMiniBadge('GPS', _isGpsEnabled),
                  const SizedBox(width: 8),
                  _buildMiniBadge('NET', _isNetworkOnline),
                ],
              ),
              
              // Status Indicator
              _buildSimpleStatus(),
              
              // Controls
              _buildSimpleControls(),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildSimpleStatus() {
    final isRunning = _status == EngineStatus.running;
    final statusColor = isRunning ? const Color(0xFF3FB950) : const Color(0xFF8B949E);
    
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        AnimatedBuilder(
          animation: _pulseAnimation,
          builder: (context, child) {
            return Container(
              width: 24,
              height: 24,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: isRunning
                    ? statusColor.withValues(alpha: _pulseAnimation.value)
                    : const Color(0xFF484F58),
                boxShadow: isRunning
                    ? [
                        BoxShadow(
                          color: statusColor.withValues(alpha: _pulseAnimation.value * 0.6),
                          blurRadius: 16,
                          spreadRadius: 4,
                        )
                      ]
                    : null,
              ),
            );
          },
        ),
        const SizedBox(height: 16),
        Text(
          _status.name.toUpperCase(),
          style: TextStyle(
            color: statusColor,
            fontSize: 20,
            fontWeight: FontWeight.w700,
            letterSpacing: 1.5,
          ),
        ),
      ],
    );
  }

  Widget _buildSimpleControls() {
    final isRunning = _status == EngineStatus.running;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 20),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          _ActionButton(
            label: 'SOS',
            icon: Icons.emergency_rounded,
            color: const Color(0xFFDA3633),
            textColor: Colors.white,
            enabled: isRunning && !_isLoading,
            onPressed: _triggerSos,
          ),
          const SizedBox(height: 16),
          _ActionButton(
            label: isRunning ? 'STOP' : 'START',
            icon: isRunning ? Icons.stop_rounded : Icons.play_arrow_rounded,
            color: isRunning ? const Color(0xFF8B949E) : const Color(0xFF238636),
            textColor: Colors.white,
            enabled: !_isLoading,
            onPressed: isRunning ? _stopEngine : _startEngine,
          ),
        ],
      ),
    );
  }

  Widget _buildMiniBadge(String label, bool isOk) {
    final color = isOk ? const Color(0xFF3FB950) : const Color(0xFFF85149);
    final bgColor = isOk ? const Color(0xFF0D2B1A) : const Color(0xFF2D1A1A);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: bgColor,
        borderRadius: BorderRadius.circular(6),
        border: Border.all(color: color, width: 1),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 8,
            height: 8,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: color,
            ),
          ),
          const SizedBox(width: 6),
          Text(
            label,
            style: TextStyle(
              color: color,
              fontSize: 12,
              fontWeight: FontWeight.w700,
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
        borderRadius: BorderRadius.circular(12),
        child: InkWell(
          onTap: enabled ? onPressed : null,
          borderRadius: BorderRadius.circular(12),
          child: Padding(
            padding: const EdgeInsets.symmetric(vertical: 16),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(icon, color: textColor, size: 24),
                const SizedBox(width: 8),
                Text(
                  label,
                  style: TextStyle(
                    color: textColor,
                    fontSize: 18,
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
"""

new_content += new_ui

with open('lib/presentation/pages/engine_dashboard_page.dart', 'w') as f:
    f.write(new_content)

print("Modification complete")
