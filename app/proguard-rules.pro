# ProGuard / R8 keep rules for TailGunner.
#
# Personal sideload builds keep isMinifyEnabled = false so Shizuku's reflective binding to
# PrivilegedService and hidden Android API calls work without surprises. Enable R8 only after
# running a full on-device pass against these rules (see docs/PLAY_STORE.md).

# Shizuku binds PrivilegedService by class name in a separate shell-UID process.
-keep class com.tailgunner450.app.PrivilegedService { *; }
-keep class com.tailgunner450.app.PrivilegedService$* { *; }

# Keep AIDL interfaces and stubs referenced across process boundaries.
-keep interface com.tailgunner450.app.IDashPrivileged { *; }
-keep class com.tailgunner450.app.IDashPrivileged$* { *; }
-keep interface com.tailgunner450.app.IMapsLayersAutomation { *; }
-keep class com.tailgunner450.app.IMapsLayersAutomation$* { *; }

# Shizuku provider & API reflection
-keep class rikka.shizuku.** { *; }
-keep interface rikka.shizuku.** { *; }
-dontwarn moe.shizuku.**

# Android framework components declared in AndroidManifest.xml
-keep class com.tailgunner450.app.TailGunnerApp { *; }
-keep class com.tailgunner450.app.MainActivity { *; }
-keep class com.tailgunner450.app.RideService { *; }
-keep class com.tailgunner450.app.DashNotificationListener { *; }
-keep class com.tailgunner450.app.MapsLayersAccessibilityService { *; }

# Keep enum names serialized in SharedPreferences (DashMode, StreamMode, Theme ids)
-keepclassmembers enum com.tailgunner450.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve line numbers for crash triage without exposing local debug tokens.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
