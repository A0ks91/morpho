plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Shared by XML and Compose: parser, binding, state, resources, theme, view model. No View classes, no Compose.
android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
    namespace = "com.morpho.module.core"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable += listOf("WrongThread", "ThreadConstraint")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            freeCompilerArgs.addAll("-jvm-default=no-compatibility", "-Xexplicit-api=strict", "-opt-in=com.morpho.annot.MorphoInternalApi")
        }
    }
}

dependencies {
    // The annotations live in their own dependency-free module so a third-party view library can
    // depend on it alone; core re-exports it, so existing consumers see no change.
    api(project(":morpho-annotations"))
    api(libs.androidx.core.ktx)
    api(libs.androidx.lifecycle.runtime.ktx)
    api(libs.androidx.lifecycle.viewmodel.ktx)
    api(libs.kotlinx.coroutines.android)
    api(libs.kotlinx.coroutines.core)
}

// Static analysis, run on demand: `gradle :morpho-<module>:detekt :morpho-<module>:ktlintCheck`. Existing findings live in
// the baselines; new code is held to the rules.
detekt {
    buildUponDefaultConfig = true
    baseline = file("detekt-baseline.xml")
    parallel = false
}
ktlint {
    android.set(true)
    baseline.set(file("ktlint-baseline.xml"))
    ignoreFailures.set(false)
}

// Command line tool for build machines: `gradle :morpho-core:cliJar` writes build/libs/morpho-cli.jar.
// Run it with `java -jar morpho-cli.jar <command>`. It holds the compiled library classes plus the Kotlin
// runtime; the CLI code paths use no Android classes.
val cliJar = tasks.register<Jar>("cliJar") {
    group = "build"
    description = "Builds the runnable morpho command line jar."
    archiveFileName.set("morpho-cli.jar")
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
    dependsOn("compileReleaseKotlin")
    from(layout.buildDirectory.dir("intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes"))
    from({
        configurations.getByName("releaseRuntimeClasspath").files
            .filter { it.name.startsWith("kotlin-stdlib") && it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/versions/**", "module-info.class")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest { attributes["Main-Class"] = "com.morpho.tooling.MorphoCli" }
}
