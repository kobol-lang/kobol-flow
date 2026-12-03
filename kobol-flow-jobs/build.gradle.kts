plugins {
    `java-library`
}

description = "JobRunr background-job adapter for Kobol flows. Java 8 compatible."

dependencies {
    api(project(":kobol-flow-core"))
    api("org.jobrunr:jobrunr:9.0.5")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.23.0")

    testRuntimeOnly("org.slf4j:slf4j-simple:2.0.20")
}
