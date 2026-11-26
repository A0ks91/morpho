plugins {
    id("java-library")
    // No version: AGP 9.x puts the Kotlin Gradle plugin on the shared classpath
    // (built-in Kotlin support), so a versioned alias cannot resolve.
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.ksp.api)
    // moshi core only: the processor streams JSON with JsonReader and does not
    // need the Kotlin reflection adapters (keeps the processor classpath small).
    implementation(libs.moshi)
    testImplementation(libs.junit)
}
