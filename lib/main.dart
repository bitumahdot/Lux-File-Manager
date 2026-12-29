import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/navigation/lux_shell.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  final controller = LuxAppController();
  runApp(LuxApp(controller: controller));
  controller.init();
  NativeBridge.instance.invoke('requestMediaPermissions');
}

class LuxApp extends StatelessWidget {
  const LuxApp({super.key, required this.controller});
  final LuxAppController controller;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: controller,
      builder: (context, _) {
        final isDark = controller.themeMode == LuxThemeMode.dark ||
            (controller.themeMode == LuxThemeMode.system &&
                MediaQuery.platformBrightnessOf(context) == Brightness.dark);
        SystemChrome.setSystemUIOverlayStyle(
          SystemUiOverlayStyle(
            statusBarColor: Colors.transparent,
            statusBarIconBrightness: isDark ? Brightness.light : Brightness.dark,
            systemNavigationBarColor: Colors.transparent,
            systemNavigationBarIconBrightness: isDark ? Brightness.light : Brightness.dark,
          ),
        );
        return MaterialApp(
          title: 'Lux Files',
          debugShowCheckedModeBanner: false,
          theme: LuxTheme.build(LuxColors.light),
          darkTheme: LuxTheme.build(LuxColors.dark),
          themeMode: controller.materialThemeMode,
          home: LuxShell(app: controller),
        );
      },
    );
  }
}
