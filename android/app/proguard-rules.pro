# ProGuard / R8 rules for ytm-android (SONDA)
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class com.ytmrs.android.model.** { *; }
-keep class com.ytmrs.android.downloads.** { *; }
-keep class com.ytmrs.android.update.** { *; }
-keep class com.ytmrs.android.cast.SondaCastOptionsProvider { *; }
-keep class androidx.media3.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
