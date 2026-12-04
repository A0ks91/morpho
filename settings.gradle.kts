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
include(":morpho-core")
include(":morpho-xml")
include(":morpho-compose")
include(":morpho-appcompat")
include(":morpho-extras")
include(":morpho-update")
include(":morpho-material")
include(":morpho-bom")
include(":app") // umbrella artifact "morpho": depends on every module, holds the XML+Compose interop and the tests
include(":sample")
include(":ksp-processor")
include(":morpho-annotations")
include(":thirdparty-fixture")

// :ksp-processor is wired into :sample via the KSP Gradle plugin. It no longer
// carries its own copy of the attribute table: built-in attribute references
// are generated as Attr constant references read from MorphoAttributes.kt (the
// single source of truth), and custom attributes resolve at runtime through
// Attr.registerCustomAttr.
include(":ksp-roundtwo-fixture")
