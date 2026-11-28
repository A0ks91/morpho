plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("com.morpho")
}

ksp {
    arg("morpho.assetsDir", file("src/main/assets/layouts").absolutePath)
    arg("morpho.attrSource", rootProject.file("morpho-core/src/main/java/com/morpho/core/render/MorphoAttributes.kt").absolutePath)
    arg("morpho.resourcesClass", "com.morpho.sample.MorphoResources")
}

morpho {
    rPackageName = "com.morpho.sample"
}

android {
    namespace = "com.morpho.sample"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.morpho.sample"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            // Demo app: R8 is verified on the library (:app:assembleRelease).
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.tracing:tracing:2.0.1") // offline cache pin, same as :app
    implementation(project(":app"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.material)
    ksp(project(":ksp-processor"))
    ksp(project(":ksp-roundtwo-fixture"))

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
