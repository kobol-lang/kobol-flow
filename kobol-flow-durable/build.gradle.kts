plugins {
    `java-library`
}

description = "Temporal durable-workflow adapter for Kobol flows. Java 8 compatible."

dependencies {
    api(project(":kobol-flow-core"))
    api("io.temporal:temporal-sdk:1.41.1")

    testImplementation("io.temporal:temporal-testing:1.41.1")
}
