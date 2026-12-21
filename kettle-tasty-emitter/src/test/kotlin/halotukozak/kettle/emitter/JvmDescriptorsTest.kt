package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.JvmDescriptors
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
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
        JvmDescriptors.descriptorOf(Scala3TypeRef(NES(pkg), NES(simple))) shouldEqual Descriptor(expected)
    }

    @Test
    fun `java lang String erases to its binary-name descriptor`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.STRING) shouldEqual Descriptor("Ljava/lang/String;")
    }

    @Test
    fun `scala Any and java lang Object both erase to Object`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.ANY) shouldEqual Descriptor("Ljava/lang/Object;")
        JvmDescriptors.descriptorOf(Scala3TypeRef.OBJECT) shouldEqual Descriptor("Ljava/lang/Object;")
    }

    @Test
    fun `an array of a reference type erases to its bracketed element descriptor`() {
        val color = Scala3TypeRef(NES("kettle.sample"), NES("Color"))
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(color)) shouldEqual Descriptor("[Lkettle/sample/Color;")
    }

    @Test
    fun `a plain reference type erases to its slash-qualified descriptor`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef(NES("kettle.sample"), NES("Point"))) shouldEqual
            Descriptor("Lkettle/sample/Point;")
    }

    @Test
    fun `a type-parameter ref erases to Object, the erasure of an unbounded parameter`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.typeParam(NES("T"))) shouldEqual Descriptor("Ljava/lang/Object;")
    }

    // A nested (owner-qualified) ref reaches a real descriptor position -- runtime backing for
    // a Kotlin nested case class (Either$Left) needs it. `Owner$Inner` is simultaneously kotlinc's real
    // nested-class JVM name and Scala's own object-member flatname (the coincidence the whole
    // companion-object nested-class model rests on), so `scala.deriving.Mirror.Product` -- itself a nested
    // Scala type -- is a perfectly ordinary example of the same rendering, no longer a caller bug.
    @Test
    fun `an owner-qualified nested ref erases to its dollar-joined internal name`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.MIRROR_PRODUCT) shouldEqual
            Descriptor("Lscala/deriving/Mirror\$Product;")
    }

    @Test
    fun `internalNameOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef(NES("arrow.core"), NES("Either"))
        val left = Scala3TypeRef(null, NES("Left"), owner = owner)
        JvmDescriptors.internalNameOf(left) shouldEqual JvmInternalName("arrow/core/Either\$Left")
    }

    @Test
    fun `internalNameOf dollar-joins a two-level nested ref`() {
        val outer = Scala3TypeRef(NES("arrow.core"), NES("Either"))
        val middle = Scala3TypeRef(null, NES("Left"), owner = outer)
        val inner = Scala3TypeRef(null, NES("Deeper"), owner = middle)
        JvmDescriptors.internalNameOf(inner) shouldEqual JvmInternalName("arrow/core/Either\$Left\$Deeper")
    }

    @Test
    fun `descriptorOf dollar-joins a one-level nested ref`() {
        val owner = Scala3TypeRef(NES("arrow.core"), NES("Either"))
        val left = Scala3TypeRef(null, NES("Left"), owner = owner)
        JvmDescriptors.descriptorOf(left) shouldEqual Descriptor("Larrow/core/Either\$Left;")
    }

    // An ordinary applied type (not scala.Array) is representable end to end, so its
    // erasure must be computable too -- the JVM drops type arguments for an ordinary generic, keeping only
    // the raw head's descriptor (unlike Array, whose element type stays part of the descriptor).
    @Test
    fun `an applied type whose simpleName is not Array erases to its raw head descriptor`() {
        val boxOfInt = Scala3TypeRef(NES("kettle.sample"), NES("Box"), typeArguments = [Scala3TypeRef.INT])
        JvmDescriptors.descriptorOf(boxOfInt) shouldEqual Descriptor("Lkettle/sample/Box;")
    }

    @Test
    fun `a nested applied type erases to its raw head descriptor, dropping arguments recursively`() {
        val boxOfBoxOfInt = Scala3TypeRef(
            NES("kettle.sample"),
            NES("Box"),
            typeArguments = [
                Scala3TypeRef(NES("kettle.sample"), NES("Box"), typeArguments = [Scala3TypeRef.INT]),
            ],
        )
        JvmDescriptors.descriptorOf(boxOfBoxOfInt) shouldEqual Descriptor("Lkettle/sample/Box;")
    }

    @Test
    fun `an applied type argument that is a type parameter erases to Object, not a crash`() {
        // The exact shape a generic method's own applied return type takes, e.g. fun <A> A.boxed(): Box<A>.
        val boxOfA =
            Scala3TypeRef(NES("kettle.sample"), NES("Box"), typeArguments = [Scala3TypeRef.typeParam(NES("A"))])
        JvmDescriptors.descriptorOf(boxOfA) shouldEqual Descriptor("Lkettle/sample/Box;")
    }

    // The exact javap-measured erasure of a generic kotlin.Array<T> element (real http4k-core's
    // `routes(vararg Pair<Method, HttpHandler>)`) -- proves scala.Array[T]'s descriptor keeps working when T
    // is itself a non-primitive, applied type, not just the reference-type shape the earlier test above
    // already covers.
    @Test
    fun `generic kotlin Array erases to a JVM array descriptor`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(Scala3TypeRef.STRING)) shouldEqual
            Descriptor("[Ljava/lang/String;")
        JvmDescriptors.descriptorOf(
            Scala3TypeRef.array(
                Scala3TypeRef(
                    NES("kotlin"),
                    NES("Pair"),
                    typeArguments = [Scala3TypeRef.STRING, Scala3TypeRef.INT],
                ),
            ),
        ) shouldEqual Descriptor("[Lkotlin/Pair;")
    }

    @Test
    fun `SCALA_IMMUTABLE_SEQ erases to the exact descriptor dotc's own repeated-parameter erasure produces`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.SCALA_IMMUTABLE_SEQ) shouldEqual
            Descriptor("Lscala/collection/immutable/Seq;")
    }

    @Test
    fun `scala repeated is a signature-only type -- descriptorOf refuses to erase it`() {
        val repeated = Scala3TypeRef.repeated(Scala3TypeRef.STRING)
        val ex = shouldThrow<IllegalArgumentException> {
            JvmDescriptors.descriptorOf(repeated)
        }
        ex.message.orEmpty() shouldContain "scala.<repeated>"
    }

    @Test
    fun `an array with other-than-one type argument throws`() {
        val badArray =
            Scala3TypeRef(NES("scala"), NES("Array"), typeArguments = listOf(Scala3TypeRef.INT, Scala3TypeRef.INT))
        shouldThrow<IllegalArgumentException> {
            JvmDescriptors.descriptorOf(badArray)
        }
    }

    @Test
    fun `methodDescriptor composes parameter descriptors and a return descriptor`() {
        val point = Scala3TypeRef(NES("kettle.sample"), NES("Point"))
        JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.INT, Scala3TypeRef.INT), point) shouldEqual
            Descriptor("(II)Lkettle/sample/Point;")
    }

    @Test
    fun `methodDescriptor erases a Unit parameter to the Unit class, not to void`() {
        JvmDescriptors.methodDescriptor(listOf(Scala3TypeRef.UNIT), Scala3TypeRef.STRING) shouldEqual
            Descriptor("(Lkotlin/Unit;)Ljava/lang/String;")
    }

    @Test
    fun `methodDescriptor with no params still composes correctly`() {
        JvmDescriptors.methodDescriptor(emptyList(), Scala3TypeRef.STRING) shouldEqual
            Descriptor("()Ljava/lang/String;")
    }

    @Test
    fun `internalNameOf returns the slash-qualified internal name`() {
        JvmDescriptors.internalNameOf(Scala3TypeRef(NES("kettle.sample"), NES("Point"))) shouldEqual
            JvmInternalName("kettle/sample/Point")
    }

    @Test
    fun `boxedInternalName maps every primitive to its box type and null for a reference descriptor`() {
        JvmDescriptors.boxedInternalName(Descriptor("Z")) shouldEqual JvmInternalName("java/lang/Boolean")
        JvmDescriptors.boxedInternalName(Descriptor("B")) shouldEqual JvmInternalName("java/lang/Byte")
        JvmDescriptors.boxedInternalName(Descriptor("C")) shouldEqual JvmInternalName("java/lang/Character")
        JvmDescriptors.boxedInternalName(Descriptor("S")) shouldEqual JvmInternalName("java/lang/Short")
        JvmDescriptors.boxedInternalName(Descriptor("I")) shouldEqual JvmInternalName("java/lang/Integer")
        JvmDescriptors.boxedInternalName(Descriptor("J")) shouldEqual JvmInternalName("java/lang/Long")
        JvmDescriptors.boxedInternalName(Descriptor("F")) shouldEqual JvmInternalName("java/lang/Float")
        JvmDescriptors.boxedInternalName(Descriptor("D")) shouldEqual JvmInternalName("java/lang/Double")
        JvmDescriptors.boxedInternalName(Descriptor("Ljava/lang/String;")).shouldBeNull()
    }

    @Test
    fun `boxesRunTimeUnboxMethod maps every primitive and null for a reference descriptor`() {
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("Z")) shouldEqual NES("unboxToBoolean")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("B")) shouldEqual NES("unboxToByte")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("C")) shouldEqual NES("unboxToChar")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("S")) shouldEqual NES("unboxToShort")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("I")) shouldEqual NES("unboxToInt")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("J")) shouldEqual NES("unboxToLong")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("F")) shouldEqual NES("unboxToFloat")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("D")) shouldEqual NES("unboxToDouble")
        JvmDescriptors.boxesRunTimeUnboxMethod(Descriptor("Ljava/lang/String;")).shouldBeNull()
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
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val comparableOfT = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = listOf(tRef))
        val typeParamBounds = mapOf(NES("T") to comparableOfT)
        JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds) shouldEqual
            Descriptor("Ljava/lang/Comparable;")
    }

    @Test
    fun `an unbounded type parameter still erases to Object, with no map or an empty one`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        JvmDescriptors.descriptorOf(tRef) shouldEqual Descriptor("Ljava/lang/Object;")
        JvmDescriptors.descriptorOf(tRef, typeParamBounds = emptyMap()) shouldEqual Descriptor("Ljava/lang/Object;")
    }

    @Test
    fun `a type parameter bounded by a non-self-referencing ordinary type erases to that type`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val typeParamBounds = mapOf(NES("T") to Scala3TypeRef(NES("kettle.sample"), NES("Named")))
        JvmDescriptors.descriptorOf(tRef, typeParamBounds = typeParamBounds) shouldEqual
            Descriptor("Lkettle/sample/Named;")
    }

    @Test
    fun `methodDescriptor threads the bounds map through params AND return type`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val comparableOfT = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = listOf(tRef))
        val typeParamBounds = mapOf(NES("T") to comparableOfT)
        JvmDescriptors.methodDescriptor(listOf(tRef, tRef), tRef, typeParamBounds = typeParamBounds) shouldEqual
            Descriptor("(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;")
    }

    @Test
    fun `a bound that is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(NES("U"))
        // U's own "bound" is U itself -- a synthetic self-referential shape, pinning the termination rule:
        // the bound is looked up ONCE, then resolved with an EMPTY map, so the recursive call's own lookup
        // of "U" fails and falls through to Object rather than looping forever.
        val typeParamBounds = mapOf(NES("U") to uRef)
        JvmDescriptors.descriptorOf(uRef, typeParamBounds = typeParamBounds) shouldEqual
            Descriptor("Ljava/lang/Object;")
    }

    // kotlinc erases a bounded vararg element to its bound, javap-measured against a real `T...` parameter.
    @Test
    fun `a bounded type parameter used as an array element erases to its bound's bracketed descriptor`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val comparableOfT = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = listOf(tRef))
        JvmDescriptors.descriptorOf(
            Scala3TypeRef.array(tRef),
            typeParamBounds = mapOf(NES("T") to comparableOfT),
        ) shouldEqual Descriptor("[Ljava/lang/Comparable;")
    }

    @Test
    fun `an array element bounded by a non-self-referencing type erases to that bound`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val bound = Scala3TypeRef.CHAR_SEQUENCE
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = mapOf(NES("T") to bound)) shouldEqual
            Descriptor("[Ljava/lang/CharSequence;")
    }

    @Test
    fun `an unbounded type parameter array element still erases to bracketed Object`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef)) shouldEqual Descriptor("[Ljava/lang/Object;")
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(tRef), typeParamBounds = emptyMap()) shouldEqual
            Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `an array element whose bound is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(NES("U"))
        JvmDescriptors.descriptorOf(Scala3TypeRef.array(uRef), typeParamBounds = mapOf(NES("U") to uRef)) shouldEqual
            Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `methodDescriptor threads the bounds map into a vararg array element, matching Arrow's real sort descriptor`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val comparableOfT = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = [tRef])
        val typeParamBounds = mapOf(NES("T") to comparableOfT)
        JvmDescriptors.methodDescriptor(
            [tRef, Scala3TypeRef.array(tRef)],
            Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [tRef]),
            typeParamBounds = typeParamBounds,
        ) shouldEqual Descriptor("(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;")
    }

    @Test
    fun `the live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element to Comparable`() {
        val module = KModule(
            [
                KFileDecl(
                    NES("bounds"),
                    NES("BoundedVararg.kt"),
                    jvmFacadeInternalName = JvmInternalName("bounds/BoundedVarargKt"),
                    topLevelFunctions = [
                        KFunctionDecl(
                            name = NES("sortedOf"),
                            returnType = KTypeRef(
                                NES("kotlin.collections"),
                                NES("List"),
                                typeArguments = [KTypeRef.typeParameter(NES("T"))],
                            ),
                            typeParameters = [
                                KTypeParam(
                                    NES("T"),
                                    upperBounds = [
                                        KTypeRef(
                                            NES("kotlin"),
                                            NES("Comparable"),
                                            typeArguments = [KTypeRef.typeParameter(NES("T"))],
                                        ),
                                    ],
                                ),
                            ],
                            valueParameters = [
                                KValueParam(
                                    NES("xs"),
                                    KTypeRef(
                                        NES("kotlin"),
                                        NES("Array"),
                                        typeArguments = [KTypeRef.typeParameter(NES("T"))],
                                    ),
                                    varargElementType = KTypeRef.typeParameter(NES("T")),
                                ),
                            ],
                        ),
                    ],
                ),
            ],
        ).mapped()
        module.unsupported.shouldBeEmpty()
        val def = module.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("sortedOf") }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        descriptors?.host shouldEqual Descriptor("([Ljava/lang/Comparable;)Ljava/util/List;")
        descriptors?.varargElementInternalName shouldEqual JvmInternalName("java/lang/Comparable")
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
        val t = Scala3TypeRef.typeParam(NES("T"))
        val typeParamBounds = bound?.let { mapOf(NES("T") to it) } ?: emptyMap()
        JvmDescriptors.methodDescriptor([t], t, typeParamBounds = typeParamBounds) shouldEqual Descriptor(expected)
    }

    @ParameterizedTest
    @MethodSource("pipelineTable")
    fun `the live VarargOverloadDisambiguation pipeline reproduces the same descriptor for each multi-bound shape`(
        shapeName: String,
        bounds: List<KTypeRef>,
        expected: String,
    ) {
        val result = mapPickShape(shapeName, bounds)
        result.unsupported.shouldBeEmpty()
        val def = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("pick") }
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def)
        descriptors?.host shouldEqual Descriptor(expected)
        val erasure = def.typeParams.single().scalaErasure
        if (erasure == null) {
            withClue("no vararg and one erasure in this shape -- facade must equal host") {
                descriptors?.facade shouldEqual descriptors?.host
            }
        } else {
            // Scala erases the intersection to the lexicographically smallest interface, kotlinc to the first.
            val internalName = JvmDescriptors.descriptorOf(erasure).toString()
            descriptors?.facade shouldEqual Descriptor("($internalName)$internalName")
        }
    }

    // scalac 3.9.0's own erasure of scala.Nothing, javap-measured on scala-library-3.9.0: Predef.$qmark$qmark$qmark
    // has descriptor ()Lscala/runtime/Nothing$;. A Scala call site always links against this, so the facade
    // descriptor must keep it -- this test is the control that stops a future one-sided flip from landing.
    @Test
    fun `scala Nothing keeps scalac's own erasure on the facade side`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING) shouldEqual Descriptor("Lscala/runtime/Nothing\$;")
    }

    // kotlinc erases kotlin.Nothing to java.lang.Void -- the real host method's own descriptor, only reached
    // when a caller explicitly asks for the host-side erasure.
    @Test
    fun `kotlinc host mode erases scala Nothing to java lang Void`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING, kotlincHost = true) shouldEqual
            Descriptor("Ljava/lang/Void;")
    }

    @Test
    fun `kotlinc host mode reaches Nothing through a type alias`() {
        val never = Scala3TypeRef(NES("p"), NES("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
        JvmDescriptors.descriptorOf(never, kotlincHost = true) shouldEqual Descriptor("Ljava/lang/Void;")
        JvmDescriptors.descriptorOf(never) shouldEqual Descriptor("Lscala/runtime/Nothing\$;")
    }

    @ParameterizedTest
    @MethodSource("hostModeControls")
    fun `kotlinc host mode leaves every other erasure row unchanged`(ref: Scala3TypeRef) {
        JvmDescriptors.descriptorOf(ref, kotlincHost = true) shouldEqual JvmDescriptors.descriptorOf(ref)
    }

    // kotlinc compiles `Nothing?` to `Void` like `Nothing`, and Kettle maps `Nothing?` to scala.Null.
    @Test
    fun `scala Null erases to Void in host mode and to its own class in scalac mode`() {
        JvmDescriptors.descriptorOf(Scala3TypeRef.NULL, kotlincHost = true) shouldEqual
            Descriptor("Ljava/lang/Void;")
        JvmDescriptors.descriptorOf(Scala3TypeRef.NULL) shouldEqual Descriptor("Lscala/runtime/Null\$;")
    }

    @Test
    fun `methodDescriptor in kotlinc host mode erases a Nothing return and parameter to Void`() {
        JvmDescriptors.methodDescriptor(
            listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING),
            Scala3TypeRef.NOTHING,
            kotlincHost = true,
        ) shouldEqual Descriptor("(Ljava/lang/String;Ljava/lang/Void;)Ljava/lang/Void;")
        JvmDescriptors.methodDescriptor(
            listOf(Scala3TypeRef.STRING, Scala3TypeRef.NOTHING),
            Scala3TypeRef.NOTHING,
        ) shouldEqual Descriptor("(Ljava/lang/String;Lscala/runtime/Nothing\$;)Lscala/runtime/Nothing\$;")
    }

    companion {
        private val A = KTypeRef(NES("bounds"), NES("A"), isInterface = true)
        private val B = KTypeRef(NES("bounds"), NES("B"), isInterface = true)
        private val BASE = KTypeRef(NES("bounds"), NES("Base"), isInterface = false)

        private fun mapPickShape(shapeName: String, bounds: List<KTypeRef>) = KModule(
            listOf(
                KFileDecl(
                    NES("bounds"),
                    NES("$shapeName.kt"),
                    classes = listOf(
                        KClassDecl(
                            packageName = NES("bounds"),
                            simpleName = NES(shapeName),
                            shape = KPlainClass(),
                            functions = listOf(
                                KFunctionDecl(
                                    name = NES("pick"),
                                    returnType = KTypeRef.typeParameter(NES("T")),
                                    typeParameters = listOf(KTypeParam(NES("T"), upperBounds = bounds)),
                                    valueParameters = listOf(KValueParam(NES("t"), KTypeRef.typeParameter(NES("T")))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ).mapped()

        fun boundTable(): List<Array<Any?>> = listOf(
            arrayOf("MethodAB", Scala3TypeRef(NES("bounds"), NES("A")), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", Scala3TypeRef(NES("bounds"), NES("B")), "(Lbounds/B;)Lbounds/B;"),
            arrayOf(
                "MethodMixedInterfaceFirst",
                Scala3TypeRef(NES("bounds"), NES("Base")),
                "(Lbounds/Base;)Lbounds/Base;",
            ),
            arrayOf("MethodMixedClassFirst", Scala3TypeRef(NES("bounds"), NES("Base")), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf(
                "MethodFBoundPlusInterface",
                Scala3TypeRef(
                    NES("java.lang"),
                    NES("Comparable"),
                    typeArguments = listOf(Scala3TypeRef.typeParam(NES("T"))),
                ),
                "(Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            ),
            arrayOf("ControlUnbounded", null, "(Ljava/lang/Object;)Ljava/lang/Object;"),
            arrayOf("ControlSingleBound", Scala3TypeRef(NES("bounds"), NES("A")), "(Lbounds/A;)Lbounds/A;"),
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
            Scala3TypeRef(NES("scala"), NES("AnyRef")),
            Scala3TypeRef.OBJECT,
            Scala3TypeRef.STRING,
            Scala3TypeRef.array(Scala3TypeRef.STRING),
            Scala3TypeRef.typeParam(NES("T")),
        )
    }
}
