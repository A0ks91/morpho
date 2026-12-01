plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Material Components views, on top of appcompat and extras.
android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
    namespace = "com.morpho.module.material"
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
        // RestrictedApi: the setters it flags are public methods called without reflection; FamilyAttrs skips a row whose method is missing (LinkageError).
        disable += listOf("WrongThread", "ThreadConstraint", "RestrictedApi")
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
    api(project(":morpho-appcompat"))
    api(project(":morpho-extras"))
    // -Pmorpho.materialVersion=X builds and tests against another Material version (drift check).
    api("com.google.android.material:material:${findProperty("morpho.materialVersion") ?: libs.versions.material.get()}")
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
