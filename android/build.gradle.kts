import io.github.kakilangit.hausmeister.android.buildlogic.AppVersion
import io.github.kakilangit.hausmeister.android.buildlogic.appVersion

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.detekt)
    alias(libs.plugins.roborazzi)
    id("hausmeister.app-version")
}

val release: AppVersion.Read =
    when (val read = appVersion(providers.fileContents(layout.projectDirectory.file("version.txt")).asText.orNull)) {
        is AppVersion.Read -> read
        is AppVersion.Refused -> throw GradleException("android/version.txt: ${read.reason}")
    }

// The release key, from the environment only. `make apk` refuses a key named in part; here anything short
// of all four leaves the release unsigned, never signed with the debug key.
val signingValues: List<String> =
    listOf("KEYSTORE", "KEY_ALIAS", "STORE_PASSWORD", "KEY_PASSWORD").mapNotNull { name ->
        providers.environmentVariable("HAUSMEISTER_ANDROID_$name").orNull?.takeIf { it.isNotEmpty() }
    }

android {
    namespace = "io.github.kakilangit.hausmeister.android"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }

    defaultConfig {
        applicationId = "io.github.kakilangit.hausmeister.android"
        minSdk = 37
        targetSdk = 37
        // AGP refuses 0, which 0.0.0 gives before the first release: the code is then left unset.
        if (release.code > 0) versionCode = release.code
        versionName = release.name
    }

    val releaseKey =
        if (signingValues.size == 4) {
            val (keystore, alias, store, key) = signingValues
            signingConfigs.create("release") {
                // A relative path starts at the repository, where `make` runs.
                storeFile = rootProject.file(keystore)
                keyAlias = alias
                storePassword = store
                keyPassword = key
            }
        } else {
            null
        }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = releaseKey
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // Robolectric reads the merged resources and manifest.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = true
    }
}

kotlin {
    explicitApi()
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

// The screenshot tests write here. As an output, deleting a picture makes the tests run again.
tasks.withType<Test>().matching { it.name == "testDebugUnitTest" }.configureEach {
    outputs.dir(layout.buildDirectory.dir("screenshots")).withPropertyName("screenshots")
}

// detekt 1.23 makes no variant tasks under AGP's built-in Kotlin, so the plain task reads the sources,
// without type resolution.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"), rootProject.file("config/detekt/android.yml"))
    source.setFrom("src", "build-logic/src")
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.adaptive.navigation3)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.markdown.renderer.m3)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.espresso.core)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}
