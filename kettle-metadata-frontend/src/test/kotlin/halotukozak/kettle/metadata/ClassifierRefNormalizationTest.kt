package halotukozak.kettle.metadata

import halotukozak.kettle.metadata.support.shouldHaveSingleDiagnostic
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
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

    private fun classNamed(result: MetadataExtractionResult, simpleName: String): KClassDecl {
        val top = result.module.files.flatMap { it.classes }

        fun search(classes: List<KClassDecl>,): KClassDecl? {
            for (c in classes) {
                if (c.simpleName == NES(simpleName)) return c
                search(c.nested)?.let { return it }
            }
            return null
        }
        return withClue({ "class $simpleName not found (top-level: ${top.map { it.simpleName }})" }) {
            search(top).shouldNotBeNull()
        }
    }

    @Test
    fun `toAsmInternalName is package-visible (internal) and still a lossless dot-to-dollar replace`() {
        // Package-visible from this test's own package (halotukozak.kettle.metadata) -- would not compile at all if
        // MetadataClassExtractor.kt's toAsmInternalName were still `private`.
        "kettle/nested/Tree.Leaf".toAsmInternalName() shouldEqual JvmInternalName($$"kettle/nested/Tree$Leaf")
        "kettle/nested/Node.Impl".toAsmInternalName() shouldEqual JvmInternalName($$"kettle/nested/Node$Impl")
        // A top-level name (no dot) is unaffected.
        "kettle/nested/Wrapper".toAsmInternalName() shouldEqual JvmInternalName("kettle/nested/Wrapper")
    }

    @Test
    fun `the clean nested-classifier fixture extracts with ZERO diagnostics -- no spurious unresolved-classifier noise`() {
        val result = extract()

        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `Wrapper's superClass resolves to the NESTED Node-Impl -- classifierRef's nested-supertype path`() {
        val wrapper = classNamed(extract(), "Wrapper")

        val superClass = wrapper.superClass
        superClass.shouldNotBeNull()
        superClass.packageName shouldBe NES("kettle.nested")
        superClass.simpleName shouldBe NES("Node.Impl")
        // isValueClass would be silently wrong (always false) if this KTypeRef came from an UNRESOLVED
        // classifier -- Node.Impl is not a value class, so false is the correct answer here either way, but
        // reaching a non-null superClass at all already proves the resolve succeeded.
        superClass.isValueClass.shouldBeFalse()
    }

    @Test
    fun `Tree's sealed subclasses -- Leaf and Branch -- both resolve with the dot-joined nested name intact`() {
        val tree = classNamed(extract(), "Tree")

        tree.isSealed.shouldBeTrue()
        val names = tree.sealedSubclasses.map { it.type.simpleName }.toSet()
        names shouldBe setOf(NES("Tree.Leaf"), NES("Tree.Branch"))
        tree.sealedSubclasses.forAll { subclass ->
            subclass.isObject.shouldBeFalse()
            // A NESTED sealed subclass -- isTopLevel must be false (both Leaf and Branch are declared
            // INSIDE Tree, exactly like Arrow's Either.Left/Ior.Both).
            subclass.isTopLevel.shouldBeFalse()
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
        ref.packageName shouldBe NES("kettle.nested")
        ref.simpleName shouldBe NES("DoesNotExist")
        ref.isValueClass.shouldBeFalse()

        val diagnostic = diagnostics.all.shouldHaveSingleDiagnostic()
        diagnostic.subject shouldBe NES("kettle/nested/DoesNotExist")
        diagnostic.reason shouldBe "unresolved classifier on the classpath"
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

        ref.packageName shouldBe NES("kotlin.reflect")
        ref.simpleName shouldBe NES("KFunction1")
        ref.isInterface.shouldBeTrue()
        diagnostics.all.shouldBeEmpty()
    }
}
