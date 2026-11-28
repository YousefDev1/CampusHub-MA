# SGU Android (Beta) ProGuard / R8 Rules

# Keep Kotlinx Serialization generated serializers & DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sgu.app.network.**$$serializer { *; }
-keepclassmembers class com.sgu.app.network.** {
    *** Companion;
}
-keepclasseswithmembers class com.sgu.app.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep AndroidX Security Crypto / Tink
-dontwarn com.google.crypto.tink.**

# Keep domain models & Firebase Messaging service
-keep class com.sgu.app.model.** { *; }
-keep class com.sgu.app.network.** { *; }
-keep class com.sgu.app.notifications.SguFirebaseMessagingService { *; }
