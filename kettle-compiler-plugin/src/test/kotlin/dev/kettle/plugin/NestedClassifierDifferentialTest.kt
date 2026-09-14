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
 * The Phase-24 sibling of [DataEnumSealedDifferentialTest] / [DifferentialEquivalenceTest] (a NEW class,
 * never an edit of either -- those classes are frozen evidence and their own fixtures stay the ones they
 * measure). Compiles the `kettle.nested.*` fixture (a nested class, `Node.Impl`, used as a declared
 * supertype; a nested sealed-subclass hierarchy, `Tree.Leaf`/`Tree.Branch`, structurally identical to
 * Arrow's `Either.Left`/`Ior.Both`; a monomorphic typealias to a nested type) ONCE through the shipped
 * IR-plugin path (the oracle), points the metadata front-end at that SAME compile's `.class` output
 * directory, and diffs the two `kettle-model` trees per the v1.2 "differential test from construct one"
 * rule (`ROADMAP.md` § "Cross-cutting rules") -- proving 24-01-PLAN.md's own `classifierRef` dot-vs-`$` fix
 * structurally equivalent to the IR oracle for exactly the nested-classifier shapes Arrow forces
 * (24-RESEARCH.md §5).
 *
 * Per this plan's own instruction: any divergence is a FRONT-END bug by default (the IR path is the
 * oracle). None was found here that would need a `kettle-mapper`/`kettle-tasty-emitter` change (this file's
 * own tests all pass unmodified).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NestedClassifierDifferentialTest {
    private val fixtureSrcDir: Path =
        Path.of(
            System.getProperty("kettle.nestedClassifierFixture.srcDir")
                ?: error(
                    "kettle.nestedClassifierFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts",
                ),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick 20-02/20-04/21-02/DifferentialEquivalenceTest's tests use.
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
        check(result.success) { "nestedClassifier fixture compilation failed:\n" + result.messages }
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
    fun `the metadata path reports zero diagnostics on the clean nestedClassifier fixture`() {
        assertTrue(
            metadata.diagnostics.isEmpty(),
            "expected zero diagnostics on the clean fixture (a non-empty list means the classifierRef " +
                "dot-vs-\$ gap is still open): ${metadata.diagnostics}",
        )
    }

    @Test
    fun `per-construct attribution -- Node's own nested Impl, Wrapper's nested-supertype, and both Tree leaves match independently`() {
        // Node's own nested Impl (an interface's nested class, itself carrying Node as a supertype).
        assertClassesEqual("Node")
        // Wrapper: a top-level class whose OWN superClass is the NESTED Node.Impl -- the exact shape that
        // (pre-fix) forced classifierRef's spurious "unresolved classifier" diagnostic.
        assertClassesEqual("Wrapper")
        // The nested sealed hierarchy -- Either/Ior's own shape (Tree.Leaf/Tree.Branch declared INSIDE Tree).
        assertClassesEqual("Tree")

        // The monomorphic typealias to a nested type (Alias = Tree.Leaf) -- top-level, so compared via the
        // whole-module normalized equality above rather than a standalone per-class helper.
        val aliasOracle = topLevelTypeAliasNamed(oracle, "Alias")
        val aliasMetadata = topLevelTypeAliasNamed(metadata.module, "Alias")
        assertEquals(aliasOracle.target.dottedName, aliasMetadata.target.dottedName)
    }

    @Test
    fun `falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence`() {
        val perturbed =
            renameFunction(
                metadata.module,
                "kettle.nested",
                "NestedClassifiers.kt",
                "Wrapper",
                oldName = "describe",
                newName = "describe2",
            )
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        assertEquals(
            1,
            diff.size,
            "expected exactly one line naming the perturbed construct, got: $diff",
        )
        assertTrue(
            diff.single().contains("Wrapper.describe"),
            "expected the single divergence line to name Wrapper.describe, got: ${diff.single()}",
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

    private fun topLevelTypeAliasNamed(module: KModule, name: String) =
        module.files.flatMap { it.topLevelTypeAliases }.single { it.name == name }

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
