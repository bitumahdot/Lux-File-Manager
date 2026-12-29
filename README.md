# Lux File Manager

A premium, iOS-inspired Android File Manager & System Suite built on a **hybrid Flutter + Kotlin + Shizuku** architecture.

- **Flutter + Dart** drives all UI screens, custom primitives, `CustomPainter` graphics, spring-physics navigation, and light/dark themes.
- **Native Kotlin + Android SDK** handles storage, SAF, MediaStore, archives, PDF/document parsing, Media3 hardware playback, SQLite persistence, and system telemetry behind a typed `MethodChannel`/`EventChannel` bridge.
- **Shizuku (`13.1.5`)** provides genuine, user-authorized ADB-level inspection of restricted directories (`Android/data`, `Android/obb`) and system properties via an AIDL `UserService` — with zero root assumptions and zero arbitrary shell execution.
- **100% Local Privacy:** Zero `INTERNET` permission is declared in `AndroidManifest.xml`.

---

## Architecture

```text
Lux-File-Manager/
├── lib/
│   ├── main.dart                     # Edge-to-edge entrypoint & light/dark MaterialApp
│   ├── core/
│   │   ├── models.dart               # LuxFile, LuxVolume, ShizukuStatus, AudioState, LuxFormat
│   │   └── app_controller.dart       # State, preferences, Shizuku & audio stream subscriptions
│   ├── theme/
│   │   └── lux_theme.dart            # Light (default) & dark surface/typography design tokens
│   ├── animations/
│   │   └── lux_motion.dart           # Spring simulations, reduced-motion & page routes
│   ├── services/
│   │   └── native_bridge.dart        # Typed MethodChannel / EventChannel gateway
│   ├── widgets/
│   │   ├── lux_primitives.dart       # LuxCard, LuxStorageRing, LuxPillChip, LuxTopBar, skeletons
│   │   └── file_widgets.dart         # List/grid tiles, thumbnail rendering, action sheet
│   ├── navigation/
│   │   └── lux_shell.dart            # 4-tab floating pill nav bar & expandable mini audio capsule
│   └── features/
│       ├── home/                     # Storage dashboard, quick access, favorites, recents
│       ├── browse/                   # Storage/SAF browser, multi-select, sort, search, CRUD
│       ├── categories/               # MediaStore & extension-based library categories
│       ├── viewers/                  # Image, PDF, Archive, APK, SQLite, DOCX/XLSX/PPTX/CSV/JSON
│       ├── shizuku/                  # Live Shizuku status, permission flow, Android/data & props
│       ├── system/                   # Installed apps (export APK), battery & usage stats
│       ├── tools/                    # Analyzer, Large/Duplicate/Empty, Trash, Checksum, Bookmarks
│       └── settings/                 # Theme switcher, density/motion/haptics, privacy audit
├── android/
│   └── app/src/main/
│       ├── aidl/com/luxfilemanager/app/shizuku/ILuxShellService.aidl
│       └── kotlin/com/luxfilemanager/app/
│           ├── MainActivity.kt       # FlutterActivity wiring LuxMethodBridge & SAF picker result
│           ├── bridge/               # LuxMethodBridge (timeouts, structured errors)
│           ├── permissions/          # PermissionManager (scoped storage, SAF, usage, audit)
│           ├── shizuku/              # ShizukuManager & LuxShellService (read-only AIDL service)
│           ├── services/             # VideoPlayerActivity (Media3) & AudioPlaybackService
│           └── system/               # StorageAndFileEngine, ArchiveAndDocumentEngine, SystemInfoEngine, LuxLocalDatabase
├── test/
│   └── lux_core_test.dart            # Unit & widget tests (formatting, models, navigation, theme)
└── .github/workflows/
    └── android-build.yml             # Automated analyze, test, release APK build & artifact upload
```

---

## Key Capabilities

### File Management & Storage
- Internal storage, SD card, and USB OTG browsing (via **Storage Access Framework**).
- Create folders, rename, copy, move, paste, multi-select batch operations, Trash & Restore, permanent delete, Share, Open With, and APK install prompt.
- Sort by name, size, date, or type; toggle Grid/List views; hidden files support; recursive search with recent searches; bookmarks and favorites persisted locally in SQLite.

