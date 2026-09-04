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
 * EXTRACT-05: compile the Phase-20 core fixture ONCE through the shipped IR-plugin path (the oracle), point
 * the metadata front-end at that SAME compile's `.class` output directory, and diff the two `kettle-model`
 * trees with any divergence attributed to a named construct. Lives in `kettle-compiler-plugin/src/test`
 * (never inside `kettle-metadata-frontend`) -- `checkFrontendPurity` forbids kctfork/kotlin-compiler on any
 * `kettle-metadata-frontend` classpath, `20-RESEARCH.md` § "Open Questions" #2.
 *
 * `19-SPIKE-VERDICT.md` §4's per-field table is the pre-built checklist for what may legitimately diverge (a
 * `partial` row) versus what is a genuine bug (any `full` row that diverges): after [KModuleNormalizer]
 * removes the ONE expected-divergent field (`KSourceLocation.line`), plain `data class` equality is the
 * whole mechanic (`20-RESEARCH.md` "Don't Hand-Roll" row 3) -- no diff library.
 *
 * Compiled once for the whole class (`@TestInstance(PER_CLASS)` + `@BeforeAll`) since a real kotlinc
 * in-process compile is the expensive part and all four tests examine the SAME one compile from two
 * front-ends.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DifferentialEquivalenceTest {
    private val fixtureSrcDir: Path =
        Path.of(
            System.getProperty("kettle.coreFixture.srcDir")
                ?: error("kettle.coreFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it,
    // exactly the same "borrow a real class's own jar" trick 20-02/20-04's tests already use.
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
        check(result.success) { "core fixture compilation failed:\n" + result.messages }
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, listOf(kotlinStdlibJar))
    }

    @Test
    fun `the IR oracle and the metadata front-end produce structurally equal KModules for the same compile`() {
        val normalizedOracle = KModuleNormalizer.normalize(oracle)
        val normalizedMetadata = KModuleNormalizer.normalize(metadata.module)
        if (normalizedOracle != normalizedMetadata) {
            val diff = KModuleNormalizer.describe(oracle, metadata.module)
            throw AssertionError("metadata-path KModule diverges from the IR-oracle KModule:\n" + diff.joinToString("\n"))
        }
    }

    @Test
    fun `the metadata path reports zero diagnostics on the clean core fixture`() {
        assertTrue(
            metadata.diagnostics.isEmpty(),
            "expected zero diagnostics on the clean fixture (a non-empty list means a construct was silently " +
                "skipped rather than genuinely matching the oracle): ${metadata.diagnostics}",
        )
    }

    @Test
    fun `per-construct attribution -- each of the five locked rung-3 constructs matches independently`() {
        // 1. Plain class + interface/impl (Shapes.kt).
        assertClassesEqual("Point")
        assertClassesEqual("Greeter")
        assertClassesEqual("EnglishGreeter")

        // 2/3. out-variance / in-variance (Variance.kt).
        assertClassesEqual("Crate")
        assertClassesEqual("Sink")

        // 4. object/companion (Registry.kt).
        assertClassesEqual("Registry")
        assertClassesEqual("Widget")

        // 5. multifile facade (UtilsA.kt/UtilsB.kt) -- compare the reconstructed KFileDecls directly, since
        // the facade's identity IS file-level (jvmFacadeInternalName + topLevelFunctions/topLevelProperties).
        assertFilesEqual("UtilsA.kt")
        assertFilesEqual("UtilsB.kt")
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed = renameFunction(metadata.module, "kettle.core", "Shapes.kt", "Point", oldName = "sum", newName = "sum2")
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        assertEquals(
            1,
            diff.size,
            "expected exactly one line naming the perturbed construct, got: $diff",
        )
        assertTrue(
            diff.single().contains("Point.sum"),
            "expected the single divergence line to name Point.sum, got: ${diff.single()}",
        )
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun assertClassesEqual(simpleName: String) {
        val expected = normalizeStandaloneClass(classIn(oracle, simpleName))
        val actual = normalizeStandaloneClass(classIn(metadata.module, simpleName))
        assertEquals(expected, actual, "class $simpleName diverges between the IR oracle and the metadata path")
    }

    private fun assertFilesEqual(fileName: String) {
        val expected = fileIn(KModuleNormalizer.normalize(oracle), fileName)
        val actual = fileIn(KModuleNormalizer.normalize(metadata.module), fileName)
        assertEquals(expected, actual, "file $fileName diverges between the IR oracle and the metadata path")
    }

    /** Depth-first search across every file's top-level classes AND their nested/companion classes. */
    private fun classIn(
        module: KModule,
        simpleName: String,
    ): KClassDecl {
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

    private fun fileIn(
        module: KModule,
        fileName: String,
    ): KFileDecl = module.files.single { it.fileName == fileName }

    /** Normalizes a single extracted class by wrapping it in a throwaway one-class [KModule] and reusing the
     * PUBLIC [KModuleNormalizer.normalize] entry point -- keeps this file from reaching into that object's
     * private per-class helper. */
    private fun normalizeStandaloneClass(c: KClassDecl): KClassDecl =
        KModuleNormalizer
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
    ): KModule =
        module.copy(
            files =
                module.files.map { f ->
                    if (f.packageName == packageName && f.fileName == fileName) {
                        f.copy(
                            classes =
                                f.classes.map { c ->
                                    if (c.simpleName == className) {
                                        c.copy(functions = c.functions.map { fn -> if (fn.name == oldName) fn.copy(name = newName) else fn })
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
