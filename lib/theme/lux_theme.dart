import 'package:material_ui/material_ui.dart';

/// Refined iOS-inspired Aura design tokens (Light default + OLED Dark).
@immutable
class LuxColors extends ThemeExtension<LuxColors> {
  const LuxColors({
    required this.isDark,
    required this.canvas,
    required this.surface,
    required this.surfaceMuted,
    required this.hairline,
    required this.inkPrimary,
    required this.inkSecondary,
    required this.inkTertiary,
    required this.accent,
    required this.accentSoft,
    required this.navSurface,
    required this.navBorder,
    required this.navIndicator,
    required this.amber,
    required this.plum,
    required this.berry,
    required this.emerald,
    required this.teal,
    required this.slate,
    required this.cobalt,
    required this.danger,
  });

  final bool isDark;
  final Color canvas;
  final Color surface;
  final Color surfaceMuted;
  final Color hairline;
  final Color inkPrimary;
  final Color inkSecondary;
  final Color inkTertiary;
  final Color accent;
  final Color accentSoft;
  final Color navSurface;
  final Color navBorder;
  final Color navIndicator;
  final Color amber;
  final Color plum;
  final Color berry;
  final Color emerald;
  final Color teal;
  final Color slate;
  final Color cobalt;
  final Color danger;

  static const light = LuxColors(
    isDark: false,
    canvas: Color(0xFFF5F5F7),
    surface: Color(0xFFFFFFFF),
    surfaceMuted: Color(0xFFEBEBF0),
    hairline: Color(0xFFE5E5EA),
    inkPrimary: Color(0xFF0E0E11),
    inkSecondary: Color(0xFF63636B),
    inkTertiary: Color(0xFF9898A1),
    accent: Color(0xFF0A66FF),
    accentSoft: Color(0xFFEBF2FF),
    navSurface: Color(0xF8FFFFFF),
    navBorder: Color(0x14000000),
    navIndicator: Color(0x140A66FF),
    amber: Color(0xFFC97A00),
    plum: Color(0xFF6D28D9),
    berry: Color(0xFFD61F4B),
    emerald: Color(0xFF058A5E),
    teal: Color(0xFF0888A8),
    slate: Color(0xFF52525B),
    cobalt: Color(0xFF2563EB),
    danger: Color(0xFFDC2626),
  );

  static const dark = LuxColors(
    isDark: true,
    canvas: Color(0xFF0A0A0C),
    surface: Color(0xFF151518),
    surfaceMuted: Color(0xFF222227),
    hairline: Color(0xFF25252B),
    inkPrimary: Color(0xFFF4F4F6),
    inkSecondary: Color(0xFF9D9DA7),
    inkTertiary: Color(0xFF63636E),
    accent: Color(0xFF4C9AFF),
    accentSoft: Color(0xFF162640),
    navSurface: Color(0xF518181C),
    navBorder: Color(0x1EFFFFFF),
    navIndicator: Color(0x284C9AFF),
    amber: Color(0xFFF59E0B),
    plum: Color(0xFFA78BFA),
    berry: Color(0xFFFB7185),
    emerald: Color(0xFF34D399),
    teal: Color(0xFF22D3EE),
    slate: Color(0xFFA1A1AA),
    cobalt: Color(0xFF60A5FA),
    danger: Color(0xFFF87171),
  );

  @override
  LuxColors copyWith({Color? accent}) => this;

  @override
  LuxColors lerp(ThemeExtension<LuxColors>? other, double t) =>
      other is LuxColors ? (t < 0.5 ? this : other) : this;
}

class LuxTheme {
  static LuxColors of(BuildContext context) =>
      Theme.of(context).extension<LuxColors>() ?? LuxColors.light;

  static ThemeData build(LuxColors c) {
    final brightness = c.isDark ? Brightness.dark : Brightness.light;
    final scheme = ColorScheme(
      brightness: brightness,
      primary: c.accent,
      onPrimary: c.isDark ? const Color(0xFF04142B) : Colors.white,
      secondary: c.slate,
      onSecondary: Colors.white,
      error: c.danger,
      onError: Colors.white,
      surface: c.surface,
      onSurface: c.inkPrimary,
    );

    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      colorScheme: scheme,
      scaffoldBackgroundColor: c.canvas,
      splashFactory: NoSplash.splashFactory,
      highlightColor: Colors.transparent,
      extensions: [c],
      textTheme: TextTheme(
        displaySmall: TextStyle(fontSize: 30, fontWeight: FontWeight.w700, letterSpacing: -0.8, height: 1.15, color: c.inkPrimary),
        headlineMedium: TextStyle(fontSize: 21, fontWeight: FontWeight.w600, letterSpacing: -0.4, height: 1.2, color: c.inkPrimary),
        titleLarge: TextStyle(fontSize: 18, fontWeight: FontWeight.w600, letterSpacing: -0.3, color: c.inkPrimary),
        titleMedium: TextStyle(fontSize: 15.5, fontWeight: FontWeight.w600, letterSpacing: -0.15, color: c.inkPrimary),
        titleSmall: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary),
        bodyLarge: TextStyle(fontSize: 15, fontWeight: FontWeight.w400, color: c.inkPrimary),
        bodyMedium: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w400, color: c.inkPrimary),
        bodySmall: TextStyle(fontSize: 12, fontWeight: FontWeight.w400, color: c.inkSecondary),
        labelLarge: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary),
        labelMedium: TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: c.inkSecondary),
        labelSmall: TextStyle(fontSize: 10.5, fontWeight: FontWeight.w600, letterSpacing: 0.3, color: c.inkSecondary),
      ),
    );
  }
}
