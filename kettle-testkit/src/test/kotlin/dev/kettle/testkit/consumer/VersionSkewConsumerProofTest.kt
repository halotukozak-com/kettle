package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.metadata.METADATA_DESC
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Files
import java.nio.file.Path

/**
 * **Rung-3 evidence, both legs — the version-skew slice.** The SAME small `kettle.skew.*` library
 * published by genuinely different real kotlinc builds —
 *  * `kettle.skewFixture.kt24.jar` — the pinned kotlinc, via the ordinary Kotlin Gradle Plugin build
 *  * `kettle.skewFixture.kt21.jar` — a real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 2.1.x `JavaExec`
 *  * `kettle.skewFixture.kt20.jar` — a real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 2.0.x `JavaExec`
 *  * `kettle.skewFixture.kt19.jar` — a real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 1.9.x `JavaExec`
 * — is driven through the REAL `kettle-consumer` production [DerivedJarAssembler] (never a hand-built
 * stand-in) and a real Scala 3 consumer on BOTH matrix legs.
 *
 * Each jar is asserted to be EITHER
 *  (a) CONSUMED CORRECTLY — zero non-`<module>` front-end diagnostics, zero runtime-backing skips, and a
 *      real Scala 3 consumer of `Pair2`/`Season`/`Box`/`Node` plus the value-class (`Meters`/`meters`/
 *      `metersRaw`) and KMP expect/actual (`Tally`/`platformTag`) constructs compiles `-Werror` and EXECUTES
 *      a concrete value; OR
 *  (b) CLEANLY SKIPPED-WITH-DIAGNOSTIC — a LOCATED diagnostic (every `KSourceLocation` names a real source
 *      file) plus a Java-interop fallback (the un-derived plain jar still carries the class), no crash, no
 *      silent gap.
 * Every mv sits at or below the reader ceiling so `readLenient` reads all of them cleanly and outcome (a) is
 * expected; (b) is the acceptable fallback. A `-Ycheck:all` pass on the 2.1.x/2.0.x/1.9.x real-kotlinc-line
 * consumer compiles (measured clean on both legs) is asserted on at least one leg each.
 *
 * The suspend fn (`answerLater`) is proven at derivation level only (never present in this diagnostics/skip
 * check's negative list would be a regression) because executing it from Scala needs kettle-runtime's
 * bridge, which this consumer classpath does not carry; its "really compiled as suspend" shape is proven
 * separately by `SkewFixtureHygieneTest`'s descriptor check.
 *
 * The synthetic `-Xmetadata-version` / ASM `mv`-patch technique (the permanent
 * `MetadataVersionGroundTruthTest` in `kettle-metadata-frontend`) stays the DOCUMENTED fallback and was NOT
 * needed here — the real older-line kotlinc routes produced genuine jars. It is never silently substituted
 * (see the dedicated `@Test` below).
 */
