plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.roborazzi) apply false
}

// ktlint runs as its own command line program, so no third-party Gradle plugin is needed.
val ktlint =
    configurations.create("ktlint") {
        isCanBeConsumed = false
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE, objects.named(TargetJvmEnvironment.STANDARD_JVM))
        }
    }

dependencies {
    ktlint(libs.ktlint.cli)
}

val kotlinSources =
    listOf(
        "*.kts",
        "core/*.kts",
        "core/src/**/*.kt",
        "android/*.kts",
        "android/src/**/*.kt",
        "android/build-logic/*.kts",
        "android/build-logic/src/**/*.kt",
    )

tasks.register<JavaExec>("ktlintCheck") {
    group = "verification"
    description = "Check Kotlin style."
    classpath = ktlint
    mainClass.set("io.github.ktlint.core.Main")
    args(kotlinSources)
}

tasks.register<JavaExec>("ktlintFormat") {
    group = "formatting"
    description = "Fix Kotlin style."
    classpath = ktlint
    mainClass.set("io.github.ktlint.core.Main")
    jvmArgs("--add-opens", "java.base/java.lang=ALL-UNNAMED")
    args(listOf("--format") + kotlinSources)
}
