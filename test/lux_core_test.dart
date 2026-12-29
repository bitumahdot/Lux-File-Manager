import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/main.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  const nativeChannel = MethodChannel('com.luxfilemanager.app/native');

  setUp(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(nativeChannel, (MethodCall call) async {
      switch (call.method) {
        case 'getPreferences':
          return <String, Object?>{
            'themeMode': 'LIGHT',
            'showHidden': false,
            'gridView': false,
            'compactMode': false,
            'reduceMotion': true,
            'haptics': true,
          };
        case 'getDashboard':
          return <String, Object?>{
            'totalBytes': 128 * 1024 * 1024 * 1024,
            'usedBytes': 48 * 1024 * 1024 * 1024,
            'freeBytes': 80 * 1024 * 1024 * 1024,
            'breakdown': <String, Object?>{
              'IMAGES': <String, Object?>{'count': 12, 'sizeBytes': 4 * 1024 * 1024},
              'VIDEOS': <String, Object?>{'count': 2, 'sizeBytes': 20 * 1024 * 1024},
            },
            'quickFolders': <Object?>[],
            'recentFiles': <Object?>[
              <String, Object?>{
                'id': '/storage/emulated/0/Download/report.pdf',
                'name': 'report.pdf',
                'path': '/storage/emulated/0/Download/report.pdf',
                'parentPath': '/storage/emulated/0/Download',
                'isDirectory': false,
                'sizeBytes': 2048,
                'lastModifiedMillis': DateTime.now().millisecondsSinceEpoch,
                'mimeType': 'application/pdf',
                'extension': 'pdf',
                'category': 'DOCUMENTS',
              },
            ],
            'favorites': <Object?>[],
          };
        case 'getShizukuStatus':
          return <String, Object?>{
            'status': 'STOPPED',
            'label': 'Shizuku installed, service stopped',
            'installed': true,
            'running': false,
            'permissionGranted': false,
            'serviceBound': false,
          };
        case 'getVolumes':
          return <Object?>[
            <String, Object?>{
              'id': 'internal',
              'label': 'Internal Storage',
              'path': '/storage/emulated/0',
              'totalBytes': 1000,
              'freeBytes': 400,
              'usedBytes': 600,
              'type': 'INTERNAL',
            },
          ];
        case 'listDirectory':
          return <String, Object?>{'ok': true, 'items': <Object?>[]};
        case 'getBookmarks':
        case 'getFavorites':
        case 'getTrashItems':
        case 'getRecentSearches':
          return <Object?>[];
        case 'setPreference':
          return true;
        default:
          return null;
      }
    });
  });

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(nativeChannel, null);
  });

  group('LuxFormat', () {
    test('formats byte sizes accurately', () {
      expect(LuxFormat.bytes(0), '0 B');
      expect(LuxFormat.bytes(-5), '0 B');
      expect(LuxFormat.bytes(512), '512 B');
      expect(LuxFormat.bytes(1024), '1.0 KB');
      expect(LuxFormat.bytes(150 * 1024), '150 KB');
      expect(LuxFormat.bytes(5 * 1024 * 1024), '5.0 MB');
      expect(LuxFormat.bytes(2 * 1024 * 1024 * 1024), '2.0 GB');
    });

    test('formats playback durations', () {
      expect(LuxFormat.duration(0), '0:00');
      expect(LuxFormat.duration(65000), '1:05');
      expect(LuxFormat.duration(3661000), '1:01:01');
    });

    test('buckets dates relative to today', () {
      final now = DateTime.now();
      expect(LuxFormat.bucket(now.millisecondsSinceEpoch), 'Today');
      expect(
        LuxFormat.bucket(now.subtract(const Duration(days: 1)).millisecondsSinceEpoch),
        'Yesterday',
      );
      expect(
        LuxFormat.bucket(now.subtract(const Duration(days: 3)).millisecondsSinceEpoch),
        'This Week',
      );
      expect(
        LuxFormat.bucket(now.subtract(const Duration(days: 15)).millisecondsSinceEpoch),
        'This Month',
      );
      expect(
        LuxFormat.bucket(now.subtract(const Duration(days: 90)).millisecondsSinceEpoch),
        'Older',
      );
      expect(LuxFormat.bucket(0), 'Older');
    });

    test('sorts directories ahead of files and respects sort keys', () {
      final items = [
        LuxFile.fromMap({'name': 'zeta.txt', 'path': '/zeta.txt', 'sizeBytes': 100, 'lastModifiedMillis': 10}),
        LuxFile.fromMap({'name': 'Alpha', 'path': '/Alpha', 'isDirectory': true, 'sizeBytes': 0, 'lastModifiedMillis': 5}),
        LuxFile.fromMap({'name': 'beta.pdf', 'path': '/beta.pdf', 'sizeBytes': 500, 'lastModifiedMillis': 20}),
      ];

      final byName = LuxFormat.sortFiles(items, FileSortBy.name, true);
      expect(byName.map((e) => e.name).toList(), ['Alpha', 'beta.pdf', 'zeta.txt']);

      final bySizeDesc = LuxFormat.sortFiles(items, FileSortBy.size, false);
      expect(bySizeDesc.map((e) => e.name).toList(), ['Alpha', 'beta.pdf', 'zeta.txt']);

      final byTypeAsc = LuxFormat.sortFiles(items, FileSortBy.type, true);
      expect(byTypeAsc.map((e) => e.name).toList(), ['Alpha', 'beta.pdf', 'zeta.txt']);
    });
  });

  group('Model parsing', () {
    test('LuxFile derives extension, hidden flag, and type helpers', () {
      final f = LuxFile.fromMap({
        'name': '.archive.tar.gz',
        'path': '/tmp/.archive.tar.gz',
        'sizeBytes': 42,
      });
      expect(f.extension, 'gz');
      expect(f.isHidden, isTrue);
      expect(f.isArchive, isTrue);
      expect(f.isImage, isFalse);
    });

    test('ShizukuStatus computes isReady accurately', () {
      expect(const ShizukuStatus(running: true, permissionGranted: false).isReady, isFalse);
      expect(const ShizukuStatus(running: false, permissionGranted: true).isReady, isFalse);
      final ready = ShizukuStatus.fromMap({
        'status': 'READY',
        'label': 'Connected (ADB Shell UID 2000)',
        'installed': true,
        'running': true,
        'permissionGranted': true,
        'serviceBound': true,
        'uid': 2000,
        'isShellMode': true,
      });
      expect(ready.isReady, isTrue);
      expect(ready.isShellMode, isTrue);
      expect(ready.isRootMode, isFalse);
    });

    test('AudioState computes bounded progress', () {
      final s = AudioState.fromMap({'active': true, 'positionMs': 150, 'durationMs': 100});
      expect(s.progress, 1.0);
      expect(const AudioState().progress, 0.0);
    });
  });

  testWidgets('LuxApp renders shell tabs, opens Tools & toggles dark theme', (tester) async {
    final controller = LuxAppController();
    addTearDown(controller.dispose);

    await tester.pumpWidget(LuxApp(controller: controller));
    await tester.pumpAndSettle();

    expect(find.text('Lux Files'), findsOneWidget);
    expect(find.text('Recents'), findsOneWidget);
    expect(find.text('Browse'), findsOneWidget);
    expect(find.text('Library'), findsOneWidget);
    expect(find.text('Tools'), findsOneWidget);

    await tester.tap(find.text('Tools'));
    await tester.pumpAndSettle();

    expect(find.text('Shizuku Manager'), findsOneWidget);
    expect(find.text('System & Apps'), findsOneWidget);
    expect(find.text('Checksum Verifier'), findsOneWidget);
    expect(find.text('Recently Deleted'), findsOneWidget);

    await controller.setThemeMode(LuxThemeMode.dark);
    await tester.pumpAndSettle();
    expect(controller.themeMode, LuxThemeMode.dark);
  });
}
