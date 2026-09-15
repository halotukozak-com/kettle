package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.zip.ZipFile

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
 */
class DataObjectFixtureTest {
    private val dataObjectFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataObjectFixture.jar")
            ?: error("kettle.dataObjectFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = dataObjectFixtureJar,
        classpath = emptyList(),
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("data-object-fixture-derived.jar"),
    )

    /**
     * Wraps [derive] in `runCatching`, records via [DataObjectEvidence] before rethrowing -- the Scala
     * matrix leg, the fixture jar path, and either the full stack trace of a thrown `Throwable` or the
     * full derivation report. Recording always happens before any assertion or rethrow so a red run never
     * destroys its own evidence.
     */
    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar {
        val outcome = runCatching { derive(tmp) }
        val report =
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $dataObjectFixtureJar")
                appendLine()
                outcome.fold(
                    onSuccess = { d ->
                        appendLine("RESULT: derivation SUCCEEDED")
                        appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                        d.frontEndDiagnostics.forEach { appendLine("  $it") }
                        appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                        appendLine(
                            "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                                "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                                "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                                "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
                        )
                        appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                        d.mapperUnsupported.forEach { appendLine("  $it") }
                        appendLine(
                            "derived .tasty entries: " +
                                DerivedTastyInspector.tastyEntries(d.jar).keys.sorted(),
                        )
                    },
                    onFailure = { e ->
                        appendLine("RESULT: derivation THREW ${e::class.qualifiedName}: ${e.message}")
                        appendLine()
                        appendLine(e.stackTraceToString())
                    },
                )
            }
        DataObjectEvidence.record(baseName, report)
        return outcome.getOrThrow()
    }

    private fun classBytesFromFixtureJar(entry: String): ByteArray = ZipFile(dataObjectFixtureJar.toFile()).use { zip ->
        val e = zip.getEntry(entry) ?: error("no $entry entry in $dataObjectFixtureJar")
        zip.getInputStream(e).use { it.readBytes() }
    }

    @Test
    fun `the dataObjectFixture jar really carries data object bytecode`(
        @TempDir tmp: Path,
    ) {
        val bytes = classBytesFromFixtureJar("kettle/dataobj/Body2\$Mem.class")
        val node = ClassNode()
        ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)

        val fieldSummary = node.fields.map { "${it.name} : ${it.desc} (access=0x%04x)".format(it.access) }
        val methodSummary = node.methods.map { "${it.name}${it.desc}" }
        DataObjectEvidence.record(
            "31-01-fixture-shape-guard",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $dataObjectFixtureJar")
                appendLine("class: kettle/dataobj/Body2\$Mem  (access=0x%04x)".format(node.access))
                appendLine("super: ${node.superName}")
                appendLine("fields:")
                fieldSummary.forEach { appendLine("  $it") }
                appendLine("methods:")
                methodSummary.forEach { appendLine("  $it") }
            },
        )

        val instance =
            node.fields.singleOrNull { it.name == "INSTANCE" }
                ?: throw AssertionError(
                    "kettle/dataobj/Body2\$Mem.class must declare a single INSTANCE field; fields=$fieldSummary",
                )
        assertTrue(
            (instance.access and Opcodes.ACC_STATIC) != 0 && (instance.access and Opcodes.ACC_FINAL) != 0,
            "the INSTANCE field must be static final (access=0x%04x); fields=$fieldSummary".format(instance.access),
        )
        val methodNames = node.methods.map { it.name }.toSet()
        listOf("equals", "hashCode", "toString").forEach { m ->
            assertTrue(
                m in methodNames,
                "a `data object` must carry a synthesised $m; methods=$methodSummary",
            )
        }
        assertFalse(
            node.methods.any { it.name.startsWith("component") },
            "a `data object` must have NO componentN accessor; methods=$methodSummary",
        )
        assertFalse(
            node.methods.any { it.name == "copy" },
            "a `data object` must have NO copy method; methods=$methodSummary",
        )
    }

    @Test
    fun `a bare data object derives and executes as a Scala 3 singleton`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-01-fixture-bare")
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        assertTrue(
            "kettle/dataobj/BareSingleton.tasty" in tastyKeys,
            "expected kettle/dataobj/BareSingleton.tasty among derived entries; actual: ${tastyKeys.sorted()}",
        )

        val src =
            """
            package kettle.consumer.dataobj

            object BareSingletonConsumer {
              def run(): String = kettle.dataobj.BareSingleton.greet()
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BareSingletonConsumer.scala" to src),
            tmp.resolve("out-bare"),
            listOf(d.jar),
        )
        DataObjectEvidence.record(
            "31-01-fixture-bare-consumer",
            "Scala ${ScalaOracle.scalaVersion}\nsuccess=${result.success} errorCount=${result.errorCount}\n\n${result.output}",
        )
        assertTrue(
            result.success,
            "expected the bare `data object` consumer to compile -Werror on Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        assertEquals(
            "hi from BareSingleton",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-bare"),
                "kettle.consumer.dataobj.BareSingletonConsumer",
                "run",
            ),
            "expected real JVM execution of BareSingleton.greet() to return \"hi from BareSingleton\"",
        )
    }

    @Test
    fun `a data object case of a sealed interface participates in an exhaustive match`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-01-fixture-sealed-sibling")
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        assertTrue(
            listOf("kettle/dataobj/Shape2.tasty", "kettle/dataobj/Dot.tasty", "kettle/dataobj/Line.tasty")
                .all { it in tastyKeys },
            "expected Shape2/Dot/Line .tasty among derived entries; actual: ${tastyKeys.sorted()}",
        )

        val src =
            """
            package kettle.consumer.dataobj

            import kettle.dataobj.{Shape2, Dot, Line}

            object Shape2Consumer {
              private def describe(s: Shape2): String = s match {
                case Dot     => "dot"
                case Line(n) => s"line(${'$'}n)"
              }
              def run(): String = describe(Dot) + "|" + describe(Line(3))
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Shape2Consumer.scala" to src),
            tmp.resolve("out-sealed-sibling"),
            listOf(d.jar),
        )
        DataObjectEvidence.record(
            "31-01-fixture-sealed-sibling-consumer",
            "Scala ${ScalaOracle.scalaVersion}\nsuccess=${result.success} errorCount=${result.errorCount}\n\n${result.output}",
        )
        assertTrue(
            result.success,
            "expected the sealed-sibling exhaustive match to compile -Werror (a non-exhaustiveness WARNING " +
                "must fail the compile) on Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
        assertEquals(
            "dot|line(3)",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-sealed-sibling"),
                "kettle.consumer.dataobj.Shape2Consumer",
                "run",
            ),
            "expected real JVM execution of the Shape2 match to return \"dot|line(3)\"",
        )
    }

    @Test
    fun `a data object nested in a sealed class body participates in an exhaustive match`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "31-01-fixture-nested")

        // Assert the mapper did not degrade the hierarchy -- otherwise "the jar derives" could pass
        // vacuously even though it derives badly (silently dropping the sealed hierarchy).
        val kettleDataobjRefusals = d.mapperUnsupported.filter { it.declarationName.startsWith("kettle.dataobj.") }
        assertTrue(
            kettleDataobjRefusals.none {
                it.construct == UnsupportedConstruct.NESTED_CLASS ||
                    it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
            },
            "the nested `data object` sealed hierarchy must survive mapping intact -- no NESTED_CLASS / " +
                "SEALED_HIERARCHY_NOT_EMITTABLE refusal may name a kettle.dataobj.* declaration. Filtered " +
                "mapperUnsupported: ${kettleDataobjRefusals.map { it.render() }}",
        )

        val src =
            """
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
            listOf(d.jar),
        )
        DataObjectEvidence.record(
            "31-01-fixture-nested-consumer",
            "Scala ${ScalaOracle.scalaVersion}\nsuccess=${result.success} errorCount=${result.errorCount}\n\n${result.output}",
        )
        assertTrue(
            result.success,
            "expected the nested-sealed exhaustive match over Body2.Mem/Body2.Str to compile -Werror on " +
                "Scala ${ScalaOracle.scalaVersion}\n\n${result.output}",
        )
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
