# WavePulse R8 / ProGuard rules (full mode)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Kotlinx Serialization runtime + generated serializers
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <1>$<2> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.wavepulse.wifi.model.**$$serializer { *; }
-keepclassmembers class app.wavepulse.wifi.model.** {
    *** Companion;
}
-keepclasseswithmembers class app.wavepulse.wifi.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum app.wavepulse.wifi.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Remove verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

