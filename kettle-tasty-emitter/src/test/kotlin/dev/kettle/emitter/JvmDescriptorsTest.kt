package dev.kettle.emitter

import dev.kettle.emitter.classfile.JvmDescriptors
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Pins [JvmDescriptors] — the erasure table that turns any [Scala3TypeRef] Kettle can pickle into the
 * exact JVM descriptor its erasure uses.
 */
class JvmDescriptorsTest {
    @ParameterizedTest
    @MethodSource("primitiveTable")
    fun `every primitive erases to its exact one-letter descriptor`(
        dottedName: String,
        expected: String,
    ) {
        val (pkg, simple) = dottedName.split(".")
        assertEquals(expected, JvmDescriptors.descriptorOf(Scala3TypeRef(pkg, simple)))
    }

    @Test
    fun `java lang String erases to its binary-name descriptor`() {
        assertEquals("Ljava/lang/String;", JvmDescriptors.descriptorOf(Scala3TypeRef("java.lang", "String")))
    }

    @Test
    fun `scala Any and java lang Object both erase to Object`() {
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(Scala3TypeRef.ANY))
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(Scala3TypeRef.OBJECT))
    }

    @Test
    fun `an array of a reference type erases to its bracketed element descriptor`() {
        val color = Scala3TypeRef("kettle.sample", "Color")
        assertEquals("[Lkettle/sample/Color;", JvmDescriptors.descriptorOf(Scala3TypeRef.array(color)))
    }

    @Test
    fun `a plain reference type erases to its slash-qualified descriptor`() {
        assertEquals("Lkettle/sample/Point;", JvmDescriptors.descriptorOf(Scala3TypeRef("kettle.sample", "Point")))
    }

    @Test
    fun `a type-parameter ref erases to Object, the erasure of an unbounded parameter`() {
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(Scala3TypeRef.typeParam("T")))
    }

    // 08-07: a nested (owner-qualified) ref now reaches a real descriptor position -- runtime backing for
    // a Kotlin nested case class (Either$Left) needs it. `Owner$Inner` is simultaneously kotlinc's real
    // nested-class JVM name and Scala's own object-member flatname (the coincidence 08-07's whole
    // companion-object nested-class model rests on), so `scala.deriving.Mirror.Product` -- itself a nested
    // Scala type -- is a perfectly ordinary example of the same rendering, no longer a caller bug.
    @Test
    fun `an owner-qualified nested ref erases to its dollar-joined internal name`() {
        assertEquals("Lscala/deriving/Mirror\$Product;", JvmDescriptors.descriptorOf(Scala3TypeRef.MIRROR_PRODUCT))
    }

    @Test
    fun `internalNameOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef("arrow.core", "Either")
        val left = Scala3TypeRef("", "Left", owner = owner)
        assertEquals("arrow/core/Either\$Left", JvmDescriptors.internalNameOf(left))
    }

    @Test
    fun `internalNameOf dollar-joins a two-level nested ref`() {
        val outer = Scala3TypeRef("arrow.core", "Either")
        val middle = Scala3TypeRef("", "Left", owner = outer)
        val inner = Scala3TypeRef("", "Deeper", owner = middle)
        assertEquals("arrow/core/Either\$Left\$Deeper", JvmDescriptors.internalNameOf(inner))
    }

    @Test
    fun `descriptorOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef("arrow.core", "Either")
        val left = Scala3TypeRef("", "Left", owner = owner)
        assertEquals("Larrow/core/Either\$Left;", JvmDescriptors.descriptorOf(left))
    }

    // 08-06: an ordinary applied type (not scala.Array) is now representable end to end (Task 1), so its
    // erasure must be computable too -- the JVM drops type arguments for an ordinary generic, keeping only
    // the raw head's descriptor (unlike Array, whose element type stays part of the descriptor).
    @Test
    fun `an applied type whose simpleName is not Array erases to its raw head descriptor`() {
        val boxOfInt = Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.INT))
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfInt))
    }

    @Test
    fun `a nested applied type erases to its raw head descriptor, dropping arguments recursively`() {
        val boxOfBoxOfInt =
            Scala3TypeRef(
                "kettle.sample",
                "Box",
                typeArguments = listOf(Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.INT))),
            )
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfBoxOfInt))
    }

    @Test
    fun `an applied type argument that is a type parameter erases to Object, not a crash`() {
        // The exact shape a generic method's own applied return type takes, e.g. fun <A> A.boxed(): Box<A>.
        val boxOfA = Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.typeParam("A")))
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfA))
    }

    @Test
    fun `an array with other-than-one type argument throws`() {
        val badArray = Scala3TypeRef("scala", "Array", typeArguments = listOf(Scala3TypeRef.INT, Scala3TypeRef.INT))
        assertThrows(IllegalArgumentException::class.java) {
            JvmDescriptors.descriptorOf(badArray)
        }
    }

    @Test
    fun `methodDescriptor composes parameter descriptors and a return descriptor`() {
        val point = Scala3TypeRef("kettle.sample", "Point")
        assertEquals(
            "(II)Lkettle/sample/Point;",
            JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.INT, Scala3TypeRef.INT), point),
        )
    }

    @Test
    fun `methodDescriptor with no params still composes correctly`() {
        assertEquals(
            "()Ljava/lang/String;",
            JvmDescriptors.methodDescriptor(emptyList(), Scala3TypeRef.STRING),
        )
    }

    @Test
    fun `internalNameOf returns the slash-qualified internal name`() {
        assertEquals("kettle/sample/Point", JvmDescriptors.internalNameOf(Scala3TypeRef("kettle.sample", "Point")))
    }

    @Test
    fun `isPrimitive is true for a one-letter descriptor and false for a reference descriptor`() {
        assertTrue(JvmDescriptors.isPrimitive("I"))
        assertFalse(JvmDescriptors.isPrimitive("Ljava/lang/String;"))
    }

    @Test
    fun `boxedInternalName maps every primitive to its box type and null for a reference descriptor`() {
        assertEquals("java/lang/Boolean", JvmDescriptors.boxedInternalName("Z"))
        assertEquals("java/lang/Byte", JvmDescriptors.boxedInternalName("B"))
        assertEquals("java/lang/Character", JvmDescriptors.boxedInternalName("C"))
        assertEquals("java/lang/Short", JvmDescriptors.boxedInternalName("S"))
        assertEquals("java/lang/Integer", JvmDescriptors.boxedInternalName("I"))
        assertEquals("java/lang/Long", JvmDescriptors.boxedInternalName("J"))
        assertEquals("java/lang/Float", JvmDescriptors.boxedInternalName("F"))
        assertEquals("java/lang/Double", JvmDescriptors.boxedInternalName("D"))
        assertNull(JvmDescriptors.boxedInternalName("Ljava/lang/String;"))
    }

    @Test
    fun `boxesRunTimeUnboxMethod maps every primitive and null for a reference descriptor`() {
        assertEquals("unboxToBoolean", JvmDescriptors.boxesRunTimeUnboxMethod("Z"))
        assertEquals("unboxToByte", JvmDescriptors.boxesRunTimeUnboxMethod("B"))
        assertEquals("unboxToChar", JvmDescriptors.boxesRunTimeUnboxMethod("C"))
        assertEquals("unboxToShort", JvmDescriptors.boxesRunTimeUnboxMethod("S"))
        assertEquals("unboxToInt", JvmDescriptors.boxesRunTimeUnboxMethod("I"))
        assertEquals("unboxToLong", JvmDescriptors.boxesRunTimeUnboxMethod("J"))
        assertEquals("unboxToFloat", JvmDescriptors.boxesRunTimeUnboxMethod("F"))
        assertEquals("unboxToDouble", JvmDescriptors.boxesRunTimeUnboxMethod("D"))
        assertNull(JvmDescriptors.boxesRunTimeUnboxMethod("Ljava/lang/String;"))
    }

    // FBOUND-01 (Phase 37, plan 37-05): descriptorOf/methodDescriptor gain a defaulted
    // `typeParamBounds: Map<String, Scala3TypeRef>` parameter -- a BOUNDED type parameter now erases to its
    // first bound's own raw erasure (matching real kotlinc+javap, re-measured in
    // evidence/37-05-kotlinc-javap-erasure.txt), instead of unconditionally to Object.
    //
    // `comparableOfT` below is built directly with packageName "java.lang" (not "kotlin"), matching the
    // REAL kotlinc-measured erasure target `Ljava/lang/Comparable;` exactly. This is a deliberate unit-test
    // simplification: `kettle-mapper`'s `Scala3TypeMapping.BUILTINS` table has NO entry mapping
    // `kotlin.Comparable` to `java.lang.Comparable` today, so `KotlinToScala3Mapper.mapTypeParam`'s real
    // output for `T : Comparable<T>`'s upper bound is actually `Scala3TypeRef("kotlin", "Comparable", ...)`
    // -- which THIS module's `descriptorOf` (fed that ref) would erase to `Lkotlin/Comparable;`, not
    // `Ljava/lang/Comparable;`. That is a SEPARATE, out-of-scope `Scala3TypeMapping` gap (not a
    // `JvmDescriptors` gap): `descriptorOf` correctly erases WHATEVER applied ref it is given by dropping
    // its type arguments; it is not this module's job to know that Kotlin's `kotlin.Comparable` and Java's
    // `java.lang.Comparable` are the same runtime type. Flagged for plan 37-06 (which narrows the mapper's
    // own `FBOUNDED_METHOD_TYPE_PARAMETER` refuse) to confirm/address before the end-to-end forwarder for a
    // REAL `T : Comparable<T>` bound can match kotlinc's real descriptor.
    @Test
    fun `a bounded type parameter erases to its bound's raw erasure`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val comparableOfT = Scala3TypeRef("java.lang", "Comparable", typeArguments = listOf(tRef))
        val typeParamBounds = mapOf("T" to comparableOfT)
        assertEquals("Ljava/lang/Comparable;", JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds))
    }

    @Test
    fun `an unbounded type parameter still erases to Object, with no map or an empty one`() {
        val tRef = Scala3TypeRef.typeParam("T")
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(tRef))
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(tRef, typeParamBounds = emptyMap()))
    }

    @Test
    fun `a type parameter bounded by a non-self-referencing ordinary type erases to that type`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val typeParamBounds = mapOf("T" to Scala3TypeRef("kettle.sample", "Named"))
        assertEquals("Lkettle/sample/Named;", JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds))
    }

    @Test
    fun `methodDescriptor threads the bounds map through params AND return type`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val comparableOfT = Scala3TypeRef("java.lang", "Comparable", typeArguments = listOf(tRef))
        val typeParamBounds = mapOf("T" to comparableOfT)
        assertEquals(
            "(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            JvmDescriptors.methodDescriptor(listOf(tRef, tRef), tRef, typeParamBounds = typeParamBounds),
        )
    }

    @Test
    fun `a bound that is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam("U")
        // U's own "bound" is U itself -- a synthetic self-referential shape, pinning the termination rule:
        // the bound is looked up ONCE, then resolved with an EMPTY map, so the recursive call's own lookup
        // of "U" fails and falls through to Object rather than looping forever.
        val typeParamBounds = mapOf("U" to uRef)
        assertEquals("Ljava/lang/Object;", JvmDescriptors.descriptorOf(uRef, typeParamBounds = typeParamBounds))
    }

    companion object {
        @JvmStatic
        fun primitiveTable(): List<Array<Any>> =
            listOf(
                arrayOf("scala.Int", "I"),
                arrayOf("scala.Long", "J"),
                arrayOf("scala.Short", "S"),
                arrayOf("scala.Byte", "B"),
                arrayOf("scala.Boolean", "Z"),
                arrayOf("scala.Char", "C"),
                arrayOf("scala.Float", "F"),
                arrayOf("scala.Double", "D"),
                arrayOf("scala.Unit", "V"),
            )
    }
}
