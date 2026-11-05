package dev.kettle.plugin

import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.plugin.support.KModuleNormalizer
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Sibling of [DataEnumSealedDifferentialTest] / [FidelityReachDifferentialTest] (a separate class, never an
 * edit of either). Compiles the WHOLE `kettle.reach.*` fixture ONCE through the shipped IR-plugin path (the
 * inner-class oracle), points the metadata front-end at that SAME compile's `.class` output directory, and
 * diffs the two `kettle-model` trees for the inner-class slice, per the "differential test from construct
 * one" rule.
 *
 * **The metadata front-end's `$outer`-parameter synthesis is exercised against a real fixture here for the
 * first time** (`MetadataClassExtractor.OUTER_BASE_NAME` / `isOuterGeneric`). The single-level inner class
 * of a non-generic outer (`Outer.Inner`) must match the IR oracle's folded-outer-param shape byte-for-byte
 * after normalization. The generic-outer case (`GenericOuter.View`, `isOuterGeneric`) has ONE documented,
 * RAW-extraction-level divergence: the IR path folds the outer param with the outer's own type argument
 * attached (`GenericOuter<T>`), the metadata path builds the folded param's type purely from the ASM
 * internal name (`GenericOuter`, no type args) -- immaterial once mapped, since the shared mapper's
 * promotion OVERWRITES the folded outer param's type arguments from `owner.typeParameters` on both paths
 * identically (asserted below via the mapped `Scala3ClassDef`, not the raw `KClassDecl`).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InnerClassDifferentialTest {
    private val fixtureSrcDir: Path = Path.of(
        System.getProperty("kettle.reachFixture.srcDir")
            ?: error("kettle.reachFixture.srcDir is not set — see kettle-compiler-plugin/build.gradle.kts"),
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val files = Files.walk(fixtureSrcDir).use { stream ->
            stream.filter { it.toString().endsWith(".kt") }.sorted().toList()
        }
        val result = KettleCompilation.compileFiles(files, outputDir = tmp.resolve("kettle-out").toFile())
        check(result.success) { "reachFixture compilation failed:\n" + result.messages }
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [kotlinStdlibJar])
    }

    @Test
    fun `the non-generic inner class matches the IR oracle -- folded outer param, isInner, describe member`() {
        // Outer's own shape (ctor param `tag`, nested `Inner`).
        assertClassesEqual("Outer")
        // Inner: primaryConstructorParams == [outer: kettle.reach.Outer, n: Int], isInner == true,
        // isOuterGeneric == false -- the Option-B folded-outer shape, identical to the Phase-13 IR oracle.
        assertClassesEqual("Inner")
    }

    @Test
    fun `the generic-outer inner class maps to byte-for-byte identical promoted shapes on both paths`() {
        val oracleView = classIn(oracle, "View")
        val metadataView = classIn(metadata.module, "View")
        assertTrue(oracleView.isInner && metadataView.isInner, "View must be isInner on both paths")
        assertTrue(oracleView.isOuterGeneric, "IR oracle: View.isOuterGeneric must be true")
        assertTrue(
            metadataView.isOuterGeneric,
            "metadata path: View.isOuterGeneric must be true (index.kmClassOf(GenericOuter).typeParameters non-empty)",
        )
        // GenericOuter's own non-inner shape still matches.
        val oracleGO = classIn(oracle, "GenericOuter")
        val metadataGO = classIn(metadata.module, "GenericOuter")
        assertEquals(oracleGO.typeParameters.map { it.name }, metadataGO.typeParameters.map { it.name })

        // The NOW-ACCEPTED shape: map both trees through the shared mapper and compare the promoted
        // `View` byte-for-byte. The two front-ends' RAW pre-promotion outer-ctor-param type arguments
        // diverge (this class's own KDoc), but the mapper's promotion overwrites them identically from
        // `owner.typeParameters`, so the divergence must not survive mapping.
        val oracleMapped = mappedNestedClass(oracle, "GenericOuter", "View")
        val metadataMapped = mappedNestedClass(metadata.module, "GenericOuter", "View")
        assertEquals(listOf(NES("T")), oracleMapped.typeParams.map { it.name }, "IR-mapped View.typeParams")
        assertEquals(
            oracleMapped.typeParams.map { it.name },
            metadataMapped.typeParams.map { it.name },
            "mapped View.typeParams must match byte-for-byte across front-ends",
        )
        assertEquals(
            oracleMapped.ctorParams.map { it.name to it.type },
            metadataMapped.ctorParams.map { it.name to it.type },
            "mapped View.ctorParams (including the folded outer param's applied type arguments) must " +
                "match byte-for-byte across front-ends",
        )
    }

    @Test
    fun `the metadata path reports only located diagnostics on the inner-class slice`() {
        val innerRelated = metadata.diagnostics.filter {
            it.subject.contains("Inner") || it.subject.contains("Outer") || it.subject.contains("View")
        }
        assertTrue(
            innerRelated.all { it.location.fileName != NES("<unknown>") },
            "every inner-class-slice metadata diagnostic must be located: $innerRelated",
        )
    }

    @Test
    fun `falsifiability control -- perturbing Inner's describe member surfaces a named divergence`() {
        val perturbed = renameNestedFunction(metadata.module, "Inner", oldName = "describe", newName = "describe2")
        val diff = KModuleNormalizer.describe(oracle, perturbed)
        assertTrue(diff.isNotEmpty(), "expected at least one divergence line after perturbing Inner.describe, got none")
        assertTrue(
            diff.any {
                it.contains("Inner.describe")
            },
            "expected a divergence line naming Inner.describe, got: $diff",
        )
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun assertClassesEqual(simpleName: String) {
        val expected = normalizeStandaloneClass(classIn(oracle, simpleName))
        val actual = normalizeStandaloneClass(classIn(metadata.module, simpleName))
        assertEquals(expected, actual, "class $simpleName diverges between the IR oracle and the metadata path")
    }

    /** Maps [module] through the shared `KotlinToScala3Mapper` and returns the mapped nested
     *  [Scala3ClassDef] named [nestedSimpleName], hosted under [outerSimpleName]'s companion object. */
    private fun mappedNestedClass(
        module: KModule,
        outerSimpleName: String,
        nestedSimpleName: String,
    ): Scala3ClassDef {
        val mapped = module.mapped()
        // Mapping the WHOLE reach fixture module also re-maps every OTHER already-refused construct
        // (out-of-slice value-class shapes, etc.) -- only $outerSimpleName.$nestedSimpleName's own
        // diagnostics matter here.
        val relevant = mapped.unsupported.filter {
            outerSimpleName in it.declarationName.toString() || nestedSimpleName in it.declarationName.toString()
        }
        assertTrue(
            relevant.isEmpty(),
            "unexpected mapper diagnostics for $outerSimpleName.$nestedSimpleName: $relevant",
        )
        val objectDef = mapped.units
            .map { it.unit }
            .mapNotNull { it.objectDef }
            .single { it.simpleName == NES(outerSimpleName) }
        return objectDef.nestedClasses.single { it.simpleName == NES(nestedSimpleName) }
    }

    private fun classIn(module: KModule, simpleName: String): KClassDecl {
        fun search(classes: List<KClassDecl>): KClassDecl? {
            for (c in classes) {
                if (c.simpleName == NES(simpleName)) return c
                search(c.nested)?.let { return it }
            }
            return null
        }
        for ((packageName, fileName, classes) in module.files) {
            search(classes)?.let { return it }
        }
        error("class $simpleName not found in module (files: ${module.files.map { it.fileName }})")
    }

    private fun normalizeStandaloneClass(c: KClassDecl): KClassDecl = KModuleNormalizer
        .normalize(
            KModule(
                files = [
                    KFileDecl(
                        packageName = NES("x"),
                        fileName = NES("x.kt"),
                        classes = [c],
                    ),
                ],
            ),
        ).files
        .single()
        .classes
        .single()

    private fun renameNestedFunction(
        module: KModule,
        nestedSimpleName: String,
        oldName: String,
        newName: String,
    ): KModule {
        fun rewrite(c: KClassDecl): KClassDecl = c.copy(
            functions = if (c.simpleName == NES(nestedSimpleName)) {
                c.functions.map {
                    if (it.name == NES(oldName)) it.copy(name = NES(newName)) else it
                }
            } else {
                c.functions
            },
            nested = c.nested.map(::rewrite),
        )
        return module.copy(files = module.files.map { f -> f.copy(classes = f.classes.map(::rewrite)) })
    }
}
