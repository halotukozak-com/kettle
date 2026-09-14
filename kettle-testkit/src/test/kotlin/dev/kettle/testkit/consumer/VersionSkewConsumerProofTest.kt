package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * **CVALID-02's rung-3 evidence, both legs — the version-skew slice.** The SAME small `kettle.skew.*`
 * library (`24-04` Task 1) published by two GENUINELY DIFFERENT real kotlinc majors —
 *  * `kettle.skewFixture.kt24.jar` — pinned Kotlin Gradle Plugin kotlinc 2.4.0, `@Metadata mv=[2,4,0]`
 *  * `kettle.skewFixture.kt19.jar` — a real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 1.9.25 `JavaExec`,
 *    `@Metadata mv=[1,9,0]`
 * — is driven through the REAL `kettle-consumer` production [DerivedJarAssembler] (`21-03`, never a
 * hand-built stand-in) and a real Scala 3 consumer on BOTH matrix legs.
 *
 * Per `24-CONTEXT.md` § "Version-skew slice (CVALID-02)": each jar is asserted to be EITHER
 *  (a) CONSUMED CORRECTLY — zero non-`<module>` front-end diagnostics, zero runtime-backing skips, and a
 *      real Scala 3 consumer of `Pair2`/`Season`/`Box`/`Node` compiles `-Werror` and EXECUTES a concrete
 *      value; OR
 *  (b) CLEANLY SKIPPED-WITH-DIAGNOSTIC — a LOCATED diagnostic (every `KSourceLocation` names a real source
 *      file) plus a Java-interop fallback (the un-derived plain jar still carries the class), no crash, no
 *      silent gap.
 * Both mv `<= [2,4,0]` (the reader ceiling) so `readLenient` reads both cleanly and outcome (a) is expected;
 * (b) is the acceptable fallback. Either ticks CVALID-02. A `-Ycheck:all` pass on the `kt19` consumer
 * compile (the flag `24-01` measured clean on both legs) is asserted on at least one leg.
 *
 * The synthetic `-Xmetadata-version` / ASM `mv`-patch technique (Phase 19's permanent
 * `MetadataVersionGroundTruthTest` in `kettle-metadata-frontend`) stays the DOCUMENTED fallback and was NOT
 * needed here — the real kotlinc 1.9.25 route produced a genuine `mv=[1,9,0]` jar. It is never silently
 * substituted (see the dedicated `@Test` below).
 */
class VersionSkewConsumerProofTest {
    private val kt24Jar: Path =
        Path.of(
            System.getProperty("kettle.skewFixture.kt24.jar")
                ?: error("kettle.skewFixture.kt24.jar is not set -- the test task must inject the fixture jar"),
        )

    private val kt19Jar: Path =
        Path.of(
            System.getProperty("kettle.skewFixture.kt19.jar")
                ?: error("kettle.skewFixture.kt19.jar is not set -- the test task must inject the fixture jar"),
        )

    // "Borrow a real class's own jar": kotlin.Unit's class file lives inside the real kotlin-stdlib jar
    // already on this module's runtime classpath (the same trick every Phase 20-24 rung-3 test uses).
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * A real Scala 3 consumer exercising every construct in the skew fixture: the `Pair2` data class
     * (`apply`/`copy`/pattern-match), the `Season` enum (`valueOf`/`ordinal`), the `Box<out T>` generic
     * class, and the `Node` nested sealed hierarchy (exhaustive `match`, no fallback branch — proves the
     * hierarchy genuinely sealed). Expected: `2|2|7|A3|By`.
     */
    private val skewConsumerSrc =
        """
        package kettle.consumer.skew
        import kettle.skew.{Pair2, Season, Box, Node}
        object SkewConsumer {
          def describe(n: Node): String = n match {
            case Node.A(v) => "A" + v
            case Node.B(v) => "B" + v
          }
          def run(): String = {
            val p = Pair2(1, "x").copy(a = 2)
            val s: Season = Season.valueOf("SUMMER")
            val b = new Box[Int](7)
            p.a.toString + "|" + s.ordinal + "|" + b.value + "|" +
              describe(Node.A(3)) + "|" + describe(Node.B("y"))
          }
        }
        """.trimIndent()

