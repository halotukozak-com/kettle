package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class Scala3TypeMappingTest {
    @Test
    fun `kotlin Int maps to scala Int`() {
        val result = KTypeRef("kotlin", "Int").toScala3()
        assertEquals(Scala3TypeRef("scala", "Int"), result)
    }

    @Test
    fun `kotlin Any maps to the shared OBJECT constant`() {
        val result = KTypeRef("kotlin", "Any").toScala3()
        assertEquals(Scala3TypeRef.OBJECT, result)
    }

    @Test
    fun `kotlin String maps to java lang String`() {
        val result = KTypeRef("kotlin", "String").toScala3()
        assertEquals(Scala3TypeRef("java.lang", "String"), result)
    }

    @Test
    fun `every builtin maps to its documented Scala 3 target`() {
        val expected =
            mapOf(
                "kotlin.Any" to "java.lang.Object",
                "kotlin.Unit" to "scala.Unit",
                "kotlin.Nothing" to "scala.Nothing",
                "kotlin.Int" to "scala.Int",
                "kotlin.Long" to "scala.Long",
                "kotlin.Short" to "scala.Short",
                "kotlin.Byte" to "scala.Byte",
                "kotlin.Boolean" to "scala.Boolean",
                "kotlin.Char" to "scala.Char",
                "kotlin.Float" to "scala.Float",
                "kotlin.Double" to "scala.Double",
                "kotlin.String" to "java.lang.String",
                "kotlin.CharSequence" to "java.lang.CharSequence",
                "kotlin.Comparable" to "java.lang.Comparable",
                "kotlin.collections.Iterable" to "java.lang.Iterable",
                "kotlin.collections.MutableIterable" to "java.lang.Iterable",
                "kotlin.collections.Iterator" to "java.util.Iterator",
                "kotlin.collections.MutableIterator" to "java.util.Iterator",
                "kotlin.collections.Collection" to "java.util.Collection",
                "kotlin.collections.MutableCollection" to "java.util.Collection",
                "kotlin.collections.List" to "java.util.List",
                "kotlin.collections.MutableList" to "java.util.List",
                "kotlin.collections.Set" to "java.util.Set",
                "kotlin.collections.MutableSet" to "java.util.Set",
                "kotlin.collections.Map" to "java.util.Map",
                "kotlin.collections.MutableMap" to "java.util.Map",
            )
        assertEquals(expected.keys, Scala3TypeMapping.builtinNames, "the builtin table drifted")
        expected.forEach { (kotlinName, scalaName) ->
            val ref = KTypeRef(kotlinName.substringBeforeLast('.'), kotlinName.substringAfterLast('.'))
            assertEquals(scalaName, ref.toScala3().dottedName, "mapping for $kotlinName")
        }
    }

    @Test
    fun `user type maps identity`() {
        val result = KTypeRef("com.example", "Widget").toScala3()
        assertEquals(Scala3TypeRef("com.example", "Widget"), result)
    }

    @Test
    fun `type parameter reference maps to typeParam`() {
        val result = KTypeRef.typeParameter("T").toScala3()
        assertEquals(Scala3TypeRef.typeParam("T"), result)
        assertTrue(result.isTypeParamRef)
        assertEquals("", result.packageName)
    }

    @Test
    fun `nullability is discarded for reference types`() {
        val nullable = KTypeRef("kotlin", "String", isNullable = true).toScala3()
        val nonNullable = KTypeRef("kotlin", "String", isNullable = false).toScala3()
        assertEquals(nonNullable, nullable)
    }

    @Test
    fun `FIDELITY-03 -- a nullable Kotlin primitive boxes to its real java-lang wrapper class`() {
        // Fixed 2026-08-29: a nullable Int? boxes to java.lang.Integer at the real compiled JVM level
        // (javap-verified), unlike a non-nullable Int which stays the primitive scala.Int -- discarding
        // nullability here (as the old version of this test asserted) pickled a TASTY signature the real
        // compiled method does not have.
        val nullableInt = KTypeRef("kotlin", "Int", isNullable = true).toScala3()
        assertEquals(Scala3TypeRef("java.lang", "Integer"), nullableInt)
        val nonNullableInt = KTypeRef("kotlin", "Int", isNullable = false).toScala3()
        assertEquals(Scala3TypeRef("scala", "Int"), nonNullableInt)

        val nullableBoolean = KTypeRef("kotlin", "Boolean", isNullable = true).toScala3()
        assertEquals(Scala3TypeRef("java.lang", "Boolean"), nullableBoolean)

        val nullableChar = KTypeRef("kotlin", "Char", isNullable = true).toScala3()
        assertEquals(Scala3TypeRef("java.lang", "Character"), nullableChar)
    }

    // 08-06: an ordinary applied type now maps recursively instead of being refused -- the pickler's
    // APPLIEDtpt writer (appliedType()) was already there and 08-03 measured the signature-position shape.
    // A user (non-BUILTINS) type is used here deliberately -- kotlin.collections.List is now itself a
    // BUILTINS entry (FIDELITY-07's collection-type fix, 2026-08-28), covered by its own dedicated test
    // below; this one keeps testing the GENERIC identity-preserving applied-type path.
    @Test
    fun `applied generic type maps with its argument mapped recursively`() {
        val ref = KTypeRef("com.example", "Box", typeArguments = listOf(KTypeRef("kotlin", "String")))
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals("com.example", result.packageName)
        assertEquals("Box", result.simpleName)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), result.typeArguments)
        assertTrue(result.isApplied)
    }

    // FIDELITY-07 (fixed 2026-08-28): kotlin.collections.List erases to the REAL java.util.List at the JVM
    // level (Kotlin's official Java-interop "mapped types" table) -- the same shape of bug kotlin.FunctionN
    // had. See the BUILTINS table's own KDoc for how building examples/arrow-showcase found this.
    @Test
    fun `kotlin collections List maps to the real java util List`() {
        val ref = KTypeRef("kotlin.collections", "List", typeArguments = listOf(KTypeRef("kotlin", "String")))
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals("java.util", result.packageName)
        assertEquals("List", result.simpleName)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), result.typeArguments)
    }

    // 08-06: higher-kinded types (an applied TYPE-PARAMETER reference such as `F<A>`) remain refused --
    // Scala3TreePickler.requireSupportedReference has no measured TASTY form for them.
    @Test
    fun `a higher-kinded reference is still unrepresentable`() {
        val ref =
            KTypeRef(
                packageName = "",
                simpleName = "F",
                typeArguments = listOf(KTypeRef("kotlin", "Int")),
                isTypeParameterRef = true,
            )
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        assertTrue(reason != null && reason.contains("higher-kinded type"))
        assertThrows(IllegalArgumentException::class.java) { ref.toScala3() }
    }

    // 08-07: a nested-class dotted simple name (`Either.Left`) is now representable -- it maps to an
    // owner-qualified Scala3TypeRef via ownerQualified, reusing the same THIS/TYPEREF/TERMREFpkg chain
    // Mirror.Product already proved (see Scala3Tree.kt's Phase 8 KDoc). Only a dot chain containing a
    // non-identifier segment stays refused (the next test).
    @Test
    fun `nested-class dotted simple name maps to an owner-qualified reference`() {
        val ref = KTypeRef("com.example", "Outer.Inner")
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals("Inner", result.simpleName)
        assertEquals("", result.packageName)
        assertEquals(Scala3TypeRef("com.example", "Outer"), result.owner)
        assertTrue(result.isNested)
    }

    @Test
    fun `a deeper nested-class dotted simple name recurses its owner chain`() {
        val ref = KTypeRef("com.example", "A.B.C")
        val result = ref.toScala3()
        assertEquals("C", result.simpleName)
        assertEquals(Scala3TypeRef("", "B", owner = Scala3TypeRef("com.example", "A")), result.owner)
    }

    @Test
    fun `a nested-class reference with a non-identifier segment stays unrepresentable`() {
        val ref = KTypeRef("com.example", "Outer.9Inner")
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        assertTrue(reason != null && reason.contains("nested-class reference"))
        assertThrows(IllegalArgumentException::class.java) { ref.toScala3() }
    }

    @Test
    fun `representable references have no reason`() {
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("kotlin", "Any")))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("com.example", "Widget")))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef.typeParameter("T")))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("com.example", "Outer.Inner")))
    }

    @Test
    fun `toScala3 throws for an unrepresentable reference`() {
        val ref =
            KTypeRef(
                packageName = "",
                simpleName = "F",
                typeArguments = listOf(KTypeRef("kotlin", "Int")),
                isTypeParameterRef = true,
            )
        assertThrows(IllegalArgumentException::class.java) { ref.toScala3() }
        assertFalse(Scala3TypeMapping.unrepresentableReason(ref) == null)
    }

    // FIDELITY-07 (fixed 2026-08-28): a Kotlin function type (`kotlin.FunctionN`, the SOURCE-level marker
    // IrModuleExtractor reads) is now representable -- it maps to the REAL `kotlin.jvm.functions.FunctionN`
    // class, javap-verified to be the one Kotlin's own backend actually lowers a call site to.
    @Test
    fun `a Kotlin function type maps to the real kotlin jvm functions package`() {
        val ref =
            KTypeRef(
                "kotlin",
                "Function1",
                typeArguments = listOf(KTypeRef("kotlin", "Int"), KTypeRef("kotlin", "Int")),
            )
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals("kotlin.jvm.functions", result.packageName)
        assertEquals("Function1", result.simpleName)
        assertEquals(listOf(Scala3TypeRef("scala", "Int"), Scala3TypeRef("scala", "Int")), result.typeArguments)
    }

    @Test
    fun `a Kotlin function type of any arity maps, including zero-arg Function0`() {
        val ref = KTypeRef("kotlin", "Function0", typeArguments = listOf(KTypeRef("kotlin", "String")))
        val result = ref.toScala3()
        assertEquals("kotlin.jvm.functions", result.packageName)
        assertEquals("Function0", result.simpleName)
    }

    @Test
    fun `a function-type-typed argument inside another type maps recursively too`() {
        // e.g. Kotlin's `List<(Int) -> Int>` -- the function type is a TYPE ARGUMENT, not the head reference.
        val ref =
            KTypeRef(
                "kotlin.collections",
                "List",
                typeArguments =
                    listOf(
                        KTypeRef(
                            "kotlin",
                            "Function1",
                            typeArguments = listOf(KTypeRef("kotlin", "Int"), KTypeRef("kotlin", "Int")),
                        ),
                    ),
            )
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals("kotlin.jvm.functions", result.typeArguments.single().packageName)
        assertEquals("Function1", result.typeArguments.single().simpleName)
    }

    @Test
    fun `a non-function type named similarly is not mistaken for a Kotlin function type`() {
        // Guards isKotlinFunctionType's own package+regex check: only "kotlin" package, only "FunctionN".
        val wrongPackage = KTypeRef("com.example", "Function1")
        assertEquals(Scala3TypeRef("com.example", "Function1"), wrongPackage.toScala3())
        val wrongName = KTypeRef("kotlin", "FunctionLike")
        assertEquals(Scala3TypeRef("kotlin", "FunctionLike"), wrongName.toScala3())
    }

    // VALCLASS-01 (Phase 17): a table-stakes @JvmInline value class erases to its underlying primitive/String
    // at a direct non-nullable parameter/return position -- via tableStakesValueClassUnderlying, NOT toScala3,
    // so the unrepresentableReason refusal chain is byte-unchanged and every non-table-stakes shape stays
    // refused.

    private fun meters(nullable: Boolean = false, underlying: KTypeRef = KTypeRef("kotlin", "Double")) = KTypeRef(
        "kettle.sample",
        "Meters",
        isValueClass = true,
        isNullable = nullable,
        valueClassUnderlying = underlying,
    )

    @Test
    fun `a primitive-underlying value class erases to its underlying Scala type`() {
        assertEquals(Scala3TypeRef("scala", "Double"), Scala3TypeMapping.tableStakesValueClassUnderlying(meters()))
    }

    @Test
    fun `a String-underlying value class erases exactly as toScala3 maps kotlin String`() {
        val name =
            KTypeRef("kettle.sample", "Name", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "String"))
        assertEquals(
            KTypeRef("kotlin", "String").toScala3(),
            Scala3TypeMapping.tableStakesValueClassUnderlying(name),
        )
    }

    @Test
    fun `a nullable value class does not erase`() {
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(meters(nullable = true)))
    }

    @Test
    fun `a value class with a non-primitive underlying does not erase`() {
        val names =
            KTypeRef(
                "kettle.sample",
                "Names",
                isValueClass = true,
                valueClassUnderlying = KTypeRef(
                    "kotlin.collections",
                    "List",
                    typeArguments = listOf(KTypeRef("kotlin", "String")),
                ),
            )
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(names))
    }

    @Test
    fun `a value class whose underlying is itself a value class does not erase`() {
        val nested =
            KTypeRef(
                "kettle.sample",
                "Outer",
                isValueClass = true,
                valueClassUnderlying =
                    KTypeRef(
                        "kettle.sample",
                        "Inner",
                        isValueClass = true,
                        valueClassUnderlying = KTypeRef("kotlin", "Int"),
                    ),
            )
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(nested))
    }

    @Test
    fun `an ordinary reference never erases`() {
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef("kotlin", "Int")))
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef("com.example", "Widget")))
    }

    @Test
    fun `the value-class refusal chain is unchanged - every value class still has an unrepresentableReason`() {
        assertFalse(Scala3TypeMapping.unrepresentableReason(meters()) == null)
        assertEquals(
            dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS,
            Scala3TypeMapping.unrepresentableConstruct(meters()),
        )
        // a value class at a type-argument position stays refused via the unchanged argument recursion
        val listOfMeters = KTypeRef("kotlin.collections", "List", typeArguments = listOf(meters()))
        assertFalse(Scala3TypeMapping.unrepresentableReason(listOfMeters) == null)
    }

    // VALCLASS-02 (Phase 17, 17-03): `kotlin.UInt`/`ULong`/`UByte`/`UShort` ride VALCLASS-01's mechanism
    // UNCHANGED (`17-VALUE-CLASS-VERDICT.md` `valclass-02 route: rides-01`) -- their IR carries the same
    // single-primitive-underlying shape a source value class does (17-01 `UINT_IR_MATCHES_SOURCE_VC`), so
    // `tableStakesValueClassUnderlying` erases them with NO unsigned-specific code path.

    @Test
    fun `the four unsigned primitives erase to their signed Scala underlying via the same table-stakes path`() {
        val cases =
            mapOf(
                "UInt" to ("kotlin.Int" to Scala3TypeRef("scala", "Int")),
                "ULong" to ("kotlin.Long" to Scala3TypeRef("scala", "Long")),
                "UByte" to ("kotlin.Byte" to Scala3TypeRef("scala", "Byte")),
                "UShort" to ("kotlin.Short" to Scala3TypeRef("scala", "Short")),
            )
        for ((name, expectation) in cases) {
            val (underlyingName, expected) = expectation
            val ref =
                KTypeRef(
                    "kotlin",
                    name,
                    isValueClass = true,
                    valueClassUnderlying = KTypeRef("kotlin", underlyingName.substringAfter('.')),
                    // The real stdlib types implement `Comparable<T>` -- the iface-impl guard must NOT
                    // refuse them (they are sanctioned VALCLASS-02 deliverables).
                    valueClassHasExtraSupertype = true,
                )
            assertEquals(
                expected,
                Scala3TypeMapping.tableStakesValueClassUnderlying(ref),
                "kotlin.$name should erase to $expected",
            )
        }
    }

    @Test
    fun `a nullable unsigned-primitive value class does not erase`() {
        val nullableUInt =
            KTypeRef(
                "kotlin",
                "UInt",
                isValueClass = true,
                isNullable = true,
                valueClassUnderlying = KTypeRef("kotlin", "Int"),
            )
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(nullableUInt))
    }

    // VALCLASS-02 (17-03): the still-refused deep-cut guards, each proven with a fixture-shaped ref reaching
    // the real predicate (not merely trusting 17-01's measurement).

    @Test
    fun `an interface-implementing value class does not erase - iface-impl guard targeted`() {
        val ordinal =
            KTypeRef(
                "kettle.sample",
                "Ordinal",
                isValueClass = true,
                valueClassUnderlying = KTypeRef("kotlin", "Int"),
                valueClassHasExtraSupertype = true,
            )
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(ordinal))
        // No regression to 17-02's shipped case: a value class with NO extra supertype still erases.
        val plainOrdinal = ordinal.copy(valueClassHasExtraSupertype = false)
        assertEquals(Scala3TypeRef("scala", "Int"), Scala3TypeMapping.tableStakesValueClassUnderlying(plainOrdinal))
    }

    @Test
    fun `kotlin Result is refused with an explicit named diagnostic`() {
        val result =
            KTypeRef("kotlin", "Result", typeArguments = listOf(KTypeRef("kotlin", "Int")), isValueClass = true)
        val reason = Scala3TypeMapping.unrepresentableReason(result)
        assertFalse(reason == null, "kotlin.Result must be refused")
        assertTrue(
            reason!!.contains("kotlin.Result"),
            "the diagnostic must name kotlin.Result explicitly; got: $reason",
        )
        assertEquals(
            dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS,
            Scala3TypeMapping.unrepresentableConstruct(result),
        )
        assertNull(
            Scala3TypeMapping.tableStakesValueClassUnderlying(result),
            "kotlin.Result never erases at a table-stakes position",
        )
    }

    @Test
    fun `kotlin Result is refused even when a given IR read did not flag it as a value class`() {
        val result = KTypeRef("kotlin", "Result", typeArguments = listOf(KTypeRef("kotlin", "Int")))
        val reason = Scala3TypeMapping.unrepresentableReason(result)
        assertTrue(reason != null && reason.contains("kotlin.Result"), "got: $reason")
        assertEquals(
            dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS,
            Scala3TypeMapping.unrepresentableConstruct(result),
        )
    }

    // BYTEARRAY-01 (Phase 32): Kotlin's 8 JVM-primitive-array types are compiler "magic" types with no
    // `.class` file anywhere -- without a mapping entry they pickled a `TYPEREF <X>Array -> TERMREFpkg kotlin`
    // reference real dotc cannot resolve, which poisoned EVERY overload of a same-named method group (real
    // dotc overload-completion semantics -- 32-RESEARCH.md § Bug 1). They now map to `scala.Array[<element>]`
    // via the already-proven Scala3TypeRef.array factory. Driven from a single table so a future ninth entry
    // cannot be added without a test (32-RESEARCH.md Pitfall 3 -- all eight, not one).

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `every Kotlin primitive-array type maps to scala Array of its element primitive`(
        kotlinSimpleName: String,
        elementSimpleName: String,
        @Suppress("UNUSED_PARAMETER") descriptor: String,
    ) {
        val result = KTypeRef("kotlin", kotlinSimpleName).toScala3()
        assertEquals(
            Scala3TypeRef("scala", "Array", typeArguments = listOf(Scala3TypeRef("scala", elementSimpleName))),
            result,
            "kotlin.$kotlinSimpleName should map to scala.Array[scala.$elementSimpleName]",
        )
        assertEquals("Array", result.simpleName)
        assertEquals("scala", result.packageName)
        assertTrue(result.isApplied)
        assertEquals(Scala3TypeRef.array(Scala3TypeRef("scala", elementSimpleName)), result)
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `every Kotlin primitive-array type erases to its exact bracketed JVM descriptor`(
        kotlinSimpleName: String,
        @Suppress("UNUSED_PARAMETER") elementSimpleName: String,
        descriptor: String,
    ) {
        val mapped = KTypeRef("kotlin", kotlinSimpleName).toScala3()
        assertEquals(descriptor, JvmErasure.descriptorOf(mapped to emptyMap()), "kotlin.$kotlinSimpleName erasure")
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `no primitive-array type gains a new unrepresentableReason refusal`(
        kotlinSimpleName: String,
        @Suppress("UNUSED_PARAMETER") elementSimpleName: String,
        @Suppress("UNUSED_PARAMETER") descriptor: String,
    ) {
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef("kotlin", kotlinSimpleName)))
    }

    @Test
    fun `the primitive-array table has exactly the eight JVM-primitive-array names`() {
        assertEquals(
            setOf(
                "kotlin.ByteArray",
                "kotlin.IntArray",
                "kotlin.LongArray",
                "kotlin.ShortArray",
                "kotlin.FloatArray",
                "kotlin.DoubleArray",
                "kotlin.CharArray",
                "kotlin.BooleanArray",
            ),
            Scala3TypeMapping.primitiveArrayNames,
            "the primitive-array table drifted",
        )
    }

    @Test
    fun `pre-existing mappings are unchanged - a primitive scalar is not array-mapped`() {
        // kotlin.Byte is the SCALAR, distinct from kotlin.ByteArray.
        assertEquals(Scala3TypeRef("scala", "Byte"), KTypeRef("kotlin", "Byte").toScala3())
        assertEquals(Scala3TypeRef("java.lang", "String"), KTypeRef("kotlin", "String").toScala3())
        val listOfString =
            KTypeRef("kotlin.collections", "List", typeArguments = listOf(KTypeRef("kotlin", "String"))).toScala3()
        assertEquals("java.util.List", listOfString.dottedName)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), listOfString.typeArguments)
        assertEquals(
            Scala3TypeRef("java.lang", "Integer"),
            KTypeRef("kotlin", "Int", isNullable = true).toScala3(),
        )
    }

    @Test
    fun `a type named like a primitive array but in another package is not array-mapped`() {
        // The lookup is keyed on the full dottedName, not the simple name.
        assertEquals(
            Scala3TypeRef("com.example", "ByteArray"),
            KTypeRef("com.example", "ByteArray").toScala3(),
        )
    }

    // 32-RESEARCH.md Open Question 1 -- generic `kotlin.Array<T>` is a genuinely distinct shape from the
    // eight primitive specializations and is DELIBERATELY not primitive-array-mapped this phase. Reasons:
    // (1) not named by BYTEARRAY-01/02's text; (2) ROADMAP v1.4 "no speculative gap-hunting" routes a new
    // gap to v1.5; (3) its element is a full recursive KTypeRef, so nullability/boxing, variance and the
    // [Ljava/lang/Object;-vs-[Ljava/lang/String; erasure choice all need their own ground-truth measurement
    // 32-RESEARCH.md did NOT do (its OQ1 confidence is MEDIUM). This test PINS today's behaviour so the
    // routing is a measured fact, not an assumption -- it is a known gap, not a desired behaviour.
    @Test
    fun `generic kotlin Array is deliberately NOT primitive-array-mapped -- pinned, routed to v1_5`() {
        val ref = KTypeRef("kotlin", "Array", typeArguments = listOf(KTypeRef("kotlin", "String")))
        val threeReasons =
            "kotlin.Array<T> is out of Phase 32 scope: (1) not named by BYTEARRAY-01/02; " +
                "(2) ROADMAP v1.4 'no speculative gap-hunting' -> v1.5 candidate; " +
                "(3) generic element carries an UNMEASURED nullability/variance/erasure design question."
        // MEASURED current behaviour: kotlin.Array is not in PRIMITIVE_ARRAY_ELEMENTS and not in BUILTINS,
        // so it falls through toScala3's generic tail to an identity-shaped reference with its argument
        // mapped recursively. This is the v1.5-routed known gap.
        assertNull(Scala3TypeMapping.unrepresentableReason(ref), threeReasons)
        val result = ref.toScala3()
        assertEquals("kotlin", result.packageName, threeReasons)
        assertEquals("Array", result.simpleName, threeReasons)
        assertEquals(listOf(Scala3TypeRef("java.lang", "String")), result.typeArguments, threeReasons)
        assertFalse("kotlin.Array" in Scala3TypeMapping.primitiveArrayNames, threeReasons)
    }

    companion object {
        @JvmStatic
        fun primitiveArrayTable(): List<Array<Any>> = listOf(
            arrayOf("ByteArray", "Byte", "[B"),
            arrayOf("IntArray", "Int", "[I"),
            arrayOf("LongArray", "Long", "[J"),
            arrayOf("ShortArray", "Short", "[S"),
            arrayOf("FloatArray", "Float", "[F"),
            arrayOf("DoubleArray", "Double", "[D"),
            arrayOf("CharArray", "Char", "[C"),
            arrayOf("BooleanArray", "Boolean", "[Z"),
        )
    }
}
