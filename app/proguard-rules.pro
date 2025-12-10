# QoE ABR Evaluator ProGuard Rules

# Keep ABR algorithm classes
-keep class com.qoeplayer.abr.** { *; }

# Keep model classes for Gson serialization
-keep class com.qoeplayer.models.** { *; }

# Keep ExoPlayer classes
-keep class androidx.media3.** { *; }

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
