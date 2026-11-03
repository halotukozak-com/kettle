package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType

/**
 * Proves `MetadataTypeMapper.classifierRef`'s dot-vs-`$` fix: a dot-joined nested classifier that IS on the
 * classpath (a nested sealed subclass, or a nested class used as a declared supertype) now resolves with
 * ZERO spurious "unresolved classifier" diagnostic, while a genuinely-absent classifier still diagnoses
 * exactly once -- the fix narrows false positives only, never suppresses a real miss. Drives the REAL
 * `MetadataModuleExtractor.extractFrom` over the `nestedClassifierFixture` jar (`kettle.nested.*`), never a
 * hand-built `KmClass`, except for the one isolating real-miss control below (no real fixture class
 * references a classifier that is genuinely absent from its own classpath -- mirrors
 * `DataEnumSealedExtractionTest`'s own precedent for a case no real fixture carries).
 */
class ClassifierRefNormalizationTest {
    private fun extract(): MetadataExtractionResult =
        MetadataModuleExtractor.extractFrom(nestedClassifierFixtureJar, [kotlinStdlibJar])

    private fun classNamed(result: MetadataExtractionResult, simpleName: String) = result.module.files
        .flatMap {
            it.classes
        }.let { top ->
            fun search(
                classes: List<dev.kettle.model.intermediate.KClassDecl>,
            ): dev.kettle.model.intermediate.KClassDecl? {
                for (c in classes) {
                    if (c.simpleName == Name(simpleName)) return c
                    search(c.nested)?.let { return it }
                }
                return null
            }
            search(top) ?: error("class $simpleName not found (top-level: ${top.map { it.simpleName }})")
        }

    @Test
    fun `toAsmInternalName is package-visible (internal) and still a lossless dot-to-dollar replace`() {
        // Package-visible from this test's own package (dev.kettle.metadata) -- would not compile at all if
        // MetadataClassExtractor.kt's toAsmInternalName were still `private`.
        assertEquals(Name("kettle/nested/Tree\$Leaf"), "kettle/nested/Tree.Leaf".toAsmInternalName())
        assertEquals(Name("kettle/nested/Node\$Impl"), "kettle/nested/Node.Impl".toAsmInternalName())
        // A top-level name (no dot) is unaffected.
        assertEquals(Name("kettle/nested/Wrapper"), "kettle/nested/Wrapper".toAsmInternalName())
    }

    @Test
    fun `the clean nested-classifier fixture extracts with ZERO diagnostics -- no spurious unresolved-classifier noise`() {
        val result = extract()

        assertTrue(
            result.diagnostics.isEmpty(),
            "expected zero diagnostics on the clean nested-classifier fixture (a non-empty list means the " +
                "dot-vs-\$ gap is still open), got: ${result.diagnostics}",
        )
    }

    @Test
    fun `Wrapper's superClass resolves to the NESTED Node-Impl -- classifierRef's nested-supertype path`() {
        val wrapper = classNamed(extract(), "Wrapper")

        val superClass = wrapper.superClass
        assertTrue(superClass != null, "expected Wrapper.superClass to resolve, got null")
        assertEquals(Name("kettle.nested"), superClass!!.packageName)
        assertEquals(Name("Node.Impl"), superClass.simpleName)
        // isValueClass would be silently wrong (always false) if this KTypeRef came from an UNRESOLVED
        // classifier -- Node.Impl is not a value class, so false is the correct answer here either way, but
        // reaching a non-null superClass at all already proves the resolve succeeded.
        assertFalse(superClass.isValueClass)
    }

    @Test
    fun `Tree's sealed subclasses -- Leaf and Branch -- both resolve with the dot-joined nested name intact`() {
        val tree = classNamed(extract(), "Tree")

        assertTrue(tree.isSealed)
        val names = tree.sealedSubclasses.map { it.type.simpleName }.toSet()
        assertEquals(setOf(Name("Tree.Leaf"), Name("Tree.Branch")), names)
        tree.sealedSubclasses.forEach { subclass ->
            assertFalse(subclass.isObject, "${subclass.type.simpleName} is a class, not an object")
            // A NESTED sealed subclass -- isTopLevel must be false (both Leaf and Branch are declared
            // INSIDE Tree, exactly like Arrow's Either.Left/Ior.Both).
            assertFalse(subclass.isTopLevel, "${subclass.type.simpleName} is nested inside Tree, not top-level")
        }
    }

    @Test
    fun `a genuinely-absent classifier still diagnoses exactly once -- the fix narrows false positives only`() {
        // Hand-authored KmType, isolating classifierRef directly (mirrors DataEnumSealedExtractionTest's own
        // precedent for a case no real fixture carries): no real fixture class references a classifier
        // that is genuinely missing from its own classpath, so this builds that classifier reference by
        // hand against an index that indexes ONLY the nested-classifier fixture jar itself (no stdlib) --
        // "kettle/nested/DoesNotExist" is not, and can never be, present there.
        val index = ClasspathIndex.of([nestedClassifierFixtureJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val missingType = KmType().apply { classifier = KmClassifier.Class("kettle/nested/DoesNotExist") }

        val ref = types.run { context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { missingType.toKotlin() } }

        // Still a legal, best-effort KTypeRef -- never a crash ("skip with warning, never abort").
        assertEquals(Name("kettle.nested"), ref.packageName)
        assertEquals(Name("DoesNotExist"), ref.simpleName)
        assertFalse(ref.isValueClass)

        assertEquals(1, diagnostics.all.size, "expected exactly one diagnostic, got: ${diagnostics.all}")
        val diagnostic = diagnostics.all.single()
        assertEquals("kettle/nested/DoesNotExist", diagnostic.subject)
        assertEquals("unresolved classifier on the classpath", diagnostic.reason)
    }

    @Test
    fun `kotlin reflect KFunctionN classifiers never diagnose -- same no-backing-class treatment as kotlin FunctionN`() {
        // kotlin.reflect.KFunction1 has no .class file on any real classpath either (kotlinc erases every
        // arity to the arity-less kotlin.reflect.KFunction); index.resolve would legitimately fail for it,
        // so classifierRef must recognize it by name alone, exactly like KOTLIN_FUNCTION_TYPE_CLASSIFIER
        // already does for kotlin/Function0..22.
        val index = ClasspathIndex.of([nestedClassifierFixtureJar])
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapperImpl(index, diagnostics)
        val kFunction1Type = KmType().apply { classifier = KmClassifier.Class("kotlin/reflect/KFunction1") }

        val ref = types.run { context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { kFunction1Type.toKotlin() } }

        assertEquals(Name("kotlin.reflect"), ref.packageName)
        assertEquals(Name("KFunction1"), ref.simpleName)
        assertTrue(ref.isInterface, "kotlin.reflect.KFunctionN is an interface")
        assertTrue(diagnostics.all.isEmpty(), "expected zero diagnostics, got: ${diagnostics.all}")
    }
}
