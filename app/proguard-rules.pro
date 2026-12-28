# Pertahankan NativeBridge — dipanggil dari native code
-keep class com.kspdroid.native.NativeBridge { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.kspdroid.model.** { *; }
-keep class com.kspdroid.store.** { *; }

-dontwarn java.lang.invoke.**
