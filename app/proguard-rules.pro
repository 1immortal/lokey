# Lokey Proguard rules for Android TV
-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Android TV Leanback
-keep class androidx.leanback.** { *; }

# Security Crypto
-keep class androidx.security.crypto.** { *; }
