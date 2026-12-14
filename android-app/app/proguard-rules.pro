# ==============================================================================
# QPulse Music — R8 / ProGuard Rules
# Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
# ==============================================================================

# Preserve JNI Rust Core bridge class and all native method signatures
-keep class com.qhiran.qpulse.core.RustCoreBridge {
    native <methods>;
}

# Preserve Kotlinx Serialization DTOs exchanged with Rust Core JSON responses
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.qhiran.qpulse.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.qhiran.qpulse.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.qhiran.qpulse.model.**$$serializer { *; }
-keep class com.qhiran.qpulse.model.** { *; }
