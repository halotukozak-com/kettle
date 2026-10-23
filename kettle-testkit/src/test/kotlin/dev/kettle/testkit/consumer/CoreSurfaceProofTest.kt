package dev.kettle.testkit.consumer

import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.testkit.ConsumerJarOracle
import org.junit.jupiter.api.Assertions.assertTrue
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
        System.getProperty("kettle.coreFixture.jar") ?: error("kettle.coreFixture.jar is not set"),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    @Test
    fun `the derived jar assembles from the real front-ends KModule with zero skips`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))
        assertTrue(
            extracted.diagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean core fixture, got: ${extracted.diagnostics}",
        )
        val (_, report) = DerivedJarAssembler.assembleReporting(
            plainJar = coreFixtureJar,
            module = extracted.module,
            workRoot = tmp,
            outJar = tmp.resolve("core-derived-test1.jar"),
        )
        assertTrue(
            report.runtimeBacking.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${report.runtimeBacking.skipped}",
        )
    }

    /**
     * Previously two independently emitted units (`UtilsA$package`, `UtilsB$package`) targeted the same
     * single `kettle/core/Utils` facade host class. Merging the two multi-file-class parts into one
     * `KFileDecl` at extraction time means exactly one `Utils$package` unit is now emitted, whose members
     * all still target the same host; the real `Utils.class` facade itself is still never patched. Asserts
     * the measured [dev.kettle.emitter.classfile.TastyAttributionPass.Report] explicitly.
     */
    @Test
    fun `assembleReporting -- the measured Report for the whole core fixture, the merged multifile facade backed without conflict`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))
        check(extracted.diagnostics.isEmpty()) { "front-end diagnostics: ${extracted.diagnostics}" }
        val (_, report) = DerivedJarAssembler.assembleReporting(
            plainJar = coreFixtureJar,
            module = extracted.module,
            workRoot = tmp,
            outJar = tmp.resolve("core-derived-test9.jar"),
        )

        println("[CPARITY-01] TastyAttributionPass.Report for the whole core fixture:")
        println("  patched=${report.patched.map { it.fileName }}")
        println("  created=${report.created.map { it.fileName }}")
        println("  alreadyAttributed=${report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${report.runtimeBacking.skipped}")

        assertTrue(
            report.runtimeBacking.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${report.runtimeBacking.skipped}",
        )

        val patchedNames = report.patched.map { it.fileName.toString() }.toSet()
        listOf(
            "Point.class",
            "Greeter.class",
            "EnglishGreeter.class",
            "Crate.class",
            "Sink.class",
            "Registry.class",
            "Widget.class",
        ).forEach { name ->
            assertTrue(patchedNames.contains(name), "expected $name to be patched, patched was: $patchedNames")
        }

        // One synthesized $package module class is backed -- a thin INVOKESTATIC forwarder onto the same
        // real kettle/core/Utils host class -- and neither per-part module class exists any more (the real
        // Utils.class itself is still never patched; only the one synthetic module class is).
        val backedNames = report.runtimeBacking.backed.map { it.fileName.toString() }
        assertTrue(
            backedNames.contains($$"Utils$package$.class"),
            "expected the single merged Utils\$package module class to be backed against the shared " +
                "kettle/core/Utils host, runtimeBacking.backed was: $backedNames",
        )
        assertTrue(
            backedNames.none { it == $$"UtilsA$package$.class" || it == $$"UtilsB$package$.class" },
            "expected NO per-part \$package module classes after MULTIFILE-01's merge, backed was: $backedNames",
        )
    }
}
