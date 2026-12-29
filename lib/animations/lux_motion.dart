import 'package:material_ui/material_ui.dart';

/// Unified 60/90/120 Hz Flutter motion system.
/// Strictly drives GPU transform & opacity layers inside RepaintBoundary.
class LuxMotion {
  static const Curve fluidCurve = Cubic(0.22, 1.0, 0.36, 1.0);
  static const Curve exitCurve = Cubic(0.4, 0.0, 1.0, 1.0);

  static const Duration tabDuration = Duration(milliseconds: 170);
  static const Duration pushDuration = Duration(milliseconds: 240);
  static const Duration popDuration = Duration(milliseconds: 190);
  static const Duration pressDuration = Duration(milliseconds: 90);

  static const SpringDescription pillSpring = SpringDescription(
    mass: 1.0,
    stiffness: 540.0,
    damping: 42.0,
  );

  /// Smooth iOS-inspired push route (8% horizontal parallax + crisp fade).
  static PageRouteBuilder<T> pushRoute<T>(Widget page, {bool reduceMotion = false}) {
    final ms = reduceMotion ? 0 : pushDuration.inMilliseconds;
    return PageRouteBuilder<T>(
      transitionDuration: Duration(milliseconds: ms),
      reverseTransitionDuration: Duration(milliseconds: reduceMotion ? 0 : popDuration.inMilliseconds),
      pageBuilder: (context, _, _) => page,
      transitionsBuilder: (context, animation, secondary, child) {
        if (reduceMotion) return child;
        final curved = CurvedAnimation(parent: animation, curve: fluidCurve, reverseCurve: exitCurve);
        return FadeTransition(
          opacity: curved,
          child: SlideTransition(
            position: Tween<Offset>(begin: const Offset(0.06, 0), end: Offset.zero).animate(curved),
            child: child,
          ),
        );
      },
    );
  }

  /// Smooth vertical modal route for viewers and fullscreen sheets.
  static PageRouteBuilder<T> modalRoute<T>(Widget page, {bool reduceMotion = false}) {
    final ms = reduceMotion ? 0 : pushDuration.inMilliseconds;
    return PageRouteBuilder<T>(
      transitionDuration: Duration(milliseconds: ms),
      reverseTransitionDuration: Duration(milliseconds: reduceMotion ? 0 : popDuration.inMilliseconds),
      pageBuilder: (context, _, _) => page,
      transitionsBuilder: (context, animation, _, child) {
        if (reduceMotion) return child;
        final curved = CurvedAnimation(parent: animation, curve: fluidCurve, reverseCurve: exitCurve);
        return FadeTransition(
          opacity: curved,
          child: SlideTransition(
            position: Tween<Offset>(begin: const Offset(0, 0.05), end: Offset.zero).animate(curved),
            child: child,
          ),
        );
      },
    );
  }
}

/// Zero-relayout, GPU-only press feedback wrapper.
class LuxPressable extends StatefulWidget {
  const LuxPressable({
    super.key,
    required this.child,
    this.onTap,
    this.onLongPress,
    this.pressedScale = 0.972,
    this.enabled = true,
  });

  final Widget child;
  final VoidCallback? onTap;
  final VoidCallback? onLongPress;
  final double pressedScale;
  final bool enabled;

  @override
  State<LuxPressable> createState() => _LuxPressableState();
}

class _LuxPressableState extends State<LuxPressable> with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: LuxMotion.pressDuration,
    lowerBound: 0.0,
    upperBound: 1.0,
  );

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _setPressed(bool down) {
    if (!widget.enabled || widget.onTap == null && widget.onLongPress == null) return;
    if (MediaQuery.maybeDisableAnimationsOf(context) ?? false) return;
    if (down) {
      _controller.forward();
    } else {
      _controller.reverse();
    }
  }

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTapDown: (_) => _setPressed(true),
      onTapUp: (_) => _setPressed(false),
      onTapCancel: () => _setPressed(false),
      onTap: widget.enabled ? widget.onTap : null,
      onLongPress: widget.enabled ? widget.onLongPress : null,
      child: AnimatedBuilder(
        animation: _controller,
        builder: (context, child) {
          final s = 1.0 - (_controller.value * (1.0 - widget.pressedScale));
          return Transform.scale(scale: s, child: child);
        },
        child: widget.child,
      ),
    );
  }
}
