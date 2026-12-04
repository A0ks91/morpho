plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    `maven-publish`
    // Publishes the plugin to the Gradle Plugin Portal so consumers apply it with plugins { id("io.github.A0ks91.morpho") }.
    id("com.gradle.plugin-publish") version "2.2.1"
}

group = (findProperty("GROUP") as String?) ?: "io.github.A0ks91"
version = (findProperty("VERSION_NAME") as String?) ?: "0.2.0"

repositories {
    google()
    mavenCentral()
}

// The layout parsers and the MRPH encoder are plain JVM Kotlin (no android.* imports), so the
// plugin compiles those exact sources instead of depending on the Android library.
val sharedFiles = listOf(
    "core/parser/LayoutNode.kt", "core/parser/MoshiStreamingParser.kt",
    "core/parser/JsonLayoutScanner.kt", "core/parser/MorphoMlParser.kt", "core/parser/MorphoMlWriter.kt",
    "core/parser/MorphoBinary.kt", "core/parser/MorphoBufferReader.kt", "core/parser/MorphoCatalog.kt",
    "core/lifecycle/PersistenceMode.kt",
    "tooling/AndroidXmlImporter.kt", "annot/MorphoInternalApi.kt",
    "core/error/MorphoException.kt"
)
val syncShared = tasks.register<Sync>("syncSharedParserSources") {
    from(file("../morpho-core/src/main/java/com/morpho")) { include(sharedFiles) }
    into(layout.buildDirectory.dir("shared-src/com/morpho"))
}
kotlin.compilerOptions.freeCompilerArgs.add("-opt-in=com.morpho.annot.MorphoInternalApi")
kotlin.sourceSets.named("main") { kotlin.srcDir(layout.buildDirectory.dir("shared-src")) }
tasks.named("compileKotlin") { dependsOn(syncShared) }

dependencies {
    compileOnly("com.android.tools.build:gradle-api:9.5.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation(gradleTestKit())
}

tasks.test {
    useJUnit()
    systemProperty("gradleHome", gradle.gradleHomeDir!!.absolutePath)
}

gradlePlugin {
    website.set("https://github.com/A0ks91/morpho")
    vcsUrl.set("https://github.com/A0ks91/morpho")
    plugins {
        register("morpho") {
            id = "io.github.A0ks91.morpho"
            implementationClass = "com.morpho.gradle.MorphoGradlePlugin"
            displayName = "Morpho UI Plugin"
            description = "Generates the Morpho resource table from res/values at build time"
            tags.set(listOf("morpho", "ui", "layout", "resources", "android", "codegen"))
        }
    }
}
