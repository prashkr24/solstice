plugins {
    alias(libs.plugins.solstice.android.feature)
}

android {
    namespace = "app.solstice.jellyfin.feature.settings"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
}
