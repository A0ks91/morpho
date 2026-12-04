plugins {
    id("java-library")
    // No version: AGP 9.x puts the Kotlin Gradle plugin on the shared classpath
    // (built-in Kotlin support), so a versioned alias cannot resolve.
    id("org.jetbrains.kotlin.jvm")
    `maven-publish`
}

group = (findProperty("GROUP") as String?) ?: "io.github.a0ks91"
version = (findProperty("VERSION_NAME") as String?) ?: "0.2.0"

java { withSourcesJar() }

publishing {
    publications {
        create<MavenPublication>("release") {
            from(components["java"])
            artifactId = "morpho-ksp-processor"
            pom {
                name.set("Morpho KSP processor")
                description.set("Generates Morpho view adapters and precompiled blueprints from @MorphoAttr and layouts.")
                url.set("https://github.com/A0ks91/morpho")
            }
        }
    }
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

// The discovery test reads a real third-party artifact: the fixture module depends only on the
// annotations artifact, and its compiled classes are what the scanner has to find.
dependencies {
    testImplementation(project(":thirdparty-fixture"))
}

tasks.test {
    dependsOn(":thirdparty-fixture:jar")
    systemProperty("morpho.fixtureJar", project(":thirdparty-fixture").layout.buildDirectory.file("libs/thirdparty-fixture.jar").get().asFile.absolutePath)
}
