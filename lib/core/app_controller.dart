import 'dart:async';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';

class LuxAppController extends ChangeNotifier {
  final NativeBridge _bridge = NativeBridge.instance;

  LuxThemeMode themeMode = LuxThemeMode.light;
  bool showHidden = false;
  bool defaultGridView = false;
  bool compactMode = false;
  bool reduceMotion = false;
  bool hapticsEnabled = true;

  ShizukuStatus shizuku = const ShizukuStatus();
  AudioState audio = const AudioState();

  StreamSubscription<Map<Object?, Object?>>? _shizukuSub;
  StreamSubscription<Map<Object?, Object?>>? _audioSub;

  ThemeMode get materialThemeMode => switch (themeMode) {
    LuxThemeMode.light => ThemeMode.light,
    LuxThemeMode.dark => ThemeMode.dark,
    LuxThemeMode.system => ThemeMode.system,
  };

  Future<void> init() async {
    await _loadPrefs();
    _shizukuSub = _bridge.shizukuStatusStream.listen((m) {
      shizuku = ShizukuStatus.fromMap(m);
      notifyListeners();
    });
    _audioSub = _bridge.audioStateStream.listen((m) {
      audio = AudioState.fromMap(m);
      notifyListeners();
    });
    unawaited(refreshShizuku());
  }

  Future<void> _loadPrefs() async {
    try {
      final raw = await _bridge.invoke<Map<Object?, Object?>>('getPreferences');
      if (raw == null) return;
      final t = raw['themeMode'] as String?;
      themeMode = switch (t) {
        'DARK' => LuxThemeMode.dark,
        'SYSTEM' => LuxThemeMode.system,
        _ => LuxThemeMode.light,
      };
      showHidden = (raw['showHidden'] as bool?) ?? false;
      defaultGridView = (raw['gridView'] as bool?) ?? false;
      compactMode = (raw['compactMode'] as bool?) ?? false;
      reduceMotion = (raw['reduceMotion'] as bool?) ?? false;
      hapticsEnabled = (raw['haptics'] as bool?) ?? true;
      notifyListeners();
    } catch (_) {}
  }

  Future<void> setThemeMode(LuxThemeMode mode) async {
    themeMode = mode;
    notifyListeners();
    await _bridge.invoke('setPreference', {'key': 'themeMode', 'value': mode.name.toUpperCase()});
  }

  Future<void> setPref(String key, bool value) async {
    switch (key) {
      case 'showHidden': showHidden = value;
      case 'gridView': defaultGridView = value;
      case 'compactMode': compactMode = value;
      case 'reduceMotion': reduceMotion = value;
      case 'haptics': hapticsEnabled = value;
    }
    notifyListeners();
    await _bridge.invoke('setPreference', {'key': key, 'value': value});
  }

  void hapticTick() {
    if (hapticsEnabled) HapticFeedback.selectionClick();
  }

  Future<void> refreshShizuku() async {
    try {
      final m = await _bridge.invoke<Map<Object?, Object?>>('getShizukuStatus');
      if (m != null) {
        shizuku = ShizukuStatus.fromMap(m);
        notifyListeners();
      }
    } catch (_) {}
  }

  Future<String?> requestShizuku() async {
    try {
      final m = await _bridge.invoke<Map<Object?, Object?>>('requestShizukuPermission');
      await refreshShizuku();
      if (m != null && m['ok'] == false) return m['error'] as String?;
      return null;
    } catch (e) {
      return e.toString().replaceFirst('Exception: ', '');
    }
  }

  Future<void> playAudio(String path, String title) =>
      _bridge.invoke('audioPlay', {'path': path, 'title': title});
  Future<void> toggleAudio() => _bridge.invoke('audioToggle');
  Future<void> seekAudio(int ms) => _bridge.invoke('audioSeek', {'positionMs': ms});
  Future<void> setAudioSpeed(double speed) => _bridge.invoke('audioSpeed', {'speed': speed});
  Future<void> stopAudio() => _bridge.invoke('audioStop');

  @override
  void dispose() {
    _shizukuSub?.cancel();
    _audioSub?.cancel();
    super.dispose();
  }
}
