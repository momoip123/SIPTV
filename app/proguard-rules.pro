# Media3 / ExoPlayer
-dontwarn org.checkerframework.**
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Kotlin metadata
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions

# cling 只在源码里引用 CDI/JSR-330 注解，Android 上没有这些类，缺类不影响投屏
-dontwarn javax.enterprise.context.ApplicationScoped
-dontwarn javax.enterprise.inject.Alternative
-dontwarn javax.inject.Inject

# 不混淆：设置里有大量枚举名/语言码按字符串落盘（DecoderMode.name、ProxyType.name 等），
# 混淆后旧数据会解析失败；只压缩代码体积，不做重命名，换来升级不丢配置。
-dontobfuscate

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
