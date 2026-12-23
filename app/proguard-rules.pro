# JNI method names are referenced from native-lib.cpp by their exact JVM descriptors.
-keep class com.smk37.companion.audio.NativeAudioEngine { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# kotlinx.serialization generated serializers and persisted preset schema.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep @kotlinx.serialization.Serializable class com.smk37.companion.data.** { *; }
-keep class com.smk37.companion.data.**$$serializer { *; }
-keepclassmembers class ** {
    @kotlinx.serialization.SerialName <fields>;
}
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
