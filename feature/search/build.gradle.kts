plugins {
    alias(libs.plugins.solstice.android.feature)
}

android {
    namespace = "app.solstice.jellyfin.feature.search"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
}
