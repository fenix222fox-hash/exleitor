-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.work.WorkerParameters <init>(...);
}
-keep class org.jsoup.nodes.** { *; }
-dontwarn org.jsoup.nodes.**
