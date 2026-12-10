plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "app.cobre.tv"
    compileSdk = 34
    defaultConfig {
        applicationId = "app.cobre.tv"   // provisório: troque pelo ID definitivo
        minSdk = 23
        targetSdk = 34
        versionCode = 57
        versionName = "0.48.0-rc.1"
        val changelog = rootProject.file("CHANGELOG.md").readLines()
        require(changelog.first().startsWith("## $versionName ")) { "Notas da versão da TV ausentes." }
        val notes = changelog.drop(1).takeWhile { !it.startsWith("## ") }.joinToString("\n").trim()
        buildConfigField("String", "RELEASE_NOTES", groovy.json.JsonOutput.toJson(notes))
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}

