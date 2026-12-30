# Preserve core models if inspected or kept for reflection safety
-keep class vn.bpass48h.gplx.model.** { *; }
-dontwarn org.json.**

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
