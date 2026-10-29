package dev.kettle.emitter

import dev.kettle.emitter.classfile.JvmDescriptors
import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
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
    fun `every primitive erases to its exact one-letter descriptor`(dottedName: String, expected: String) {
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

    // A nested (owner-qualified) ref reaches a real descriptor position -- runtime backing for
    // a Kotlin nested case class (Either$Left) needs it. `Owner$Inner` is simultaneously kotlinc's real
    // nested-class JVM name and Scala's own object-member flatname (the coincidence the whole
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

    // An ordinary applied type (not scala.Array) is representable end to end, so its
    // erasure must be computable too -- the JVM drops type arguments for an ordinary generic, keeping only
    // the raw head's descriptor (unlike Array, whose element type stays part of the descriptor).
    @Test
    fun `an applied type whose simpleName is not Array erases to its raw head descriptor`() {
        val boxOfInt = Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.INT))
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfInt))
    }

    @Test
    fun `a nested applied type erases to its raw head descriptor, dropping arguments recursively`() {
        val boxOfBoxOfInt = Scala3TypeRef(
            "kettle.sample",
            "Box",
            typeArguments = listOf(
                Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.INT)),
            ),
        )
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfBoxOfInt))
    }

    @Test
    fun `an applied type argument that is a type parameter erases to Object, not a crash`() {
        // The exact shape a generic method's own applied return type takes, e.g. fun <A> A.boxed(): Box<A>.
        val boxOfA = Scala3TypeRef("kettle.sample", "Box", typeArguments = listOf(Scala3TypeRef.typeParam("A")))
        assertEquals("Lkettle/sample/Box;", JvmDescriptors.descriptorOf(boxOfA))
    }

    // The exact javap-measured erasure of a generic kotlin.Array<T> element (real http4k-core's
    // `routes(vararg Pair<Method, HttpHandler>)`) -- proves scala.Array[T]'s descriptor keeps working when T
    // is itself a non-primitive, applied type, not just the reference-type shape the earlier test above
    // already covers.
    @Test
    fun `generic kotlin Array erases to a JVM array descriptor`() {
        assertEquals(
            "[Ljava/lang/String;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(Scala3TypeRef("java.lang", "String"))),
        )
        assertEquals(
            "[Lkotlin/Pair;",
            JvmDescriptors.descriptorOf(
                Scala3TypeRef.array(
                    Scala3TypeRef(
                        "kotlin",
                        "Pair",
                        typeArguments = listOf(Scala3TypeRef("java.lang", "String"), Scala3TypeRef("scala", "Int")),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `SCALA_IMMUTABLE_SEQ erases to the exact descriptor dotc's own repeated-parameter erasure produces`() {
        assertEquals(
            "Lscala/collection/immutable/Seq;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.SCALA_IMMUTABLE_SEQ),
        )
    }

    @Test
    fun `scala repeated is a signature-only type -- descriptorOf refuses to erase it`() {
        val repeated = Scala3TypeRef.repeated(Scala3TypeRef("java.lang", "String"))
        val ex = assertThrows(IllegalArgumentException::class.java) {
            JvmDescriptors.descriptorOf(repeated)
        }
        assertTrue(
            ex.message.orEmpty().contains("scala.<repeated>"),
            "expected the failure to name scala.<repeated>, got: ${ex.message}",
        )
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

    // descriptorOf/methodDescriptor gain a defaulted
    // `typeParamBounds: Map<String, Scala3TypeRef>` parameter -- a BOUNDED type parameter now erases to its
    // first bound's own raw erasure (matching real kotlinc+javap), instead of unconditionally to Object.
    //
    // `comparableOfT` is built directly as `java.lang.Comparable` because that is the real erasure target
    // kotlinc emits, and the mapper's own BUILTINS table (`kotlin.Comparable` -> `java.lang.Comparable`)
    // produces exactly this ref for a real `T : Comparable<T>` bound.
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

    // kotlinc erases a bounded vararg element to its bound, javap-measured against a real `T...` parameter.
    @Test
    fun `a bounded type parameter used as an array element erases to its bound's bracketed descriptor`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val comparableOfT = Scala3TypeRef("java.lang", "Comparable", typeArguments = listOf(tRef))
        assertEquals(
            "[Ljava/lang/Comparable;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = mapOf("T" to comparableOfT)),
        )
    }

    @Test
    fun `an array element bounded by a non-self-referencing type erases to that bound`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val bound = Scala3TypeRef("java.lang", "CharSequence")
        assertEquals(
            "[Ljava/lang/CharSequence;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = mapOf("T" to bound)),
        )
    }

    @Test
    fun `an unbounded type parameter array element still erases to bracketed Object`() {
        val tRef = Scala3TypeRef.typeParam("T")
        assertEquals("[Ljava/lang/Object;", JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef)))
        assertEquals(
            "[Ljava/lang/Object;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = emptyMap()),
        )
    }

    @Test
    fun `an array element whose bound is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam("U")
        assertEquals(
            "[Ljava/lang/Object;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(uRef), typeParamBounds = mapOf("U" to uRef)),
        )
    }

    @Test
    fun `methodDescriptor threads the bounds map into a vararg array element, matching Arrow's real sort descriptor`() {
        val tRef = Scala3TypeRef.typeParam("T")
        val comparableOfT = Scala3TypeRef("java.lang", "Comparable", typeArguments = listOf(tRef))
        val typeParamBounds = mapOf("T" to comparableOfT)
        assertEquals(
            "(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;",
            JvmDescriptors.methodDescriptor(
                listOf(tRef, Scala3TypeRef.array(tRef)),
                Scala3TypeRef("java.util", "List", typeArguments = listOf(tRef)),
                typeParamBounds = typeParamBounds,
            ),
        )
    }

    @Test
    fun `the live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element to Comparable`() {
        val module = KModule(
            listOf(
                KFileDecl(
                    "bounds",
                    "BoundedVararg.kt",
                    classes = listOf(
                        KClassDecl(
                            packageName = "bounds",
                            simpleName = "BoundedVararg",
                            shape = KPlainClass(),
                            functions = listOf(
                                KFunctionDecl(
                                    name = "sortedOf",
                                    returnType = KTypeRef(
                                        "kotlin.collections",
                                        "List",
                                        typeArguments = listOf(KTypeRef.typeParameter("T")),
                                    ),
                                    typeParameters = listOf(
                                        KTypeParam(
                                            "T",
                                            upperBounds = listOf(
                                                KTypeRef(
                                                    "kotlin",
                                                    "Comparable",
                                                    typeArguments = listOf(KTypeRef.typeParameter("T")),
                                                ),
                                            ),
                                        ),
                                    ),
                                    valueParameters = listOf(
                                        KValueParam(
                                            "xs",
                                            KTypeRef(
                                                "kotlin",
                                                "Array",
                                                typeArguments = listOf(KTypeRef.typeParameter("T")),
                                            ),
                                            varargElementType = KTypeRef.typeParameter("T"),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ).mapped()
        assertTrue(module.unsupported.isEmpty(), "unexpected refusal: ${module.unsupported}")
        val def = module.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == "sortedOf" }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        assertEquals("([Ljava/lang/Comparable;)Ljava/util/List;", descriptors?.host)
        assertEquals("java/lang/Comparable", descriptors?.varargElementInternalName)
    }

    // kotlinc javap ground truth for multi-bound method type parameters; JvmErasureTest pins the identical
    // strings.
    /*
     * kotlinc javap ground truth, default package (quoted verbatim):
     *   MethodAB -> (LA;)LA;                        MethodBA -> (LB;)LB;
     *   MethodMixedInterfaceFirst -> (LBase;)LBase; MethodMixedClassFirst -> (LBase;)LBase;
     *   MethodFBoundPlusInterface -> (Ljava/lang/Comparable;)Ljava/lang/Comparable;
     *   ControlUnbounded -> (Ljava/lang/Object;)Ljava/lang/Object; ControlSingleBound -> (LA;)LA;
     *
     * Scala3TypeRef cannot represent a package-less top-level type (a plain ref's own invariant requires a
     * non-empty package unless it is a type-parameter ref or owner-qualified), so every shape below is
     * pinned under a real package ("bounds") instead -- only the package prefix differs from the numbers
     * above.
     */
    @ParameterizedTest
    @MethodSource("boundTable")
    fun `methodDescriptor pins the kotlinc multi-bound ground truth, table-level`(
        name: String,
        bound: Scala3TypeRef?,
        expected: String,
    ) {
        val t = Scala3TypeRef.typeParam("T")
        val typeParamBounds = bound?.let { mapOf("T" to it) } ?: emptyMap()
        assertEquals(expected, JvmDescriptors.methodDescriptor(listOf(t), t, typeParamBounds = typeParamBounds), name)
    }

    @ParameterizedTest
    @MethodSource("pipelineTable")
    fun `the live VarargOverloadDisambiguation pipeline reproduces the same descriptor for each multi-bound shape`(
        shapeName: String,
        bounds: List<KTypeRef>,
        expected: String,
    ) {
        val result = mapPickShape(shapeName, bounds)
        assertTrue(result.unsupported.isEmpty(), "unexpected refusal: ${result.unsupported}")
        val def = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == "pick" }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        assertEquals(expected, descriptors?.host, shapeName)
        assertEquals(descriptors?.host, descriptors?.facade, "no vararg in this shape -- facade must equal host")
    }

    // scalac 3.9.0's own erasure of scala.Nothing, javap-measured on scala-library-3.9.0: Predef.$qmark$qmark$qmark
    // has descriptor ()Lscala/runtime/Nothing$;. A Scala call site always links against this, so the facade
    // descriptor must keep it -- this test is the control that stops a future one-sided flip from landing.
    @Test
    fun `scala Nothing keeps scalac's own erasure on the facade side`() {
        assertEquals("Lscala/runtime/Nothing\$;", JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING))
    }

    // kotlinc erases kotlin.Nothing to java.lang.Void -- the real host method's own descriptor, only reached
    // when a caller explicitly asks for the host-side erasure.
    @Test
    fun `kotlinc host mode erases scala Nothing to java lang Void`() {
        assertEquals(
            "Ljava/lang/Void;",
            JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING, kotlincHost = true),
        )
    }

    @Test
    fun `kotlinc host mode reaches Nothing through a type alias`() {
        val never = Scala3TypeRef("p", "Never", aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals("Ljava/lang/Void;", JvmDescriptors.descriptorOf(never, kotlincHost = true))
        assertEquals("Lscala/runtime/Nothing\$;", JvmDescriptors.descriptorOf(never))
    }

    @ParameterizedTest
    @MethodSource("hostModeControls")
    fun `kotlinc host mode leaves every other erasure row unchanged`(ref: Scala3TypeRef) {
        assertEquals(JvmDescriptors.descriptorOf(ref), JvmDescriptors.descriptorOf(ref, kotlincHost = true))
    }

    // scala.Null is a negative control: it must NOT follow scala.Nothing's host-side flip.
    @Test
    fun `scala Null stays scalac's own erasure in host mode too`() {
        assertEquals(
            "Lscala/runtime/Null\$;",
            JvmDescriptors.descriptorOf(Scala3TypeRef("scala", "Null"), kotlincHost = true),
        )
    }

    @Test
    fun `methodDescriptor in kotlinc host mode erases a Nothing return and parameter to Void`() {
        assertEquals(
            "(Ljava/lang/String;Ljava/lang/Void;)Ljava/lang/Void;",
            JvmDescriptors.methodDescriptor(
                listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING),
                Scala3TypeRef.NOTHING,
                kotlincHost = true,
            ),
        )
        assertEquals(
            "(Ljava/lang/String;Lscala/runtime/Nothing\$;)Lscala/runtime/Nothing\$;",
            JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING), Scala3TypeRef.NOTHING),
        )
    }

    companion object {
        private val A = KTypeRef("bounds", "A", isInterface = true)
        private val B = KTypeRef("bounds", "B", isInterface = true)
        private val BASE = KTypeRef("bounds", "Base", isInterface = false)

        private fun mapPickShape(shapeName: String, bounds: List<KTypeRef>) = KModule(
            listOf(
                KFileDecl(
                    "bounds",
                    "$shapeName.kt",
                    classes = listOf(
                        KClassDecl(
                            packageName = "bounds",
                            simpleName = shapeName,
                            shape = KPlainClass(),
                            functions = listOf(
                                KFunctionDecl(
                                    name = "pick",
                                    returnType = KTypeRef.typeParameter("T"),
                                    typeParameters = listOf(KTypeParam("T", upperBounds = bounds)),
                                    valueParameters = listOf(KValueParam("t", KTypeRef.typeParameter("T"))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ).mapped()

        @JvmStatic
        fun boundTable(): List<Array<Any?>> = listOf(
            arrayOf("MethodAB", Scala3TypeRef("bounds", "A"), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", Scala3TypeRef("bounds", "B"), "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", Scala3TypeRef("bounds", "Base"), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", Scala3TypeRef("bounds", "Base"), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf(
                "MethodFBoundPlusInterface",
                Scala3TypeRef("java.lang", "Comparable", typeArguments = listOf(Scala3TypeRef.typeParam("T"))),
                "(Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            ),
            arrayOf("ControlUnbounded", null, "(Ljava/lang/Object;)Ljava/lang/Object;"),
            arrayOf("ControlSingleBound", Scala3TypeRef("bounds", "A"), "(Lbounds/A;)Lbounds/A;"),
        )

        @JvmStatic
        fun pipelineTable(): List<Array<Any?>> = listOf(
            arrayOf("MethodAB", listOf(A, B), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", listOf(B, A), "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", listOf(A, BASE), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", listOf(BASE, A), "(Lbounds/Base;)Lbounds/Base;"),
        )

        @JvmStatic
        fun primitiveTable(): List<Array<Any>> = listOf(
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

        @JvmStatic
        fun hostModeControls(): List<Scala3TypeRef> = listOf(
            Scala3TypeRef("scala", "Int"),
            Scala3TypeRef("scala", "Long"),
            Scala3TypeRef("scala", "Short"),
            Scala3TypeRef("scala", "Byte"),
            Scala3TypeRef("scala", "Boolean"),
            Scala3TypeRef("scala", "Char"),
            Scala3TypeRef("scala", "Float"),
            Scala3TypeRef("scala", "Double"),
            Scala3TypeRef("scala", "Unit"),
            Scala3TypeRef.ANY,
            Scala3TypeRef("scala", "AnyRef"),
            Scala3TypeRef.OBJECT,
            Scala3TypeRef("scala", "Null"),
            Scala3TypeRef.STRING,
            Scala3TypeRef.array(Scala3TypeRef.STRING),
            Scala3TypeRef.typeParam("T"),
        )
    }
}
