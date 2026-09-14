package dev.kettle.plugin

import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KModuleNormalizer
import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Phase 24-05 sibling of [DataEnumSealedDifferentialTest] / [NestedClassifierDifferentialTest] (a NEW
 * class, never an edit of either -- those are frozen evidence). Compiles the WHOLE `kettle.reach.*`
 * fidelity-reach fixture (nullable types, monomorphic typealias incl. alias-to-nested-type, interface
 * delegation, class-member operators, delegated & mutable properties, companion factories, default
 * arguments) ONCE through the shipped IR-plugin path (the oracle), points the metadata front-end at that
 * SAME compile's `.class` output directory, and diffs the two `kettle-model` trees per the v1.2
 * "differential test from construct one" rule (`ROADMAP.md` § "Cross-cutting rules").
 *
 * Per this plan's own instruction: divergence is a FRONT-END bug by default; a mapper/emitter-shaped
 * divergence STOPS and is recorded for the closing plan. The metadata path's benign
 * `MemberKind.DELEGATION` member drops (kotlinc's own DELEGATED_MEMBER forwarders, recovered through the
 * `Repo` supertype) are the one expected structural difference in member lists -- see the per-construct
 * test which compares only the non-delegated surface.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FidelityReachDifferentialTest {
    private val fixtureSrcDir: Path =
        Path.of(
            System.getProperty("kettle.reachFixture.srcDir")
                ?: error("kettle.reachFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val files =
            Files.walk(fixtureSrcDir).use { stream ->
                stream.filter { it.toString().endsWith(".kt") }.sorted().toList()
            }
        val result = KettleCompilation.compileFiles(files, outputDir = tmp.resolve("kettle-out").toFile())
        check(result.success) { "reachFixture compilation failed:\n" + result.messages }
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, listOf(kotlinStdlibJar))
    }

    @Test
    fun `per-construct attribution -- every non-delegation reach construct matches the IR oracle independently`() {
        // Nullable-typed plain class.
        assertClassesEqual("NullableHolder")
        // Monomorphic typealias + alias-to-nested-type: the sealed Tree hierarchy and both aliases.
        assertClassesEqual("Tree")
        val nameAlias = topLevelTypeAliasNamed(oracle, "Name")
        assertEquals(nameAlias.target.dottedName, topLevelTypeAliasNamed(metadata.module, "Name").target.dottedName)
        val leafAlias = topLevelTypeAliasNamed(oracle, "LeafAlias")
        assertEquals(
            leafAlias.target.dottedName,
            topLevelTypeAliasNamed(metadata.module, "LeafAlias").target.dottedName,
        )
        // Class-member operator.
        assertClassesEqual("Vec")
        // Delegated + mutable properties.
        assertClassesEqual("Config")
        // Companion factories.
        assertClassesEqual("Widget")
        // Default arguments (top-level data class + the refused nested case's outer).
        assertClassesEqual("Prefs")
    }

    @Test
    fun `the metadata path reports only located, benign diagnostics on the clean reach fixture`() {
        assertTrue(
            metadata.diagnostics.all { it.location.fileName != "<unknown>" },
            "every metadata-path diagnostic must be located: ${metadata.diagnostics}",
        )
        // Expected, benign, located diagnostics only:
        //  - kotlinc's DELEGATED_MEMBER forwarders (`get`, `of`) -- MemberKind.DELEGATION, recovered through
        //    the interface supertype;
        //  - the `@JvmInline value class` DECLARATION skip (24-06: `UserId` / `Slug` in `InnerAndValue.kt`)
        //    -- the front-end's out-of-scope guard, mirroring `IrModuleExtractor`'s own value-class
        //    early-return (which emits nothing at all); the value-class TYPE positions still map + ship.
        val unexpected =
            metadata.diagnostics.filterNot {
                it.reason.contains("MemberKind.DELEGATION") ||
                    (it.reason.contains("out of scope") && it.reason.contains("value class"))
            }
        assertTrue(unexpected.isEmpty(), "unexpected metadata-path diagnostics on the clean fixture: $unexpected")
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces a named divergence`() {
        val perturbed =
            renameFunction(
                metadata.module,
                "kettle.reach",
                "ReachSurface.kt",
                "Vec",
                oldName = "plus",
                newName = "plus2",
            )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        assertTrue(diff.isNotEmpty(), "expected at least one divergence line after perturbing Vec.plus, got none")
        assertTrue(
            diff.any { it.contains("Vec.plus") },
            "expected a divergence line naming Vec.plus, got: $diff",
        )
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun assertClassesEqual(simpleName: String) {
        val expected = normalizeStandaloneClass(classIn(oracle, simpleName))
        val actual = normalizeStandaloneClass(classIn(metadata.module, simpleName))
        assertEquals(expected, actual, "class $simpleName diverges between the IR oracle and the metadata path")
    }

    private fun classIn(module: KModule, simpleName: String): KClassDecl {
        fun search(classes: List<KClassDecl>): KClassDecl? {
            for (c in classes) {
                if (c.simpleName == simpleName) return c
                search(c.nested)?.let { return it }
            }
            return null
        }
        for (file in module.files) {
            search(file.classes)?.let { return it }
        }
        error("class $simpleName not found in module (files: ${module.files.map { it.fileName }})")
    }

    private fun topLevelTypeAliasNamed(module: KModule, name: String) =
        module.files.flatMap { it.topLevelTypeAliases }.single { it.name == name }

    private fun normalizeStandaloneClass(c: KClassDecl): KClassDecl = KModuleNormalizer
        .normalize(KModule(files = listOf(KFileDecl(packageName = "x", fileName = "x.kt", classes = listOf(c)))))
        .files
        .single()
        .classes
        .single()

    private fun renameFunction(
        module: KModule,
        packageName: String,
        fileName: String,
        className: String,
        oldName: String,
        newName: String,
    ): KModule = module.copy(
        files =
            module.files.map { f ->
                if (f.packageName == packageName && f.fileName == fileName) {
                    f.copy(
                        classes =
                            f.classes.map { c ->
                                if (c.simpleName == className) {
                                    c.copy(
                                        functions = c.functions.map { fn ->
                                            if (fn.name ==
                                                oldName
                                            ) {
                                                fn.copy(name = newName)
                                            } else {
                                                fn
                                            }
                                        },
                                    )
                                } else {
                                    c
                                }
                            },
                    )
                } else {
                    f
                }
            },
    )
}
