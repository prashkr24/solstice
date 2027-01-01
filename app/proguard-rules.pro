# Solstice ProGuard / R8 Rules (R8 full mode)
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# Kotlinx Serialization (Navigation Compose type-safe routes, DataStore, Jellyfin/Seerr DTOs)
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.solstice.jellyfin.**$$serializer { *; }
-keepclassmembers class app.solstice.jellyfin.** {
    *** Companion;
}
-keepclasseswithmembers class app.solstice.jellyfin.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class app.solstice.jellyfin.** { *; }
-dontwarn kotlinx.serialization.**

# Jellyfin Kotlin SDK
-keep class org.jellyfin.sdk.model.** { *; }
-keep class org.jellyfin.sdk.api.** { *; }
-dontwarn org.jellyfin.sdk.**

# Media3 & native/JNI subtitle and HDR helper extensions
-keep class io.github.peerless2012.ass.** { *; }
-keep class com.suyashbelekar.exoplayerhdrutils.** { *; }
-dontwarn androidx.media3.**
-dontwarn io.github.peerless2012.ass.**
-dontwarn com.suyashbelekar.exoplayerhdrutils.**

# Room & Hilt / WorkManager
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}

# OkHttp / Okio / SLF4J optional platform hooks
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
