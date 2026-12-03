plugins {
    `java-library`
}

description = "Local Java 8 chunk-batch adapter for Kobol flows."

dependencies {
    api(project(":kobol-flow-core"))
}