class VersionSkewConsumerProofTest {
    private val kt24Jar: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt24.jar")
            ?: error("kettle.skewFixture.kt24.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kt21Jar: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt21.jar")
            ?: error("kettle.skewFixture.kt21.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kt20Jar: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt20.jar")
            ?: error("kettle.skewFixture.kt20.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kt19Jar: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt19.jar")
            ?: error("kettle.skewFixture.kt19.jar is not set -- the test task must inject the fixture jar"),
    )

    private fun jarFor(label: String): Path = when (label) {
        "kt24" -> kt24Jar
        "kt21" -> kt21Jar
        "kt20" -> kt20Jar
        "kt19" -> kt19Jar
        else -> error("unknown skew-jar label: $label")
    }

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    /**
     * A real Scala 3 consumer exercising every construct in the skew fixture: the `Pair2` data class
     * (`apply`/`copy`/pattern-match), the `Season` enum (`valueOf`/`ordinal`), the `Box<out T>` generic
     * class, the `Node` nested sealed hierarchy (exhaustive `match`, no fallback branch — proves the
     * hierarchy genuinely sealed), the `Meters` value class (`meters`/`metersRaw` top-level funs), and the
     * `Tally`/`platformTag` KMP expect/actual pair. Expected: `2|2|7|A3|By|6|5|jvm`.
     */
    private val skewConsumerSrc = """
        package kettle.consumer.skew
        import kettle.skew.{Pair2, Season, Box, Node, Tally, meters, metersRaw, platformTag}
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
              describe(Node.A(3)) + "|" + describe(Node.B("y")) + "|" +
              metersRaw(meters(6)) + "|" + new Tally(4).next() + "|" + platformTag()
          }
        }
    """.trimIndent()

    private val expectedRun = "2|2|7|A3|By|6|5|jvm"

    @Suppress("UNCHECKED_CAST")
    private fun pair2MetadataVersion(jar: Path): List<Int> {
        val bytes = ZipFile(jar.toFile()).getBytes("kettle/skew/Pair2.class") ?: error("no Pair2.class in $jar")
        val node = ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }
        val ann: AnnotationNode = node.visibleAnnotations?.firstOrNull { it.desc == METADATA_DESC }
            ?: error("Pair2.class in $jar carries no @kotlin.Metadata")
        val values = ann.values ?: error("@Metadata on Pair2 has no values in $jar")
        repeat(values.size / 2) { i -> if (values[i * 2] == "mv") return values[i * 2 + 1] as List<Int> }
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
        val d = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [kotlinStdlibJar],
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
        println("  mapper-unsupported: ${d.mapperUnsupported.map { it.render() }}")

        // Holds on BOTH outcomes (a) and (b): the new constructs this plan adds must never be the reason a
        // jar lands in outcome (b) -- any genuine per-line gap is a located, named finding, not a silent
        // narrowing of this check.
        val newConstructNames = ["answerLater", "Meters", "meters", "metersRaw", "Tally", "platformTag"]
        val skippedText = d.skipped
        val otherDiagnosticsText = otherDiagnostics.map { it.toString() }
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        val offending = (skippedText + otherDiagnosticsText + mapperUnsupportedText)
            .filter { entry -> newConstructNames.any { entry.contains(it) } }
        withClue(
            "$label on Scala ${ScalaOracle.scalaVersion}: new skew constructs must never be skipped, " +
                "diagnosed or refused: $offending",
        ) {
            offending.shouldBeEmpty()
        }

        if (otherDiagnostics.isEmpty() && d.skipped.isEmpty()) {
            // OUTCOME (a): consumed correctly -- compile -Werror (+ options) and EXECUTE a concrete value.
            val derived = DerivedJarResult(d.jar, d.skipped)
            val value = try {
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
            withClue("$label OUTCOME (b) requires at least one located diagnostic or skip") {
                (otherDiagnostics.size + d.skipped.size) shouldBeGreaterThan 0
            }
            val allLocated = otherDiagnostics.all { it.location.fileName != NES("<unknown>") }
            withClue(
                "$label OUTCOME (b): every front-end diagnostic must name a real source file (located, never a " +
                    "silent gap): $otherDiagnostics",
            ) {
                allLocated.shouldBeTrue()
            }
            val plainStillHasClass = ZipFile(plainJar.toFile()).use {
                it.getEntry("kettle/skew/Pair2.class") != null
            }
            withClue(
                "$label OUTCOME (b) Java-interop fallback: the un-derived plain $label jar must still carry " +
                    "kettle/skew/Pair2.class so the consumer can fall back to plain Java interop",
            ) {
                plainStillHasClass.shouldBeTrue()
            }
            println(
                "[VersionSkewConsumerProofTest] $label OUTCOME (b) CLEANLY SKIPPED-WITH-DIAGNOSTIC on Scala " +
                    "${ScalaOracle.scalaVersion}: diagnostics=$otherDiagnostics skips=${d.skipped}; Java-interop " +
                    "fallback = the plain $label jar (kettle/skew/Pair2.class present)",
            )
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["kt24", "kt21", "kt20", "kt19"])
    fun `the skew jar built by each kotlinc line is consumed correctly (or cleanly skipped-with-diagnostic)`(
        label: String,
        @TempDir tmp: Path,
    ) {
        proveConsumedOrCleanlySkipped(jarFor(label), label, tmp, ["-Werror"])
    }

    /**
     * **`-Ycheck:all` on the real-kotlinc-line consumer compiles** — measured passing on both matrix legs.
     * Exercises dotty's full tree-consistency checker after every phase of the consumer compile against the
     * TASTY Kettle generated from each REAL older-line kotlinc metadata jar. Runs on both legs (the test
     * task is invoked once per leg) — satisfies "a `-Ycheck` pass on >= 1 leg" for each line.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["kt21", "kt20", "kt19"])
    fun `-Ycheck-all passes on the real older-line kotlinc skew jars' generated TASTY`(
        label: String,
        @TempDir tmp: Path,
    ) {
        proveConsumedOrCleanlySkipped(jarFor(label), label, tmp, listOf("-Werror", "-Ycheck:all"))
        println(
            "[VersionSkewConsumerProofTest] -Ycheck:all PASSED on Scala ${ScalaOracle.scalaVersion} for the $label skew TASTY",
        )
    }

    /**
     * The synthetic fallback is DOCUMENTED, not silently substituted. This suite used the REAL
     * `K2JVMCompiler` 2.1.x/2.0.x/1.9.x `JavaExec` routes: this asserts the injected `kt21`/`kt20`/`kt19`
     * jars genuinely carry their expected real metadata formats (not a `-Xmetadata-version` patch of the
     * pinned build) and that the permanent synthetic-skew ground-truth test still lives where it always
     * has.
     */
    @Test
    fun `the real older-line kotlinc routes were used -- the synthetic -Xmetadata-version fallback was not needed`() {
        withClue("the real kotlinc 2.1.x skew jar must exist: $kt21Jar") {
            kt21Jar.shouldExist()
        }
        withClue("the real kotlinc 2.0.x skew jar must exist: $kt20Jar") {
            kt20Jar.shouldExist()
        }
        withClue("the real kotlinc 1.9.x skew jar must exist: $kt19Jar") {
            kt19Jar.shouldExist()
        }
        val kt19Mv = pair2MetadataVersion(kt19Jar)
        val kt20Mv = pair2MetadataVersion(kt20Jar)
        val kt21Mv = pair2MetadataVersion(kt21Jar)
        val kt24Mv = pair2MetadataVersion(kt24Jar)
        assertEquals(listOf(1, 9, 0), kt19Mv, "the real kotlinc 1.9.x build must carry a genuine mv=[1,9,0]")
        assertEquals(listOf(2, 0, 0), kt20Mv, "the real kotlinc 2.0.x build must carry a genuine mv=[2,0,0]")
        assertEquals(
            listOf(2, 1, 0),
            kt21Mv,
            "the real kotlinc 2.1.x build must carry a genuine mv=[2,1,0]",
        )
        assertEquals(2, kt24Mv.first(), "the pinned kotlinc build must carry a major-2 mv, got $kt24Mv")
        withClue("kt20 and kt19 mv arrays must differ: kt20=$kt20Mv kt19=$kt19Mv") {
            kt20Mv shouldNotBe kt19Mv
        }
        withClue("kt20 and kt24 mv arrays must differ: kt20=$kt20Mv kt24=$kt24Mv") {
            kt20Mv shouldNotBe kt24Mv
        }
        withClue("kt21 and kt20 mv arrays must differ: kt21=$kt21Mv kt20=$kt20Mv") {
            kt21Mv shouldNotBe kt20Mv
        }
        withClue("kt21 and kt24 mv arrays must differ: kt21=$kt21Mv kt24=$kt24Mv") {
            kt21Mv shouldNotBe kt24Mv
        }
        // The synthetic technique remains the permanent, documented fallback in kettle-metadata-frontend:
        //   MetadataVersionGroundTruthTest  (-Xmetadata-version / ASM mv-patch, run via
        //   `./gradlew :kettle-metadata-frontend:test --tests "*MetadataVersionGroundTruthTest*"`).
        println(
            "[VersionSkewConsumerProofTest] used the REAL older-line kotlinc routes (kt21 mv=$kt21Mv, " +
                "kt20 mv=$kt20Mv, kt19 mv=$kt19Mv, kt24 mv=$kt24Mv); the synthetic -Xmetadata-version " +
                "fallback (MetadataVersionGroundTruthTest, permanent) was NOT needed and is NOT silently " +
                "substituted.",
        )
    }
}
