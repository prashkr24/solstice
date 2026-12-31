plugins {
    alias(libs.plugins.solstice.android.library)
    alias(libs.plugins.solstice.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.solstice.jellyfin.core.network"

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.datastore)

    api(libs.jellyfin.core)
    api(libs.jellyfin.api)
    api(libs.jellyfin.api.okhttp)
    api(libs.jellyfin.model)

    api(platform(libs.okhttp.bom))
    api(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)
    implementation(libs.slf4j2.timber)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
}
