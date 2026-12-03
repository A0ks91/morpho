plugins {
    `java-platform`
}

// One version for every Morpho module. Import with platform("io.github.a0ks91:morpho-bom:<version>").
javaPlatform {
    allowDependencies()
}

dependencies {
    constraints {
        api(project(":morpho-core"))
        api(project(":morpho-xml"))
        api(project(":morpho-compose"))
        api(project(":morpho-appcompat"))
        api(project(":morpho-material"))
        api(project(":morpho-extras"))
        api(project(":morpho-update"))
        api(project(":app"))
    }
}
