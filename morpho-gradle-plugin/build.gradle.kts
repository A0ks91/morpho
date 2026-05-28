plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

group = "com.morpho.gradle"
version = "1.0.0"

repositories {
    mavenCentral()
    google()
}

dependencies {
    compileOnly("com.android.tools.build:gradle:8.1.0")
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.0")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.0")
}

gradlePlugin {
    plugins {
        register("morpho") {
            id = "com.morpho"
            implementationClass = "com.morpho.gradle.MorphoGradlePlugin"
            displayName = "Morpho UI Plugin"
            description = "Gradle plugin for Morpho JSON UI framework optimization"
        }
    }
}
