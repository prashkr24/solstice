plugins {
    alias(libs.plugins.solstice.android.library)
    alias(libs.plugins.solstice.android.hilt)
}

android {
    namespace = "app.solstice.jellyfin.core.player"
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.data)
    implementation(projects.core.network)

    api(libs.androidx.media3.exoplayer)
    api(libs.androidx.media3.exoplayer.hls)
    api(libs.androidx.media3.exoplayer.dash)
    api(libs.androidx.media3.exoplayer.rtsp)
    api(libs.androidx.media3.session)
    api(libs.androidx.media3.ui)
    api(libs.androidx.media3.ui.compose)
    api(libs.androidx.media3.common)
    api(libs.androidx.media3.datasource.okhttp)
    api(libs.androidx.media3.decoder)
    api(libs.androidx.media3.effect)

    implementation(libs.ass.media)
    implementation(libs.exoplayer.hdr.utils)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
}
