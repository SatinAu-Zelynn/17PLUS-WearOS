-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class cn.satinau.wear17plus.data.**$$serializer { *; }
-keepclassmembers class cn.satinau.wear17plus.data.** {
    *** Companion;
}

# Release 体积与运行效率极致优化（R8 Full Mode）
-allowaccessmodification
-repackageclasses ''
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
