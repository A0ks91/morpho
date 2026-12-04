plugins {
    id("java-library")
    // No version: AGP 9.x puts the Kotlin Gradle plugin on the shared classpath.
    id("org.jetbrains.kotlin.jvm")
    `maven-publish`
}

group = (findProperty("GROUP") as String?) ?: "io.github.a0ks91"
version = (findProperty("VERSION_NAME") as String?) ?: "0.1.0"

java { withSourcesJar() }

// Nothing but annotations: no runtime dependency, no Android, no Morpho runtime. A third-party
// view library adds this artifact and nothing else.

publishing {
    publications {
        create<MavenPublication>("release") {
            from(components["java"])
            artifactId = "morpho-annotations"
            pom {
                name.set("Morpho annotations")
                description.set("Annotations that tell Morpho about a view type, its attributes and their setters. Annotations only: no runtime dependency.")
                url.set("https://github.com/A0ks91/morpho")
            }
        }
    }
}
