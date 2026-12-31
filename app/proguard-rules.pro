# Safe R8 shrinking for under-100KB offline ARM64 APK
# Keep Kotlin intrinsics & control-flow throwing helpers intact so ART never hits VerifyError or null derefs.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

-keep class com.cg.ludo.MainActivity { *; }
