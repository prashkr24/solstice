plugins {
    alias(libs.plugins.solstice.android.feature)
}

android {
    namespace = "app.solstice.jellyfin.feature.player"
}

dependencies {
    implementation(projects.core.player)
}
