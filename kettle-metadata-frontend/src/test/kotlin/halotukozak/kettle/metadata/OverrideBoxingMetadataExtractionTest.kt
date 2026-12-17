package halotukozak.kettle.metadata

import halotukozak.kettle.model.testing.shouldOverridePrimitiveGenericSupertypeMember
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmFunction
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmVariance
import kotlin.metadata.kind

/**
 * Proves `MetadataClassExtractor`'s override-boxing signal -- the metadata-front-end twin of
 * `OverrideBoxingIrExtractionTest`, via classpath-resolved `KmClass` signature matching instead of
 * `overriddenSymbols`.
 *
 * The primitive-bound case is proven against the REAL, classpath-resolved `kettle.reach.GRepo`/
 * `AppliedIntRepo` fixture pair (real compiled bytes, real `index.kmClassOf` resolution) -- the same
 * shape `OverrideBoxingIrExtractionTest` proves on the IR front-end. The two control cases exercise the
 * signature-matching logic directly against hand-built `KmClass`/`KmType` metadata (this file's own
 * `MetadataTypeMappingTest` sibling already establishes this as this module's own precedent for proving
 * pure metadata-shape logic without a real classfile round-trip).
 */
class OverrideBoxingMetadataExtractionTest {
    private val index = ClasspathIndex.of([reachFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val members = MetadataMemberExtractor(types, diagnostics)
    private val extractor = MetadataClassExtractor(index, types, members, diagnostics)

    @Test
    fun `real classpath-resolved AppliedIntRepo of() overriding GRepo's bare T bound to Int is flagged`() {
        val resolved = index.resolve(
            JvmInternalName("kettle/reach/AppliedIntRepo"),
        ) as ResolvedClassifier.KotlinAuthored
        val decl = extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()

        val of = decl.functions.single { it.name == NES("of") }
        of.returnType.shouldOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `real kotlin IntIterator next(), a declared function boxed by kotlinc, is flagged`() {
        val resolved = index.resolve(
            JvmInternalName("kotlin/collections/IntIterator"),
        ) as ResolvedClassifier.KotlinAuthored
        val decl = extractor.extractClass(resolved.classFile, resolved.kmClass).shouldNotBeNull()

        val next = decl.functions.single { it.name == NES("next") }
        next.returnType.shouldOverridePrimitiveGenericSupertypeMember()
        val nextInt = decl.functions.single { it.name == NES("nextInt") }
        nextInt.returnType.overridesPrimitiveGenericSupertypeMember shouldEqual false
    }

    /** `interfaceKm.of(): T`, `T` at index 0 -- mirrors `kettle.reach.GRepo<T>`'s own real shape. */
    private fun bareTypeParamInterface(): KmClass {
        val interfaceKm = KmClass().apply { name = "kettle/sample/GRepo" }
        interfaceKm.kind = ClassKind.INTERFACE
        interfaceKm.typeParameters += KmTypeParameter("T", 0, KmVariance.INVARIANT)
        val of = KmFunction("of")
        of.returnType = KmType().apply { classifier = KmClassifier.TypeParameter(0) }
        interfaceKm.functions += of
        return interfaceKm
    }

    private fun appliedTypeArgument(classifierName: String): KmType = KmType().apply {
        classifier = KmClassifier.Class(classifierName)
    }

    @Test
    fun `a bare type-parameter override bound to a REFERENCE type argument is NOT flagged`() {
        val interfaceKm = bareTypeParamInterface()
        val appliedType = KmType().apply {
            classifier = KmClassifier.Class("kettle/sample/GRepo")
            arguments += KmTypeProjection(KmVariance.INVARIANT, appliedTypeArgument("kotlin/String"))
        }

        val positions = extractor.run { interfaceKm.primitiveBoundOverridePositions(appliedType) }

        positions.shouldBeEmpty()
    }

    @Test
    fun `a member with no bare type-parameter return position is NOT flagged, even bound to a primitive`() {
        val interfaceKm = KmClass().apply { name = "kettle/sample/Sized" }
        interfaceKm.kind = ClassKind.INTERFACE
        interfaceKm.typeParameters += KmTypeParameter("T", 0, KmVariance.INVARIANT)
        val size = KmFunction("size")
        size.returnType = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") } // NOT a bare T ref
        interfaceKm.functions += size
        val appliedType = KmType().apply {
            classifier = KmClassifier.Class("kettle/sample/Sized")
            arguments += KmTypeProjection(KmVariance.INVARIANT, appliedTypeArgument("kotlin/Int"))
        }

        val positions = extractor.run { interfaceKm.primitiveBoundOverridePositions(appliedType) }

        positions shouldNotContain ("size" to 0)
    }
}
