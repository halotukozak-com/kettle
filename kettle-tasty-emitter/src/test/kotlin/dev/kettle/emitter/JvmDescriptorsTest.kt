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
import dev.kettle.util.Name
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
        assertEquals(Name(expected), JvmDescriptors.descriptorOf(Scala3TypeRef(Name(pkg), Name(simple))))
    }

    @Test
    fun `java lang String erases to its binary-name descriptor`() {
        assertEquals(Name("Ljava/lang/String;"), JvmDescriptors.descriptorOf(Scala3TypeRef.STRING))
    }

    @Test
    fun `scala Any and java lang Object both erase to Object`() {
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(Scala3TypeRef.ANY))
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(Scala3TypeRef.OBJECT))
    }

    @Test
    fun `an array of a reference type erases to its bracketed element descriptor`() {
        val color = Scala3TypeRef(Name("kettle.sample"), Name("Color"))
        assertEquals(Name("[Lkettle/sample/Color;"), JvmDescriptors.descriptorOf(Scala3TypeRef.array(color)))
    }

    @Test
    fun `a plain reference type erases to its slash-qualified descriptor`() {
        assertEquals(Name("Lkettle/sample/Point;"), JvmDescriptors.descriptorOf(Scala3TypeRef(Name("kettle.sample"), Name("Point"))))
    }

    @Test
    fun `a type-parameter ref erases to Object, the erasure of an unbounded parameter`() {
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(Scala3TypeRef.typeParam(Name("T"))))
    }

    // A nested (owner-qualified) ref reaches a real descriptor position -- runtime backing for
    // a Kotlin nested case class (Either$Left) needs it. `Owner$Inner` is simultaneously kotlinc's real
    // nested-class JVM name and Scala's own object-member flatname (the coincidence the whole
    // companion-object nested-class model rests on), so `scala.deriving.Mirror.Product` -- itself a nested
    // Scala type -- is a perfectly ordinary example of the same rendering, no longer a caller bug.
    @Test
    fun `an owner-qualified nested ref erases to its dollar-joined internal name`() {
        assertEquals(Name("Lscala/deriving/Mirror\$Product;"), JvmDescriptors.descriptorOf(Scala3TypeRef.MIRROR_PRODUCT))
    }

    @Test
    fun `internalNameOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef(Name("arrow.core"), Name("Either"))
        val left = Scala3TypeRef(null, Name("Left"), owner = owner)
        assertEquals(Name("arrow/core/Either\$Left"), JvmDescriptors.internalNameOf(left))
    }

    @Test
    fun `internalNameOf dollar-joins a two-level nested ref`() {
        val outer = Scala3TypeRef(Name("arrow.core"), Name("Either"))
        val middle = Scala3TypeRef(null, Name("Left"), owner = outer)
        val inner = Scala3TypeRef(null, Name("Deeper"), owner = middle)
        assertEquals(Name("arrow/core/Either\$Left\$Deeper"), JvmDescriptors.internalNameOf(inner))
    }

    @Test
    fun `descriptorOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef(Name("arrow.core"), Name("Either"))
        val left = Scala3TypeRef(null, Name("Left"), owner = owner)
        assertEquals(Name("Larrow/core/Either\$Left;"), JvmDescriptors.descriptorOf(left))
    }

    // An ordinary applied type (not scala.Array) is representable end to end, so its
    // erasure must be computable too -- the JVM drops type arguments for an ordinary generic, keeping only
    // the raw head's descriptor (unlike Array, whose element type stays part of the descriptor).
    @Test
    fun `an applied type whose simpleName is not Array erases to its raw head descriptor`() {
        val boxOfInt = Scala3TypeRef(Name("kettle.sample"), Name("Box"), typeArguments = [Scala3TypeRef.INT])
        assertEquals(Name("Lkettle/sample/Box;"), JvmDescriptors.descriptorOf(boxOfInt))
    }

    @Test
    fun `a nested applied type erases to its raw head descriptor, dropping arguments recursively`() {
        val boxOfBoxOfInt = Scala3TypeRef(
            Name("kettle.sample"),
            Name("Box"),
            typeArguments = [
                Scala3TypeRef(Name("kettle.sample"), Name("Box"), typeArguments = [Scala3TypeRef.INT]),
            ],
        )
        assertEquals(Name("Lkettle/sample/Box;"), JvmDescriptors.descriptorOf(boxOfBoxOfInt))
    }

    @Test
    fun `an applied type argument that is a type parameter erases to Object, not a crash`() {
        // The exact shape a generic method's own applied return type takes, e.g. fun <A> A.boxed(): Box<A>.
        val boxOfA = Scala3TypeRef(Name("kettle.sample"), Name("Box"), typeArguments = [Scala3TypeRef.typeParam(Name("A"))])
        assertEquals(Name("Lkettle/sample/Box;"), JvmDescriptors.descriptorOf(boxOfA))
    }

    // The exact javap-measured erasure of a generic kotlin.Array<T> element (real http4k-core's
    // `routes(vararg Pair<Method, HttpHandler>)`) -- proves scala.Array[T]'s descriptor keeps working when T
    // is itself a non-primitive, applied type, not just the reference-type shape the earlier test above
    // already covers.
    @Test
    fun `generic kotlin Array erases to a JVM array descriptor`() {
        assertEquals(
            Name("[Ljava/lang/String;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(Scala3TypeRef.STRING)),
        )
        assertEquals(
            Name("[Lkotlin/Pair;"),
            JvmDescriptors.descriptorOf(
                Scala3TypeRef.array(
                    Scala3TypeRef(
                        Name("kotlin"),
                        Name("Pair"),
                        typeArguments = [Scala3TypeRef.STRING, Scala3TypeRef.INT],
                    ),
                ),
            ),
        )
    }

    @Test
    fun `SCALA_IMMUTABLE_SEQ erases to the exact descriptor dotc's own repeated-parameter erasure produces`() {
        assertEquals(
            Name("Lscala/collection/immutable/Seq;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.SCALA_IMMUTABLE_SEQ),
        )
    }

    @Test
    fun `scala repeated is a signature-only type -- descriptorOf refuses to erase it`() {
        val repeated = Scala3TypeRef.repeated(Scala3TypeRef.STRING)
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
        val badArray = Scala3TypeRef(Name("scala"), Name("Array"), typeArguments = listOf(Scala3TypeRef.INT, Scala3TypeRef.INT))
        assertThrows(IllegalArgumentException::class.java) {
            JvmDescriptors.descriptorOf(badArray)
        }
    }

    @Test
    fun `methodDescriptor composes parameter descriptors and a return descriptor`() {
        val point = Scala3TypeRef(Name("kettle.sample"), Name("Point"))
        assertEquals(
            Name("(II)Lkettle/sample/Point;"),
            JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.INT, Scala3TypeRef.INT), point),
        )
    }

    @Test
    fun `methodDescriptor with no params still composes correctly`() {
        assertEquals(
            Name("()Ljava/lang/String;"),
            JvmDescriptors.methodDescriptor(emptyList(), Scala3TypeRef.STRING),
        )
    }

    @Test
    fun `internalNameOf returns the slash-qualified internal name`() {
        assertEquals(Name("kettle/sample/Point"), JvmDescriptors.internalNameOf(Scala3TypeRef(Name("kettle.sample"), Name("Point"))))
    }

    @Test
    fun `boxedInternalName maps every primitive to its box type and null for a reference descriptor`() {
        assertEquals(Name("java/lang/Boolean"), JvmDescriptors.boxedInternalName(Name("Z")))
        assertEquals(Name("java/lang/Byte"), JvmDescriptors.boxedInternalName(Name("B")))
        assertEquals(Name("java/lang/Character"), JvmDescriptors.boxedInternalName(Name("C")))
        assertEquals(Name("java/lang/Short"), JvmDescriptors.boxedInternalName(Name("S")))
        assertEquals(Name("java/lang/Integer"), JvmDescriptors.boxedInternalName(Name("I")))
        assertEquals(Name("java/lang/Long"), JvmDescriptors.boxedInternalName(Name("J")))
        assertEquals(Name("java/lang/Float"), JvmDescriptors.boxedInternalName(Name("F")))
        assertEquals(Name("java/lang/Double"), JvmDescriptors.boxedInternalName(Name("D")))
        assertNull(JvmDescriptors.boxedInternalName(Name("Ljava/lang/String;")))
    }

    @Test
    fun `boxesRunTimeUnboxMethod maps every primitive and null for a reference descriptor`() {
        assertEquals(Name("unboxToBoolean"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("Z")))
        assertEquals(Name("unboxToByte"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("B")))
        assertEquals(Name("unboxToChar"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("C")))
        assertEquals(Name("unboxToShort"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("S")))
        assertEquals(Name("unboxToInt"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("I")))
        assertEquals(Name("unboxToLong"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("J")))
        assertEquals(Name("unboxToFloat"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("F")))
        assertEquals(Name("unboxToDouble"), JvmDescriptors.boxesRunTimeUnboxMethod(Name("D")))
        assertNull(JvmDescriptors.boxesRunTimeUnboxMethod(Name("Ljava/lang/String;")))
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
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val comparableOfT = Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = listOf(tRef))
        val typeParamBounds = mapOf(Name("T") to comparableOfT)
        assertEquals(Name("Ljava/lang/Comparable;"), JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds))
    }

    @Test
    fun `an unbounded type parameter still erases to Object, with no map or an empty one`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(tRef))
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(tRef, typeParamBounds = emptyMap()))
    }

    @Test
    fun `a type parameter bounded by a non-self-referencing ordinary type erases to that type`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val typeParamBounds = mapOf(Name("T") to Scala3TypeRef(Name("kettle.sample"), Name("Named")))
        assertEquals(Name("Lkettle/sample/Named;"), JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds))
    }

    @Test
    fun `methodDescriptor threads the bounds map through params AND return type`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val comparableOfT = Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = listOf(tRef))
        val typeParamBounds = mapOf(Name("T") to comparableOfT)
        assertEquals(
            Name("(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;"),
            JvmDescriptors.methodDescriptor(listOf(tRef, tRef), tRef, typeParamBounds = typeParamBounds),
        )
    }

    @Test
    fun `a bound that is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(Name("U"))
        // U's own "bound" is U itself -- a synthetic self-referential shape, pinning the termination rule:
        // the bound is looked up ONCE, then resolved with an EMPTY map, so the recursive call's own lookup
        // of "U" fails and falls through to Object rather than looping forever.
        val typeParamBounds = mapOf(Name("U") to uRef)
        assertEquals(Name("Ljava/lang/Object;"), JvmDescriptors.descriptorOf(uRef, typeParamBounds = typeParamBounds))
    }

    // kotlinc erases a bounded vararg element to its bound, javap-measured against a real `T...` parameter.
    @Test
    fun `a bounded type parameter used as an array element erases to its bound's bracketed descriptor`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val comparableOfT = Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = listOf(tRef))
        assertEquals(
            Name("[Ljava/lang/Comparable;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = mapOf(Name("T") to comparableOfT)),
        )
    }

    @Test
    fun `an array element bounded by a non-self-referencing type erases to that bound`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val bound = Scala3TypeRef.CHAR_SEQUENCE
        assertEquals(
            Name("[Ljava/lang/CharSequence;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = mapOf(Name("T") to bound)),
        )
    }

    @Test
    fun `an unbounded type parameter array element still erases to bracketed Object`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        assertEquals(Name("[Ljava/lang/Object;"), JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef)))
        assertEquals(
            Name("[Ljava/lang/Object;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = emptyMap()),
        )
    }

    @Test
    fun `an array element whose bound is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(Name("U"))
        assertEquals(
            Name("[Ljava/lang/Object;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.array(uRef), typeParamBounds = mapOf(Name("U") to uRef)),
        )
    }

    @Test
    fun `methodDescriptor threads the bounds map into a vararg array element, matching Arrow's real sort descriptor`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val comparableOfT = Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = [tRef])
        val typeParamBounds = mapOf(Name("T") to comparableOfT)
        assertEquals(
            Name("(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;"),
            JvmDescriptors.methodDescriptor(
                [tRef, Scala3TypeRef.array(tRef)],
                Scala3TypeRef(Name("java.util"), Name("List"), typeArguments = [tRef]),
                typeParamBounds = typeParamBounds,
            ),
        )
    }

    @Test
    fun `the live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element to Comparable`() {
        val module = KModule(
            [
                KFileDecl(
                    Name("bounds"),
                    Name("BoundedVararg.kt"),
                    classes = [
                        KClassDecl(
                            packageName = Name("bounds"),
                            simpleName = Name("BoundedVararg"),
                            shape = KPlainClass(),
                            functions = [
                                KFunctionDecl(
                                    name = Name("sortedOf"),
                                    returnType = KTypeRef(
                                        Name("kotlin.collections"),
                                        Name("List"),
                                        typeArguments = [KTypeRef.typeParameter(Name("T"))],
                                    ),
                                    typeParameters = [
                                        KTypeParam(
                                            Name("T"),
                                            upperBounds = [
                                                KTypeRef(
                                                    Name("kotlin"),
                                                    Name("Comparable"),
                                                    typeArguments = [KTypeRef.typeParameter(Name("T"))],
                                                ),
                                            ],
                                        ),
                                    ],
                                    valueParameters = [
                                        KValueParam(
                                            Name("xs"),
                                            KTypeRef(
                                                Name("kotlin"),
                                                Name("Array"),
                                                typeArguments = [KTypeRef.typeParameter(Name("T"))],
                                            ),
                                            varargElementType = KTypeRef.typeParameter(Name("T")),
                                        ),
                                    ],
                                ),
                            ],
                        ),
                    ],
                ),
            ],
        ).mapped()
        assertTrue(module.unsupported.isEmpty(), "unexpected refusal: ${module.unsupported}")
        val def = module.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == Name("sortedOf") }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        assertEquals(Name("([Ljava/lang/Comparable;)Ljava/util/List;"), descriptors?.host)
        assertEquals(Name("java/lang/Comparable"), descriptors?.varargElementInternalName)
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
        val t = Scala3TypeRef.typeParam(Name("T"))
        val typeParamBounds = bound?.let { mapOf(Name("T") to it) } ?: emptyMap()
        assertEquals(Name(expected), JvmDescriptors.methodDescriptor([t], t, typeParamBounds = typeParamBounds), name)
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
            .single { it.name == Name("pick") }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        assertEquals(Name(expected), descriptors?.host, shapeName)
        assertEquals(descriptors?.host, descriptors?.facade, "no vararg in this shape -- facade must equal host")
    }

    // scalac 3.9.0's own erasure of scala.Nothing, javap-measured on scala-library-3.9.0: Predef.$qmark$qmark$qmark
    // has descriptor ()Lscala/runtime/Nothing$;. A Scala call site always links against this, so the facade
    // descriptor must keep it -- this test is the control that stops a future one-sided flip from landing.
    @Test
    fun `scala Nothing keeps scalac's own erasure on the facade side`() {
        assertEquals(Name("Lscala/runtime/Nothing\$;"), JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING))
    }

    // kotlinc erases kotlin.Nothing to java.lang.Void -- the real host method's own descriptor, only reached
    // when a caller explicitly asks for the host-side erasure.
    @Test
    fun `kotlinc host mode erases scala Nothing to java lang Void`() {
        assertEquals(
            Name("Ljava/lang/Void;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING, kotlincHost = true),
        )
    }

    @Test
    fun `kotlinc host mode reaches Nothing through a type alias`() {
        val never = Scala3TypeRef(Name("p"), Name("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals(Name("Ljava/lang/Void;"), JvmDescriptors.descriptorOf(never, kotlincHost = true))
        assertEquals(Name("Lscala/runtime/Nothing\$;"), JvmDescriptors.descriptorOf(never))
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
            Name("Lscala/runtime/Null\$;"),
            JvmDescriptors.descriptorOf(Scala3TypeRef.NULL, kotlincHost = true),
        )
    }

    @Test
    fun `methodDescriptor in kotlinc host mode erases a Nothing return and parameter to Void`() {
        assertEquals(
            Name("(Ljava/lang/String;Ljava/lang/Void;)Ljava/lang/Void;"),
            JvmDescriptors.methodDescriptor(
                listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING),
                Scala3TypeRef.NOTHING,
                kotlincHost = true,
            ),
        )
        assertEquals(
            Name("(Ljava/lang/String;Lscala/runtime/Nothing\$;)Lscala/runtime/Nothing\$;"),
            JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING), Scala3TypeRef.NOTHING),
        )
    }

    companion {
        private val A = KTypeRef(Name("bounds"), Name("A"), isInterface = true)
        private val B = KTypeRef(Name("bounds"), Name("B"), isInterface = true)
        private val BASE = KTypeRef(Name("bounds"), Name("Base"), isInterface = false)

        private fun mapPickShape(shapeName: String, bounds: List<KTypeRef>) = KModule(
            listOf(
                KFileDecl(
                    Name("bounds"),
                    Name("$shapeName.kt"),
                    classes = listOf(
                        KClassDecl(
                            packageName = Name("bounds"),
                            simpleName = Name(shapeName),
                            shape = KPlainClass(),
                            functions = listOf(
                                KFunctionDecl(
                                    name = Name("pick"),
                                    returnType = KTypeRef.typeParameter(Name("T")),
                                    typeParameters = listOf(KTypeParam(Name("T"), upperBounds = bounds)),
                                    valueParameters = listOf(KValueParam(Name("t"), KTypeRef.typeParameter(Name("T")))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ).mapped()

        fun boundTable(): List<Array<Any?>> = listOf(
            arrayOf("MethodAB", Scala3TypeRef(Name("bounds"), Name("A")), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", Scala3TypeRef(Name("bounds"), Name("B")), "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", Scala3TypeRef(Name("bounds"), Name("Base")), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", Scala3TypeRef(Name("bounds"), Name("Base")), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf(
                "MethodFBoundPlusInterface",
                Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = listOf(Scala3TypeRef.typeParam(Name("T")))),
                "(Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            ),
            arrayOf("ControlUnbounded", null, "(Ljava/lang/Object;)Ljava/lang/Object;"),
            arrayOf("ControlSingleBound", Scala3TypeRef(Name("bounds"), Name("A")), "(Lbounds/A;)Lbounds/A;"),
        )

        fun pipelineTable(): List<Array<Any?>> = listOf(
            arrayOf("MethodAB", listOf(A, B), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", listOf(B, A), "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", listOf(A, BASE), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", listOf(BASE, A), "(Lbounds/Base;)Lbounds/Base;"),
        )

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

        fun hostModeControls(): List<Scala3TypeRef> = listOf(
            Scala3TypeRef.INT,
            Scala3TypeRef.LONG,
            Scala3TypeRef.SHORT,
            Scala3TypeRef.BYTE,
            Scala3TypeRef.BOOLEAN,
            Scala3TypeRef.CHAR,
            Scala3TypeRef.FLOAT,
            Scala3TypeRef.DOUBLE,
            Scala3TypeRef.UNIT,
            Scala3TypeRef.ANY,
            Scala3TypeRef(Name("scala"), Name("AnyRef")),
            Scala3TypeRef.OBJECT,
            Scala3TypeRef.NULL,
            Scala3TypeRef.STRING,
            Scala3TypeRef.array(Scala3TypeRef.STRING),
            Scala3TypeRef.typeParam(Name("T")),
        )
    }
}
