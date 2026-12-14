# Debug logging is a user-facing setting, so Log calls must survive R8.
# Never add -assumenosideeffects for android.util.Log here.
-keep class com.drdisagree.teledrive.core.common.SafeLog { *; }
-keep class android.util.Log { *; }

# TDLib is reached through JNI, so its classes and native callbacks must stay.
-keep class org.drinkless.tdlib.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Room entities are constructed reflectively by generated code.
-keep class com.drdisagree.teledrive.data.local.entity.** { *; }
-keep class com.drdisagree.teledrive.data.local.dao.** { *; }

# kotlinx.serialization keeps generated serializers on the classes themselves.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.drdisagree.teledrive.data.remote.telegram.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.drdisagree.teledrive.data.remote.telegram.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.drdisagree.teledrive.domain.storage.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.drdisagree.teledrive.core.localsend.** {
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