### Built-In Viewers & Media Players
- **Images:** Native Flutter viewer for JPG, JPEG, PNG, WEBP, GIF, BMP, HEIC/HEIF, AVIF (device decoder dependent).
- **Documents & Code:** Android `PdfRenderer` page viewer, TXT, LOG, MD, HTML, XML, SQL, formatted JSON, CSV/TSV tables, DOCX/XLSX/PPTX XML text extraction, RTF stripping, APK manifest/permission inspector, and read-only SQLite table inspector. Unsupported formats clearly offer **Open With**.
- **Archives:** Browse & extract ZIP, JAR, TAR, TAR.GZ/TGZ, TAR.BZ2, TAR.XZ, 7Z, and RAR v4 (with Zip-Slip path-traversal protection); compress to ZIP, 7Z, or TAR.GZ. Encrypted RAR and RAR5 require an external extractor via Open With.
- **Video:** Native hardware-accelerated Media3 (`ExoPlayer`) activity with swipe brightness (left), volume (right), horizontal seek drag, speed cycle (`0.5x–2.0x`), fullscreen rotation toggle, subtitle button, and Picture-in-Picture.
- **Audio:** Background Media3 `MediaSessionService` with notification controls and a tappable floating mini player capsule offering seek scrub, ±10s skip, and playback speed (`0.75x–2.0x`).

### Shizuku Integration (Genuine, Optional)
- Uses `dev.rikka.shizuku:api:13.1.5` and `dev.rikka.shizuku:provider:13.1.5`.
- Detects Shizuku installation, binder liveness, permission status, API version, and UID (`2000` ADB shell or `0` if user runs root).
- Binds an AIDL `UserService` (`LuxShellService`) with disconnection recovery and 6-second timeout.
- Exposes only bounded, read-only, sanitized operations: listing `Android/data` and `Android/obb`, calculating package data/OBB sizes, and reading an allowlist of `ro.*` device properties plus SELinux context.

### System & Tools
- **System & Apps:** Installed user/system app list, app launch, system App Info, APK export to `Downloads/Lux_APK_Backups`, battery telemetry, and optional 24-hour `UsageStatsManager` screen-time view.
- **Cleanup & Security:** Storage Analyzer, Large Files finder (>50 MB), SHA-256 Duplicate Finder (manual review only — never deletes automatically), Empty Folders finder, Recently Deleted / Trash, standalone Checksum Verifier (`SHA-256`, `SHA-1`, `MD5` with expected-hash comparison), and Bookmarks.

---

## Requirements & Build

- **Flutter:** `3.50.0` (Dart `3.14.0`, `material_ui: ^1.1.0`)
- **Java:** JDK `17` or newer
- **Android SDK:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26` (Android 8.0+)
- **NDK:** Not required (all native code uses Kotlin/AIDL directly)

```bash
flutter pub get
flutter analyze
flutter test
flutter build apk --release
```

The generated APK is written to:
`build/app/outputs/flutter-apk/app-release.apk`

---

## CI/CD & Release Signing

GitHub Actions (`.github/workflows/android-build.yml`) runs on pushes to `main`, pull requests to `main`, and manual `workflow_dispatch`:

1. Sets up JDK 17, Android SDK 36 (`build-tools;35.0.0`), Flutter `3.50.0`, and Gradle caching.
2. Runs `flutter pub get`, `flutter analyze`, and `flutter test`.
3. Builds a release APK (R8 minified and resource-shrunk).
4. Uploads `Lux-File-Manager-Release-APK` as an artifact (retained 14 days).

To produce a production-signed APK in CI, configure these repository secrets:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

When secrets are absent, the workflow still produces an installable release APK signed with the debug keystore fallback. Temporary keystores are never committed and are always deleted after the build step.

---

## Privacy & Permissions

- **Zero `INTERNET` permission** — files and telemetry never leave the device.
- Uses scoped storage / MediaStore and Storage Access Framework by default, with optional `MANAGE_EXTERNAL_STORAGE` (All Files Access), `PACKAGE_USAGE_STATS`, `REQUEST_INSTALL_PACKAGES`, and `moe.shizuku.manager.permission.API_V23` gated behind explicit user action and surfaced in **Settings → Privacy & Permission Audit**.

---

## License

See [LICENSE](LICENSE).
