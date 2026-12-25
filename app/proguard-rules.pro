# Kotlinx Serialization (required under R8 fullMode!)
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.cinefin.tv.data.model.** { *; }
-keep,includedescriptorclasses class com.cinefin.tv.data.model.**$$serializer { *; }
-keepclassmembers class com.cinefin.tv.data.model.** { *** Companion; }
-keepclasseswithmembers class com.cinefin.tv.data.model.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.cinefin.tv.data.api.JellyfinApi { *; }

# Retrofit & OkHttp
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Media3 / ExoPlayer
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.ui.** { *; }
-dontwarn androidx.media3.**

# ZXing QR
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# WebView JS bridge safety
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Remove verbose debug/info logs in release for speed
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
