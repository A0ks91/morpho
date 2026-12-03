// Shared publishing setup for every Morpho library module and the bom. Applied from the root build.
// Nothing is published by building. Coordinates: io.github.a0ks91:<module>:<VERSION_NAME>.
// Override the version on the command line, e.g. -PVERSION_NAME=1.0.0.

val morphoGroup = (findProperty("GROUP") as String?) ?: "io.github.a0ks91"
val morphoVersion = (findProperty("VERSION_NAME") as String?) ?: "0.1.0"

val publishedModules = listOf(
    "morpho-core", "morpho-xml", "morpho-compose", "morpho-appcompat", "morpho-extras", "morpho-update", "morpho-material", "app",
)

subprojects {
    val isLibrary = name in publishedModules
    val isBom = name == "morpho-bom"
    if (!isLibrary && !isBom) return@subprojects

    group = morphoGroup
    version = morphoVersion
    // The umbrella module "app" is published as "morpho"; every other module keeps its own name.
    val artifactName = if (name == "app") "morpho" else name

    apply(plugin = "maven-publish")
    apply(plugin = "signing")

    // Each library module declares `android { publishing { singleVariant("release") { withSourcesJar() } } }` itself.

    val javadocJar = tasks.register<Jar>("javadocJar") {
        // Maven Central requires a javadoc jar; Kotlin docs are in the README for now.
        archiveClassifier.set("javadoc")
        from(rootProject.file("README.md"))
    }

    // Registered once the Android (or platform) plugin is applied, so its afterEvaluate has already run first.
    pluginManager.withPlugin(if (isBom) "java-platform" else "com.android.library") {
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications {
                    register<MavenPublication>("release") {
                        if (!isBom) {
                            // Test fixtures are for Morpho's own tests: keep them (and the junit they pull in) out of the POM and module file.
                            val component = components["release"] as AdhocComponentWithVariants
                            configurations.matching { it.name.startsWith("releaseTestFixturesVariantRelease") && (it.name.endsWith("ApiPublication") || it.name.endsWith("RuntimePublication")) }.forEach { cfg ->
                                component.withVariantsFromConfiguration(cfg) { skip() }
                            }
                        }
                        from(components[if (isBom) "javaPlatform" else "release"])
                        if (!isBom) artifact(javadocJar)
                        artifactId = artifactName
                        pom {
                            name.set(if (artifactName == "morpho") "Morpho" else "Morpho ${artifactName.removePrefix("morpho-")}")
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
                    // Maven Central through the Sonatype Central Portal. Credentials come from gradle properties or
                    // the environment; none are stored in the repo.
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
                extensions.configure<SigningExtension> {
                    useInMemoryPgpKeys(signingKey, signingPassword)
                    sign(extensions.getByType<PublishingExtension>().publications["release"])
                }
            }
        }
    }
}
