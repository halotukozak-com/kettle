package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataExtractionResult
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.support.KModuleNormalizer
import halotukozak.kettle.plugin.support.assertClassesEqual
import halotukozak.kettle.plugin.support.compileDifferentialFixture
import halotukozak.kettle.plugin.support.renameFunction
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.substringAfterLast
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Compile the core fixture ONCE through the shipped IR-plugin path (the oracle), point
 * the metadata front-end at that SAME compile's `.class` output directory, and diff the two `kettle-model`
 * trees with any divergence attributed to a named construct. Lives in `kettle-compiler-plugin/src/test`
 * (never inside `kettle-metadata-frontend`) -- `checkFrontendPurity` forbids kctfork/kotlin-compiler on any
 * `kettle-metadata-frontend` classpath.
 *
 * A per-field support table is the pre-built checklist for what may legitimately diverge (a
 * `partial` row) versus what is a genuine bug (any `full` row that diverges): after [KModuleNormalizer]
 * removes the ONE expected-divergent field (`KSourceLocation.line`), plain `data class` equality is the
 * whole mechanic -- no diff library.
 *
 * Compiled once for the whole class (`@TestInstance(PER_CLASS)` + `@BeforeAll`) since a real kotlinc
 * in-process compile is the expensive part and all four tests examine the SAME one compile from two
 * front-ends.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DifferentialEquivalenceTest {
    private val fixtureSrcDir: Path = Path.of(
        withClue("kettle.coreFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts") {
            System.getProperty("kettle.coreFixture.srcDir").shouldNotBeNull()
        },
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val compiled = compileDifferentialFixture(fixtureSrcDir, "core fixture", tmp)
        oracle = compiled.oracle
        metadata = compiled.metadata
    }

    /**
     * Multi-file-class parts are merged by their shared facade on the METADATA path only
     * -- `kettle-compiler-plugin/src/main`'s `IrModuleExtractor` (the ORACLE here) is frozen and
     * still groups per source file. This test's own equality check therefore folds the oracle's own
     * split-per-part `KFileDecl`s the SAME way the metadata front-end now groups them BEFORE comparing, so
     * the two front ends can still be compared field-for-field on everything else. The divergence this
     * compensates for is REAL, DELIBERATE and PINNED by
     * `MEASURED DIVERGENCE, routed to v1_5 -- the IR oracle still groups multifile parts per source file`
     * below -- not fixed here (kettle-compiler-plugin/src/main stays frozen;
     * kettle-metadata-frontend/src/main is the only side that unfreezes to merge facades).
     */
    @Test
    fun `the IR oracle and the metadata front-end produce structurally equal KModules for the same compile`() {
        val mergedOracle = mergeMultifileFacades(oracle)
        val normalizedOracle = KModuleNormalizer.normalize(mergedOracle)
        val normalizedMetadata = KModuleNormalizer.normalize(metadata.module)
        if (normalizedOracle != normalizedMetadata) {
            val diff = KModuleNormalizer.describe(mergedOracle, metadata.module)
            throw AssertionError(
                "metadata-path KModule diverges from the IR-oracle KModule:\n" + diff.joinToString("\n"),
            )
        }
    }

    @Test
    fun `the metadata path reports zero diagnostics on the clean core fixture`() {
        withClue(
            "expected zero diagnostics on the clean fixture (a non-empty list means a construct was silently " +
                "skipped rather than genuinely matching the oracle)",
        ) {
            metadata.diagnostics.shouldBeEmpty()
        }
    }

    @Test
    fun `per-construct attribution -- each of the five locked rung-3 constructs matches independently`() {
        // 1. Plain class + interface/impl (Shapes.kt).
        assertClassesEqual(oracle, metadata.module, "Point")
        assertClassesEqual(oracle, metadata.module, "Greeter")
        assertClassesEqual(oracle, metadata.module, "EnglishGreeter")

        // 2/3. out-variance / in-variance (Variance.kt).
        assertClassesEqual(oracle, metadata.module, "Crate")
        assertClassesEqual(oracle, metadata.module, "Sink")

        // 4. object/companion (Registry.kt).
        assertClassesEqual(oracle, metadata.module, "Registry")
        assertClassesEqual(oracle, metadata.module, "Widget")

        // 5. multifile facade (Utils.kt) -- the parts are now compared as ONE merged
        // facade, folding the oracle's own still-per-source-file UtilsA.kt/UtilsB.kt split the same way the
        // metadata front-end now groups them, since the facade's identity IS file-level
        // (jvmFacadeInternalName + topLevelFunctions/topLevelProperties).
        assertFilesEqual("Utils.kt")
    }

    /**
     * MEASURED, PRE-EXISTING-IR-behaviour divergence created by the metadata-front-end fix:
     * `kettle-compiler-plugin/src/main` stays frozen, so the IR path keeps its per-source-file
     * grouping. The practical consequence is that the LIBRARY-SIDE plugin path still emits two `$package`
     * objects for a multifile facade while the CONSUMER-SIDE metadata path now emits one. If this test ever fails because the oracle side merged too, the IR path was fixed and this test
     * -- not the divergence -- should be removed.
     */
    // KNOWN-GAP: IR path still emits two $package objects for a multifile facade while metadata path emits one; flips when the IR path groups multifile parts like the metadata path
    @Test
    fun `MEASURED DIVERGENCE, routed to v1_5 -- the IR oracle still groups multifile parts per source file`() {
        val oracleUtilsFiles = oracle.files
            .filter {
                it.jvmFacadeInternalName == JvmInternalName("kettle/core/Utils")
            }.map { it.fileName }
            .toSet()
        oracleUtilsFiles shouldEqual setOf(NES("UtilsA.kt"), NES("UtilsB.kt"))

        val metadataUtilsFiles = metadata.module.files
            .filter {
                it.jvmFacadeInternalName == JvmInternalName("kettle/core/Utils")
            }.map { it.fileName }
            .toSet()
        metadataUtilsFiles shouldEqual setOf(NES("Utils.kt"))
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed =
            renameFunction(metadata.module, "kettle.core", "Shapes.kt", "Point", oldName = "sum", newName = "sum2")
        val diff = KModuleNormalizer.describe(mergeMultifileFacades(oracle), perturbed)
        diff shouldHaveSize 1
        diff.single() shouldContain "Point.sum"
    }

    // --- helpers -------------------------------------------------------------------------------------

    /** Always folds the oracle's own multifile parts before comparing --
     * `mergeMultifileFacades` is a no-op for every file with a `null` `jvmFacadeInternalName`, so this is
     * safe for both non-multifile and multifile file-level comparisons alike. */
    private fun assertFilesEqual(fileName: String) {
        val expected = fileIn(KModuleNormalizer.normalize(mergeMultifileFacades(oracle)), fileName)
        val actual = fileIn(KModuleNormalizer.normalize(metadata.module), fileName)
        withClue("file $fileName diverges between the IR oracle and the metadata path") { actual shouldEqual expected }
    }

    private fun fileIn(module: KModule, fileName: String): KFileDecl = module.files.single {
        it.fileName == NES(fileName)
    }

}

