# Keep Flutter embedding & platform classes
-keep class io.flutter.app.** { *; }
-keep class io.flutter.plugin.** { *; }
-keep class io.flutter.util.** { *; }
-keep class io.flutter.view.** { *; }
-keep class io.flutter.** { *; }
-keep class io.flutter.plugins.** { *; }

# Keep Shizuku API & UserService AIDL binders
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class com.luxfilemanager.app.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Keep Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Apache Commons Compress, XZ & Junrar
-dontwarn org.apache.commons.compress.**
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.tukaani.xz.**
-keep class org.tukaani.xz.** { *; }
-dontwarn com.github.junrar.**
-keep class com.github.junrar.** { *; }
-dontwarn org.slf4j.**

# Flutter optional Play Store deferred components (not used)
-dontwarn com.google.android.play.core.splitcompat.**
-dontwarn com.google.android.play.core.splitinstall.**
-dontwarn com.google.android.play.core.tasks.**

