-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.work.WorkerParameters <init>(...);
}
-keep class org.jsoup.nodes.** { *; }
-dontwarn org.jsoup.nodes.**

# Anotações de compile-time usadas pelo Tink (security-crypto); não existem no runtime Android.
-dontwarn com.google.errorprone.annotations.**

# Serialização kotlinx das rotas tipadas e dos modelos de domínio.
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <members>;
}
-keepclassmembers class **$$serializer {
    *;
}
