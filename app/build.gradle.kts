import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.solstice.android.application)
    alias(libs.plugins.solstice.android.compose)
    alias(libs.plugins.solstice.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing is loaded from a gitignored signing.properties at the repo root OR from
// environment variables (SOLSTICE_STORE_FILE, SOLSTICE_STORE_PASSWORD, SOLSTICE_KEY_ALIAS,
// SOLSTICE_KEY_PASSWORD). When absent (e.g. local builds or CI without signing secrets),
// release APKs fall back to the debug keystore so every build is signed and installable.
val signingProps = Properties().apply {
    rootProject.file("signing.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(propKey: String, envKey: String): String? =
    providers.environmentVariable(envKey).orNull?.takeIf { it.isNotBlank() }
        ?: signingProps.getProperty(propKey)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "SOLSTICE_STORE_FILE")?.let { path ->
    File(path).takeIf { it.isAbsolute } ?: rootProject.file(path)
}
val releaseStorePassword = signingValue("storePassword", "SOLSTICE_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "SOLSTICE_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "SOLSTICE_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile?.exists() == true &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

android {
    namespace = "app.solstice.jellyfin"

    defaultConfig {
        applicationId = "app.solstice.jellyfin"
        versionCode = 1
        versionName = "0.1.0-alpha01"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions += "device"
    productFlavors {
        create("tv") {
            dimension = "device"
            versionNameSuffix = "-tv"
            buildConfigField("boolean", "IS_TV_FLAVOR", "true")
        }
        create("phone") {
            dimension = "device"
            versionNameSuffix = "-phone"
            buildConfigField("boolean", "IS_TV_FLAVOR", "false")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            pickFirsts += "lib/*/libc++_shared.so"
        }
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.designsystem)
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.network)
    implementation(projects.core.data)
    implementation(projects.core.player)

    implementation(projects.feature.auth)
    implementation(projects.feature.home)
    implementation(projects.feature.library)
    implementation(projects.feature.details)
    implementation(projects.feature.player)
    implementation(projects.feature.livetv)
    implementation(projects.feature.search)
    implementation(projects.feature.discover)
    implementation(projects.feature.settings)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.window)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.tvprovider)
    implementation(libs.androidx.palette.ktx)

    implementation(libs.coil.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.network.cachecontrol)
    implementation(libs.coil.gif)
    implementation(libs.coil.svg)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)
    implementation(libs.slf4j2.timber)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
