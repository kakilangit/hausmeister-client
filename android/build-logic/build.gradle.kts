plugins {
    `kotlin-dsl`
}

kotlin {
    explicitApi()
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    // Assertions for the tests; the version is the one Gradle's own Kotlin has.
    testImplementation(kotlin("test"))
}

gradlePlugin {
    plugins {
        // Applying it is what puts `appVersion` on a build script's classpath.
        register("appVersion") {
            id = "hausmeister.app-version"
            implementationClass = "io.github.kakilangit.hausmeister.android.buildlogic.AppVersionPlugin"
        }
    }
}
