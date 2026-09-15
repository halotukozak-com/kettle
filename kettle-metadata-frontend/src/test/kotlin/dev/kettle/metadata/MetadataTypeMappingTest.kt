package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmVariance
import kotlin.metadata.Visibility
import kotlin.metadata.isSecondary

/**
 * Proves `MetadataTypeMapper` against the real Phase-20 core fixture jar — types, type parameters, value
 * parameters and visibility all map onto `kettle-model` the same way `IrModuleExtractor` would.
 */
class MetadataTypeMappingTest {
    private val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
    private val diagnostics = MetadataDiagnostics()
    private val mapper = MetadataTypeMapper(index, diagnostics)

    @Test
    fun `Point's primary-ctor param x maps to kotlin Int, non-nullable, not a type-parameter ref`() {
        val point = index.kmClassOf("kettle/core/Point")!!
        val primaryCtor = point.constructors.first { !it.isSecondary }
        val x = primaryCtor.valueParameters.first { it.name == "x" }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { x.type.toKotlin() } }

        assertEquals(KTypeRef(packageName = "kotlin", simpleName = "Int"), ref)
        assertFalse(ref.isNullable)
        assertFalse(ref.isTypeParameterRef)
    }

    @Test
    fun `Crate's type parameter is OUT and Sink's is IN, carried verbatim`() {
        val crate = index.kmClassOf("kettle/core/Crate")!!
        val sink = index.kmClassOf("kettle/core/Sink")!!

        val crateT =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                mapper.run { crate.typeParameters.single().toKotlin() }
            }
        val sinkT =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                mapper.run { sink.typeParameters.single().toKotlin() }
            }

        assertEquals("T", crateT.name)
        assertEquals(KVariance.OUT, crateT.variance)
        assertEquals("T", sinkT.name)
        assertEquals(KVariance.IN, sinkT.variance)
    }

    @Test
    fun `Crate item's type resolves the numeric TypeParameter id to the name T through the scope stack`() {
        val crate = index.kmClassOf("kettle/core/Crate")!!
        val primaryCtor = crate.constructors.first { !it.isSecondary }
        val item = primaryCtor.valueParameters.single { it.name == "item" }
        val scope = TypeParameterScope.EMPTY.push(crate.typeParameters)

        val ref = context(KSourceLocation.UNKNOWN, scope) { mapper.run { item.type.toKotlin() } }

        assertEquals(KTypeRef.typeParameter("T"), ref)
        assertTrue(ref.isTypeParameterRef)
    }

    @Test
    fun `nested-scope probe - class-level and method-level ids resolve independently, popping loses the inner one`() {
        val classScope = TypeParameterScope.EMPTY.push(listOf(KmTypeParameter("T", 0, KmVariance.INVARIANT)))
        val methodScope = classScope.push(listOf(KmTypeParameter("R", 1, KmVariance.INVARIANT)))

        assertEquals("T", methodScope.nameOf(0))
        assertEquals("R", methodScope.nameOf(1))

        // "Popping" the method scope means going back to the pre-push scope value - R's id is then
        // unresolvable (a diagnostic-bearing fallback at the toK layer, never a crash here).
        assertEquals("T", classScope.nameOf(0))
        assertNull(classScope.nameOf(1))
    }

    @Test
    fun `a nested class name splits on the last slash, dot-nested simple name preserved`() {
        val type =
            KmType().apply {
                classifier = KmClassifier.Class("kettle/core/Widget.Companion")
            }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }

        assertEquals("kettle.core", ref.packageName)
        assertEquals("Widget.Companion", ref.simpleName)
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
}
