plugins {
    alias(libs.plugins.solstice.android.feature)
}

android {
    namespace = "app.solstice.jellyfin.feature.discover"
}

dependencies {
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
}
