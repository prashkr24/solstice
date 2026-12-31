plugins {
    alias(libs.plugins.solstice.android.feature)
}

android {
    namespace = "app.solstice.jellyfin.feature.library"
}

dependencies {
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
}
