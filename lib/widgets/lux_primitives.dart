import 'dart:math' as math;
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';

class LuxCard extends StatelessWidget {
  const LuxCard({
    super.key,
    required this.child,
    this.onTap,
    this.padding,
    this.radius = 22,
    this.color,
  });

  final Widget child;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry? padding;
  final double radius;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final body = Container(
      padding: padding,
      decoration: BoxDecoration(
        color: color ?? c.surface,
        borderRadius: BorderRadius.circular(radius),
      ),
      child: child,
    );
    if (onTap == null) return body;
    return LuxPressable(onTap: onTap, child: body);
  }
}

class LuxCircleButton extends StatelessWidget {
  const LuxCircleButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.onTap,
    this.size = 40,
    this.color,
    this.iconColor,
  });

  final IconData icon;
  final String tooltip;
  final VoidCallback onTap;
  final double size;
  final Color? color;
  final Color? iconColor;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Semantics(
      button: true,
      label: tooltip,
      child: LuxPressable(
        onTap: onTap,
        pressedScale: 0.90,
        child: Container(
          width: size,
          height: size,
          decoration: BoxDecoration(
            color: color ?? c.surface,
            shape: BoxShape.circle,
          ),
          alignment: Alignment.center,
          child: Icon(icon, size: 20, color: iconColor ?? c.inkPrimary),
        ),
      ),
    );
  }
}

class LuxTopBar extends StatelessWidget {
  const LuxTopBar({
    super.key,
    required this.title,
    this.subtitle,
    this.onBack,
    this.actions = const [],
  });

  final String title;
  final String? subtitle;
  final VoidCallback? onBack;
  final List<Widget> actions;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(18, 10, 18, 10),
      child: Row(
        children: [
          if (onBack != null) ...[
            LuxCircleButton(icon: Icons.arrow_back_ios_new_rounded, tooltip: 'Back', onTap: onBack!),
            const SizedBox(width: 12),
          ],
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(title, style: Theme.of(context).textTheme.headlineMedium, maxLines: 1, overflow: TextOverflow.ellipsis),
                if (subtitle != null && subtitle!.isNotEmpty)
                  Text(subtitle!, style: TextStyle(fontSize: 12, color: c.inkSecondary), maxLines: 1, overflow: TextOverflow.ellipsis),
              ],
            ),
          ),
          for (var i = 0; i < actions.length; i++) ...[
            if (i > 0) const SizedBox(width: 8),
            actions[i],
          ],
        ],
      ),
    );
  }
}

class LuxSectionHeader extends StatelessWidget {
  const LuxSectionHeader({super.key, required this.title, this.actionLabel, this.onAction});

  final String title;
  final String? actionLabel;
  final VoidCallback? onAction;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        Text(title, style: Theme.of(context).textTheme.titleMedium),
        if (actionLabel != null && onAction != null)
          LuxPressable(
            onTap: onAction,
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 4),
              child: Text(actionLabel!, style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.accent)),
            ),
          ),
      ],
    );
  }
}

class LuxPillChip extends StatelessWidget {
  const LuxPillChip({
    super.key,
    required this.label,
    required this.selected,
    required this.onTap,
    this.icon,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;
  final IconData? icon;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final bg = selected ? c.accent : c.surface;
    final fg = selected ? (c.isDark ? const Color(0xFF04142B) : Colors.white) : c.inkPrimary;
    return LuxPressable(
      onTap: onTap,
      pressedScale: 0.94,
      child: AnimatedContainer(
        duration: LuxMotion.tabDuration,
        curve: LuxMotion.fluidCurve,
        height: 36,
        padding: const EdgeInsets.symmetric(horizontal: 14),
        decoration: BoxDecoration(color: bg, borderRadius: BorderRadius.circular(18)),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (icon != null) ...[
              Icon(icon, size: 15, color: selected ? fg : c.accent),
              const SizedBox(width: 6),
            ],
            Text(label, style: TextStyle(fontSize: 12.5, fontWeight: FontWeight.w600, color: fg)),
          ],
        ),
      ),
    );
  }
}

class LuxSearchBar extends StatelessWidget {
  const LuxSearchBar({
    super.key,
    required this.controller,
    required this.hint,
    required this.onChanged,
    this.onClear,
  });

