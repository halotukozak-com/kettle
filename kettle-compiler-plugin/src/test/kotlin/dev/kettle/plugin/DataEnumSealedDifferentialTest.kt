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
 * The Phase-21 sibling of [DifferentialEquivalenceTest] (a NEW class, never an edit of it -- that class is
 * Phase 20 evidence and its own core fixture stays the one it measures). Compiles the `kettle.dataenum.*`
 * fixture (`Money`/`Ratio` data classes, `Palette`/`Suit` enums, the `Shape`/`Circle`/`Polygon`/`Square`/
 * `Triangle` 2-level multi-file sealed hierarchy) ONCE through the shipped IR-plugin path (the oracle), points
 * the metadata front-end at that SAME compile's `.class` output directory, and diffs the two `kettle-model`
 * trees per the v1.2 "differential test from construct one" rule (`ROADMAP.md` § "Cross-cutting rules").
 *
 * Per this plan's own instruction: any divergence is a FRONT-END bug by default (the IR path is the oracle).
 * The one legitimate divergence class is `19-SPIKE-VERDICT.md` §4's `partial` rows -- `KSourceLocation.line`,
 * already normalized away by [KModuleNormalizer]. None was found here that would need a
 * `kettle-mapper`/`kettle-tasty-emitter` change (this file's own tests all pass unmodified).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DataEnumSealedDifferentialTest {
    private val fixtureSrcDir: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.srcDir")
                ?: error(
                    "kettle.dataEnumSealedFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts",
                ),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it,
    // the same "borrow a real class's own jar" trick 20-02/20-04/DifferentialEquivalenceTest's tests use.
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
        // A separate outputDir for Kettle's OWN .tasty/sidecar artifacts -- the metadata front-end must see
        // a clean, plain .class output directory, never Kettle's own emitted files alongside it.
        val result = KettleCompilation.compileFiles(files, outputDir = tmp.resolve("kettle-out").toFile())
        check(result.success) { "dataEnumSealed fixture compilation failed:\n" + result.messages }
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, listOf(kotlinStdlibJar))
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
        assertTrue(
            metadata.diagnostics.isEmpty(),
            "expected zero diagnostics on the clean fixture (a non-empty list means a construct was silently " +
                "skipped rather than genuinely matching the oracle): ${metadata.diagnostics}",
        )
    }

    @Test
    fun `per-construct attribution -- data class, both enums (with hasBodyOverride), and the whole sealed hierarchy match independently`() {
        // Data classes (the synthesized-member filter, Task 1) + the user-toString-override variant.
        assertClassesEqual("Money")
        assertClassesEqual("Ratio")

        // Enums (the hasBodyOverride ASM fallback, Task 2) -- Palette's bodied GREEN entry, Suit's minimal
        // no-bodied-entry shape.
        assertClassesEqual("Palette")
        assertClassesEqual("Suit")

        // The 2-level, multi-file sealed hierarchy (EXTRACT-02's carried-forward PermittedSubclasses
        // consumer) -- isSealed/sealedSubclasses (names, isObject, isTopLevel) on every level, plus each
        // leaf's own data-class shape.
        assertClassesEqual("Shape")
        assertClassesEqual("Circle")
        assertClassesEqual("Polygon")
        assertClassesEqual("Square")
        assertClassesEqual("Triangle")
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed =
            renameFunction(
                metadata.module,
                "kettle.dataenum",
                "Palette.kt",
                "Palette",
                oldName = "label",
                newName = "label2",
            )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        assertEquals(
            1,
            diff.size,
            "expected exactly one line naming the perturbed construct, got: $diff",
        )
        assertTrue(
            diff.single().contains("Palette.label"),
            "expected the single divergence line to name Palette.label, got: ${diff.single()}",
        )
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun assertClassesEqual(simpleName: String) {
        val expected = normalizeStandaloneClass(classIn(oracle, simpleName))
        val actual = normalizeStandaloneClass(classIn(metadata.module, simpleName))
        assertEquals(expected, actual, "class $simpleName diverges between the IR oracle and the metadata path")
    }

    /** Depth-first search across every file's top-level classes AND their nested/companion classes. */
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

    /** Normalizes a single extracted class by wrapping it in a throwaway one-class [KModule] and reusing the
     * PUBLIC [KModuleNormalizer.normalize] entry point -- keeps this file from reaching into that object's
     * private per-class helper. */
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
