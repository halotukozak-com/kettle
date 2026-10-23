package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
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
            // out-of-scope SLF4J/Logback bridge classes (per the milestone's locked Scope Decision): those
            // bridge classes' own members can share a bare name with KLogger's accessors (e.g.
            // `Slf4jMarker.getName`), so the location field tells them apart.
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
