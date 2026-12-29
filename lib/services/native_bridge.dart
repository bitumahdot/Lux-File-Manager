import 'dart:async';
import 'package:flutter/services.dart';

/// Typed MethodChannel & EventChannel gateway to native Kotlin, Media3, SystemInfo & Shizuku.
class NativeBridge {
  NativeBridge._();
  static final NativeBridge instance = NativeBridge._();

  static const _method = MethodChannel('com.luxfilemanager.app/native');
  static const _shizukuEvents = EventChannel('com.luxfilemanager.app/shizuku_status');
  static const _audioEvents = EventChannel('com.luxfilemanager.app/audio_state');

  Future<T?> invoke<T>(String method, [Map<String, dynamic>? args, Duration timeout = const Duration(seconds: 25)]) async {
    try {
      return await _method.invokeMethod<T>(method, args).timeout(timeout);
    } on PlatformException catch (e) {
      throw Exception(e.message ?? 'Native error in $method');
    } on MissingPluginException {
      return null;
    } on TimeoutException {
      throw Exception('Operation "$method" timed out.');
    }
  }

  Stream<Map<Object?, Object?>> get shizukuStatusStream => _shizukuEvents
      .receiveBroadcastStream()
      .map((e) => e is Map ? Map<Object?, Object?>.from(e) : <Object?, Object?>{})
      .handleError((_) {});

  Stream<Map<Object?, Object?>> get audioStateStream => _audioEvents
      .receiveBroadcastStream()
      .map((e) => e is Map ? Map<Object?, Object?>.from(e) : <Object?, Object?>{})
      .handleError((_) {});
}
