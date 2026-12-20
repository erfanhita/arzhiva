import com.android.build.api.variant.FilterConfiguration
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.arzhiva"
    compileSdk {
        version = release(37)
    }

    val localProps = Properties().apply {
        val propsFile = rootProject.file("local.properties")
        if (propsFile.isFile) {
            propsFile.inputStream().use { load(it) }
        }
    }
    val envFile = rootProject.file(".env")
    val dotEnvValues = if (envFile.isFile) {
        envFile.readLines().mapNotNull { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@mapNotNull null
            val idx = line.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            line.substring(0, idx).trim() to line.substring(idx + 1).trim().trim('"', '\'')
        }.toMap()
    } else {
        emptyMap()
    }
    fun secretProp(key: String): String =
        providers.gradleProperty(key).orNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: localProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
            ?: dotEnvValues[key]?.trim()?.takeIf { it.isNotEmpty() }
            ?: System.getenv(key)?.trim()?.takeIf { it.isNotEmpty() }
            ?: ""
    fun buildConfigString(value: String): String =
        "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

    val baseVersionCode = libs.versions.appVersionCode.get().toInt() * 1000

    defaultConfig {
        applicationId = "com.arzhiva.app"
        minSdk = 26
        targetSdk = 37
        versionCode = baseVersionCode
        versionName = libs.versions.appVersion.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "store"
    productFlavors {
        create("direct") {
            dimension = "store"
            buildConfigField("String", "STORE_CHANNEL", "\"direct\"")
            buildConfigField("String", "DEFAULT_LANGUAGE_CODE", "\"en\"")
            buildConfigField("boolean", "IS_IRAN_STORE", "false")
            buildConfigField("String", "IAB_PUBLIC_KEY", "\"\"")
            buildConfigField("String", "GOOGLE_DRIVE_CLIENT_ID", buildConfigString(secretProp("GOOGLE_DRIVE_ANDROID_CLIENT_ID")))
        }
        create("myket") {
            dimension = "store"
            applicationIdSuffix = ".myket"
            versionNameSuffix = "-myket"
            val marketApplicationId = "ir.mservices.market"
            val marketBindAddress = "ir.mservices.market.InAppBillingService.BIND"
            manifestPlaceholders["marketApplicationId"] = marketApplicationId
            manifestPlaceholders["marketBindAddress"] = marketBindAddress
            manifestPlaceholders["marketPermission"] = "${marketApplicationId}.BILLING"
            buildConfigField("String", "STORE_CHANNEL", "\"myket\"")
            buildConfigField("String", "DEFAULT_LANGUAGE_CODE", "\"fa\"")
            buildConfigField("boolean", "IS_IRAN_STORE", "true")
            buildConfigField("String", "IAB_PUBLIC_KEY", buildConfigString(secretProp("MYKET_IAB_PUBLIC_KEY")))
            buildConfigField(
                "String",
                "GOOGLE_DRIVE_CLIENT_ID",
                buildConfigString(
                    secretProp("GOOGLE_DRIVE_MYKET_CLIENT_ID")
                        .ifBlank { secretProp("GOOGLE_DRIVE_ANDROID_CLIENT_ID") }
                )
            )
        }
        create("bazaar") {
            dimension = "store"
            applicationIdSuffix = ".bazaar"
            versionNameSuffix = "-bazaar"
            val marketApplicationId = "com.farsitel.bazaar"
            manifestPlaceholders["marketApplicationId"] = marketApplicationId
            manifestPlaceholders["marketPermission"] = "com.farsitel.bazaar.permission.PAY_THROUGH_BAZAAR"
            buildConfigField("String", "STORE_CHANNEL", "\"bazaar\"")
            buildConfigField("String", "DEFAULT_LANGUAGE_CODE", "\"fa\"")
            buildConfigField("boolean", "IS_IRAN_STORE", "true")
            buildConfigField("String", "IAB_PUBLIC_KEY", buildConfigString(secretProp("BAZAAR_IAB_PUBLIC_KEY")))
            buildConfigField(
                "String",
                "GOOGLE_DRIVE_CLIENT_ID",
                buildConfigString(
                    secretProp("GOOGLE_DRIVE_BAZAAR_CLIENT_ID")
                        .ifBlank { secretProp("GOOGLE_DRIVE_ANDROID_CLIENT_ID") }
                )
            )
        }
    }

    androidResources {
        localeFilters += listOf("en", "fa")
    }

    val splitAbis = providers.gradleProperty("splitAbis").orNull?.toBoolean() ?: true
    splits {
        abi {
            isEnable = splitAbis
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            isUniversalApk = splitAbis
        }
    }

    val releaseKeystorePath = secretProp("RELEASE_STORE_FILE").ifBlank { secretProp("KEYSTORE_FILE") }
    val releaseStorePassword = secretProp("RELEASE_STORE_PASSWORD").ifBlank { secretProp("KEYSTORE_PASSWORD") }
    val releaseKeyAlias = secretProp("RELEASE_KEY_ALIAS").ifBlank { secretProp("KEY_ALIAS") }
    val releaseKeyPassword = secretProp("RELEASE_KEY_PASSWORD").ifBlank { secretProp("KEY_PASSWORD") }
    val hasReleaseSigning = releaseKeystorePath.isNotEmpty() &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty() &&
        file(releaseKeystorePath).isFile
    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }
    buildTypes {
        debug {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            // Compress native libraries (.so) inside APKs for direct GitHub/website distribution.
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/DEPENDENCIES",
                "DebugProbesKt.bin",
                "org/bouncycastle/pqc/legacy/**",
                "org/fusesource/jansi/**"
            )
        }
    }
}

val abiVersionBase = libs.versions.appVersionCode.get().toInt() * 1000
val abiVersionOffsets = mapOf(
    "armeabi-v7a" to 1,
    "arm64-v8a" to 2,
    "x86" to 3,
    "x86_64" to 4
)

@Suppress("UnstableApiUsage")
androidComponents {
    onVariants { variant ->
        val flavorPrefix = variant.flavorName?.takeIf { it.isNotBlank() && it != "direct" }
            ?.let { "-$it" }
            .orEmpty()
        variant.outputs.forEach { output ->
            val abi = output.filters
                .find { it.filterType == FilterConfiguration.FilterType.ABI }
                ?.identifier
                ?: "universal"
            val versionCodeOffset = abiVersionOffsets[abi] ?: 0
            output.versionCode.set(abiVersionBase + versionCodeOffset)
            val extension = output.outputFileName.get().substringAfterLast('.')
            output.outputFileName.set(
                output.versionName.map { version ->
                    val effectiveFlavor = if (flavorPrefix.isNotEmpty() && !version.endsWith(flavorPrefix)) {
                        flavorPrefix
                    } else {
                        ""
                    }
                    "${rootProject.name}-$version$effectiveFlavor-$abi-${variant.buildType}.$extension"
                }
            )
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":ui"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.androidx.workmanager)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.paging.runtime)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasource)
    if (providers.gradleProperty("withFfmpegDecoder").isPresent) {
        implementation(libs.androidx.media3.decoder.ffmpeg)
    }

    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(libs.coil.video)
    implementation(libs.telephoto.zoomable.coil)

    implementation(libs.androidx.biometric)
    implementation(libs.androidx.documentfile)
    implementation(libs.simple.storage)
    implementation(libs.androidx.exifinterface)
    implementation(libs.tdlib)
    implementation(libs.youtubedl.android.library)
    "bazaarImplementation"(libs.cafebazaar.poolakey)
    "myketImplementation"(libs.myket.billing)

    testImplementation(libs.junit)
    testImplementation(libs.koin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.room.testing)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
