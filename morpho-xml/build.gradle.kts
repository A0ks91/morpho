plugins {
    alias(libs.plugins.android.library)
}

// The View side: inflater, view pool, registry, framework-view adapters. Depends only on core.
android {
    namespace = "com.morpho.module.xml"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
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
