plugins {
    id("java-library")
    id("org.jetbrains.kotlin.jvm")
}

kotlin { jvmToolchain(21) }

// Test fixture only: a second KSP processor whose generated class the Morpho processor
// can only see on round 2. Applied to :sample, never published.
dependencies {
    implementation(libs.ksp.api)
}
