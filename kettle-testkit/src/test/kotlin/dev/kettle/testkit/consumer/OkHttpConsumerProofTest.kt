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
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(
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
            ?.let { m -> "ArrayIndexOutOfBoundsException: Index ${m.groupValues[1]} out of bounds for length ${m.groupValues[2]}" }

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
                classOf[okhttp3.internal.dns.MemoryCache].getName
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
                appendLine("probe classes: okhttp3.WebSocketListener | okhttp3.internal.concurrent.Task | okhttp3.internal.dns.MemoryCache")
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
}
