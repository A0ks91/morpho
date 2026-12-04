plugins {
    id("java-library")
    // No version: AGP 9.x puts the Kotlin Gradle plugin on the shared classpath.
    id("org.jetbrains.kotlin.jvm")
    `maven-publish`
}

group = (findProperty("GROUP") as String?) ?: "io.github.a0ks91"
version = (findProperty("VERSION_NAME") as String?) ?: "0.2.0"

java { withSourcesJar() }

// Same shape as every other module: a sources jar and a javadoc jar, because Maven Central requires
// both and JitPack serves what is published here.
val javadocJar = tasks.register<Jar>("javadocJar") {
    archiveClassifier.set("javadoc")
    from(rootProject.file("README.md"))
}

// Nothing but annotations: no runtime dependency, no Android, no Morpho runtime. A third-party
// view library adds this artifact and nothing else.

publishing {
    publications {
        create<MavenPublication>("release") {
            from(components["java"])
            artifact(javadocJar)
            artifactId = "morpho-annotations"
            pom {
                name.set("Morpho annotations")
                description.set("Annotations that tell Morpho about a view type, its attributes and their setters. Annotations only: no runtime dependency.")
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
}
