package dev.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path

/**
 * A minimal, self-contained Scala 3 Gradle consumer project that applies `dev.kettle.consumer` — the
 * consumer-path analogue of [KettleSampleProject]. Builds the FULL parameter surface now even though
 * this plan's own test only exercises the default path — 23-02/23-03/23-04 consume this object
 * unmodified (interface-first ordering).
 *
 * A real TASTY-only construct (`kettle.dataenum.Money`'s case-class `apply`/`copy`/`unapply`) is used as
 * the discriminating shape, mirroring `ScalaConsumerDependencyTest`'s own KDoc discipline: this cannot be
 * resolved via plain Java-interop classfile reading, so a successful `compileScala` here is direct
 * evidence the derived (TASTY-carrying) jar, not the original plain jar, was on the classpath.
 */
object KettleConsumerSampleProject {
    const val FIXTURE_GROUP: String = "com.example"
    const val FIXTURE_NAME: String = "kettle-dataenum-fixture"
    const val FIXTURE_VERSION: String = "1.0"

    private val transformConsumerSource =
        """
        package kettle.consumer.transform

        import kettle.dataenum.Money

        object TransformConsumer:
          def run: Int =
            val bumped = Money(5, "USD").copy(amount = 8)
            bumped match
              case Money(amount, _) => amount
        """.trimIndent() + "\n"

    fun write(
        projectDir: Path,
        fixtureJar: Path =
            Path.of(
                requireNotNull(System.getProperty("kettle.dataEnumSealedFixture.jar")) {
                    "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
                },
            ),
        testRepo: String = requireNotNull(System.getProperty("kettle.testRepo")),
        kettleVersion: String = requireNotNull(System.getProperty("kettle.version")),
        scalaVersion: String = requireNotNull(System.getProperty("kettle.scalaOracle.version")),
        /** 23-02's negative control: after the plugin applies, re-request `false` on runtimeClasspath --
         *  proves the mechanism is genuinely attribute-driven substitution, not a fluke of ordering. */
        overrideRuntimeClasspathAttribute: Boolean = false,
        /** 24-03 / StdlibPassThroughTest: extra Maven coordinates (resolved from mavenCentral(), already
         *  declared below) added as ordinary `implementation(...)` dependencies alongside the flatDir
         *  fixture -- e.g. a real `org.jetbrains.kotlin:kotlin-stdlib:<version>` to prove the transform's
         *  Kotlin-runtime-jar denylist passes it through byte-unchanged inside a real nested build. */
        extraImplementationCoordinates: List<String> = emptyList(),
    ): Path {
        val repoUri = Path.of(testRepo).toUri().toString()
        val libsDir = Files.createDirectories(projectDir.resolve("libs"))
        Files.copy(fixtureJar, libsDir.resolve("$FIXTURE_NAME-$FIXTURE_VERSION.jar"))

        write(
            projectDir.resolve("settings.gradle.kts"),
            //language=kotlin
            """
            pluginManagement {
                repositories {
                    maven { url = uri("$repoUri") }
                    gradlePluginPortal()
                    mavenCentral()
                }
            }
            dependencyResolutionManagement {
                repositories {
                    maven { url = uri("$repoUri") }
                    mavenCentral()
                }
            }
            rootProject.name = "kettle-consumer-sample"
            """.trimIndent(),
        )

        val runtimeOverride =
            if (overrideRuntimeClasspathAttribute) {
                """
                run {
                    val kettleDerivedOverride = Attribute.of("dev.kettle.derived", Boolean::class.javaObjectType)
                    configurations.named("runtimeClasspath") { attributes { attribute(kettleDerivedOverride, false) } }
                }
                """.trimIndent()
            } else {
                ""
            }

        val dependencyCoordinate = "$FIXTURE_GROUP:$FIXTURE_NAME:$FIXTURE_VERSION"
        val extraDependencyLines =
            extraImplementationCoordinates.joinToString("\n") { "    implementation(\"$it\")" }
        write(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            import org.gradle.api.attributes.Attribute

            plugins {
                scala
                id("dev.kettle.consumer") version "$kettleVersion"
            }

            // A project-level repositories {} block makes Gradle ignore the settings-level
            // dependencyResolutionManagement repositories entirely ("The project declares repositories,
            // effectively ignoring the repositories you have declared in the settings" -- measured
            // directly: without this maven {} entry, the transform's own detachedConfiguration on
            // dev.kettle:kettle-consumer could not resolve, searching flatDir's libs/ only). The flatDir
            // repository is needed for the fixture jar itself, so both are declared here.
            repositories {
                flatDir { dirs("libs") }
                maven { url = uri("$repoUri") }
                mavenCentral()
            }

            java {
                toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
            }

            scala {
                scalaVersion = "$scalaVersion"
            }

            dependencies {
                implementation("$dependencyCoordinate")
            $extraDependencyLines
            }

            $runtimeOverride

            tasks.register<Copy>("kettleResolveCompileClasspath") {
                from(configurations.named("compileClasspath"))
                into(layout.buildDirectory.dir("kettle-resolved/compile"))
            }
            tasks.register<Copy>("kettleResolveRuntimeClasspath") {
                from(configurations.named("runtimeClasspath"))
                into(layout.buildDirectory.dir("kettle-resolved/runtime"))
            }
            """.trimIndent(),
        )

        write(
            projectDir.resolve("src/main/scala/kettle/consumer/transform/TransformConsumer.scala"),
            transformConsumerSource,
        )
        return projectDir
    }

    fun resolvedCompileClasspathDir(projectDir: Path): Path = projectDir.resolve("build/kettle-resolved/compile")

    fun resolvedRuntimeClasspathDir(projectDir: Path): Path = projectDir.resolve("build/kettle-resolved/runtime")

    fun scalaClassesDir(projectDir: Path): Path = projectDir.resolve("build/classes/scala/main")

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
