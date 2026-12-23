# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.resona.**$$serializer { *; }
-keepclassmembers class com.resona.** {
    *** Companion;
}
-keepclasseswithmembers class com.resona.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve enums (e.g. ThemePreference.valueOf, SoundSourceType) & data/DSP models under R8
-keepclassmembers enum com.resona.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.resona.dsp.model.** { *; }
-keep class com.resona.data.model.** { *; }
-keep class com.resona.data.codec.** { *; }
-keep class com.resona.data.local.** { *; }

# Glance AppWidget & Quick Settings Tile
-keep class com.resona.app.system.** { *; }
