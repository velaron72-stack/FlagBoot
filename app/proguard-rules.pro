-keep class dev.flagboot.PrivilegedService { *; }
-keep class dev.flagboot.IPrivileged { *; }
-keep class dev.flagboot.IPrivileged$Stub { *; }
-keep class dev.flagboot.IPrivileged$Stub$Proxy { *; }
-keep class dev.flagboot.system.UpdateJobService { *; }
-keep class dev.flagboot.system.InstallReceiver { *; }
-keepclassmembers class * extends android.app.Activity { public void *(android.view.View); }
-dontwarn rikka.**
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
}
-repackageclasses ''
-allowaccessmodification
-optimizationpasses 5
