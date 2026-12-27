plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from CI secrets; without them the debug key is used.
val signingStore = System.getenv("SIGNING_STORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

// Robolectric's own downloader is refused on CI runners, so Gradle fetches its Android image and the tests run offline.
// The versions must match the Robolectric release. 14 runs the tests (sdk in robolectric.properties); 15 is compileSdk,
// which it reads the app's resources with. Each is resolved on its own: together, Gradle would keep only the newest.
val robolectricImages = listOf("14-robolectric-10818077-i7", "15-robolectric-12650502-i7").map {
    configurations.detachedConfiguration(dependencies.create("org.robolectric:android-all-instrumented:$it")).apply { isTransitive = false }
}
val robolectricDir = layout.buildDirectory.dir("robolectric")
val copyRobolectricImages by tasks.registering(Sync::class) {
    from(robolectricImages)
    into(robolectricDir)
}

android {
    namespace = "com.lj.pinkcalendar"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lj.pinkcalendar"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        if (signingStore != null) {
            create("release") {
                storeFile = signingStore
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "pinkcalendar"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    lint {
        checkReleaseBuilds = false
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Test classes run side by side; screenshots go to build/screens.
        unitTests.all {
            it.maxParallelForks = 3
            it.maxHeapSize = "768m"
            it.dependsOn(copyRobolectricImages)
            it.systemProperty("robolectric.offline", "true")
            // Full causes in the log, which is all there is to read on CI.
            it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; events("failed") }
            it.systemProperty("robolectric.dependency.dir", robolectricDir.get().asFile.absolutePath)
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")

    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
