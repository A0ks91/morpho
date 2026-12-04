plugins {
    id("java-library")
    id("org.jetbrains.kotlin.jvm")
}

// Stands in for a third-party view library: it depends on the annotations artifact and nothing
// else, annotates its view and its setter, and Morpho discovers it from the compiled classes.
dependencies {
    api(project(":morpho-annotations"))
}
