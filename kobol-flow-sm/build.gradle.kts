plugins {
    `java-library`
}

description = "Local Java 8 state-machine adapter for Kobol flows."

dependencies {
    api(project(":kobol-flow-core"))
}
