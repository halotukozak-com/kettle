package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path

/**
 * The synthetic half of a regression pair (the real-`http4k-core` half is `Http4kConsumerProofTest`; both
 * are required, neither substitutes for the other). Drives the real production [DerivedJarAssembler] over
 * the plain-kotlinc `dataObjectFixture` jar and proves the result with real `scalac -Werror` plus real JVM
 * execution -- never `.success` alone.
 *
 * `data object` support requires two things: relaxing `kettle-model`'s `require` that a data class have
 * primary-constructor parameters (the bare and sealed-sibling cases), and letting `KotlinToScala3Mapper`
 * map a class-body-nested `object` instead of refusing it as `UnsupportedConstruct.NESTED_CLASS` (the
 * nested-sealed case, since the refusal also downgrades the hierarchy via `SealedHierarchySynthesis`).
 * Without either fix, extraction fails outright with `IllegalArgumentException: <Name> is a data class
 * but has no primary-constructor parameters` from `KClassDecl.<init>`.
 *
 * The bare-singleton and sealed-sibling round-trip proofs live as `consumerFixtures/data-object-*` folders
 * (see `ConsumerFixtureFactoryTest`); this class keeps the ASM bytecode-shape guard (no fixture folder
 * inspects raw `.class` bytes) and the nested-sealed case, whose `mapperUnsupported`-filtering guard
 * against a silently degraded hierarchy the folder-based `ConsumerFixture` format cannot express.
 */
class DataObjectFixtureTest {
    private val dataObjectFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataObjectFixture.jar")
            ?: error("kettle.dataObjectFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = dataObjectFixtureJar,
        classpath = [],
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("data-object-fixture-derived.jar"),
    )

    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar = deriveWithEvidence(
        baseName = baseName,
        record = DataObjectEvidence::record,
        header = {
            appendLine("fixture jar: $dataObjectFixtureJar")
            appendLine()
        },
    ) { derive(tmp) }

    @Test
    fun `the dataObjectFixture jar really carries data object bytecode`() {
        val entryName = $$"kettle/dataobj/Body2$Mem.class"
        val bytes = ZipFile(dataObjectFixtureJar.toFile()).getBytes(entryName)
            ?: error("no $entryName entry in $dataObjectFixtureJar")
        val node = ClassNode()
        ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)

        val fieldSummary = node.fields.map { "${it.name} : ${it.desc} (access=0x%04x)".format(it.access) }
        val methodSummary = node.methods.map { "${it.name}${it.desc}" }
        DataObjectEvidence.record(
            "31-01-fixture-shape-guard",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $dataObjectFixtureJar")
                appendLine($$"class: kettle/dataobj/Body2$Mem  (access=0x%04x)".format(node.access))
                appendLine("super: ${node.superName}")
                appendLine("fields:")
                fieldSummary.forEach { appendLine("  $it") }
                appendLine("methods:")
                methodSummary.forEach { appendLine("  $it") }
            },
        )

        val instance = node.fields.singleOrNull { it.name == "INSTANCE" }
            ?: throw AssertionError(
                $$"kettle/dataobj/Body2$Mem.class must declare a single INSTANCE field; fields=$$fieldSummary",
            )
        withClue(
            "the INSTANCE field must be static final (access=0x%04x); fields=$fieldSummary".format(instance.access),
        ) {
            (instance.access and Opcodes.ACC_STATIC) shouldNotBe 0
            (instance.access and Opcodes.ACC_FINAL) shouldNotBe 0
        }
        val methodNames = node.methods.map { it.name }.toSet()
        ["equals", "hashCode", "toString"].forEach { m ->
            withClue("a `data object` must carry a synthesised $m") {
                methodNames shouldContain m
            }
        }
        withClue("a `data object` must have NO componentN accessor") {
            node.methods.filter { it.name.startsWith("component") }.shouldBeEmpty()
        }
        withClue("a `data object` must have NO copy method") {
            node.methods.filter { it.name == "copy" }.shouldBeEmpty()
        }
    }

    @Test
    fun `a data object nested in a sealed class body participates in an exhaustive match`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-01-fixture-nested")

        // Assert the mapper did not degrade the hierarchy -- otherwise "the jar derives" could pass
        // vacuously even though it derives badly (silently dropping the sealed hierarchy).
        val kettleDataobjRefusals = d.mapperUnsupported.filter {
            it.declarationName.toString().startsWith("kettle.dataobj.")
        }
        kettleDataobjRefusals
            .filter {
                it.construct == UnsupportedConstruct.NESTED_CLASS ||
                    it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
            }.shouldBeEmpty()

        val src = """
            package kettle.consumer.dataobj

            import kettle.dataobj.Body2

            object Body2Consumer {
              private def describe(b: Body2): String = b match {
                case Body2.Mem => "mem"
                case Body2.Str => "str"
              }
              def run(): String = describe(Body2.Mem) + "|" + describe(Body2.Str)
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Body2Consumer.scala" to src),
            tmp.resolve("out-nested"),
            [d.jar],
        )
        DataObjectEvidence.record(
            "31-01-fixture-nested-consumer",
            "Scala ${ScalaOracle.scalaVersion}\nsuccess=${result.success} errorCount=${result.errorCount}\n\n${result.output}",
        )
        withClue(
            "expected the nested-sealed exhaustive match over Body2.Mem/Body2.Str to compile -Werror on " +
                "Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "mem|str",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-nested"),
                "kettle.consumer.dataobj.Body2Consumer",
                "run",
            ),
            "expected real JVM execution of the Body2 match to return \"mem|str\"",
        )
    }
}
