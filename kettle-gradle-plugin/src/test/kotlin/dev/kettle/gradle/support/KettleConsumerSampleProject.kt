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

    /** 24-03 / ArrowTransformAcceptanceTest: the flatDir coordinate for the copied `arrowGlueFixture` jar. */
    const val ARROW_GLUE_NAME: String = "arrow-glue-fixture"
    const val ARROW_GLUE_VERSION: String = "1.0"
    const val ARROW_CORE_COORDINATE: String = "io.arrow-kt:arrow-core:2.2.3"

    /** Arrow 2.2.3 is built against Kotlin 2.4.0 -- match its own stdlib so no version-skew shim appears. */
    const val ARROW_STDLIB_COORDINATE: String = "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"

    /** Phase 27 / SBT-04: sbt/Ivy has no Gradle-variant selection, so the sbt consumer names the JVM
     *  artifact Gradle itself variant-selects to for [ARROW_CORE_COORDINATE]. Same published artifact. */
    const val ARROW_CORE_JVM_COORDINATE: String = "io.arrow-kt:arrow-core-jvm:2.2.3"

    /** Shared with Phase 27's sbt delivery test (SbtPluginArrowValidationTest) — one definition, never two. */
    val ARROW_CONSUMER_SOURCE =
        """
        package kettle.consumer.arrow

        import com.example.arrowglue.{parsePositive, lookupGreeting, noScores, oneScore, bothScores}
        import arrow.core.{Either, Option, Some, None, Ior}

        object ArrowTransformConsumer:
          private def describeEither(e: Either[String, Int]): String = e match
            case Either.Left(reason) => "Left(" + reason + ")"
            case Either.Right(value) => "Right(" + value + ")"

          private def describeOption(o: Option[String]): String = o match
            case Some(v) => "Some(" + v + ")"
            case None    => "None"

          private def describeIor(i: Ior[String, Int]): String = i match
            case Ior.Left(note)         => "Left(" + note + ")"
            case Ior.Right(total)       => "Right(" + total + ")"
            case Ior.Both(note, total)  => "Both(" + note + "," + total + ")"

          def run(): String =
            val eitherResult = describeEither(parsePositive("42")) + "," + describeEither(parsePositive("-7"))
            val optionResult = describeOption(lookupGreeting("kettle")) + "," + describeOption(lookupGreeting("nope"))
            val iorResult =
              describeIor(noScores()) + "," + describeIor(oneScore(5)) + "," + describeIor(bothScores(3, 4))
            val narrow: Either[Nothing, Int] = Either.Right[Int](1)
            val widened: Either[String, Int] = narrow
            val varianceResult = widened match
              case Either.Left(_)  => -1
              case Either.Right(v) => v
            val swapped: Either[Int, String] = Either.Right[Int](99).swap()
            val swapResult = swapped match
              case Either.Left(v)  => v
              case Either.Right(_) => -1
            eitherResult + ";" + optionResult + ";" + iorResult + ";" +
              varianceResult.toString + ";" + swapResult.toString
        """.trimIndent() + "\n"

    private val arrowTransformConsumerSource = ARROW_CONSUMER_SOURCE

    /** The exact string [arrowTransformConsumerSource]'s `run()` returns when executed against a correctly
     *  derived real Arrow surface -- asserted verbatim by [dev.kettle.gradle.ArrowTransformAcceptanceTest]. */
    const val ARROW_EXPECTED_RUN_OUTPUT: String =
        "Right(42),Left(negative: -7);" +
            "Some(Hello from Kettle!),None;" +
            "Left(no scores provided),Right(5),Both(both scores provided, summing,7);" +
            "1;" +
            "99"

    /**
     * 24-03 / ArrowTransformAcceptanceTest: a Scala 3 consumer project applying `dev.kettle.consumer` +
     * a NORMAL `implementation("io.arrow-kt:arrow-core:2.2.3")` (a real Maven Central dependency, NOT a
     * local fixture jar) + the `arrowGlueFixture` glue jar copied into a flatDir repo. CVALID-01's literal
     * "consumed as a dependency" shape.
     */
    fun writeArrow(
        projectDir: Path,
        arrowGlueFixtureJar: Path =
            Path.of(
                requireNotNull(System.getProperty("kettle.arrowGlueFixture.jar")) {
                    "kettle.arrowGlueFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
                }.substringBefore(java.io.File.pathSeparatorChar),
            ),
        testRepo: String = requireNotNull(System.getProperty("kettle.testRepo")),
        kettleVersion: String = requireNotNull(System.getProperty("kettle.version")),
        scalaVersion: String = requireNotNull(System.getProperty("kettle.scalaOracle.version")),
    ): Path {
        val repoUri = Path.of(testRepo).toUri().toString()
        val libsDir = Files.createDirectories(projectDir.resolve("libs"))
        Files.copy(arrowGlueFixtureJar, libsDir.resolve("$ARROW_GLUE_NAME-$ARROW_GLUE_VERSION.jar"))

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
            rootProject.name = "kettle-consumer-arrow-sample"
            """.trimIndent(),
        )

        write(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            plugins {
                scala
                id("dev.kettle.consumer") version "$kettleVersion"
            }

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
                implementation("$ARROW_CORE_COORDINATE")
                implementation("$FIXTURE_GROUP:$ARROW_GLUE_NAME:$ARROW_GLUE_VERSION")
                // Arrow declares kotlin-stdlib as an implementation (runtime-only) dependency, so it is
                // absent from this consumer's compileClasspath -- but arrow-core's derived TASTY references
                // kotlin.jvm.functions.FunctionN, which scalac must be able to see as a Java-interop class.
                // The transform's Kotlin-runtime denylist passes this jar straight through, unchanged.
                implementation("$ARROW_STDLIB_COORDINATE")
            }

            tasks.register<Copy>("kettleResolveRuntimeClasspath") {
                from(configurations.named("runtimeClasspath"))
                into(layout.buildDirectory.dir("kettle-resolved/runtime"))
            }
            """.trimIndent(),
        )

        write(
            projectDir.resolve("src/main/scala/kettle/consumer/arrow/ArrowTransformConsumer.scala"),
            arrowTransformConsumerSource,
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
