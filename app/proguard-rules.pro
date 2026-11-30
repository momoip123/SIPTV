# Media3 / ExoPlayer
-dontwarn org.checkerframework.**
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Kotlin metadata
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
