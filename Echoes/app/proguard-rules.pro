# 保留 Media3 / OkHttp 相关反射入口
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keepclassmembers class okhttp3.** { *; }
