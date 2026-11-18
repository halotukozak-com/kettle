package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The synthetic half of a regression pair (the real-`okhttp-jvm` half is `OkHttpConsumerProofTest`; both
 * are required, neither substitutes for the other). Drives the real production `DerivedJarAssembler` over
 * the plain-kotlinc `corruptFixture` jar and proves the derived `.tasty` is loadable by the real scalac
 * classfile/TASTY reader -- the only trustworthy oracle for this bug class.
 *
 * The bug: a TASTY file whose ASTs section ends on the ABSTRACT tag right at physical EOF trips dotc's
 * `TreeUnpickler.readModifiers` one-byte lookahead into an `ArrayIndexOutOfBoundsException`. The fix is
 * for `TastyFileWriter`/`NameTableWriter` to always emit a trailing zero-length distinctly-named section
 * after ASTs.
 */
class CorruptedClassfileFixtureTest {
    private val corruptFixtureJar: Path = Path.of(
        withClue("kettle.corruptFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.corruptFixture.jar").shouldNotBeNull()
        },
    )

    private val abstractNoCompanionTastyEntry: String = "kettle/corrupt/AbstractNoCompanion.tasty"

    /** Derives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = corruptFixtureJar,
        classpath = [],
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("corrupt-fixture-derived.jar"),
    )

    private fun deriveWellFormed(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = derive(tmp)
        withClue({ "front-end diagnostics deriving the corrupt fixture: ${d.frontEndDiagnostics}" }) {
            d.frontEndDiagnostics.shouldBeEmpty()
        }
        withClue({ "runtime-backing skipped deriving the corrupt fixture: ${d.skipped}" }) {
            d.skipped.shouldBeEmpty()
        }
        return d
    }

    private fun abstractNoCompanionTasty(d: DerivedJarAssembler.DerivedJar): ByteArray {
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        return withClue({
            "expected a $abstractNoCompanionTastyEntry entry in the derived jar; found: ${entries.keys}"
        }) {
            entries[abstractNoCompanionTastyEntry].shouldNotBeNull()
        }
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
        withClue(
            "the derived $abstractNoCompanionTastyEntry ASTs section must end on the TASTY ABSTRACT tag " +
                "(0x09 == dotty.tools.tasty.TastyFormat.ABSTRACT); any other value means the synthetic " +
                "fixture no longer reproduces the root-caused shape and the whole regression bar is void",
        ) {
            DerivedTastyInspector.astsLastByte(tasty) shouldEqual 0x09
        }
    }

    @Test
    fun `the synthetic fixture's derived tasty carries a trailing zero-length non-standard section`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val tasty = abstractNoCompanionTasty(d)
        val frames = DerivedTastyInspector.sections(tasty)
        val sectionNames = frames.map { it.name }

        sectionNames shouldEqual listOf("ASTs", "KettlePadding")
        withClue("the trailing KettlePadding section must be zero-length (section list: $sectionNames)") {
            frames.last().byteLength shouldEqual 0
        }
        sectionNames.drop(1).filter { it in ["ASTs", "Positions", "Comments", "Attributes"] }.shouldBeEmpty()
    }

    @Test
    fun `the synthetic fixture's derived tasty file no longer ends on a lookahead-sensitive modifier byte`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val tasty = abstractNoCompanionTasty(d)
        val lastByte = tasty.last().toInt() and 0xFF
        withClue(
            "after the fix the file's last byte must be 0x80 -- the single byte TastyBuffer.writeNat(0) " +
                "emits for the trailing section's zero length (TASTY nat encoding sets the HIGH BIT on the " +
                "terminal byte). A 0x09 here is the exact " +
                "physical-EOF condition dotc's TreeUnpickler.readModifiers ABSTRACT-case one-byte lookahead " +
                "reads past (last byte was 0x%02x)".format(lastByte),
        ) {
            lastByte shouldEqual 0x80
        }
    }

    @Test
    fun `a Scala 3 consumer loads and executes the ABSTRACT-terminated fixture through real scalac`(
        @TempDir tmp: Path,
    ) {
        val d = deriveWellFormed(tmp)
        val derived = DerivedJarResult(d.jar, d.skipped)
        val src = """
            package kettle.consumer.corrupt
            import kettle.corrupt.{AbstractNoCompanion, ConcreteImpl}

            object CorruptFixtureConsumer {
              def describe(a: AbstractNoCompanion): String = a.describe()
              def run(): String = describe(new ConcreteImpl("concrete-impl"))
            }
        """.trimIndent()

        val outcome = runCatching {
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
        // bounds for length N"); normalise it back to a single-line canonical form so the evidence and
        // this test's own failure message both carry the exact signature verbatim.
        val rootCausedSignature: String? = outcome.exceptionOrNull()?.message?.let { msg ->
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

        val value = outcome.getOrElse { e ->
            if (e is IllegalStateException) {
                throw AssertionError(
                    "CorruptedClassfileFixtureTest FAILED on Scala ${ScalaOracle.scalaVersion} -- " +
                        "root-caused signature: ${rootCausedSignature ?: "<not matched>"}\n${e.message}",
                    e,
                )
            }
            throw e
        }
        withClue(
            "expected the derived ABSTRACT-terminated fixture to load and execute to \"concrete-impl\" on " +
                "Scala ${ScalaOracle.scalaVersion}",
        ) {
            value shouldEqual "concrete-impl"
        }
    }
}
