package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Phase 30 / CORRUPT-01 + CORRUPT-02, ROADMAP Phase 30 SC3 + SC4 -- the REAL-LIBRARY half of the phase's
 * regression bar (the synthetic half is `CorruptedClassfileFixtureTest`, 30-01; per 30-CONTEXT.md both are
 * required, neither substitutes for the other). Drives the REAL production [DerivedJarAssembler] over the
 * REAL published, unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` resolved from Maven Central
 * (`okhttpProbe`, 30-01) -- nothing in this project builds OkHttp. Root cause and fix mechanism are
 * established in `30-RESEARCH.md` with HIGH confidence; this file is the committed, re-runnable proof, not
 * a re-investigation.
 *
 * **EXPECTED STATE UNTIL 30-03's FIX LANDS: this class is RED.** The derivation-health test
 * (`the real okhttp-jvm jar derives and contains all three ABSTRACT-terminated tasty entries`) PASSES both
 * before and after the fix -- it only proves the real jar derives and still carries the hazard-shaped
 * entries 30-RESEARCH.md measured. The whole-jar sweep and the three-class load/execute probe FAIL until
 * `TastyFileWriter`/`NameTableWriter` gain their trailing zero-length `KettlePadding` section (30-03); the
 * probe fails with exactly the root-caused
 * `ArrayIndexOutOfBoundsException: Index N out of bounds for length N` signature (`N` == the crashing
 * `.tasty` entry's own byte length), reproduced from this repository's own test suite for the first time.
 */
class OkHttpConsumerProofTest {
    /**
     * The resolved OkHttp file list (`okhttpProbe`, 30-01 Task 1): `okhttp-jvm-5.5.0.jar`,
     * `okio-jvm-3.18.1.jar`, `kotlin-stdlib-2.4.0.jar`, and `kotlin-stdlib`'s own transitive
     * `org.jetbrains:annotations` jar. Split exactly the way `ArrowConsumerProofTest` splits
     * `kettle.arrowCore.files`. Recorded verbatim for the SUMMARY.
     */
    private val okhttpFiles: List<Path> =
        (
            System.getProperty("kettle.okhttpJvm.files")
                ?: error("kettle.okhttpJvm.files is not set -- the test task must inject the resolved OkHttp file list")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val okhttpJvmJar: Path =
        okhttpFiles.singleOrNull { it.fileName.toString().startsWith("okhttp-jvm") }
            ?: error("expected exactly one okhttp-jvm-*.jar in the resolved OkHttp file list: $okhttpFiles")

    /** okio-jvm, kotlin-stdlib and stdlib's own annotations jar -- resolve-only classpath, NEVER a plainJar
     *  under test (only okhttp-jvm is derived, mirroring `ArrowConsumerProofTest`'s own arrow-core-only rule). */
    private val okhttpSiblingJars: List<Path> = okhttpFiles.filterNot { it == okhttpJvmJar }

    private val abstractTerminatedEntries: List<String> =
        listOf(
            "okhttp3/WebSocketListener.tasty",
            "okhttp3/internal/concurrent/Task.tasty",
            "okhttp3/internal/dns/MemoryCache.tasty",
        )

    /**
     * Derives the real, unmodified `okhttp-jvm` jar through the REAL production [DerivedJarAssembler].
     *
     * It deliberately does NOT assert `frontEndDiagnostics`/`skipped` are empty: OkHttp's real surface is
     * far larger than this phase's `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` scope, and
     * 30-RESEARCH.md step 2 already MEASURED the real derivation at `patched=130 created=0 backed=186
     * skipped=261` -- a non-empty skip list is expected and out of scope (the same honest framing
     * `ArrowConsumerProofTest`'s own top-level KDoc uses for Arrow). What this phase owns is that no derived
     * `.tasty` crashes the reader; that is what the tests below assert.
     */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = okhttpJvmJar,
        classpath = okhttpSiblingJars,
        workRoot = tmp.resolve("okhttp-work"),
        outJar = tmp.resolve("okhttp-jvm-derived.jar"),
    )

    /** Normalises dotc's two-line AIOOBE render
     *  (`...ArrayIndexOutOfBoundsException\n  Index N out of bounds for length N`) back to 30-RESEARCH.md's
     *  single-line canonical form; `null` when the compiler output carries no such exception. */
    private fun rootCausedSignature(output: String): String? =
        Regex("""ArrayIndexOutOfBoundsException\s*:?\s*Index (\d+) out of bounds for length (\d+)""")
            .find(output)
            ?.let { m ->
                "ArrayIndexOutOfBoundsException: Index ${m.groupValues[1]} out of bounds for length ${m.groupValues[2]}"
            }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real okhttp-jvm jar derives and contains all three ABSTRACT-terminated tasty entries`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val entries = DerivedTastyInspector.tastyEntries(d.jar)

        val report =
            buildString {
                appendLine("Scala ${ScalaOracle.scalaVersion}")
                appendLine("resolved kettle.okhttpJvm.files:")
                okhttpFiles.forEach { appendLine("  $it") }
                appendLine("derived plainJar: $okhttpJvmJar")
                appendLine("frontEndDiagnostics.size = ${d.frontEndDiagnostics.size}")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("skipped.size = ${d.skipped.size}")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("report.patched.size = ${d.report.patched.size}")
                appendLine("report.created.size = ${d.report.created.size}")
                appendLine("report.alreadyAttributed.size = ${d.report.alreadyAttributed.size}")
                appendLine("report.runtimeBacking.backed.size = ${d.report.runtimeBacking.backed.size}")
                appendLine("report.runtimeBacking.skipped.size = ${d.report.runtimeBacking.skipped.size}")
                appendLine("mapperUnsupported = ${d.mapperUnsupported}")
                appendLine("total .tasty entries in the derived jar = ${entries.size}")
            }
        println("[OkHttpConsumerProofTest] real okhttp-jvm derivation report:\n$report")
        CorruptEvidence.record("30-02-okhttp-derivation", report)

        val present = abstractTerminatedEntries.filter { it in entries.keys }
        assertEquals(
            abstractTerminatedEntries.toSet(),
            present.toSet(),
            "expected the derived jar to contain all three ABSTRACT-terminated entries 30-RESEARCH.md " +
                "step 9 measured. Derived .tasty key set size = ${entries.size}; okhttp3/ entries present: " +
                "${entries.keys.filter { it.startsWith("okhttp3/") }.sorted()}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `every derived tasty in the real okhttp-jvm jar carries the trailing zero-length KettlePadding section`(
        @TempDir tmp: Path,
    ) {
        val entries = DerivedTastyInspector.tastyEntries(derive(tmp).jar)

        val abstractTerminated = entries.filterValues { DerivedTastyInspector.astsLastByte(it) == 0x09 }
        val abstractTerminatedReport =
            buildString {
                appendLine("Scala ${ScalaOracle.scalaVersion}")
                appendLine("total derived .tasty entries (SC4 denominator) = ${entries.size}")
                appendLine("ABSTRACT-terminated (.tasty whose ASTs section ends on 0x09 == TastyFormat.ABSTRACT):")
                appendLine("count = ${abstractTerminated.size}")
                abstractTerminated.keys.sorted().forEach { key ->
                    appendLine("  $key -- ${abstractTerminated.getValue(key).size} bytes")
                }
            }
        println("[OkHttpConsumerProofTest] SC4 whole-jar sweep:\n$abstractTerminatedReport")
        CorruptEvidence.record("30-02-okhttp-abstract-terminated", abstractTerminatedReport)

        assertTrue(
            abstractTerminated.size >= 3,
            "expected at least the three ABSTRACT-terminated entries 30-RESEARCH.md step 9 measured " +
                "($abstractTerminatedEntries) so this SC4 guard can never go vacuous; found " +
                "${abstractTerminated.keys.sorted()} out of ${entries.size} total .tasty entries",
        )
        abstractTerminatedEntries.forEach { name ->
            assertTrue(
                name in abstractTerminated.keys,
                "expected $name to still be ABSTRACT-terminated in the derived ASTs section; " +
                    "actual ABSTRACT-terminated set: ${abstractTerminated.keys.sorted()}",
            )
        }

        val sectionViolations =
            entries.entries
                .mapNotNull { (name, bytes) ->
                    val frames = DerivedTastyInspector.sections(bytes)
                    val names = frames.map { it.name }
                    val trailingLen = frames.lastOrNull()?.byteLength
                    if (names != listOf("ASTs", "KettlePadding") || trailingLen != 0) {
                        "$name -> sections=$names trailingByteLength=$trailingLen"
                    } else {
                        null
                    }
                }.sorted()
        assertTrue(
            sectionViolations.isEmpty(),
            "30-03's fix must give EVERY derived .tasty exactly [ASTs, KettlePadding] with a zero-length " +
                "trailing section. ${sectionViolations.size} of ${entries.size} entries violate that:\n" +
                sectionViolations.joinToString("\n"),
        )

        val stillAbstractTerminated =
            entries.filterValues { (it.last().toInt() and 0xFF) == 0x09 }.keys.sorted()
        assertTrue(
            stillAbstractTerminated.isEmpty(),
            "no derived .tasty file's FINAL byte may be 0x09 (the physical-EOF-on-ABSTRACT hazard " +
                "30-RESEARCH.md root-caused); these still end on 0x09: $stillAbstractTerminated",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `real scalac loads and executes all three ABSTRACT-terminated okhttp classes`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = okhttpSiblingJars)
        val src =
            """
            package kettle.consumer.okhttp

            object OkHttpAbstractTerminatedConsumer {
              def run(): String =
                classOf[okhttp3.WebSocketListener].getName + "|" +
                classOf[okhttp3.internal.concurrent.Task].getName + "|" +
                // MemoryCache is generic (`abstract class MemoryCache<K, V>`); classOf needs wildcard
                // type arguments. `.getName` still returns the erased binary name.
                classOf[okhttp3.internal.dns.MemoryCache[?, ?]].getName
            }
            """.trimIndent()

        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("OkHttpAbstractTerminatedConsumer.scala" to src),
                tmp.resolve("out-three"),
                listOf(d.jar) + okhttpSiblingJars,
            )
        val signature = rootCausedSignature(result.output)
        CorruptEvidence.record(
            "30-02-okhttp-three-class-probe",
            buildString {
                appendLine("Scala ${ScalaOracle.scalaVersion}")
                appendLine(
                    "probe classes: okhttp3.WebSocketListener | okhttp3.internal.concurrent.Task | okhttp3.internal.dns.MemoryCache",
                )
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${signature ?: "<not matched>"}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && signature == null) {
            throw AssertionError(
                "OkHttpConsumerProofTest three-class probe FAILED on Scala ${ScalaOracle.scalaVersion} for a " +
                    "reason OTHER than the root-caused ArrayIndexOutOfBoundsException -- this phase's " +
                    "reproduction may not be the one it owns. STOP and investigate.\n\nFull output:\n${result.output}",
            )
        }
        assertTrue(
            result.success,
            "expected the three-class probe to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Pre-30-03 this is the required Wave-0 RED with the root-caused signature: " +
                "${signature ?: "<not matched>"}\n\nFull output:\n${result.output}",
        )
        assertEquals(
            "okhttp3.WebSocketListener|okhttp3.internal.concurrent.Task|okhttp3.internal.dns.MemoryCache",
            ConsumerJarOracle.run(
                derived,
                tmp.resolve("out-three"),
                "kettle.consumer.okhttp.OkHttpAbstractTerminatedConsumer",
                "run",
            ),
            "expected real JVM execution to return the three fully-qualified names joined by '|' on Scala " +
                "${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * The ORIGINAL reported trigger (`project_kettle_engine_gaps_from_examples` finding #5): merely
     * referencing `okhttp3.OkHttpClient.Builder` transitively touches `okhttp3.WebSocketListener` and
     * crashes the classfile reader. This test pins EXACTLY the corruption class CORRUPT-01/02 own -- no
     * `ArrayIndexOutOfBoundsException`, no diagnostic naming `WebSocketListener`, no "is broken" -- with
     * three unconditional `assertFalse`s.
     *
     * 30-RESEARCH.md Open Question 2 measured a SEPARATE, pre-existing `scala.MatchError: 162`
     * (`APPLIEDtpt`) on `okhttp3/Handshake.tasty`, which sits in `OkHttpClient.Builder().build()`'s own
     * reachable closure -- `APPLIEDtpt`/162, the SAME A1 tag-confusion family as Phase 31's `Wildcard` and
     * Phase 32's `okhttp3.MediaType`, routed to v1.5/Phase 34.1. FIXED by v1.4 Phase 34.1 (A1FIX-01): this
     * marker flipping `PRESENT -> ABSENT` is Handshake's own rung-3 real-library proof, and is now
     * hard-asserted below (a strengthening, not a weakening -- CORRUPT-01/02's own three unconditional
     * `assertFalse`s are untouched). The compile half (`result.success`) is likewise promoted to a hard
     * `assertTrue` (34.1-03's sweep MEASURED it succeeding), and the JVM-execution round trip -- previously
     * guarded behind `if (result.success)` only because compilation was not yet guaranteed -- is now
     * unconditional too, a strict superset of the prior bar, never less.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `referencing OkHttpClient Builder no longer crashes the classfile reader`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src =
            """
            package kettle.consumer.okhttp

            object OkHttpBuilderConsumer {
              def run(): String = {
                val client = new okhttp3.OkHttpClient.Builder().build()
                if (client eq null) "null" else "ok"
              }
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("OkHttpBuilderConsumer.scala" to src),
                tmp.resolve("out-builder"),
                listOf(d.jar) + okhttpSiblingJars,
            )

        val hasAioobe = result.output.contains("ArrayIndexOutOfBoundsException")
        val namesWebSocketListener = result.output.contains("WebSocketListener")
        val hasIsBroken = result.output.contains("is broken")
        val hasMatchError162 =
            result.output.contains("scala.MatchError: 162") ||
                result.output.contains("MatchError") || result.output.contains("Handshake")

        // Recording MUST happen before any assertion, so a failing assertion never destroys the evidence.
        CorruptEvidence.record(
            "30-02-okhttp-builder-probe",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine()
                appendLine("compiled Scala source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine("MARKER: ArrayIndexOutOfBoundsException -> ${if (hasAioobe) "PRESENT" else "ABSENT"}")
                appendLine("MARKER: WebSocketListener -> ${if (namesWebSocketListener) "PRESENT" else "ABSENT"}")
                appendLine("MARKER: is broken -> ${if (hasIsBroken) "PRESENT" else "ABSENT"}")
                appendLine(
                    "MARKER: scala.MatchError: 162 / Handshake -> ${if (hasMatchError162) "PRESENT" else "ABSENT"} " +
                        "-- FIXED by v1.4 Phase 34.1 (A1FIX-01); this marker flipping PRESENT -> ABSENT is " +
                        "Handshake's own rung-3 proof",
                )
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        assertFalse(
            result.output.contains("ArrayIndexOutOfBoundsException"),
            "CORRUPT-01's own crash class must be gone. Full output:\n${result.output}",
        )
        assertFalse(
            result.output.contains("WebSocketListener"),
            "no diagnostic may name WebSocketListener any more (SC3's named class). Full output:\n${result.output}",
        )
        assertFalse(
            result.output.contains("is broken"),
            "no classfile/TASTY reader may report a broken file. Full output:\n${result.output}",
        )
        assertTrue(
            result.success,
            "MEASURED 34.1-03: referencing okhttp3.OkHttpClient.Builder now compiles -Werror on Scala " +
                "${ScalaOracle.scalaVersion} -- the okhttp3/Handshake APPLIEDtpt/162 blocker is fixed (v1.4 " +
                "Phase 34.1, A1FIX-01).\n\n${result.output}",
        )
        assertFalse(
            hasMatchError162,
            "MEASURED 34.1-02 (A1FIX-01): the okhttp3/Handshake APPLIEDtpt/162 crash must be ABSENT.\n\n${result.output}",
        )

        println(
            "[OkHttpConsumerProofTest] OkHttpClient.Builder probe on Scala ${ScalaOracle.scalaVersion}: " +
                "success=${result.success} errorCount=${result.errorCount}; " +
                "MatchError-162/Handshake present=${
                    result.output.contains(
                        "MatchError",
                    ) || result.output.contains("Handshake")
                }",
        )

        // Promoted from a conditional to an unconditional hard assertion (a strict superset of the prior
        // bar, never less): 34.1-03's sweep MEASURED the compile succeeding, so real JVM execution is now
        // guaranteed to run, not merely attempted.
        assertEquals(
            "ok",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = okhttpSiblingJars),
                tmp.resolve("out-builder"),
                "kettle.consumer.okhttp.OkHttpBuilderConsumer",
                "run",
            ),
            "expected new okhttp3.OkHttpClient.Builder().build() to execute to \"ok\" on Scala " +
                "${ScalaOracle.scalaVersion}",
        )
    }
}