/**
 * Folds every `KFileDecl` sharing one non-null `jvmFacadeInternalName` into a
 * single group keyed exactly the way `MetadataModuleExtractor`'s `MultiFileClassPart` branch now keys them
 * (`facade.substringAfterLast('/') + ".kt"`), concatenating members in stable order. Applied to the IR
 * ORACLE side only, so the two front ends can still be compared field-for-field on everything else. The
 * divergence this compensates for is REAL, DELIBERATE and PINNED by
 * `the IR oracle still groups multifile parts per source file` below -- not fixed here
 * (kettle-compiler-plugin/src/main stays frozen; kettle-metadata-frontend/src/main is the only side that
 * unfreezes to merge facades).
 */
private fun mergeMultifileFacades(module: KModule): KModule {
    val [multifile, rest] = module.files.partition { it.jvmFacadeInternalName != null }
    val merged = multifile
        .groupBy { it.packageName to it.jvmFacadeInternalName.shouldNotBeNull() }
        .map { [key, parts] ->
            val [packageName, facade] = key
            KFileDecl(
                packageName = packageName,
                fileName = NES(facade.simpleName + ".kt"),
                classes = parts.flatMap { it.classes },
                topLevelFunctions = parts.flatMap { it.topLevelFunctions },
                topLevelProperties = parts.flatMap { it.topLevelProperties },
                jvmFacadeInternalName = facade,
                topLevelTypeAliases = parts.flatMap { it.topLevelTypeAliases },
            )
        }
    return module.copy(
        files = (rest + merged).sortedWith(
            compareBy(
                { it.packageName?.toString() },
                { it.fileName.toString() },
            ),
        ),
    )
}
