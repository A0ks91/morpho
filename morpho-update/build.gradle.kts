plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Hot updates: MorphoUpdate, MorphoModules, ModuleManager, module signing. Optional, apps add it only when they want it.
android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
    namespace = "com.morpho.module.update"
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
    api(project(":morpho-xml"))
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
