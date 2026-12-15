# Keep entry points declared in AndroidManifest.xml and ViewModels created via reflection
-keep class com.hushtone.app.HushToneApplication { *; }
-keep class com.hushtone.app.MainActivity { *; }
-keep class com.hushtone.app.audio.NoisePlaybackService { *; }
-keep class com.hushtone.app.audio.NoisePlaybackReceiver { *; }
-keep class com.hushtone.app.BuildConfig { *; }

-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
    <init>(android.app.Application, ...);
}

# Keep app models and enums used by DataStore, Compose state, and updater
-keep class com.hushtone.app.model.** { *; }
-keep class com.hushtone.app.update.** { *; }

# Keep SplashScreen theme/impl reflection hooks on older Android versions
-keep class androidx.core.splashscreen.** { *; }

# Keep DataStore & Protobuf Lite internals
-keep class androidx.datastore.** { *; }
-keep class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }

# Keep Kotlin coroutines ServiceLoader & metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.debug.**

# Keep OkHttp / Okio / Moshi cleanly without breaking release shrinking
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn kotlin.reflect.**
# Suppress warnings for optional newer Android graphics APIs
-dontwarn android.graphics.RuntimeShader
-dontwarn android.graphics.RenderEffect

-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,SourceFile,LineNumberTable
