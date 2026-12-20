# Debug logging is a user-facing setting, so Log calls must survive R8.
# Never add -assumenosideeffects for android.util.Log here.
-keep class com.arzhiva.core.common.SafeLog { *; }
-keep class android.util.Log { *; }

# TDLib is reached through JNI, so its classes and native callbacks must stay.
-keep class org.drinkless.tdlib.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Room entities are constructed reflectively by generated code.
-keep class com.arzhiva.data.local.entity.** { *; }
-keep class com.arzhiva.data.local.dao.** { *; }

# kotlinx.serialization keeps generated serializers on the classes themselves.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.arzhiva.data.remote.telegram.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.arzhiva.data.remote.telegram.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.arzhiva.domain.storage.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.arzhiva.core.localsend.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# SMBJ / SSHJ / BouncyCastle crypto & reflection-based factories on Android
-keep class com.hierynomus.** { *; }
-keep class net.schmizz.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.security.auth.**
-dontwarn javax.security.sasl.**
-dontwarn javax.el.**
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**

# Apache Commons Compress optional codecs & Coil SVG
-dontwarn org.apache.commons.compress.compressors.brotli.**
-dontwarn org.apache.commons.compress.compressors.zstandard.**
-dontwarn org.apache.commons.compress.compressors.pack200.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
-keep class coil3.svg.** { *; }
-keep class coil3.network.** { *; }

# Myket In-App Billing Client
-keep class com.android.vending.billing.** { *; }
-keep class ir.myket.billingclient.** { *; }
-keep interface ir.myket.billingclient.** { *; }
-dontwarn ir.myket.billingclient.**

# Cafe Bazaar Poolakey
-keep class ir.cafebazaar.poolakey.** { *; }
-dontwarn ir.cafebazaar.poolakey.**
