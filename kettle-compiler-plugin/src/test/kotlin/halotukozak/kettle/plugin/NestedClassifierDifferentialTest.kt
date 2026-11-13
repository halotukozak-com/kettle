package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataExtractionResult
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.support.KModuleNormalizer
import halotukozak.kettle.plugin.support.assertClassesEqual
import halotukozak.kettle.plugin.support.compileDifferentialFixture
import halotukozak.kettle.plugin.support.renameFunction
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A sibling of [DataEnumSealedDifferentialTest] / [DifferentialEquivalenceTest] (a separate class, never an
 * edit of either -- those classes are frozen evidence and their own fixtures stay the ones they measure).
 * Compiles the `kettle.nested.*` fixture (a nested class, `Node.Impl`, used as a declared supertype; a
 * nested sealed-subclass hierarchy, `Tree.Leaf`/`Tree.Branch`, structurally identical to Arrow's
 * `Either.Left`/`Ior.Both`; a monomorphic typealias to a nested type) ONCE through the shipped IR-plugin
 * path (the oracle), points the metadata front-end at that SAME compile's `.class` output directory, and
 * diffs the two `kettle-model` trees, per the "differential test from construct one" rule -- proving the
 * front end's `classifierRef` dot-vs-`$` fix structurally equivalent to the IR oracle for exactly the
 * nested-classifier shapes Arrow forces.
 *
 * Any divergence found here is treated as a FRONT-END bug by default (the IR path is the oracle). None was
 * found that would need a `kettle-mapper`/`kettle-tasty-emitter` change (this file's own tests all pass
 * unmodified).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NestedClassifierDifferentialTest {
    private val fixtureSrcDir: Path = Path.of(
        withClue("kettle.nestedClassifierFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts") {
            System.getProperty("kettle.nestedClassifierFixture.srcDir").shouldNotBeNull()
        },
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val compiled = compileDifferentialFixture(fixtureSrcDir, "nestedClassifier fixture", tmp)
        oracle = compiled.oracle
        metadata = compiled.metadata
    }

    @Test
    fun `the IR oracle and the metadata front-end produce structurally equal KModules for the same compile`() {
        val normalizedOracle = KModuleNormalizer.normalize(oracle)
        val normalizedMetadata = KModuleNormalizer.normalize(metadata.module)
        if (normalizedOracle != normalizedMetadata) {
            val diff = KModuleNormalizer.describe(oracle, metadata.module)
            throw AssertionError(
                "metadata-path KModule diverges from the IR-oracle KModule:\n" + diff.joinToString("\n"),
            )
        }
    }

    @Test
    fun `the metadata path reports zero diagnostics on the clean nestedClassifier fixture`() {
        withClue(
            "a non-empty list means the classifierRef " +
                $$"dot-vs-$ gap is still open",
        ) {
            metadata.diagnostics.shouldBeEmpty()
        }
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `per-construct attribution -- Node's own nested Impl, Wrapper's nested-supertype, and both Tree leaves match independently`() {
        // Node's own nested Impl (an interface's nested class, itself carrying Node as a supertype).
        assertClassesEqual(oracle, metadata.module, "Node")
        // Wrapper: a top-level class whose OWN superClass is the NESTED Node.Impl -- the exact shape that
        // (pre-fix) forced classifierRef's spurious "unresolved classifier" diagnostic.
        assertClassesEqual(oracle, metadata.module, "Wrapper")
        // The nested sealed hierarchy -- Either/Ior's own shape (Tree.Leaf/Tree.Branch declared INSIDE Tree).
        assertClassesEqual(oracle, metadata.module, "Tree")

        // The monomorphic typealias to a nested type (Alias = Tree.Leaf) -- top-level, so compared via the
        // whole-module normalized equality above rather than a standalone per-class helper.
        val aliasOracle = topLevelTypeAliasNamed(oracle, "Alias")
        val aliasMetadata = topLevelTypeAliasNamed(metadata.module, "Alias")
        aliasMetadata.target.dottedName shouldBe aliasOracle.target.dottedName
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed = renameFunction(
            metadata.module,
            "kettle.nested",
            "NestedClassifiers.kt",
            "Wrapper",
            oldName = "describe",
            newName = "describe2",
        )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        diff shouldHaveSize 1
        diff.single() shouldContain "Wrapper.describe"
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun topLevelTypeAliasNamed(module: KModule, name: String) = module.files
        .flatMap {
            it.topLevelTypeAliases
        }.single {
            it.name == NES(name)
        }
}
