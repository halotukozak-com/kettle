package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.testkit.ConsumerJarOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Closes the loop end to end: the real metadata front-end (`MetadataModuleExtractor`) extracts a `KModule`
 * from the plain, un-Kettle'd `coreFixture` jar -- never a hand-built stand-in -- and that `KModule` drives
 * the same `DerivedJarAssembler` over the same unchanged mapper/emitter/attribution passes. The round-trip
 * proofs for the four locked constructs (plain class, both variance directions, object+companion, the
 * `@JvmMultifileClass` top-level facade) live as `consumerFixtures/core-*` folders (see
 * `ConsumerFixtureFactoryTest`); this class keeps only the whole-fixture assembly check and the measured
 * `TastyAttributionPass.Report` assertions, which the folder-based `ConsumerFixture` format cannot express.
 */
class CoreSurfaceProofTest {
    private val coreFixtureJar: Path = Path.of(
        withClue("kettle.coreFixture.jar is not set") {
            System.getProperty("kettle.coreFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    @Test
    fun `the derived jar assembles from the real front-ends KModule with zero skips`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])
        extracted.diagnostics.shouldBeEmpty()
        val report = DerivedJarAssembler
            .assembleReporting(
                plainJar = coreFixtureJar,
                module = extracted.module,
                workRoot = tmp,
                outJar = tmp.resolve("core-derived-test1.jar"),
            ).report
        report.runtimeBacking.skipped.shouldBeEmpty()
    }

    /**
     * The two multi-file-class parts (`UtilsA`, `UtilsB`) merge into one `KFileDecl`, so exactly one
     * `Utils$package` unit is emitted and all its members target the single `kettle/core/Utils` facade host;
     * the real `Utils.class` facade itself is never patched. Asserts the measured
     * [halotukozak.kettle.emitter.classfile.TastyAttributionPass.Report] explicitly.
     */
    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `assembleReporting -- the measured Report for the whole core fixture, the merged multifile facade backed without conflict`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, [kotlinStdlibJar])
        withClue({ "front-end diagnostics: ${extracted.diagnostics}" }) { extracted.diagnostics.shouldBeEmpty() }
        val report = DerivedJarAssembler
            .assembleReporting(
                plainJar = coreFixtureJar,
                module = extracted.module,
                workRoot = tmp,
                outJar = tmp.resolve("core-derived-test9.jar"),
            ).report

        println("[CPARITY-01] TastyAttributionPass.Report for the whole core fixture:")
        println("  patched=${report.patched.map { it.fileName }}")
        println("  created=${report.created.map { it.fileName }}")
        println("  alreadyAttributed=${report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${report.runtimeBacking.skipped}")

        report.runtimeBacking.skipped.shouldBeEmpty()

        val patchedNames = report.patched.map { it.fileName.toString() }.toSet()
        patchedNames shouldContainAll listOf(
            "Point.class",
            "Greeter.class",
            "EnglishGreeter.class",
            "Crate.class",
            "Sink.class",
            "Registry.class",
            "Widget.class",
        )

        // One synthesized $package module class is backed -- a thin INVOKESTATIC forwarder onto the same
        // real kettle/core/Utils host class -- and neither per-part module class exists any more (the real
        // Utils.class itself is still never patched; only the one synthetic module class is).
        val backedNames = report.runtimeBacking.backed.map { it.fileName.toString() }
        backedNames shouldContain $$"Utils$package$.class"
        backedNames.filter { it == $$"UtilsA$package$.class" || it == $$"UtilsB$package$.class" }.shouldBeEmpty()
    }
}
