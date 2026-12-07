# kotlinx.serialization: keep generated serializers for settings
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.wbcw.dynamicisland.**$$serializer { *; }
-keepclassmembers class com.wbcw.dynamicisland.** { *** Companion; }
-keepclasseswithmembers class com.wbcw.dynamicisland.** { kotlinx.serialization.KSerializer serializer(...); }
