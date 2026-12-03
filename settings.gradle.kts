pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}

rootProject.name = "kobol-flow"

include("kobol-flow-core")
include("kobol-flow-sm")
include("kobol-flow-jobs")
include("kobol-flow-batch")
include("kobol-flow-durable")
