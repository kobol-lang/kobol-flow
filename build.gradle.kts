import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.javadoc.Javadoc
import org.gradle.api.tasks.testing.Test
import org.gradle.external.javadoc.StandardJavadocDocletOptions
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.plugins.signing.SigningExtension

plugins {
    base
}

allprojects {
    group = "org.kobol-lang.flow"
    version = property("kobolVersion") as String
    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "maven-publish")
    apply(plugin = "signing")

    repositories {
        mavenCentral()
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
        withSourcesJar()
        withJavadocJar()
    }

    dependencies {
        add("testImplementation", platform("org.junit:junit-bom:5.14.5"))
        add("testImplementation", "org.junit.jupiter:junit-jupiter")
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher:1.14.5")
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(8)
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Werror"))
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    tasks.named<Test>("test") {
        javaLauncher.set(
            project.extensions.getByType<JavaToolchainService>().launcherFor {
                languageVersion.set(JavaLanguageVersion.of(8))
            }
        )
    }

    val extraTestTasks = listOf(17, 21).map { jvm ->
        tasks.register<Test>("testJava$jvm") {
            description = "Run tests on Java $jvm."
            group = "verification"
            val sourceSets = project.extensions.getByType<SourceSetContainer>()
            testClassesDirs = sourceSets.getByName("test").output.classesDirs
            classpath = sourceSets.getByName("test").runtimeClasspath
            javaLauncher.set(
                project.extensions.getByType<JavaToolchainService>().launcherFor {
                    languageVersion.set(JavaLanguageVersion.of(jvm))
                }
            )
        }
    }

    tasks.named("check") {
        dependsOn(extraTestTasks)
    }

    tasks.register("verifyJarContents") {
        description = "Fail if the module jar contains forbidden entries."
        group = "verification"
        dependsOn(tasks.named("jar"))

        doLast {
            val archive = tasks.named<Jar>("jar").get().archiveFile.get().asFile
            check(archive.isFile) { "Jar not found: $archive" }

            val forbidden = java.util.zip.ZipFile(archive).use { zip ->
                zip.entries().asSequence()
                    .map { it.name }
                    .filter { name ->
                        name.startsWith("org/springframework/") ||
                            name.startsWith("kotlin/") ||
                            name.startsWith("ru/nsk/") ||
                            name == "module-info.class"
                    }
                    .toList()
            }

            check(forbidden.isEmpty()) {
                "${project.name} jar has forbidden entries: $forbidden"
            }
            println("${project.name}: jar content gate passed.")
        }
    }

    tasks.register("verifyDependencies") {
        description = "Fail if runtime dependencies include forbidden stacks."
        group = "verification"

        doLast {
            val forbidden = configurations.getByName("runtimeClasspath")
                .resolvedConfiguration
                .resolvedArtifacts
                .map { it.moduleVersion.id }
                .filter { id ->
                    id.group.startsWith("org.springframework") ||
                        id.group.startsWith("org.jetbrains.kotlin") ||
                        id.group == "ru.nsk" ||
                        id.group.startsWith("ru.nsk.")
                }

            check(forbidden.isEmpty()) {
                "${project.name} has forbidden runtime dependencies: $forbidden"
            }
            println("${project.name}: dependency gate passed.")
        }
    }

    tasks.register("verifyBytecode") {
        description = "Fail if any shipped class exceeds Java 8 bytecode."
        group = "verification"
        dependsOn(tasks.named("classes"))

        doLast {
            val dirs = project.extensions.getByType<SourceSetContainer>().getByName("main").output.classesDirs
            val classFiles = dirs.files.flatMap { dir ->
                if (!dir.exists()) {
                    emptyList()
                } else {
                    dir.walkTopDown().filter { it.isFile && it.extension == "class" }.toList()
                }
            }

            check(classFiles.isNotEmpty()) { "No compiled classes found in ${project.name}." }

            classFiles.forEach { file ->
                check(file.name != "module-info.class") {
                    "module-info.class is not allowed: $file"
                }

                val bytes = file.readBytes()
                check(bytes.size >= 8) { "Truncated class file: $file" }
                check(
                    bytes[0] == 0xCA.toByte() &&
                        bytes[1] == 0xFE.toByte() &&
                        bytes[2] == 0xBA.toByte() &&
                        bytes[3] == 0xBE.toByte()
                ) { "Bad class magic: $file" }

                val major = (bytes[6].toInt() and 0xFF) * 256 + (bytes[7].toInt() and 0xFF)
                check(major <= 52) {
                    "$file has major $major; Java 8 requires 52 or lower."
                }
            }

            println("${project.name}: bytecode gate passed (${classFiles.size} classes, major <= 52).")
        }
    }

    tasks.withType<Javadoc>().configureEach {
        options.encoding = "UTF-8"
        if (JavaVersion.current().isJava9Compatible) {
            (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:none", true)
        }
    }

    tasks.named<Jar>("jar") {
        manifest {
            attributes("Automatic-Module-Name" to project.name.replace('-', '.'))
        }
    }

    extensions.configure<PublishingExtension> {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                pom {
                    name.set("${project.group}:${project.name}")
                    description.set("Kobol flow, job, batch, and durable workflow module.")
                    url.set("https://kobol-lang.org/")
                    licenses {
                        license {
                            name.set("Eclipse Public License - v 2.0")
                            url.set("https://www.eclipse.org/legal/epl-2.0/")
                        }
                    }
                    developers {
                        developer {
                            id.set("mrtinkz")
                            name.set("Kobol Lang")
                            url.set("https://github.com/mrtinkz")
                        }
                    }
                    scm {
                        url.set("https://github.com/kobol-lang/kobol-flow")
                        connection.set("scm:git:git://github.com/kobol-lang/kobol-flow.git")
                        developerConnection.set(
                            "scm:git:ssh://git@github.com/kobol-lang/kobol-flow.git",
                        )
                    }
                }
            }
        }
    }

    val signingKey = providers.gradleProperty("signingInMemoryKey").orNull
    val signingPassword = providers.gradleProperty("signingInMemoryKeyPassword").orNull
    if (!signingKey.isNullOrBlank()) {
        extensions.configure<SigningExtension> {
            useInMemoryPgpKeys(
                providers.gradleProperty("signingInMemoryKeyId").orNull,
                signingKey,
                signingPassword,
            )
            sign(
                extensions.getByType<PublishingExtension>().publications,
            )
        }
    }
}

tasks.register("verifyBytecode") {
    description = "Run bytecode, jar content, and dependency gates for all modules."
    group = "verification"
    dependsOn(subprojects.flatMap {
        listOf(
            it.tasks.named("verifyBytecode"),
            it.tasks.named("verifyJarContents"),
            it.tasks.named("verifyDependencies")
        )
    })
}
