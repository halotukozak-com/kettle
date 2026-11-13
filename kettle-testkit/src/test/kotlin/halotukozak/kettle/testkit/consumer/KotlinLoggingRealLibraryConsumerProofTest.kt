package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.github.oshai:kotlin-logging-jvm:8.0.4` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM. The headline mechanism under test is `KotlinLogging.logger(name: String)` and
 * `KotlinLogging.logger(func: () -> Unit)` -- the latter resolves a `KLogger`'s name from the LAMBDA'S OWN
 * compiled class name (via the internal `KLoggerNameResolver`), not from any reified type parameter.
 *
 * Re-measured directly against the real jar's own bytecode (`javap -p`, not cited from research alone):
 * `KotlinLogging` is a real Kotlin `object` exposing exactly the two plain, non-generic overloads above;
 * `KLogger`, `KLogging`, `KLoggable`, `NamedKLogging`, `KLoggerFactory`, `DirectLoggerFactory`, and every
 * top-level `*Kt` facade in the jar (`DefaultAppenderKt`, `KotlinLoggingConfigurationKt`,
 * `KotlinLoggingMDCKt`, `slf4j/Slf4jExtensionsKt`, `logback/LogbackExtensionsKt`) carry zero reified type
 * parameters anywhere in their public API. `KLogger.exit<T>`/`throwing<T>`/`catching<T>` and
 * `KotlinLoggingMDCKt.withLoggingContext<T>` are ordinary, non-reified generics. There is no reified call
 * site anywhere in this library's public surface as of 8.0.4; see the owning evidence file's own
 * `## Re-confirmed reified-absence measurement` section for the full `javap -p` excerpt this class text
 * summarizes.
 */
class KotlinLoggingRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.kotlinLoggingJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.kotlinLoggingJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one kotlin-logging-jvm-8.0.4.jar (exact filename) in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "kotlin-logging-jvm-8.0.4.jar" }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlin-logging-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinLoggingRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinLoggingRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotlinLoggingRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the logger-factory smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTLIN-LOGGING-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLIN-LOGGING-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // Every member Task 2's smoke probes call: both KotlinLogging.logger overloads, the KLogger
        // accessor Task 2 ends up using to read a logger's resolved name, and the Marker-taking enabled-
        // state accessor Task 2 uses for its second value check.
        val forbidden = [
            "logger",
            "getName",
            "isInfoEnabled",
        ]
        forbidden.forAll { term ->
            d.skipped.filter { declarationMemberNameOf(it).equals(term, ignoreCase = false) }.shouldBeEmpty()
            mapperUnsupportedText
                .filter {
                    declarationMemberNameOf(
                        it,
                    ).equals(term, ignoreCase = false)
                }.shouldBeEmpty()
            // frontEndDiagnostics entries are matched by their OWN `subject` field, excluding the
            // out-of-scope SLF4J/Logback bridge classes (per the milestone's locked Scope Decision): those
            // bridge classes' own members can share a bare name with KLogger's accessors (e.g.
            // `Slf4jMarker.getName`), so the location field tells them apart.
            d.frontEndDiagnostics
                .filter { diag ->
                    diag.subject == term &&
                        "Slf4j" !in diag.location.toString() &&
                        "Logback" !in diag.location.toString() &&
                        "Jul" !in diag.location.toString()
                }.shouldBeEmpty()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    @Suppress("ktlint:standard:max-line-length")
    fun `setting KotlinLoggingConfiguration's derived var property from Scala compiles and executes correctly, reading back the real assigned value`(
        @TempDir tmp: Path,
    ) {
        // `io.github.oshai.kotlinlogging.KotlinLoggingConfiguration` is a real Kotlin `object` exposing a
        // mutable `var loggerFactory: KLoggerFactory`. Assigning it from a real Scala 3 consumer against the
        // real derived jar now compiles AND executes correctly on a real JVM: the pickler pairs the
        // object-body value with its own setter DEFDEF sibling, and the runtime-backing forwarder dispatches
        // the real, name-encoded assignment call site to the library's own compiled `setLoggerFactory`
        // instance method -- both halves measured working together against this real, unmodified jar.
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinlogging
            import io.github.oshai.kotlinlogging.{KLogger, KLoggerFactory, KotlinLoggingConfiguration, DirectLoggerFactory}

            // The real measured default `loggerFactory`, once detection is steered to the no-backend path
            // via the library's own `kotlin-logging-to-direct` system property (required before the FIRST
            // touch of KotlinLoggingConfiguration on this classpath -- it carries no SLF4J/Logback/JUL
            // provider, so the un-steered default detection path crashes with NoClassDefFoundError,
            // reproduced independent of Kettle), IS already a DirectLoggerFactory. A distinct custom
            // KLoggerFactory identity is assigned instead, so `before eq after` genuinely distinguishes a
            // real assignment from a no-op read.
            object CustomLoggerFactory extends KLoggerFactory {
              override def logger(name: String): KLogger = DirectLoggerFactory.logger(name)
            }

            object SetterProbe {
              def run: String = {
                System.setProperty("kotlin-logging-to-direct", "true")
                val before = KotlinLoggingConfiguration.loggerFactory
                KotlinLoggingConfiguration.loggerFactory = CustomLoggerFactory
                val after = KotlinLoggingConfiguration.loggerFactory
                (before eq after).toString + "|" + (after eq CustomLoggerFactory).toString
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SetterProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinLoggingRealLibraryConsumerProofTest] SetterProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinlogging.SetterProbe",
            "run",
        )
        println("KOTLIN-LOGGING-E2E-SETTER: $value")
        withClue(
            "the assignment must genuinely change the singleton's own field (before != after, since the " +
                "real steered-default value is itself a DirectLoggerFactory, a DISTINCT custom " +
                "KLoggerFactory is assigned instead), and the read-back value must be reference-identical " +
                "to the real custom factory object assigned",
        ) {
            value shouldBe "false|true"
        }
    }
}
