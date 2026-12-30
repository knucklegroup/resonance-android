plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "app.resonance"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.resonance"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "1.2.0"
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    // Release signing activates only when the keystore env is present
    // (CI decodes ANDROID_KEYSTORE_BASE64 to that path). Local builds
    // without it stay unsigned, exactly as before.
    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val keystoreFile = System.getenv("ANDROID_KEYSTORE_FILE")
            if (!keystoreFile.isNullOrBlank()) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
        }
        release {
            // Unsigned unless CI provides the keystore; keeps local
            // `assembleRelease` output byte-identical to before.
            if (!System.getenv("ANDROID_KEYSTORE_FILE").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    defaultConfig {
        val apiBase = (project.findProperty("resonanceApiBase") as String?)
            ?: "https://resonance.env.pm"
        buildConfigField("String", "API_BASE_URL", "\"$apiBase\"")

        // Public Discord application used for the optional rich-presence integration.
        // Override with -PresonanceDiscordAppId=<id> for a fork or a private build.
        val discordAppId = (project.findProperty("resonanceDiscordAppId") as String?)
            ?.trim()
            ?.takeIf { it.matches(Regex("\\d{15,21}")) }
            ?: "1578792091247579369"
        buildConfigField("String", "DISCORD_APP_ID", "\"$discordAppId\"")
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("dev.chrisbanes.haze:haze:1.6.10")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.security:security-crypto:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
