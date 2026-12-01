plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// The View side: inflater, view pool, registry, framework-view adapters. Depends only on core.
android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
    namespace = "com.morpho.module.xml"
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
    api(project(":morpho-core"))
    api(libs.androidx.recyclerview)
    api(libs.androidx.activity)
    api(libs.androidx.fragment)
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