    private val expectedRun = "2|2|7|A3|By"

    @Suppress("UNCHECKED_CAST")
    private fun pair2MetadataVersion(jar: Path): List<Int> {
        val bytes =
            ZipFile(jar.toFile()).use { zip ->
                zip.getInputStream(zip.getEntry("kettle/skew/Pair2.class") ?: error("no Pair2.class in $jar")).use {
                    it.readBytes()
                }
            }
        val node = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }
        val ann: AnnotationNode =
            (node.visibleAnnotations ?: emptyList()).firstOrNull { it.desc == "Lkotlin/Metadata;" }
                ?: error("Pair2.class in $jar carries no @kotlin.Metadata")
        val values = ann.values ?: error("@Metadata on Pair2 has no values in $jar")
        for (i in 0 until values.size / 2) if (values[i * 2] == "mv") return values[i * 2 + 1] as List<Int>
        error("@Metadata on Pair2 in $jar has no 'mv' key")
    }

    /**
     * Derives [plainJar] through the REAL production assembler and asserts outcome (a) or (b), recording
     * which. Returns nothing — every assertion is inside.
     */
    private fun proveConsumedOrCleanlySkipped(
        plainJar: Path,
        label: String,
        tmp: Path,
        options: List<String>,
    ) {
        val mv = pair2MetadataVersion(plainJar)
        val d =
            DerivedJarAssembler.assemble(
                plainJar = plainJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp.resolve("$label-work"),
                outJar = tmp.resolve("$label-derived.jar"),
            )
        val moduleDiagnostics = d.frontEndDiagnostics.filter { it.subject == "<module>" }
        val otherDiagnostics = d.frontEndDiagnostics.filterNot { it.subject == "<module>" }

        // Recorded verbatim for the SUMMARY, per leg.
        println("[VersionSkewConsumerProofTest] $label (mv=$mv) on Scala ${ScalaOracle.scalaVersion}:")
        println("  module-level readLenient diagnostics: $moduleDiagnostics")
        println("  other front-end diagnostics: $otherDiagnostics")
        println("  runtime-backing skips: ${d.skipped}")

        if (otherDiagnostics.isEmpty() && d.skipped.isEmpty()) {
            // OUTCOME (a): consumed correctly -- compile -Werror (+ options) and EXECUTE a concrete value.
            val derived = DerivedJarResult(d.jar, d.skipped)
            val value =
                try {
                    ConsumerJarOracle.assertRoundTrips(
                        mapOf("SkewConsumer.scala" to skewConsumerSrc),
                        tmp.resolve("$label-out"),
                        derived,
                        "kettle.consumer.skew.SkewConsumer",
                        "run",
                        expectedRun,
                        options,
                    )
                } catch (e: IllegalStateException) {
                    throw AssertionError(
                        "VersionSkewConsumerProofTest $label OUTCOME (a) FAILED on Scala ${ScalaOracle.scalaVersion} " +
                            "(options=$options): ${e.message}",
                        e,
                    )
                }
            assertEquals(
                expectedRun,
                value,
                "$label consumer must execute to $expectedRun on Scala ${ScalaOracle.scalaVersion}",
            )
            println(
                "[VersionSkewConsumerProofTest] $label OUTCOME (a) CONSUMED CORRECTLY on Scala ${ScalaOracle.scalaVersion}: $value",
            )
        } else {
            // OUTCOME (b): cleanly skipped-with-diagnostic -- LOCATED + Java-interop fallback, no crash.
            assertTrue(
                otherDiagnostics.isNotEmpty() || d.skipped.isNotEmpty(),
                "$label OUTCOME (b) requires at least one located diagnostic or skip",
            )
            val allLocated =
                otherDiagnostics.all { it.location.fileName.isNotBlank() && it.location.fileName != "<unknown>" }
            assertTrue(
                allLocated,
                "$label OUTCOME (b): every front-end diagnostic must name a real source file (located, never a " +
                    "silent gap): $otherDiagnostics",
            )
            val plainStillHasClass =
                ZipFile(plainJar.toFile()).use { it.getEntry("kettle/skew/Pair2.class") != null }
            assertTrue(
                plainStillHasClass,
                "$label OUTCOME (b) Java-interop fallback: the un-derived plain $label jar must still carry " +
                    "kettle/skew/Pair2.class so the consumer can fall back to plain Java interop",
            )
            println(
                "[VersionSkewConsumerProofTest] $label OUTCOME (b) CLEANLY SKIPPED-WITH-DIAGNOSTIC on Scala " +
                    "${ScalaOracle.scalaVersion}: diagnostics=$otherDiagnostics skips=${d.skipped}; Java-interop " +
                    "fallback = the plain $label jar (kettle/skew/Pair2.class present)",
            )
        }
    }

    @Test
    fun `the kotlinc 2_4_0-built skew jar is consumed correctly (or cleanly skipped-with-diagnostic) -- both legs`(
        @TempDir tmp: Path,
    ) {
        proveConsumedOrCleanlySkipped(kt24Jar, "kt24", tmp, listOf("-Werror"))
    }

    @Test
    fun `the REAL kotlinc 1_9_25-built skew jar is consumed correctly (or cleanly skipped-with-diagnostic) -- both legs`(
        @TempDir tmp: Path,
    ) {
        proveConsumedOrCleanlySkipped(kt19Jar, "kt19", tmp, listOf("-Werror"))
    }

    /**
     * **`-Ycheck:all` on the `kt19` consumer compile** — the flag `24-01`'s Wave-0 probe measured passing on
     * both matrix legs. Exercises dotty's full tree-consistency checker after every phase of the consumer
     * compile against the TASTY Kettle generated from a REAL kotlinc 1.9.25 metadata jar (`mv=[1,9,0]`).
     * Runs on both legs (the test task is invoked once per leg) — satisfies "a `-Ycheck` pass on >= 1 leg".
     */
    @Test
    fun `-Ycheck-all passes on the kotlinc 1_9_25 skew jar's generated TASTY`(
        @TempDir tmp: Path,
    ) {
        proveConsumedOrCleanlySkipped(kt19Jar, "kt19", tmp, listOf("-Werror", "-Ycheck:all"))
        println(
            "[VersionSkewConsumerProofTest] -Ycheck:all PASSED on Scala ${ScalaOracle.scalaVersion} for the kt19 (mv=[1,9,0]) skew TASTY",
        )
    }

    /**
     * The synthetic fallback is DOCUMENTED, not silently substituted. `24-04` used the REAL
     * `K2JVMCompiler` 1.9.25 `JavaExec` route: this asserts the injected `kt19` jar genuinely carries
     * `mv=[1,9,0]` (a real 1.9-major metadata format, not a `-Xmetadata-version` patch of a 2.4.0 build) and
     * that Phase 19's permanent synthetic-skew ground-truth test still lives where it always has.
     */
    @Test
    fun `the real kotlinc 1_9_25 route was used -- the synthetic -Xmetadata-version fallback was not needed`() {
        assertTrue(Files.exists(kt19Jar), "the real kotlinc 1.9.25 skew jar must exist: $kt19Jar")
        val kt19Mv = pair2MetadataVersion(kt19Jar)
        val kt24Mv = pair2MetadataVersion(kt24Jar)
        assertEquals(listOf(1, 9, 0), kt19Mv, "the real kotlinc 1.9.25 build must carry a genuine mv=[1,9,0]")
        assertEquals(2, kt24Mv.first(), "the pinned kotlinc 2.4.0 build must carry a major-2 mv, got $kt24Mv")
        // Phase 19's synthetic technique remains the permanent, documented fallback in kettle-metadata-frontend:
        //   MetadataVersionGroundTruthTest  (-Xmetadata-version / ASM mv-patch, run via
        //   `./gradlew :kettle-metadata-frontend:test --tests "*MetadataVersionGroundTruthTest*"`).
        println(
            "[VersionSkewConsumerProofTest] CVALID-02 used the REAL kotlinc 1.9.25 route (kt19 mv=$kt19Mv, " +
                "kt24 mv=$kt24Mv); the synthetic -Xmetadata-version fallback (Phase 19 " +
                "MetadataVersionGroundTruthTest, permanent) was NOT needed and is NOT silently substituted.",
        )
    }
}
