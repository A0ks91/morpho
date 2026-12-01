import java.lang.management.ManagementFactory

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
    `maven-publish`
    signing
}

// Publishing coordinates. Override on the command line, e.g. -PVERSION_NAME=1.0.0
group = (findProperty("GROUP") as String?) ?: "io.github.a0ks91"
version = (findProperty("VERSION_NAME") as String?) ?: "0.1.0"

android {
    namespace = "com.morpho"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 24

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    @Suppress("UnstableApiUsage")
    testFixtures {
        enable = true
    }

    lint {
        // Report everything, fail the build on nothing fatal-only: lint on the
        // legacy codebase is noisy; the report is uploaded as a CI artifact.
        abortOnError = false
        checkReleaseBuilds = false
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = false
    }
    sourceSets {
        // The rail test style needs rail attrs that older Material versions lack.
        if (findProperty("morpho.runtimeMaterialVersion") == null) getByName("debug").res.directories.add("src/railStyle/res")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // Robolectric loads a full Android per test JVM. The heap and the restart interval follow the machine's memory
            // (a 2 GB machine gets 512m and a restart every 20 classes; 8 GB or more gets 2g and no restarts).
            // Override with -Pmorpho.test.heapMb=N and -Pmorpho.test.forkEvery=N.
            val totalMb = (ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean).totalMemorySize / (1024 * 1024)
            val heapMb = (findProperty("morpho.test.heapMb") as String?)?.toInt() ?: (totalMb / 4).coerceIn(512, 2048).toInt()
            // Robolectric and the native-graphics pixel tests fill the 256m metaspace cap as classes accumulate, so the
            // test JVM must restart on every machine size. With restarts disabled (the old default for 8 GB+ machines)
            // a big CI runner runs the whole suite in one JVM and dies with OutOfMemoryError: Metaspace.
            val restartEvery = (findProperty("morpho.test.forkEvery") as String?)?.toLong() ?: 20L
            all {
                it.maxHeapSize = "${heapMb}m"
                it.maxParallelForks = 1
                it.setForkEvery(restartEvery)
                it.jvmArgs("-XX:MaxMetaspaceSize=256m", "-XX:+UseSerialGC", "-Xss512k", "-XX:TieredStopAtLevel=1", "-XX:CICompilerCount=1")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    kotlin {
        compilerOptions {
            freeCompilerArgs.addAll(
                "-jvm-default=no-compatibility",
                "-opt-in=com.morpho.annot.MorphoInternalApi"
            )
        }
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt"
            )
        }
    }
}

dependencies {
    api(project(":morpho-core"))
    api(project(":morpho-xml"))
    api(project(":morpho-compose"))
    api(project(":morpho-appcompat"))
    api(project(":morpho-extras"))
    api(project(":morpho-material"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)

    // Pins tracing to the version the full graph used before the split (offline cache and Robolectric agree on it).
    testImplementation(libs.androidx.tracing)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.core)

    testFixturesImplementation(libs.junit)
    testFixturesImplementation(libs.androidx.core)
    testFixturesImplementation(libs.androidx.compose.ui)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.androidx.benchmark.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// ---------------------------------------------------------------------------
// Publishing (JitPack and Maven Central). Nothing is published by building.
// ---------------------------------------------------------------------------

val javadocJar = tasks.register<Jar>("javadocJar") {
    // Maven Central requires a javadoc jar; Kotlin docs are in the README for now.
    archiveClassifier.set("javadoc")
    from(rootProject.file("README.md"))
}

afterEvaluate {
    publishing {
        publications {
            register<MavenPublication>("release") {
                from(components["release"])
                artifact(javadocJar)
                artifactId = "morpho"
                pom {
                    name.set("Morpho")
                    description.set("JSON-driven native Android UI: inflate Views from JSON at runtime, with typed data binding, server-driven UI and Compose support.")
                    url.set("https://github.com/A0ks91/morpho")
                    licenses {
                        license {
                            name.set("The Apache License, Version 2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        }
                    }
                    developers {
                        developer {
                            id.set("A0ks91")
                            name.set("Abdelrahman Omar")
                        }
                    }
                    scm {
                        connection.set("scm:git:https://github.com/A0ks91/morpho.git")
                        developerConnection.set("scm:git:ssh://git@github.com/A0ks91/morpho.git")
                        url.set("https://github.com/A0ks91/morpho")
                    }
                }
            }
        }
        repositories {
            // Maven Central through the Sonatype Central Portal. Credentials come
            // from gradle properties or the environment; none are stored in the repo.
            val centralUser = (findProperty("centralUsername") as String?) ?: System.getenv("CENTRAL_USERNAME")
            val centralPass = (findProperty("centralPassword") as String?) ?: System.getenv("CENTRAL_PASSWORD")
            if (centralUser != null && centralPass != null) {
                maven {
                    name = "central"
                    url = uri("https://ossrh-staging-api.central.sonatype.com/service/local/staging/deploy/maven2/")
                    credentials {
                        username = centralUser
                        password = centralPass
                    }
                }
            }
        }
    }

    // Sign only when a key is provided (CI release job); local builds stay unsigned.
    val signingKey = (findProperty("signingKey") as String?) ?: System.getenv("SIGNING_KEY")
    val signingPassword = (findProperty("signingPassword") as String?) ?: System.getenv("SIGNING_PASSWORD")
    if (signingKey != null) {
        signing {
            useInMemoryPgpKeys(signingKey, signingPassword)
            sign(publishing.publications["release"])
        }
    }
}

// Explicit API mode for the shipped library code only (not tests or fixtures).
tasks.configureEach {
    if (this is org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*> &&
        (name == "compileDebugKotlin" || name == "compileReleaseKotlin")
    ) {
        compilerOptions.freeCompilerArgs.add("-Xexplicit-api=strict")
    }
}

// Static analysis. Run on demand: `gradle :app:detekt :app:ktlintCheck`. Not part of `test`, so it never slows the build loop.
// Existing findings live in the baselines; new code is held to the rules.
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

// Drift check: compile against the Material in the version catalog, but run the unit tests on an older one:
// gradle :app:testDebugUnitTest -Pmorpho.runtimeMaterialVersion=1.12.0
(findProperty("morpho.runtimeMaterialVersion") as String?)?.let { v ->
    configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
        resolutionStrategy.force("com.google.android.material:material:$v")
    }
}
