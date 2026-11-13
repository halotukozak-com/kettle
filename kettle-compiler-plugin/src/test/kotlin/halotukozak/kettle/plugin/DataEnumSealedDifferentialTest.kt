package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataExtractionResult
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.support.KModuleNormalizer
import halotukozak.kettle.plugin.support.assertClassesEqual
import halotukozak.kettle.plugin.support.compileDifferentialFixture
import halotukozak.kettle.plugin.support.renameFunction
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Sibling of [DifferentialEquivalenceTest] (a separate class -- that one's own core fixture stays the one
 * it measures). Compiles the `kettle.dataenum.*` fixture (`Money`/`Ratio` data classes, `Palette`/`Suit`
 * enums, the `Shape`/`Circle`/`Polygon`/`Square`/`Triangle` 2-level multi-file sealed hierarchy) ONCE
 * through the shipped IR-plugin path (the oracle), points the metadata front-end at that SAME compile's
 * `.class` output directory, and diffs the two `kettle-model` trees.
 *
 * Any divergence is treated as a front-end bug by default (the IR path is the oracle). The one legitimate
 * divergence is `KSourceLocation.line`, already normalized away by [KModuleNormalizer]; none were found
 * here that would need a `kettle-mapper`/`kettle-tasty-emitter` change.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DataEnumSealedDifferentialTest {
    private val fixtureSrcDir: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts") {
            System.getProperty("kettle.dataEnumSealedFixture.srcDir").shouldNotBeNull()
        },
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val compiled = compileDifferentialFixture(fixtureSrcDir, "dataEnumSealed fixture", tmp)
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
    fun `the metadata path reports zero diagnostics on the clean dataEnumSealed fixture`() {
        withClue(
            "expected zero diagnostics on the clean fixture (a non-empty list means a construct was silently " +
                "skipped rather than genuinely matching the oracle)",
        ) {
            metadata.diagnostics.shouldBeEmpty()
        }
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `per-construct attribution -- data class, both enums (with hasBodyOverride), and the whole sealed hierarchy match independently`() {
        // Data classes (the synthesized-member filter) + the user-toString-override variant.
        assertClassesEqual(oracle, metadata.module, "Money")
        assertClassesEqual(oracle, metadata.module, "Ratio")

        // Enums (the hasBodyOverride ASM fallback) -- Palette's bodied GREEN entry, Suit's minimal
        // no-bodied-entry shape.
        assertClassesEqual(oracle, metadata.module, "Palette")
        assertClassesEqual(oracle, metadata.module, "Suit")

        // The 2-level, multi-file sealed hierarchy (PermittedSubclasses-derived) --
        // isSealed/sealedSubclasses (names, isObject, isTopLevel) on every level, plus each leaf's own
        // data-class shape.
        assertClassesEqual(oracle, metadata.module, "Shape")
        assertClassesEqual(oracle, metadata.module, "Circle")
        assertClassesEqual(oracle, metadata.module, "Polygon")
        assertClassesEqual(oracle, metadata.module, "Square")
        assertClassesEqual(oracle, metadata.module, "Triangle")
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed = renameFunction(
            metadata.module,
            "kettle.dataenum",
            "Palette.kt",
            "Palette",
            oldName = "label",
            newName = "label2",
        )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        diff shouldHaveSize 1
        diff.single() shouldContain "Palette.label"
    }
}
