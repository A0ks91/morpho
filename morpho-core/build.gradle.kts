plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Shared by XML and Compose: parser, binding, state, resources, theme, view model. No View classes, no Compose.
android {
    namespace = "com.morpho.module.core"
    compileSdk = 36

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
