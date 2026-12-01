plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
}

// Keep every Morpho module on the same versions of the libraries they share, so a module built alone resolves
// exactly what the full graph does. gradle/morpho-versions.txt lists group:name:version, one per line.
val pinned: Map<String, String> = rootProject.file("gradle/morpho-versions.txt").readLines()
    .filter { it.isNotBlank() && !it.startsWith("#") }
    .associate { l -> val p = l.split(":"); "${p[0]}:${p[1]}" to p[2] }
subprojects {
    if (name.startsWith("morpho-") && name != "morpho-bom" && name != "morpho-gradle-plugin") {
        configurations.matching { !it.name.startsWith("detekt") && !it.name.startsWith("ktlint") }.configureEach {
            resolutionStrategy.eachDependency {
                pinned["${requested.group}:${requested.name}"]?.let { useVersion(it) }
            }
        }
    }
}

apply(from = "gradle/publishing.gradle.kts")
