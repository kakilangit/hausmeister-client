import io.gitlab.arturbosch.detekt.Detekt
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
}

kotlin {
    explicitApi()
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
    jvmToolchain(21)
    jvm()

    // Not a target that ships. `make lint` adds it to compile commonMain without a JDK behind it,
    // so anything from java.* or android.* is a compile error, imported or not (java.lang too).
    if (providers.gradleProperty("portability").isPresent) {
        @OptIn(ExperimentalWasmDsl::class)
        wasmJs { nodejs() }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
            implementation(libs.okio)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

// For a multiplatform module detekt 1.23 gives these tasks no commonMain or commonTest sources, so
// they would pass without reading them.
mapOf("detektJvmMain" to "Main", "detektJvmTest" to "Test").forEach { (task, half) ->
    tasks.withType<Detekt>().matching { it.name == task }.configureEach {
        setSource(files("src/common$half/kotlin", "src/jvm$half/kotlin"))
    }
}

tasks.named<Test>("jvmTest") {
    val schema = rootProject.file("contract/openapi.json")
    inputs.file(schema).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("contract.schema", schema.path)
    val vectors = rootProject.file("contract/vectors.json")
    inputs.file(vectors).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("contract.vectors", vectors.path)
}
