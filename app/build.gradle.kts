plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.tombad8900.mediaflow"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tombad8900.mediaflow"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "0.2.0+${gitCommitSha()}"
    }

    signingConfigs {
        // One fixed debug key, committed on purpose. CI runners generate a fresh
        // debug keystore on every run, so two builds of the same app carried two
        // different certificates and Android refused to install the new one over
        // the old ("package conflicts with existing package"). This key is debug
        // only: it signs debug builds, it is not a release key, and it holds no
        // secret worth protecting.
        create("committedDebug") {
            storeFile = rootProject.file("keystore/mediaflow-debug.jks")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("committedDebug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.8.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.github.mlm-games:adblock:0.1.3")
    implementation("org.jsoup:jsoup:1.18.3")
    ksp("androidx.room:room-compiler:2.8.5")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
}

fun gitCommitSha(): String = runCatching {
    val process = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    process.inputStream.bufferedReader().readText().trim().ifBlank { "unknown" }
}.getOrDefault("unknown")
