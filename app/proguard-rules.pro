# Keep Kotlinx Serialization models & enums across all app packages
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.meutreino.**$$serializer { *; }
-keepclassmembers class com.meutreino.** {
    *** Companion;
}
-keepclasseswithmembers class com.meutreino.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum com.meutreino.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
