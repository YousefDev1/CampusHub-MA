# SGU Android (Beta) ProGuard / R8 Rules

# Keep Kotlinx Serialization generated serializers & @Serializable types
-keepattributes *Annotation*, InnerClasses, Signature, SourceFile, LineNumberTable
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
-keepclassmembers class com.sgu.app.core.network.** {
    *** Companion;
}
-keepclasseswithmembers class com.sgu.app.core.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.sgu.app.core.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.sgu.app.core.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.sgu.app.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.sgu.app.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okhttp3.internal.platform.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep AndroidX Security Crypto / Tink
-dontwarn com.google.crypto.tink.**

# Keep Application, Hilt, ViewModels & Firebase Messaging / Crashlytics entry points
-keep class com.sgu.app.SguApplication { *; }
-keep class com.sgu.app.core.notifications.SguFirebaseMessagingService { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class com.google.firebase.crashlytics.** { *; }
