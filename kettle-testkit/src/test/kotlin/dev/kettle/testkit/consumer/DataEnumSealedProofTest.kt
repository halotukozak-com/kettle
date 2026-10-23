package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Drives the real `kettle-consumer` production assembler -- never a throwaway helper -- over the plain,
 * un-Kettle'd `dataEnumSealedFixture` jar. The round-trip proofs for the data class, enums, and the
 * multi-file sealed hierarchy live as `consumerFixtures/data-enum-sealed-*` folders (see
 * `ConsumerFixtureFactoryTest`); this class keeps only the whole-fixture assembly check and the
 * `Mirror.SumOf` proof, which the folder-based `ConsumerFixture` format cannot express.
 */
class DataEnumSealedProofTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    /**
     * Drives the real `kettle-consumer` [DerivedJarAssembler] -- never the `kettle-testkit`-local
     * throwaway helper -- over [dataEnumSealedFixtureJar], adapting its own `DerivedJar` result type to
     * [ConsumerJarOracle]'s [DerivedJarResult].
     */
    private fun derived(tmp: Path): DerivedJarResult {
        val d = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp,
            outJar = tmp.resolve("data-enum-sealed-derived.jar"),
        )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `the derived jar assembles from the real front-end with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(
            d.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean data/enum/sealed fixture, got: ${d.frontEndDiagnostics}",
        )
        assertTrue(
            d.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${d.skipped}",
        )

        println("[DataEnumSealedProofTest] TastyAttributionPass.Report for the whole data/enum/sealed fixture:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }

    /**
     * `Mirror.SumOf[Shape].ordinal(Circle(1))` -- a Mirror.Sum's child order is a measured fact (the order
     * `SealedHierarchySynthesis.childAnnotations` emits `@Child` annotations in, mirroring
     * `KClassDecl.sealedSubclasses`' own declaration order), not a guaranteed constant.
     */
    @Test
    fun `Mirror SumOf resolves for the sealed Shape root with zero Kettle-authored Mirror code`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer
            import kettle.dataenum.{Circle, Shape}
            object MirrorSumConsumer {
              def run(): Int = summon[scala.deriving.Mirror.SumOf[Shape]].ordinal(Circle(1))
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-mirror-sum")
        val compiled = ConsumerJarOracle.compile(mapOf("MirrorSumConsumer.scala" to src), outDir, derived)
        assertTrue(compiled.success, "Mirror.SumOf[Shape] consumer must compile -Werror:\n${compiled.output}")
        val value = ConsumerJarOracle.run(derived, outDir, "kettle.consumer.MirrorSumConsumer", "run")
        println(
            "[DataEnumSealedProofTest] measured Mirror.SumOf[Shape].ordinal(Circle(1)) on Scala ${ScalaOracle.scalaVersion}: $value",
        )
        assertTrue(value is Int, "expected a concrete Int ordinal, got: $value")
    }
}
