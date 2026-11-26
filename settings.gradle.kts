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

// NOTE: :ksp-processor and the morpho-gradle-plugin composite build are
// temporarily excluded from the build. Their generated code carried wrong
// attribute IDs (shifted by one) and build-time code injection risks; see the
// review file. They are kept in the repo but not wired into the build until
// the KSP attr table is generated from MorphoAttributes.kt (ACB-138 fix).
// include(":ksp-processor")
