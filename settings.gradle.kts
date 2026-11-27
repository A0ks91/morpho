pluginManagement {
    includeBuild("morpho-gradle-plugin")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "morpho"
include(":app")
include(":sample")
include(":ksp-processor")

// :ksp-processor is wired into :sample via the KSP Gradle plugin. It no longer
// carries its own copy of the attribute table: built-in attribute references
// are generated as Attr constant references read from MorphoAttributes.kt (the
// single source of truth), and custom attributes resolve at runtime through
// Attr.registerCustomAttr.
include(":ksp-roundtwo-fixture")
