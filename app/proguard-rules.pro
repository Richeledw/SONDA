# ProGuard / R8 rules for ytm-android (SONDA)
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class com.ytmrs.android.model.** { *; }
-keep class com.ytmrs.android.downloads.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
