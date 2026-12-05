plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("io.github.A0ks91.morpho")
}

ksp {
    arg("morpho.assetsDir", file("src/main/assets/layouts").absolutePath)
    arg("morpho.attrSource", rootProject.file("morpho-core/src/main/java/com/morpho/core/render/MorphoAttributes.kt").absolutePath)
    arg("morpho.resourcesClass", "com.morpho.sample.MorphoResources")
    arg("morpho.attrIdsFile", rootProject.file("examples/morpho-attr-ids.txt").absolutePath)
    arg("morpho.viewTypeIdsFile", rootProject.file("examples/morpho-view-type-ids.txt").absolutePath)
}

morpho {
}

android {
    namespace = "com.morpho.sample"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.morpho.sample"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    // The demo release APK is signed with the local debug key so it can be installed straight from
    // a file for startup measurements. It is a demo build, never a published artifact.
    signingConfigs {
        create("demoRelease") {
            storeFile = File(System.getProperty("user.home"), ".android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            // The demo app ships shrunk too: the library's consumer rules carry the widget sets and the
            // generated hooks, and this is the build a phone installs to read startup timings off.
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("demoRelease")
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
    // Offline cache pin, same as :app.
    implementation(libs.androidx.tracing)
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
