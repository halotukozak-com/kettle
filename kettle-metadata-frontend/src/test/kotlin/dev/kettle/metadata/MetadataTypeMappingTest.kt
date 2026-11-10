package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmVariance
import kotlin.metadata.Visibility
import kotlin.metadata.isSecondary

/**
 * Proves `MetadataTypeMapper` against the real core fixture jar — types, type parameters, value
 * parameters and visibility all map onto `kettle-model` the same way `IrModuleExtractor` would.
 */
class MetadataTypeMappingTest {
    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val mapper = MetadataTypeMapperImpl(index, diagnostics)

    @Test
    fun `Point's primary-ctor param x maps to kotlin Int, non-nullable, not a type-parameter ref`() {
        val point = index.kmClassOf(NES("kettle/core/Point"))!!
        val primaryCtor = point.constructors.first { !it.isSecondary }
        val x = primaryCtor.valueParameters.first { it.name == "x" }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { x.type.toKotlin() } }

        assertEquals(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int")), ref)
        ref.isNullable.shouldBeFalse()
        ref.isTypeParameterRef.shouldBeFalse()
    }

    @Test
    fun `Crate's type parameter is OUT and Sink's is IN, carried verbatim`() {
        val crate = index.kmClassOf(NES("kettle/core/Crate"))!!
        val sink = index.kmClassOf(NES("kettle/core/Sink"))!!

        val crateT = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { crate.typeParameters.single().toKotlin() }
        }
        val sinkT = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { sink.typeParameters.single().toKotlin() }
        }

        assertEquals(NES("T"), crateT.name)
        assertEquals(KVariance.OUT, crateT.variance)
        assertEquals(NES("T"), sinkT.name)
        assertEquals(KVariance.IN, sinkT.variance)
    }

    @Test
    fun `Crate item's type resolves the numeric TypeParameter id to the name T through the scope stack`() {
        val crate = index.kmClassOf(NES("kettle/core/Crate"))!!
        val primaryCtor = crate.constructors.first { !it.isSecondary }
        val item = primaryCtor.valueParameters.single { it.name == "item" }
        val scope = TypeParameterScope.EMPTY.push(crate.typeParameters)

        val ref = context(KSourceLocation.UNKNOWN, scope) { mapper.run { item.type.toKotlin() } }

        assertEquals(KTypeRef.typeParameter(NES("T")), ref)
        ref.isTypeParameterRef.shouldBeTrue()
    }

    @Test
    fun `nested-scope probe - class-level and method-level ids resolve independently, popping loses the inner one`() {
        val classScope = TypeParameterScope.EMPTY.push([KmTypeParameter("T", 0, KmVariance.INVARIANT)])
        val methodScope = classScope.push([KmTypeParameter("R", 1, KmVariance.INVARIANT)])

        assertEquals("T", methodScope.nameOf(0))
        assertEquals("R", methodScope.nameOf(1))

        // "Popping" the method scope means going back to the pre-push scope value - R's id is then
        // unresolvable (a diagnostic-bearing fallback at the toK layer, never a crash here).
        assertEquals("T", classScope.nameOf(0))
        assertNull(classScope.nameOf(1))
    }

    @Test
    fun `a nested class name splits on the last slash, dot-nested simple name preserved`() {
        val type = KmType().apply {
            classifier = KmClassifier.Class("kettle/core/Widget.Companion")
        }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }

        assertEquals(NES("kettle.core"), ref.packageName)
        assertEquals(NES("Widget.Companion"), ref.simpleName)
    }

    @Test
    fun `visibility maps 1-to-1, PRIVATE_TO_THIS to PRIVATE, and an unmapped case defaults to PUBLIC`() {
        mapper.run {
            assertEquals(KVisibility.PUBLIC, Visibility.PUBLIC.toKotlin())
            assertEquals(KVisibility.PROTECTED, Visibility.PROTECTED.toKotlin())
            assertEquals(KVisibility.INTERNAL, Visibility.INTERNAL.toKotlin())
            assertEquals(KVisibility.PRIVATE, Visibility.PRIVATE.toKotlin())
            assertEquals(KVisibility.PRIVATE, Visibility.PRIVATE_TO_THIS.toKotlin())
            assertEquals(KVisibility.PUBLIC, Visibility.LOCAL.toKotlin())
        }
    }

    private fun starProbeParamType(function: String): KTypeRef {
        val probe = index.kmClassOf(NES("kettle/core/StarProbe"))!!
        val param = probe.functions
            .single { it.name == function }
            .valueParameters
            .single()
        return context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { param.type.toKotlin() } }
    }

    @Test
    fun `a star projection against an unbounded covariant parameter keeps its slot as kotlin Any`() {
        val ref = starProbeParamType("crate")

        assertEquals(NES("Crate"), ref.simpleName)
        assertEquals(
            listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any"))),
            ref.typeArguments,
        )
    }

    @Test
    fun `a star projection against a contravariant parameter keeps its slot as kotlin Nothing`() {
        val ref = starProbeParamType("sink")

        assertEquals(NES("Sink"), ref.simpleName)
        assertEquals(
            listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing"))),
            ref.typeArguments,
        )
    }

    @Test
    fun `a star projection against an invariant parameter is still dropped, no single type is sound for it`() {
        val ref = starProbeParamType("shelf")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
    }

    @Test
    fun `a star projection against an explicitly bounded covariant parameter is still dropped`() {
        val ref = starProbeParamType("labelled")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
    }

    @Test
    fun `a star projection on a kotlin stdlib type is still dropped`() {
        val ref = starProbeParamType("list")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
    }

    private fun classType(name: String) = KmType().apply { classifier = KmClassifier.Class(name) }

    @Test
    fun `isInterface matches the IR front end for interfaces, classes, annotations and Kotlin built-ins`() {
        fun isInterfaceOf(name: String) = context(
            KSourceLocation.UNKNOWN,
            TypeParameterScope.EMPTY,
        ) { mapper.run { classType(name).toKotlin() } }.isInterface

        // Kotlin interface / class on the real core fixture jar.
        isInterfaceOf("kettle/core/Greeter").shouldBeTrue()
        isInterfaceOf("kettle/core/Point").shouldBeFalse()

        // JDK: an interface, an abstract class, and an annotation (annotations carry ACC_INTERFACE but are
        // not interfaces here, matching IR's ANNOTATION_CLASS kind).
        isInterfaceOf("java/io/Serializable").shouldBeTrue()
        isInterfaceOf("java/lang/Number").shouldBeFalse()
        isInterfaceOf("java/lang/Deprecated").shouldBeFalse()

        // Kotlin built-in interfaces, never resolved (no physical .class file).
        isInterfaceOf("kotlin/Comparable").shouldBeTrue()
        isInterfaceOf("kotlin/collections/List").shouldBeTrue()
        isInterfaceOf("kotlin/Function1").shouldBeTrue()

        // Kotlin built-in non-interfaces.
        isInterfaceOf("kotlin/Any").shouldBeFalse()
        isInterfaceOf("kotlin/String").shouldBeFalse()
        isInterfaceOf("kotlin/Int").shouldBeFalse()
    }

    @Test
    fun `a type parameter's upper bounds carry isInterface so the mapper can sort a class bound first`() {
        val tp = KmTypeParameter("T", 0, KmVariance.INVARIANT)
        tp.upperBounds += classType("kettle/core/Greeter")
        tp.upperBounds += classType("kettle/core/Point")
        val scope = TypeParameterScope.EMPTY.push(listOf(tp))

        val mapped = context(KSourceLocation.UNKNOWN, scope) { mapper.run { tp.toKotlin() } }

        assertEquals(listOf(true, false), mapped.upperBounds.map { it.isInterface })
    }
}
