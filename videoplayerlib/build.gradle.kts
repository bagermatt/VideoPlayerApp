plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.example.videoplayerlib"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        minSdk = 31

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    api(libs.media3.exoplayer)
    api(libs.media3.ui.v141)
    api(libs.media3.common)
    api(libs.media3.exoplayer.dash)
    api(libs.media3.exoplayer.hls)
}