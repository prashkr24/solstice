plugins {
    alias(libs.plugins.solstice.android.library)
    alias(libs.plugins.solstice.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.solstice.jellyfin.core.data"
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.datastore)
    implementation(projects.core.database)
    implementation(projects.core.network)

    implementation(libs.androidx.paging.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
}
