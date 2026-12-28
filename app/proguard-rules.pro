# Keep Hilt generated classes
-dontwarn dagger.hilt.**
-keep class dagger.hilt.** { *; }

# Keep Room entities/databases
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep Apache Commons Compress & XZ reflection classes
-dontwarn org.apache.commons.compress.**
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.tukaani.xz.**
-keep class org.tukaani.xz.** { *; }

# Keep Junrar archive decoder
-dontwarn com.github.junrar.**
-keep class com.github.junrar.** { *; }
-dontwarn org.slf4j.**

# Keep Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Kotlin Coroutines metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlin.Metadata

# Keep Parcelables
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# Remove debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
