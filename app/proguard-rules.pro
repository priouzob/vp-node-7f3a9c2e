# VitalPulse R8 / ProGuard Rules

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Glance Widget ActionCallbacks
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# CameraX / ML Kit / LiteRT / Health Connect
-dontwarn com.google.mlkit.**
-dontwarn org.tensorflow.lite.**
-dontwarn com.google.ai.edge.litert.**
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn androidx.camera.**
-dontwarn androidx.health.connect.**

# kotlinx.serialization
-keepattributes RuntimeVisibleAnnotations
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.vitalpulse.app.** {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.vitalpulse.app.data.remote.model.** { *; }
-keep,includedescriptorclasses class com.vitalpulse.app.domain.model.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Security Crypto / Tink
-dontwarn com.google.crypto.tink.**
