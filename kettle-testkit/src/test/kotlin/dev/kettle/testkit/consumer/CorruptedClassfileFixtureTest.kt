package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Phase 30 / CORRUPT-01, ROADMAP Phase 30 SC2 — the SYNTHETIC half of the phase's regression bar (the
 * real-`okhttp-jvm` half is `OkHttpConsumerProofTest`, 30-02; per 30-CONTEXT.md both are required,
 * neither substitutes for the other). Drives the REAL production `DerivedJarAssembler` over the
 * plain-kotlinc `corruptFixture` jar and proves the derived `.tasty` is loadable by the REAL scalac
 * classfile/TASTY reader — the only trustworthy oracle for this bug class (30-RESEARCH.md § 'Don't
 * Hand-Roll').
 *
 * **EXPECTED STATE UNTIL 30-03's FIX LANDS: this class is RED.** The shape-guard test (`...ends on the
 * TASTY ABSTRACT tag`) PASSES — it proves the synthetic fixture genuinely reproduces 30-RESEARCH.md's
 * root-caused ABSTRACT-tag-on-physical-EOF shape. The other three tests FAIL with exactly the
 * `ArrayIndexOutOfBoundsException: Index N out of bounds for length N` signature 30-RESEARCH.md
 * root-caused (`N` == the derived `AbstractNoCompanion.tasty`'s own byte length). This is the documented
 * Wave-0 RED, not a defect — 30-03 fixes `TastyFileWriter`/`NameTableWriter` to always emit a trailing
 * zero-length distinctly-named section, after which all four tests go green.
 */
class CorruptedClassfileFixtureTest {
    private val corruptFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.corruptFixture.jar")
                ?: error("kettle.corruptFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    private val abstractNoCompanionTastyEntry: String = "kettle/corrupt/AbstractNoCompanion.tasty"

    /** Derives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = corruptFixtureJar,
        classpath = emptyList(),
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("corrupt-fixture-derived.jar"),
    )

    private fun deriveWellFormed(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = derive(tmp)
        check(d.frontEndDiagnostics.isEmpty()) {
            "front-end diagnostics deriving the corrupt fixture: ${d.frontEndDiagnostics}"
        }
        check(d.skipped.isEmpty()) {
            "runtime-backing skipped deriving the corrupt fixture: ${d.skipped}"
        }
        return d
    }

    private fun abstractNoCompanionTasty(d: DerivedJarAssembler.DerivedJar): ByteArray {
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        return entries[abstractNoCompanionTastyEntry]
            ?: error(
                "expected a $abstractNoCompanionTastyEntry entry in the derived jar; found: ${entries.keys}",
            )
    }

    @Test
    fun `the synthetic fixture's derived ASTs section ends on the TASTY ABSTRACT tag`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val tasty = abstractNoCompanionTasty(d)
        val sectionNames = DerivedTastyInspector.sectionNames(tasty)
        println(
            "[CorruptedClassfileFixtureTest] derived $abstractNoCompanionTastyEntry: ${tasty.size} bytes, " +
                "sections=$sectionNames on Scala ${ScalaOracle.scalaVersion}",
        )
        assertEquals(
            0x09,
            DerivedTastyInspector.astsLastByte(tasty),
            "the derived $abstractNoCompanionTastyEntry ASTs section must end on the TASTY ABSTRACT tag " +
                "(0x09 == dotty.tools.tasty.TastyFormat.ABSTRACT); any other value means the synthetic " +
                "fixture no longer reproduces 30-RESEARCH.md's root-caused shape and the whole regression " +
                "bar is void (re-read 30-RESEARCH.md § 'Real Root-Cause Investigation Log' step 8)",
        )
    }

    @Test
    fun `the synthetic fixture's derived tasty carries a trailing zero-length non-standard section`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val tasty = abstractNoCompanionTasty(d)
        val frames = DerivedTastyInspector.sections(tasty)
        val sectionNames = frames.map { it.name }

        assertEquals(
            listOf("ASTs", "KettlePadding"),
            sectionNames,
            "30-03's fix must append exactly one trailing, distinctly-named section after ASTs " +
                "(current derived section list: $sectionNames)",
        )
        assertEquals(
            0,
            frames.last().byteLength,
            "the trailing KettlePadding section must be zero-length (section list: $sectionNames)",
        )
        assertTrue(
            sectionNames.drop(1).none { it in setOf("ASTs", "Positions", "Comments", "Attributes") },
            "the trailing section must NOT reuse one of dotc's four standard section names " +
                "(TastyFormat.scala:394-397) -- naming it \"Positions\" would hand dotc's real " +
                "PositionsSectionUnpickler a zero-length reader and crash it (section list: $sectionNames)",
        )
    }

    @Test
    fun `the synthetic fixture's derived tasty file no longer ends on a lookahead-sensitive modifier byte`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val tasty = abstractNoCompanionTasty(d)
        val lastByte = tasty.last().toInt() and 0xFF
        assertEquals(
            0x80,
            lastByte,
            "after 30-03's fix the file's last byte must be 0x80 -- the single byte TastyBuffer.writeNat(0) " +
                "emits for the trailing section's zero length (TASTY nat encoding sets the HIGH BIT on the " +
                "terminal byte; 30-RESEARCH.md § 'Anti-Patterns to Avoid'). A 0x09 here is the exact " +
                "physical-EOF condition dotc's TreeUnpickler.readModifiers ABSTRACT-case one-byte lookahead " +
                "reads past (last byte was 0x%02x)".format(lastByte),
        )
    }

    @Test
    fun `a Scala 3 consumer loads and executes the ABSTRACT-terminated fixture through real scalac`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val derived = DerivedJarResult(d.jar, d.skipped)
        val src =
            """
            package kettle.consumer.corrupt
            import kettle.corrupt.{AbstractNoCompanion, ConcreteImpl}

            object CorruptFixtureConsumer {
              def describe(a: AbstractNoCompanion): String = a.describe()
              def run(): String = describe(new ConcreteImpl("concrete-impl"))
            }
            """.trimIndent()

        val outcome =
            runCatching {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("CorruptFixtureConsumer.scala" to src),
                    tmp.resolve("out-corrupt-consumer"),
                    derived,
                    "kettle.consumer.corrupt.CorruptFixtureConsumer",
                    "run",
                    "concrete-impl",
                )
            }

        val tasty = abstractNoCompanionTasty(d)
        val sectionNames = DerivedTastyInspector.sectionNames(tasty)
        // dotc renders the AIOOBE across two lines ("...ArrayIndexOutOfBoundsException\n  Index N out of
        // bounds for length N"); normalise it back to 30-RESEARCH.md's single-line canonical form so the
        // Wave-0 RED evidence and this test's own failure message both carry the exact root-caused
        // signature verbatim.
        val rootCausedSignature: String? =
            outcome.exceptionOrNull()?.message?.let { msg ->
                Regex("""ArrayIndexOutOfBoundsException\s*:?\s*Index (\d+) out of bounds for length (\d+)""")
                    .find(msg)
                    ?.let { m ->
                        "ArrayIndexOutOfBoundsException: Index ${m.groupValues[1]} out of bounds for length ${m.groupValues[2]}"
                    }
            }
        CorruptEvidence.record(
            "30-01-fixture-consumer",
            buildString {
                appendLine("Scala ${ScalaOracle.scalaVersion}")
                appendLine("derived $abstractNoCompanionTastyEntry byte length: ${tasty.size}")
                appendLine("derived section names: $sectionNames")
                outcome.fold(
                    onSuccess = { appendLine("RESULT: SUCCESS -- run() returned: $it") },
                    onFailure = {
                        appendLine(
                            "RESULT: FAILURE -- root-caused signature: ${rootCausedSignature ?: "<not matched>"}",
                        )
                        appendLine(it.message)
                    },
                )
            },
        )

        val value =
            outcome.getOrElse { e ->
                if (e is IllegalStateException) {
                    throw AssertionError(
                        "CorruptedClassfileFixtureTest FAILED on Scala ${ScalaOracle.scalaVersion} -- " +
                            "root-caused signature: ${rootCausedSignature ?: "<not matched>"}\n${e.message}",
                        e,
                    )
                }
                throw e
            }
        assertEquals(
            "concrete-impl",
            value,
            "expected the derived ABSTRACT-terminated fixture to load and execute to \"concrete-impl\" on " +
                "Scala ${ScalaOracle.scalaVersion}",
        )
    }
}
