plugins {
    alias(libs.plugins.solstice.android.library)
    alias(libs.plugins.solstice.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.solstice.jellyfin.core.datastore"
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
