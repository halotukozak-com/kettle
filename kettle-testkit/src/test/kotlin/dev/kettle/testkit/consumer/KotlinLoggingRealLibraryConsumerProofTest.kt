package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own declaration name -- the part right after the last
 * `.` in the leading `kettle: <fqn>.<member> ...` prefix. Falls back to the whole message if it does not
 * match that shape, so an unexpected message shape never silently passes a forbidden-term check.
 */
private fun declarationNameOf(message: String): String {
    val afterPrefix = message.removePrefix("kettle: ").substringBefore(' ')
    return afterPrefix.substringAfterLast('.', afterPrefix)
}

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
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinLoggingJvm.files")
            ?: error("kettle.kotlinLoggingJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotlin-logging-jvm-8.0.4.jar" }
        ?: error("expected exactly one kotlin-logging-jvm-8.0.4.jar (exact filename) in the resolved file list: $files")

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
        val forbidden = listOf(
            "logger",
            "getName",
            "isInfoEnabled",
        )
        forbidden.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "a skip entry's own declaration is named '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "an unsupported entry's own declaration is named '$term': $mapperUnsupportedText",
            )
            // frontEndDiagnostics entries are matched by their OWN `subject` field, excluding the
            // out-of-scope SLF4J/Logback bridge classes (per the milestone's locked Scope Decision): a
            // DELEGATION-member diagnostic on Slf4jMarker's own `getName` (forwarding to org.slf4j.Marker)
            // shares the bare name "getName" with KLogger's own accessor without being the same
            // declaration -- the location field disambiguates them.
            assertTrue(
                d.frontEndDiagnostics.none { diag ->
                    diag.subject == term &&
                        !diag.location.toString().contains("Slf4j") &&
                        !diag.location.toString().contains("Logback") &&
                        !diag.location.toString().contains("Jul")
                },
                "a frontEndDiagnostics entry's own subject is named '$term' (in-scope location): ${d.frontEndDiagnostics}",
            )
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `NamedProbe -- KotlinLogging logger(String) produces a KLogger named with the exact string supplied`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinlogging
            import io.github.oshai.kotlinlogging.KotlinLogging
            object NamedProbe:
              def run: String =
                // This probe's resolved classpath carries zero SLF4J/Logback/JUL provider (the library
                // bundles all three bridge adapters inside its own jar, and its own auto-detection logic
                // probes for THOSE bundled classes rather than the real provider, so it mis-selects
                // Slf4jLoggerFactory and crashes with a NoClassDefFoundError -- reproduced independent of
                // Kettle via a plain Java call against the same two jars with zero Scala/Kettle involvement.
                // The library's own documented `kotlin-logging-to-direct` system property forces its
                // in-scope, no-backend fallback before any KotlinLogging call -- a plain java.lang.System
                // call, never touching anything Kettle derives.
                System.setProperty("kotlin-logging-to-direct", "true")
                val log = KotlinLogging.logger("kettle.wave2.named")
                log.name + "|" + (!log.name.isBlank).toString() + "|" + log.isInfoEnabled(null).toString()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("NamedProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinLoggingRealLibraryConsumerProofTest] NamedProbe compile result.success=${result.success}")
        println("[KotlinLoggingRealLibraryConsumerProofTest] NamedProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinlogging.NamedProbe",
            "run",
        )
        println("KOTLIN-LOGGING-E2E-NAMED: $value")
        val parts = (value as String).split("|")
        assertEquals("kettle.wave2.named", parts[0], "logger(String) must resolve the KLogger's name to the exact string supplied")
        assertEquals("true", parts[1], "a non-blank explicit name must report non-blank")
        assertEquals("true", parts[2], "the no-backend DirectLoggerFactory path reports INFO enabled by default")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `LambdaProbe -- KotlinLogging logger{} resolves its name from the lambda's own compiled class, not the explicit-string case's name`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinlogging
            import io.github.oshai.kotlinlogging.KotlinLogging
            object LambdaProbe:
              def run: String =
                // Same unrelated classpath-detection crash as NamedProbe (reproduced independent of Kettle
                // via plain Java), sidestepped the same way.
                System.setProperty("kotlin-logging-to-direct", "true")
                val log1 = KotlinLogging.logger("kettle.wave2.named")
                val log2 = KotlinLogging.logger(() => ())
                log2.name + "|" + (log2.name != log1.name).toString() + "|" + (!log2.name.isBlank).toString()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("LambdaProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinLoggingRealLibraryConsumerProofTest] LambdaProbe compile result.success=${result.success}")
        println("[KotlinLoggingRealLibraryConsumerProofTest] LambdaProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinlogging.LambdaProbe",
            "run",
        )
        println("KOTLIN-LOGGING-E2E-LAMBDA: $value")
        val parts = (value as String).split("|")
        // The lambda-class-name-resolution mechanism this probe exists to exercise: resolved from the
        // SCALA lambda's own compiled class (this file's own `LambdaProbe` object enclosing the `() => ()`
        // literal), never from a reified type parameter -- measured directly, not predicted.
        assertEquals("kettle.consumer.kotlinlogging.LambdaProbe", parts[0], "the lambda-resolved name must be this probe's own enclosing compiled class")
        assertEquals("true", parts[1], "the lambda-resolved name must differ from the explicit-string case's name")
        assertEquals("true", parts[2], "the lambda-resolved name must be non-blank")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `SetterGapProbe -- setting KotlinLoggingConfiguration's derived var property from Scala is a pinned, disclosed gap`(
        @TempDir tmp: Path,
    ) {
        // Found incidentally while building NamedProbe/LambdaProbe above, NOT one of this plan's own
        // planned call sites: `io.github.oshai.kotlinlogging.KotlinLoggingConfiguration` is a real Kotlin
        // `object` exposing a mutable `var loggerFactory: KLoggerFactory`. Reading it compiles and runs
        // fine; ASSIGNING it from a real Scala 3 consumer against the real derived jar crashes `scalac`
        // itself with an internal compiler assertion, never a plain -Werror diagnostic -- measured directly,
        // not predicted. Per this milestone's scope override this is disclosed, not fixed; the probes above
        // sidestep it entirely via the library's own plain `kotlin-logging-to-direct` system property
        // instead of this setter. When this tripwire fails the gap is fixed: replace it with a real
        // value-asserted call that reads `KotlinLoggingConfiguration.loggerFactory` after the assignment.
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinlogging
            import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
            import io.github.oshai.kotlinlogging.DirectLoggerFactory
            object SetterGapProbe:
              def run: String =
                KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory
                KotlinLoggingConfiguration.loggerFactory.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")

        // The crash is a scalac INTERNAL COMPILER ASSERTION thrown straight out of compilation itself --
        // not a plain -Werror diagnostic surfaced through ScalaCompileResult.success -- measured directly.
        val thrown = assertThrows(Throwable::class.java) {
            ConsumerJarOracle.compileAgainst(
                mapOf("SetterGapProbe.scala" to src),
                outDir,
                listOf(d.jar) + siblings,
            )
        }
        // scalac's own internal compiler assertion escapes as a bare AssertionError, wrapped by reflection
        // in a java.lang.reflect.InvocationTargetException -- measured directly, not predicted.
        println("KOTLIN-LOGGING-SETTER-GAP: ${thrown.javaClass.name}: ${thrown.message}")
        println("KOTLIN-LOGGING-SETTER-GAP-CAUSE: ${thrown.cause?.javaClass?.name}: ${thrown.cause?.message}")
        assertEquals(java.lang.reflect.InvocationTargetException::class.java, thrown.javaClass)
        assertEquals(AssertionError::class.java, thrown.cause?.javaClass)
        assertTrue(
            thrown.cause?.message?.contains("setter loggerFactory_= entered in object KotlinLoggingConfiguration") == true,
            "expected the exact measured scalac internal-compiler-assertion message; actual: ${thrown.cause?.message}",
        )
    }
}
