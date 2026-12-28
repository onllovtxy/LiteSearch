# Keep org.json classes and standard Android runtime classes untouched
-dontwarn org.json.**

# Keep methods exposed to WebView JavaScript (blob downloads)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
