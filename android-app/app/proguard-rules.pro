# =========================================================
# ProGuard / R8 Rules for AutoCar OS
# =========================================================

# Keep Native JNI Bridge
-keep class com.autocar.os.core.security.NativeBridge {
    *;
}
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.autocar.os.domain.model.**$$serializer { *; }
-keepclassmembers class com.autocar.os.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.autocar.os.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# SQLCipher
-keep class net.zetetic.** { *; }
-keep class net.sqlcipher.** { *; }
-dontwarn net.sqlcipher.**
-dontwarn net.zetetic.**

# MapLibre GL Native
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# UVCCamera (USB Dashcam library if added via AAR/Maven)
-keep class com.serenegiant.usb.** { *; }
-dontwarn com.serenegiant.usb.**

# OkHttp & Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# WebView JS Interface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Tink / AndroidX Security Crypto compile-time annotations
-dontwarn com.google.errorprone.annotations.**
