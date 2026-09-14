package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 34.1 / 34.1-01 (A1FIX-01) -- the SYNTHETIC RED bar for the "A1 tag-confusion family"
 * (`scala.MatchError: 162` -- dotc's SEMANTIC type reader has no case for TASTY tag 162 (`APPLIEDtpt`),
 * only 161 (`APPLIEDtype`); Kettle's pickler always wrote 162 regardless of position). Drives the REAL
 * production [DerivedJarAssembler] over the plain-kotlinc `a1Fixture` jar (`kettle.a1.Marker`/`Concrete`,
 * 34.1-01 Task 1), never a real third-party library -- the real-library half of this bar is
 * `Http4kConsumerProofTest`'s new `RoutingHttpHandler` probe (Task 3 of this same plan).
 *
 * **POST-34.1-02 STATE: GREEN on all four methods.** 34.1-02 applied the `semantic: Boolean` pickler
 * tag-selection fix (`Scala3TreePickler.kt`'s `identTpt`/`classLevelTypeParam`/`selfAwareCtorParamTpt`
 * flip to the semantic `APPLIEDtype`(161) tag at exactly the three positions real dotc reads via
 * `readType()`) and re-ran this exact class against it, unchanged -- methods 2 and 3, previously RED with
 * the literal `scala.MatchError: 162`, are now measured GREEN, confirmed by the same literal marker now
 * reading `-> ABSENT` in the regenerated evidence transcripts. Methods 1 and 4 are anti-vacuity guards and
 * stay GREEN both before and after the fix.
 * - method 1 (`the a1 fixture jar derives cleanly with both trigger shapes present`) -- derivation health
 *   + anti-vacuity: the bug is malformed EMISSION (both `.tasty` entries ARE present), not a refusal. GREEN
 *   before and after 34.1-02.
 * - method 2 (`a primary-constructor value parameter of an applied generic type no longer crashes the
 *   reader`) -- the `Handshake`/`MediaType` mechanism (`selfAwareCtorParamTpt`'s applied branch). RED
 *   pre-fix with the literal `scala.MatchError: 162`; measured GREEN post-34.1-02, including real JVM
 *   execution (`Concrete(List("a","b","c")).count()` returns 3).
 * - method 3 (`an applied interface in a class's own PARENT position no longer crashes the reader`) -- the
 *   `Wildcard` mechanism (`identTpt`, used by `moduleClass`'s trait-parent list). RED pre-fix at COMPILE
 *   level with the literal `scala.MatchError: 162`; measured GREEN post-34.1-02 at COMPILE level. Real
 *   JVM EXECUTION is RECORDED, NOT hard-asserted -- the same record-not-assert precedent
 *   `Http4kConsumerProofTest`'s Wildcard probe and `OkHttpConsumerProofTest`'s Handshake marker already
 *   establish; measured (34.1-02): the synthetic `Marker`'s own JVM execution succeeds cleanly (`OK
 *   kettle.a1.Marker$@...`), UNLIKE the real `org.http4k.core.Wildcard`, whose own separate, out-of-scope
 *   JVM-execution defect (34.1-CONTEXT.md item 3) is a DIFFERENT failure mode measured by 34.1-02 in
 *   `Http4kConsumerProofTest` (see `evidence/34.1-02-a1-bars-green-scala-3.8.4.txt`, handed to 34.1-04) --
 *   the two mechanisms share the SAME compile-time tag-confusion root cause but do not share this
 *   execution-time symptom.
 * - method 4 (`the a1 fixture probes are not vacuous`) -- anti-vacuity guard for methods 2/3's own probe
 *   sources plus the plain-jar Java-interop fallback. GREEN before and after 34.1-02.
 *
 * Every method records via [A1Evidence] BEFORE asserting (record-before-assert), so a failing assertion
 * never destroys the captured transcript.
 */
class A1FixtureProofTest {
    private val a1FixtureJar: Path =
        Path.of(
            System.getProperty("kettle.a1Fixture.jar")
                ?: error("kettle.a1Fixture.jar is not set -- the test task must inject the fixture jar"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * Derives the `a1Fixture` jar through the REAL production [DerivedJarAssembler], recording -- via
     * [A1Evidence], BEFORE rethrowing -- the Scala matrix leg and either the full stack trace of a thrown
     * `Throwable` or the full derivation report. Identical contract to `Http4kConsumerProofTest`'s own
     * `deriveRecording`.
     */
    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar {
        val outcome =
            runCatching {
                DerivedJarAssembler.assemble(
                    plainJar = a1FixtureJar,
                    classpath = listOf(kotlinStdlibJar),
                    workRoot = tmp.resolve("work"),
                    outJar = tmp.resolve("a1-fixture-derived.jar"),
                )
            }
        val report =
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("a1Fixture.jar = $a1FixtureJar")
                outcome.fold(
                    onSuccess = { d ->
                        appendLine("RESULT: derivation SUCCEEDED")
                        appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                        d.frontEndDiagnostics.forEach { appendLine("  $it") }
                        appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                        d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                        appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                        appendLine(
                            "total .tasty entries in the derived jar = " +
                                "${DerivedTastyInspector.tastyEntries(d.jar).size}",
                        )
                    },
                    onFailure = { e ->
                        appendLine("RESULT: derivation THREW ${e::class.qualifiedName}: ${e.message}")
                        appendLine()
                        appendLine(e.stackTraceToString())
                    },
                )
            }
        A1Evidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 1 -- ANTI-VACUITY GUARD. GREEN before and after 34.1-02: the bug is malformed emission, not a
    // refusal -- both trigger shapes' .tasty entries ARE present and neither is refused by the mapper.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the a1 fixture jar derives cleanly with both trigger shapes present`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-01-a1fixture-derivation")
        val entries = DerivedTastyInspector.tastyEntries(d.jar)

        assertTrue(
            "kettle/a1/Marker.tasty" in entries.keys,
            "expected kettle/a1/Marker.tasty among derived entries; kettle/a1/ entries present: " +
                "${entries.keys.filter { it.startsWith("kettle/a1/") }.sorted()}",
        )
        assertTrue(
            "kettle/a1/Concrete.tasty" in entries.keys,
            "expected kettle/a1/Concrete.tasty among derived entries; kettle/a1/ entries present: " +
                "${entries.keys.filter { it.startsWith("kettle/a1/") }.sorted()}",
        )
        val badRefusals =
            d.mapperUnsupported.filter {
                it.declarationName.contains("Marker") ||
                    it.declarationName.contains("Concrete")
            }
        assertTrue(
            badRefusals.isEmpty(),
            "the A1 bug is malformed EMISSION, not a mapper refusal -- expected NO mapperUnsupported entry " +
                "naming Marker or Concrete. Offending entries: ${badRefusals.map { it.render() }}",
        )
        assertTrue(
            d.mapperUnsupported.all { it.location.fileName != "<unknown>" } &&
                d.frontEndDiagnostics.all { it.location.fileName != "<unknown>" },
            "every diagnostic that does exist must be LOCATED (never unlocated): " +
                "mapperUnsupported=${d.mapperUnsupported.map { it.render() }} " +
                "frontEndDiagnostics=${d.frontEndDiagnostics}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 2 -- the Handshake/MediaType mechanism (selfAwareCtorParamTpt's applied branch). RED pre-fix,
    // measured GREEN post-34.1-02 (see evidence/34.1-02-a1-bars-green-scala-3.8.4.txt).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a primary-constructor value parameter of an applied generic type no longer crashes the reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-01-a1fixture-concrete-ctor-param")
        val src =
            """
            package kettle.consumer.a1

            object ConcreteConsumer {
              def run(): Int = new kettle.a1.Concrete(java.util.List.of("a", "b", "c")).count()
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("ConcreteConsumer.scala" to src),
                tmp.resolve("out-concrete"),
                listOf(d.jar),
            )
        val hasMatchError162 = result.output.contains("scala.MatchError: 162")

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        A1Evidence.record(
            "34.1-01-a1fixture-concrete-ctor-param-compile",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine(
                    "MARKER: scala.MatchError: 162 reading kettle/a1/Concrete.tasty -> " +
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- RED by design pre-fix (34.1-01); " +
                        "flipped GREEN by 34.1-02's pickler fix",
                )
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            result.success,
            "expected referencing kettle.a1.Concrete's primary-ctor applied List<String> value parameter to " +
                "compile on Scala ${ScalaOracle.scalaVersion} after the A1 fix (RED by design pre-fix -- " +
                "34.1-02 flips this GREEN). Output:\n${result.output}",
        )
        assertEquals(
            3,
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-concrete"),
                "kettle.consumer.a1.ConcreteConsumer",
                "run",
            ),
            "expected real JVM execution of Concrete(List(\"a\",\"b\",\"c\")).count() to return 3",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 3 -- the Wildcard mechanism (identTpt, applied trait-parent position). RED pre-fix at COMPILE
    // level, measured GREEN post-34.1-02 at COMPILE level (see evidence/34.1-02-a1-bars-green-scala-3.8.4.txt).
    // JVM execution is RECORDED, NOT hard-asserted -- and (measured, 34.1-02) succeeds cleanly for the
    // synthetic Marker, unlike the real org.http4k.core.Wildcard's own separate, out-of-scope
    // JVM-execution defect.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `an applied interface in a class's own PARENT position no longer crashes the reader`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "34.1-01-a1fixture-marker-parent-position")
        // MEASURED (this plan): a bare `.toString` selector on Marker's singleton type degrades to dotc's
        // implicit-extension-method fallback ("Required: ?{ toString: ? }") WITHOUT forcing full base-class
        // resolution -- it never reaches the literal `scala.MatchError: 162`. An EXPLICIT upcast to AnyRef
        // forces dotc to fully resolve Marker's own base classes (the SAME two-different-reference-forms
        // nuance Http4kConsumerProofTest's own real Wildcard probe already documents: "the literal
        // scala.MatchError: 162 only surfaces on an EXPLICIT upcast ... ; a plain .toString reference instead
        // degrades to dotc's implicit-extension-method fallback").
        val src =
            """
            package kettle.consumer.a1

            object MarkerConsumer {
              def run(): String = (kettle.a1.Marker: AnyRef).toString
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("MarkerConsumer.scala" to src),
                tmp.resolve("out-marker"),
                listOf(d.jar),
            )
        val hasMatchError162 = result.output.contains("scala.MatchError: 162")

        // Real JVM execution is RECORDED, NOT hard-asserted -- org.http4k.core.Wildcard's own JVM-execution
        // IncompatibleClassChangeError (34.1-CONTEXT.md item 3) is explicitly OUT of scope for this phase
        // and the synthetic Marker (the SAME identTpt-applied-trait-parent mechanism) may reproduce it.
        val executionOutcome =
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped),
                    tmp.resolve("out-marker"),
                    "kettle.consumer.a1.MarkerConsumer",
                    "run",
                )
            }
        val executionMarker =
            executionOutcome.fold(
                onSuccess = { v -> "OK $v" },
                onFailure = { e -> "THREW ${e::class.qualifiedName}: ${e.message}" },
            )

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        A1Evidence.record(
            "34.1-01-a1fixture-marker-parent-position-compile",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine(
                    "MARKER: scala.MatchError: 162 reading kettle/a1/Marker.tasty -> " +
                        "${if (hasMatchError162) "PRESENT" else "ABSENT"} -- RED by design pre-fix (34.1-01); " +
                        "flipped GREEN by 34.1-02's pickler fix (COMPILE level only)",
                )
                appendLine("MARKER: Marker JVM execution -> $executionMarker")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertTrue(
            result.success,
            "expected referencing kettle.a1.Marker (applied trait-parent position, the SAME mechanism as " +
                "org.http4k.core.Wildcard) to compile on Scala ${ScalaOracle.scalaVersion} after the A1 fix " +
                "(RED by design pre-fix -- 34.1-02 flips this GREEN at compile level). Output:\n${result.output}",
        )
        println(
            "[A1FixtureProofTest] Marker JVM execution on Scala ${ScalaOracle.scalaVersion}: $executionMarker " +
                "(RECORDED, not hard-asserted -- see class KDoc / 34.1-CONTEXT.md item 3)",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 4 -- ANTI-VACUITY GUARD for methods 2/3's own probe sources plus the plain-jar Java-interop
    // fallback. GREEN before and after 34.1-02.
    // ---------------------------------------------------------------------------------------------------
    @Test
    fun `the a1 fixture probes are not vacuous`() {
        val concreteProbeSrc =
            """
            package kettle.consumer.a1

            object ConcreteConsumer {
              def run(): Int = new kettle.a1.Concrete(java.util.List.of("a", "b", "c")).count()
            }
            """.trimIndent()
        val markerProbeSrc =
            """
            package kettle.consumer.a1

            object MarkerConsumer {
              def run(): String = (kettle.a1.Marker: AnyRef).toString
            }
            """.trimIndent()
        val plainJarHasMarker =
            ZipFile(a1FixtureJar.toFile()).use { it.getEntry("kettle/a1/Marker.class") != null }
        val plainJarHasConcrete =
            ZipFile(a1FixtureJar.toFile()).use { it.getEntry("kettle/a1/Concrete.class") != null }

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        A1Evidence.record(
            "34.1-01-a1fixture-anti-vacuity",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine(
                    "concreteProbeSrc names kettle.a1.Concrete = ${concreteProbeSrc.contains("kettle.a1.Concrete")}",
                )
                appendLine("markerProbeSrc names kettle.a1.Marker = ${markerProbeSrc.contains("kettle.a1.Marker")}")
                appendLine("plain a1Fixture jar has kettle/a1/Marker.class = $plainJarHasMarker")
                appendLine("plain a1Fixture jar has kettle/a1/Concrete.class = $plainJarHasConcrete")
            },
        )

        assertTrue(
            concreteProbeSrc.contains("kettle.a1.Concrete"),
            "method 2's probe source must literally name kettle.a1.Concrete",
        )
        assertTrue(
            markerProbeSrc.contains("kettle.a1.Marker"),
            "method 3's probe source must literally name kettle.a1.Marker",
        )
        assertTrue(
            plainJarHasMarker,
            "the plain (underived) a1Fixture jar must carry kettle/a1/Marker.class -- the Java-interop " +
                "fallback is intact either way",
        )
        assertTrue(
            plainJarHasConcrete,
            "the plain (underived) a1Fixture jar must carry kettle/a1/Concrete.class -- the Java-interop " +
                "fallback is intact either way",
        )
    }
}