  final TextEditingController controller;
  final String hint;
  final ValueChanged<String> onChanged;
  final VoidCallback? onClear;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Container(
      height: 44,
      padding: const EdgeInsets.symmetric(horizontal: 14),
      decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(22)),
      child: Row(
        children: [
          Icon(Icons.search_rounded, size: 19, color: c.inkSecondary),
          const SizedBox(width: 8),
          Expanded(
            child: TextField(
              controller: controller,
              onChanged: onChanged,
              style: TextStyle(fontSize: 14.5, color: c.inkPrimary),
              decoration: InputDecoration(
                isDense: true,
                border: InputBorder.none,
                hintText: hint,
                hintStyle: TextStyle(fontSize: 14, color: c.inkSecondary),
              ),
            ),
          ),
          if (controller.text.isNotEmpty)
            GestureDetector(
              onTap: onClear ?? () { controller.clear(); onChanged(''); },
              child: Icon(Icons.close_rounded, size: 18, color: c.inkSecondary),
            ),
        ],
      ),
    );
  }
}

/// High-precision CustomPainter storage ring inside RepaintBoundary.
class LuxStorageRing extends StatelessWidget {
  const LuxStorageRing({
    super.key,
    required this.fraction,
    required this.centerText,
    required this.subText,
    this.size = 86,
  });

  final double fraction;
  final String centerText;
  final String subText;
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final arcColor = fraction >= 0.90 ? c.danger : fraction >= 0.78 ? c.amber : c.accent;
    return RepaintBoundary(
      child: TweenAnimationBuilder<double>(
        tween: Tween(begin: 0.0, end: fraction.clamp(0.0, 1.0)),
        duration: const Duration(milliseconds: 680),
        curve: LuxMotion.fluidCurve,
        builder: (context, value, _) {
          return SizedBox(
            width: size,
            height: size,
            child: CustomPaint(
              painter: _RingPainter(progress: value, track: c.surfaceMuted, color: arcColor),
              child: Center(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(centerText, style: TextStyle(fontSize: 18, fontWeight: FontWeight.w700, color: c.inkPrimary)),
                    Text(subText, style: TextStyle(fontSize: 10.5, fontWeight: FontWeight.w500, color: c.inkSecondary)),
                  ],
                ),
              ),
            ),
          );
        },
      ),
    );
  }
}

class _RingPainter extends CustomPainter {
  _RingPainter({required this.progress, required this.track, required this.color});

  final double progress;
  final Color track;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    const stroke = 8.0;
    final rect = Offset(stroke / 2, stroke / 2) & Size(size.width - stroke, size.height - stroke);
    final base = Paint()
      ..color = track
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke
      ..strokeCap = StrokeCap.round;
    canvas.drawArc(rect, 0, math.pi * 2, false, base);
    if (progress > 0.005) {
      final fg = Paint()
        ..color = color
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke
        ..strokeCap = StrokeCap.round;
      canvas.drawArc(rect, -math.pi / 2, math.pi * 2 * progress, false, fg);
    }
  }

  @override
  bool shouldRepaint(_RingPainter old) => old.progress != progress || old.color != color || old.track != track;
}

class LuxEmptyState extends StatelessWidget {
  const LuxEmptyState({
    super.key,
    required this.icon,
    required this.title,
    required this.subtitle,
    this.actionLabel,
    this.onAction,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final String? actionLabel;
  final VoidCallback? onAction;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 36, vertical: 44),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 62,
              height: 62,
              decoration: BoxDecoration(color: c.surfaceMuted, shape: BoxShape.circle),
              child: Icon(icon, size: 28, color: c.inkSecondary),
            ),
            const SizedBox(height: 16),
            Text(title, textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 6),
            Text(subtitle, textAlign: TextAlign.center, style: TextStyle(fontSize: 13.5, color: c.inkSecondary)),
            if (actionLabel != null && onAction != null) ...[
              const SizedBox(height: 20),
              LuxPressable(
                onTap: onAction,
                child: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 12),
                  decoration: BoxDecoration(color: c.accent, borderRadius: BorderRadius.circular(24)),
                  child: Text(
                    actionLabel!,
                    style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.isDark ? const Color(0xFF04142B) : Colors.white),
                  ),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class LuxSkeletonList extends StatelessWidget {
  const LuxSkeletonList({super.key, this.rows = 6});
  final int rows;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 8),
      child: Column(
        children: List.generate(rows, (i) => Padding(
          padding: const EdgeInsets.symmetric(vertical: 8),
          child: Row(
            children: [
              Container(width: 44, height: 44, decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(12))),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Container(height: 13, width: 170, decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(6))),
                    const SizedBox(height: 7),
                    Container(height: 10, width: 110, decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(5))),
                  ],
                ),
              ),
            ],
          ),
        )),
      ),
    );
  }
}

void showLuxToast(BuildContext context, String message) {
  final messenger = ScaffoldMessenger.maybeOf(context);
  if (messenger == null) return;
  messenger.hideCurrentSnackBar();
  messenger.showSnackBar(
    SnackBar(
      content: Text(message),
      behavior: SnackBarBehavior.floating,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      margin: const EdgeInsets.fromLTRB(18, 0, 18, 92),
      duration: const Duration(seconds: 2),
    ),
  );
}
