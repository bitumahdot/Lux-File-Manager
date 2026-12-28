# Lux File Manager

A production-quality, privacy-first Android file manager inspired by iOS clarity and tactile polish — built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Clean Architecture**, **Hilt**, **Room**, **DataStore**, **Coil**, and **Media3 / ExoPlayer**.

> **100% Local & Private:** `Lux File Manager` does **not** request the `INTERNET` permission. Your files never leave your device.

---

## Highlights

- **iOS-Inspired Aesthetic** — Light mode default (`#FFFFFF` + `#F2F2F7` grouped surfaces, `#007AFF` accents), optional OLED Dark mode, rounded cards, subtle hairline dividers, tabular numbers, pill search bar, and a **floating pill-shaped bottom navigation bar** (`Recents`, `Browse`, `Categories`, `Tools`).
- **Home Dashboard** — Animated storage ring & segmented usage breakdown, multi-volume switcher (Internal, SD Card, USB OTG), quick access folders, category pills, favorites row, and recent files preview.
- **Full File Management** — Create folders, rename, copy, move, paste with streaming progress & cancellation, Trash/Restore (Room-persisted original path recovery), permanent delete, Share, Open With, multi-select batch toolbar, swipe-to-favorite/delete, Sort (Name/Size/Date/Type × Asc/Desc), animated Grid/List switch, recursive search with history, hidden files toggle, bookmarks, and live SHA-256 properties.
- **Built-In Viewers (Honest Format Support)**
  - **Images:** JPG, JPEG, PNG, WEBP, GIF, BMP, SVG (`coil-svg`), HEIC/HEIF (via OS decoder) with pinch/double-tap zoom, pan, and metadata sheet.
  - **PDF:** Native `PdfRenderer` with pinch-to-zoom, pan, bounded LRU cache for 2GB RAM devices, and page scrubber.
  - **Documents & Code:** TXT, LOG, MD (formatted), HTML (offline sandboxed WebView with JS disabled + source toggle), XML, JSON (pretty-printed), SQL, CSV/TSV (table grid), DOCX, XLSX (multi-sheet), PPTX (slide cards), RTF — parsed with zero-bloat native Kotlin XML pull parsers.
  - **Inspectors:** APK (package info, version, SDK levels, permissions, DEX/ABI summary + Install button), AAB (bundle module breakdown), SQLite DB (read-only schema & row browser).
  - **Archives:** Browse & extract ZIP, 7Z, TAR, GZ/TGZ, BZ2, XZ, and RAR v4 (with Zip-Slip traversal protection); create ZIP, 7Z, TAR, and TAR.GZ archives. Encrypted/RAR5 files clearly offer external **Open With** fallback.
- **Premium Media3 Player**
  - **Video:** Hardware-accelerated ExoPlayer, gesture brightness (left vertical), gesture volume (right vertical), horizontal swipe seek HUD, double-tap ±10s skip, playback speed (0.5x–2.0x), audio & subtitle track selector + external `.srt`/`.vtt` loader, landscape fullscreen, control lock, and Picture-in-Picture (API 26+).
  - **Audio:** Real background `MediaSessionService` playback, lock-screen & notification controls, queue drawer, shuffle, repeat (Off/All/One), playback speed, and floating mini-player above the pill nav bar.
- **Advanced Tools**
  - Storage Analyzer (largest folder breakdown)
  - Large File Finder (configurable threshold)
  - Duplicate File Finder (two-pass size + SHA-256 verification — **manual review only, never auto-deletes**)
  - Empty Folder Finder
  - Recently Deleted / Trash Manager
  - Checksum Verifier (SHA-256 / SHA-1 / MD5 with hash comparison)
  - Bookmarks Manager
- **Performance & Accessibility**
  - Tuned for 2GB RAM devices (low-RAM Coil cache sizing, bounded PDF bitmap LRU, bounded text/CSV previews, IO-dispatched scans, compact density mode).
  - Respects system `ANIMATOR_DURATION_SCALE` and in-app **Reduce Animations** toggle.

---

## Modular Architecture

```text
Lux-File-Manager/
├── app/                   # Application shell, Hilt DI root, Coil factory, NavHost, FileProvider
├── core/                  # Design system (LuxTheme), animations, pill nav, reusable UI, ExternalOpener
├── domain/                # Pure Kotlin/JVM models, repository interfaces, classifier, sort/validator use cases
├── data/                  # Room DB, DataStore, SAF/FileSystem, MediaStore, Archive codecs, OOXML/APK/SQLite parsers
└── feature/
    ├── home/              # Storage dashboard & quick access
    ├── browse/            # File explorer, batch ops, clipboard, properties, compression
    ├── categories/        # Category overview & detail explorer
    ├── recents/           # Date-grouped recents timeline
    ├── player/            # Media3 video player, background audio service, mini-player
    ├── pdfviewer/         # Native PDF, Image, and universal Document/APK/AAB/SQLite viewers
    ├── archive/           # Archive browser, extractor, and Zip-Slip protection
    ├── tools/             # Analyzer, Large/Duplicate/Empty finders, Trash, Checksum, Bookmarks
    └── settings/          # Theme, density, motion, storage permissions, privacy
```

---

## Requirements & Compatibility

- **Minimum SDK:** Android 8.0 (`API 26`)
- **Compile / Target SDK:** Android 15 (`API 35`)
- **JDK:** 17+ (configured with `jvmTarget = "17"`, builds cleanly on JDK 17 & 21)
- **Gradle:** 8.11.1 (wrapper committed)
- **AGP:** 8.9.2 | **Kotlin:** 2.1.20 | **KSP:** 2.1.20-2.0.0

---

## Build Locally

```bash
# Clone the repository
git clone https://github.com/bitumahdot/Lux-File-Manager.git
cd Lux-File-Manager

# Run unit tests
./gradlew testDebugUnitTest :domain:test

# Run Android Lint
./gradlew :app:lintDebug

# Build Debug APK
./gradlew :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

---

## Automated CI & Signed Release Builds

GitHub Actions workflow: [`.github/workflows/android-build.yml`](.github/workflows/android-build.yml)

Runs on every `push` / `pull_request` to `main` and manual `workflow_dispatch`:
1. Sets up JDK 17, Android SDK 35 (`build-tools;35.0.0`), and cached Gradle.
2. Runs `./gradlew clean`, unit tests, `:app:lintDebug`, and `:app:assembleDebug`.
3. Uploads **`Lux-File-Manager-Debug-APK`** and **`Lux-File-Manager-Reports`**.
4. Conditionally decodes and builds a **signed release APK** when all 4 GitHub Secrets are present (otherwise skips signing cleanly without failing):

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.keystore` file (`base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Key password |

Temporary keystores are always removed in an `if: always()` cleanup step and never committed to Git.

---

## Permissions & Privacy

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, `READ_MEDIA_VISUAL_USER_SELECTED` (API 33+/34+) / `READ_EXTERNAL_STORAGE` (≤ API 32): browse media via MediaStore (supports Android 14+ partial photo access).
- `MANAGE_EXTERNAL_STORAGE` (optional, user-initiated via Settings): full access to non-media directories. Storage Access Framework (`OpenDocumentTree`) works without it for SD cards & USB OTG.
- `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`: background audio & notification controls.
- `REQUEST_INSTALL_PACKAGES`: triggered solely when the user taps **Install APK** inside the APK inspector.
- **No `INTERNET` permission** — zero telemetry, zero uploads, zero ads.

---

## License

MIT License — see [`LICENSE`](LICENSE).
