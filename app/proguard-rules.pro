# SGU Android (Beta) ProGuard / R8 Rules

# Keep Kotlinx Serialization generated serializers & @Serializable types
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclasseswithmembers class <1> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sgu.app.**$$serializer { *; }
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

# Keep Firebase Messaging service entry point
-keep class com.sgu.app.notifications.SguFirebaseMessagingService { *; }
