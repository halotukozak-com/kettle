package halotukozak.kettle.gradle.support

import halotukozak.kettle.gradle.support.KettleConsumerSampleProject.arrowTransformConsumerSource
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path

/**
 * A minimal, self-contained Scala 3 Gradle consumer project that applies `com.halotukozak.kettle.consumer` — the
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

    private val transformConsumerSource = """
        package kettle.consumer.transform

        import kettle.dataenum.Money

        object TransformConsumer {
          def run: Int = {
            val bumped = Money(5, "USD").copy(amount = 8)
            bumped match {
              case Money(amount, _) => amount
            }
          }
        }
    """.trimIndent() + "\n"

    @IgnorableReturnValue
    fun write(
        projectDir: Path,
        fixtureJar: Path = Path.of(
            withClue(
                "kettle.dataEnumSealedFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
            ) {
                System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
            },
        ),
        testRepo: String = System.getProperty("kettle.testRepo").shouldNotBeNull(),
        kettleVersion: String = System.getProperty("kettle.version").shouldNotBeNull(),
        scalaVersion: String = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull(),
        /** 23-02's negative control: after the plugin applies, re-request `false` on runtimeClasspath --
         *  proves the mechanism is genuinely attribute-driven substitution, not a fluke of ordering. */
        overrideRuntimeClasspathAttribute: Boolean = false,
        /** Extra Maven coordinates (resolved from mavenCentral(), already
         *  declared below) added as ordinary `implementation(...)` dependencies alongside the flatDir
         *  fixture -- e.g. a real `org.jetbrains.kotlin:kotlin-stdlib:<version>` to prove the transform's
         *  Kotlin-runtime-jar denylist passes it through byte-unchanged inside a real nested build. */
        extraImplementationCoordinates: List<String> = [],
    ): Path {
        val repoUri = Path.of(testRepo).toUri().toString()
        val libsDir = Files.createDirectories(projectDir.resolve("libs"))
        Files.copy(fixtureJar, libsDir.resolve("$FIXTURE_NAME-$FIXTURE_VERSION.jar"))

        writeFile(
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

        val runtimeOverride = if (overrideRuntimeClasspathAttribute) {
            """
                run {
                    val kettleDerivedOverride = Attribute.of("halotukozak.kettle.derived", Boolean::class.javaObjectType)
                    configurations.named("runtimeClasspath") { attributes { attribute(kettleDerivedOverride, false) } }
                }
            """.trimIndent()
        } else {
            ""
        }

        val dependencyCoordinate = "$FIXTURE_GROUP:$FIXTURE_NAME:$FIXTURE_VERSION"
        val extraDependencyLines = extraImplementationCoordinates.joinToString("\n") { "    implementation(\"$it\")" }
        writeFile(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            import org.gradle.api.attributes.Attribute

            plugins {
                scala
                id("com.halotukozak.kettle.consumer") version "$kettleVersion"
            }

            // A project-level repositories {} block makes Gradle ignore the settings-level
            // dependencyResolutionManagement repositories entirely ("The project declares repositories,
            // effectively ignoring the repositories you have declared in the settings" -- measured
            // directly: without this maven {} entry, the transform's own detachedConfiguration on
            // com.halotukozak:kettle-consumer could not resolve, searching flatDir's libs/ only). The flatDir
            // repository is needed for the fixture jar itself, so both are declared here; it is exclusive for the
            // fixture group because a flatDir has no metadata, so Gradle would otherwise ask the remote repositories first.
            repositories {
                exclusiveContent {
                    forRepository { flatDir { dirs("libs") } }
                    filter { includeGroup("$FIXTURE_GROUP") }
                }
                maven { url = uri("$repoUri") }
                mavenCentral()
            }

            java {
                toolchain { languageVersion.set(JavaLanguageVersion.of(25)) }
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

        writeFile(
            projectDir.resolve("src/main/scala/kettle/consumer/transform/TransformConsumer.scala"),
            transformConsumerSource,
        )
        return projectDir
    }

    /** The flatDir coordinate for the copied `arrowGlueFixture` jar. */
    const val ARROW_GLUE_NAME: String = "arrow-glue-fixture"
    const val ARROW_GLUE_VERSION: String = "1.0"
    const val ARROW_CORE_COORDINATE: String = "io.arrow-kt:arrow-core:2.2.3"

    /** Arrow 2.2.3 is built against Kotlin 2.4.0 -- match its own stdlib so no version-skew shim appears. */
    const val ARROW_STDLIB_COORDINATE: String = "org.jetbrains.kotlin:kotlin-stdlib:2.4.0"

    /** sbt/Ivy has no Gradle-variant selection, so the sbt consumer names the JVM artifact Gradle itself
     *  variant-selects to for [ARROW_CORE_COORDINATE]. Same published artifact. */
    const val ARROW_CORE_JVM_COORDINATE: String = "io.arrow-kt:arrow-core-jvm:2.2.3"

    /** Shared with the sbt delivery test (SbtPluginArrowValidationTest) — one definition, never two. */
    val ARROW_CONSUMER_SOURCE = """
        package kettle.consumer.arrow

        import com.example.arrowglue.{parsePositive, lookupGreeting, noScores, oneScore, bothScores}
        import arrow.core.{Either, Option, Some, None, Ior}

        object ArrowTransformConsumer {
          private def describeEither(e: Either[String, Int]): String = e match {
            case Either.Left(reason) => "Left(" + reason + ")"
            case Either.Right(value) => "Right(" + value + ")"
          }

          private def describeOption(o: Option[String]): String = o match {
            case Some(v) => "Some(" + v + ")"
            case None    => "None"
          }

          private def describeIor(i: Ior[String, Int]): String = i match {
            case Ior.Left(note)         => "Left(" + note + ")"
            case Ior.Right(total)       => "Right(" + total + ")"
            case Ior.Both(note, total)  => "Both(" + note + "," + total + ")"
          }

          def run(): String = {
            val eitherResult = describeEither(parsePositive("42")) + "," + describeEither(parsePositive("-7"))
            val optionResult = describeOption(lookupGreeting("kettle")) + "," + describeOption(lookupGreeting("nope"))
            val iorResult =   describeIor(noScores()) + "," + describeIor(oneScore(5)) + "," + describeIor(bothScores(3, 4))
            val narrow: Either[Nothing, Int] = Either.Right[Int](1)
            val widened: Either[String, Int] = narrow
            val varianceResult = widened match {
              case Either.Left(_)  => -1
              case Either.Right(v) => v
            }
            val swapped: Either[Int, String] = Either.Right[Int](99).swap()
            val swapResult = swapped match {
              case Either.Left(v)  => v
              case Either.Right(_) => -1
            }
            eitherResult + ";" + optionResult + ";" + iorResult + ";" +
              varianceResult.toString + ";" + swapResult.toString
          }
        }
    """.trimIndent() + "\n"

    private val arrowTransformConsumerSource = ARROW_CONSUMER_SOURCE

    /** The exact string [arrowTransformConsumerSource]'s `run()` returns when executed against a correctly
     *  derived real Arrow surface -- asserted verbatim by [halotukozak.kettle.gradle.ArrowTransformAcceptanceTest]. */
    const val ARROW_EXPECTED_RUN_OUTPUT: String = "Right(42),Left(negative: -7);" +
        "Some(Hello from Kettle!),None;" +
        "Left(no scores provided),Right(5),Both(both scores provided, summing,7);" +
        "1;" +
        "99"

    /** The Arrow release every module of the second-module build-tool tests runs at: the census release. */
    val arrowCensusRelease: String
        get() = System.getProperty("kettle.arrowRelease").shouldNotBeNull()

    val ARROW_SECOND_MODULE_ARTIFACTS: List<String> = ["arrow-core", "arrow-fx-coroutines"]

    /** Gradle variant-selects the JVM artifact, so the plain module names are enough. */
    fun arrowSecondModuleCoordinates(): List<String> =
        ARROW_SECOND_MODULE_ARTIFACTS.map { "io.arrow-kt:$it:$arrowCensusRelease" }

    /** sbt and Mill have no variant selection, so they name the JVM artifacts directly. */
    fun arrowSecondModuleJvmCoordinates(): List<String> =
        ARROW_SECOND_MODULE_ARTIFACTS.map { "io.arrow-kt:$it-jvm:$arrowCensusRelease" }

    const val ARROW_SECOND_MODULE_OBJECT: String = "ArrowSecondModuleConsumer"

    /**
     * Drives one emitted member of `arrow-core` (`Either.swap` and its `Left`/`Right` patterns) and one of
     * `arrow-fx-coroutines` (the `ExitCase` subclasses), so the program only compiles when both derived jars,
     * and the chain between them, are on the classpath.
     */
    val ARROW_SECOND_MODULE_SOURCE = """
        package kettle.consumer.arrow

        import arrow.core.Either
        import arrow.fx.coroutines.ExitCase

        object $ARROW_SECOND_MODULE_OBJECT {
          def run(): String = {
            val swapped: Either[Int, String] = Either.Right[Int](99).swap()
            val coreResult = swapped match {
              case Either.Left(v)  => v.toString
              case Either.Right(_) => "right"
            }
            val failed: ExitCase = new ExitCase.Failure(new RuntimeException("boom"))
            val cancelled: ExitCase = new ExitCase.Cancelled(new java.util.concurrent.CancellationException("c"))
            val fxResult = List(failed, cancelled).map(_.getClass.getSimpleName).mkString(",")
            coreResult + ";" + fxResult
          }
        }
    """.trimIndent() + "\n"

    const val ARROW_SECOND_MODULE_EXPECTED_RUN_OUTPUT: String = "99;Failure,Cancelled"

    /**
     * A Scala 3 consumer project applying `com.halotukozak.kettle.consumer` +
     * a NORMAL `implementation("io.arrow-kt:arrow-core:2.2.3")` (a real Maven Central dependency, NOT a
     * local fixture jar) + the `arrowGlueFixture` glue jar copied into a flatDir repo: the
     * "consumed as a dependency" shape. (proof: ArrowTransformAcceptanceTest)
     */
    @IgnorableReturnValue
    fun writeArrow(
        projectDir: Path,
        arrowCoordinates: List<String> = [ARROW_CORE_COORDINATE],
        withGlue: Boolean = true,
        consumerSource: String = arrowTransformConsumerSource,
        consumerFileName: String = "ArrowTransformConsumer.scala",
        arrowGlueFixtureJar: Path = Path.of(
            withClue(
                "kettle.arrowGlueFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
            ) {
                System.getProperty("kettle.arrowGlueFixture.jar").shouldNotBeNull()
            }.substringBefore(java.io.File.pathSeparatorChar),
        ),
        testRepo: String = System.getProperty("kettle.testRepo").shouldNotBeNull(),
        kettleVersion: String = System.getProperty("kettle.version").shouldNotBeNull(),
        scalaVersion: String = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull(),
    ): Path {
        val repoUri = Path.of(testRepo).toUri().toString()
        val arrowDependencyLines = arrowCoordinates.joinToString("\n                ") { "implementation(\"$it\")" }
        val glueDependencyLine = if (withGlue) {
            "\n                implementation(\"$FIXTURE_GROUP:$ARROW_GLUE_NAME:$ARROW_GLUE_VERSION\")"
        } else {
            ""
        }
        val libsDir = Files.createDirectories(projectDir.resolve("libs"))
        if (withGlue) Files.copy(arrowGlueFixtureJar, libsDir.resolve("$ARROW_GLUE_NAME-$ARROW_GLUE_VERSION.jar"))

        writeFile(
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

        writeFile(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            plugins {
                scala
                id("com.halotukozak.kettle.consumer") version "$kettleVersion"
            }

            repositories {
                exclusiveContent {
                    forRepository { flatDir { dirs("libs") } }
                    filter { includeGroup("$FIXTURE_GROUP") }
                }
                maven { url = uri("$repoUri") }
                mavenCentral()
            }

            java {
                toolchain { languageVersion.set(JavaLanguageVersion.of(25)) }
            }

            scala {
                scalaVersion = "$scalaVersion"
            }

            dependencies {
                $arrowDependencyLines$glueDependencyLine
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

        writeFile(
            projectDir.resolve("src/main/scala/kettle/consumer/arrow/$consumerFileName"),
            consumerSource,
        )
        return projectDir
    }

    fun resolvedCompileClasspathDir(projectDir: Path): Path = projectDir.resolve("build/kettle-resolved/compile")

    fun resolvedRuntimeClasspathDir(projectDir: Path): Path = projectDir.resolve("build/kettle-resolved/runtime")

    fun scalaClassesDir(projectDir: Path): Path = projectDir.resolve("build/classes/scala/main")
}
