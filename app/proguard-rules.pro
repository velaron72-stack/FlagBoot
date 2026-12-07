-keep class dev.flagboot.PrivilegedService { *; }
-keep class dev.flagboot.IPrivileged { *; }
-keep class dev.flagboot.IPrivileged$Stub { *; }
-keep class dev.flagboot.IPrivileged$Stub$Proxy { *; }
-keep class dev.flagboot.system.UpdateJobService { *; }
-keep class dev.flagboot.system.InstallReceiver { *; }
-keepclassmembers class * extends android.app.Activity { public void *(android.view.View); }
-dontwarn rikka.**
-dontwarn java.lang.invoke.StringConcatFactory
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(java.lang.Object);
    public static void checkNotNull(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
}
-repackageclasses ''
-allowaccessmodification
-mergeinterfacesaggressively
-overloadaggressively
-optimizationpasses 7
