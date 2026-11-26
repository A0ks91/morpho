plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

group = "com.morpho.gradle"
version = "1.0.0"

repositories {
    google()
    mavenCentral()
}

dependencies {
    compileOnly("com.android.tools.build:gradle-api:9.5.3")
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }

gradlePlugin {
    plugins {
        register("morpho") {
            id = "com.morpho"
            implementationClass = "com.morpho.gradle.MorphoGradlePlugin"
            displayName = "Morpho UI Plugin"
            description = "Generates the Morpho resource table from res/values"
        }
    }
}
