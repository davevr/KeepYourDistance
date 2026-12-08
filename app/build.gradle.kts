import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from outside the repo: keystore.properties (local, gitignored)
// or KYD_* environment variables (CI). Without either, release builds are left unsigned.
val signingProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(prop: String, env: String): String? =
    signingProps.getProperty(prop)?.takeIf { it.isNotBlank() } ?: System.getenv(env)?.takeIf { it.isNotBlank() }
val storePath = signingValue("storeFile", "KYD_KEYSTORE_FILE")

android {
    namespace = "com.keepyourdistance.game"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vronaystudios.keepyourdistance"
        minSdk = 26
        targetSdk = 36
        // Play needs a higher versionCode on every upload; CI can pass -PversionCode=N.
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0"
    }

    signingConfigs {
        if (storePath != null) {
            create("upload") {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "KYD_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KYD_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KYD_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        debug {
            // Lets a debug build sit next to the installed release app instead of colliding with its key.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            if (storePath != null) signingConfig = signingConfigs.getByName("upload")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "3g"
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("roborazzi.test.record", "true")
                // Optional Maven mirror for Robolectric's Android runtime jars (useful behind rate limits).
                System.getenv("KYD_MAVEN_MIRROR")?.let { m -> it.systemProperty("robolectric.dependency.repo.url", m) }
            }
        }
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(project(":engine"))
    implementation(platform("androidx.compose:compose-bom:2025.05.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
    testImplementation(platform("androidx.compose:compose-bom:2025.05.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
