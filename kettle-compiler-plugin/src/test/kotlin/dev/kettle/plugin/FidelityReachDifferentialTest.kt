package dev.kettle.plugin

import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KModuleNormalizer
import dev.kettle.plugin.support.assertClassesEqual
import dev.kettle.plugin.support.compileDifferentialFixture
import dev.kettle.plugin.support.renameFunction
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Sibling of [DataEnumSealedDifferentialTest] / [NestedClassifierDifferentialTest] (a new class, never an
 * edit of either -- those are frozen evidence). Compiles the whole `kettle.reach.*` fidelity-reach fixture
 * (nullable types, monomorphic typealias incl. alias-to-nested-type, interface delegation, class-member
 * operators, delegated & mutable properties, companion factories, default arguments) once through the
 * shipped IR-plugin path (the oracle), points the metadata front-end at that same compile's `.class`
 * output directory, and diffs the two `kettle-model` trees -- a differential test from construct one.
 *
 * A divergence is treated as a front-end bug by default; a mapper/emitter-shaped divergence stops and gets
 * recorded separately. kotlinc's own interface-delegation forwarders (`MemberKind.DELEGATION` -- the
 * `Repo`/`GRepo` supertype's `get`/`of`) are compared like any other member, with no whitelist -- see the
 * dedicated `CachingRepo`/`IntRepo` test below.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FidelityReachDifferentialTest {
    private val fixtureSrcDir: Path = Path.of(
        System.getProperty("kettle.reachFixture.srcDir")
            ?: error("kettle.reachFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts"),
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val compiled = compileDifferentialFixture(fixtureSrcDir, "reachFixture", tmp)
        oracle = compiled.oracle
        metadata = compiled.metadata
    }

    @Test
    fun `per-construct attribution -- every reach construct matches the IR oracle independently`() {
        // Nullable-typed plain class.
        assertClassesEqual(oracle, metadata.module, "NullableHolder")
        // Monomorphic typealias + alias-to-nested-type: the sealed Tree hierarchy and both aliases.
        assertClassesEqual(oracle, metadata.module, "Tree")
        val nameAlias = topLevelTypeAliasNamed(oracle, "Name")
        assertEquals(nameAlias.target.dottedName, topLevelTypeAliasNamed(metadata.module, "Name").target.dottedName)
        val leafAlias = topLevelTypeAliasNamed(oracle, "LeafAlias")
        assertEquals(
            leafAlias.target.dottedName,
            topLevelTypeAliasNamed(metadata.module, "LeafAlias").target.dottedName,
        )
        // Class-member operator.
        assertClassesEqual(oracle, metadata.module, "Vec")
        // Delegated + mutable properties.
        assertClassesEqual(oracle, metadata.module, "Config")
        // Companion factories.
        assertClassesEqual(oracle, metadata.module, "Widget")
        // Default arguments (top-level data class + the refused nested case's outer).
        assertClassesEqual(oracle, metadata.module, "Prefs")
    }

    @Test
    fun `interface delegation forwarders match the IR oracle -- CachingRepo and IntRepo`() {
        assertClassesEqual(oracle, metadata.module, "CachingRepo")
        assertClassesEqual(oracle, metadata.module, "IntRepo")
    }

    @Test
    fun `the metadata path reports only located, benign diagnostics on the clean reach fixture`() {
        withClue("every metadata-path diagnostic must be located") {
            metadata.diagnostics.forAll { it.location.fileName shouldNotBe NES("<unknown>") }
        }
        // Expected, benign, located diagnostics only: the `@JvmInline value class` DECLARATION skip
        // (`UserId` / `Slug` in `InnerAndValue.kt`) -- the front-end's out-of-scope guard, mirroring
        // `IrModuleExtractor`'s own value-class early-return (which emits nothing at all); the value-class
        // TYPE positions still map + ship.
        val unexpected = metadata.diagnostics.filterNot {
            "out of scope" in it.reason && "value class" in it.reason
        }
        withClue("unexpected metadata-path diagnostics on the clean fixture") { unexpected.shouldBeEmpty() }
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces a named divergence`() {
        val perturbed = renameFunction(
            metadata.module,
            "kettle.reach",
            "ReachSurface.kt",
            "Vec",
            oldName = "plus",
            newName = "plus2",
        )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        withClue("expected at least one divergence line after perturbing Vec.plus") { diff.shouldNotBeEmpty() }
        diff.shouldExist { "Vec.plus" in it }
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun topLevelTypeAliasNamed(module: KModule, name: String) = module.files
        .flatMap { it.topLevelTypeAliases }
        .single { it.name == NES(name) }
}
