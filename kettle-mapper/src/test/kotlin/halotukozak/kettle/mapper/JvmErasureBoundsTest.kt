package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.testing.shouldHaveNoMethodNamed
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.testing.shouldHaveRefusals
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Pins [JvmErasure]'s bound-aware erasure to kotlinc's real javap descriptors for multi-bound method type
 * parameters. `JvmDescriptorsTest` pins the same strings; the two tables must stay in sync.
 *
 * kotlinc javap ground truth, default package (quoted verbatim):
 *   MethodAB -> (LA;)LA;                        MethodBA -> (LB;)LB;
 *   MethodMixedInterfaceFirst -> (LBase;)LBase; MethodMixedClassFirst -> (LBase;)LBase;
 *   MethodFBoundPlusInterface -> (Ljava/lang/Comparable;)Ljava/lang/Comparable;
 *   ControlUnbounded -> (Ljava/lang/Object;)Ljava/lang/Object; ControlSingleBound -> (LA;)LA;
 *
 * Scala3TypeRef cannot represent a package-less top-level type (a plain ref's own invariant requires a
 * non-empty package unless it is a type-parameter ref or owner-qualified), so every shape below is pinned
 * under a real package ("bounds") instead -- only the package prefix differs from the numbers above.
 */
class JvmErasureBoundsTest {
    @ParameterizedTest
    @MethodSource("boundTable")
    fun `descriptorOf pins the kotlinc multi-bound ground truth, table-level`(
        name: String,
        bound: Scala3TypeRef?,
        expected: String,
    ) {
        val t = Scala3TypeRef.typeParam(NES("T"))
        val typeParamBounds = bound?.let { mapOf(NES("T") to it) } ?: emptyMap()
        val actual = "(" + t.descriptor(typeParamBounds, emptyMap()) + ")" +
            t.descriptor(typeParamBounds, emptyMap())
        withClue(name) { actual shouldEqual expected }
    }

    @ParameterizedTest
    @MethodSource("pipelineTable")
    fun `the real mapper pipeline reproduces the same descriptor for each multi-bound shape`(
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
        val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
        val actual = "(" + def.params.joinToString("") { it.type.descriptor(typeParamBounds, emptyMap()) } +
            ")" + def.returnType.descriptor(typeParamBounds, emptyMap())
        withClue(shapeName) { actual shouldEqual expected }
    }

    // JvmDescriptorsTest pins the same bounded-array-element cases for the kettle-tasty-emitter copy; this
    // mirrors them for the hand-synced duplicate, even though no production caller passes a non-empty
    // bounds map into this table's Array branch today.
    @Test
    fun `a bounded type parameter used as an array element erases to its bound's bracketed descriptor`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val comparableOfT = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = listOf(tRef))
        Scala3TypeRef.array(tRef).descriptor(mapOf(NES("T") to comparableOfT), emptyMap()) shouldEqual
            Descriptor("[Ljava/lang/Comparable;")
    }

    @Test
    fun `an array element bounded by a non-self-referencing type erases to that bound`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        val bound = Scala3TypeRef.CHAR_SEQUENCE
        Scala3TypeRef.array(tRef).descriptor(mapOf(NES("T") to bound), emptyMap()) shouldEqual
            Descriptor("[Ljava/lang/CharSequence;")
    }

    @Test
    fun `an unbounded type parameter array element still erases to bracketed Object`() {
        val tRef = Scala3TypeRef.typeParam(NES("T"))
        Scala3TypeRef.array(tRef).descriptor() shouldEqual Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `an array element whose bound is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(NES("U"))
        Scala3TypeRef.array(uRef).descriptor(mapOf(NES("U") to uRef), emptyMap()) shouldEqual
            Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `without interface flags the interface-first mixed bound erases to the interface, proving the class-first sort is load-bearing`() {
        val result = mapPickShape(
            "MethodMixedInterfaceFirstNoFlags",
            listOf(KTypeRef(NES("bounds"), NES("A")), KTypeRef(NES("bounds"), NES("Base"))),
        )
        result.unsupported.shouldBeEmpty()
        val def = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("pick") }
        val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
        val actual = "(" + def.params.joinToString("") { it.type.descriptor(typeParamBounds, emptyMap()) } +
            ")" + def.returnType.descriptor(typeParamBounds, emptyMap())
        actual shouldEqual "(Lbounds/A;)Lbounds/A;"
    }

    // scalac 3.9.0's own erasure (javap-measured on scala-library-3.9.0) -- this table models the facade's
    // own overload identity, which is always scalac-side, so it must never follow a kotlinc-host-only flip.
    @Test
    fun `scala Nothing and scala Null keep scalac's own erasure for the facade overload key`() {
        Scala3TypeRef.NOTHING.descriptor() shouldEqual Descriptor("Lscala/runtime/Nothing$;")
        Scala3TypeRef.NULL.descriptor() shouldEqual Descriptor("Lscala/runtime/Null$;")
    }

    // KNOWN-GAP-UPSTREAM: F-bound plus interface bound refused; flips when scala/scala3#27176 is fixed upstream; https://github.com/scala/scala3/issues/27176
    @Test
    fun `the mapper still refuses the F-bound-plus-interface shape with FBOUNDED_METHOD_TYPE_PARAMETER`() {
        val comparableOfT = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            isInterface = true,
        )
        val result = mapPickShape("MethodFBoundPlusInterface", [comparableOfT, A])

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER, 1)
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods shouldHaveNoMethodNamed NES("pick")
    }

    companion {
        private val A = KTypeRef(NES("bounds"), NES("A"), isInterface = true)
        private val B = KTypeRef(NES("bounds"), NES("B"), isInterface = true)
        private val BASE = KTypeRef(NES("bounds"), NES("Base"), isInterface = false)

        private fun mapPickShape(shapeName: String, bounds: List<KTypeRef>): MappedModule {
            val fn = KFunctionDecl(
                name = NES("pick"),
                returnType = KTypeRef.typeParameter(NES("T")),
                typeParameters = [KTypeParam(NES("T"), upperBounds = bounds)],
                valueParameters = [KValueParam(NES("t"), KTypeRef.typeParameter(NES("T")))],
            )
            val decl = KClassDecl(
                packageName = NES("bounds"),
                simpleName = NES(shapeName),
                shape = KPlainClass(),
                functions = [fn],
            )
            val module = KModule([KFileDecl(NES("bounds"), NES("$shapeName.kt"), classes = [decl])])
            return module.mapped()
        }

        fun boundTable(): List<Array<Any?>> = [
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
                Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = [Scala3TypeRef.typeParam(NES("T"))]),
                "(Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            ),
            arrayOf("ControlUnbounded", null, "(Ljava/lang/Object;)Ljava/lang/Object;"),
            arrayOf("ControlSingleBound", Scala3TypeRef(NES("bounds"), NES("A")), "(Lbounds/A;)Lbounds/A;"),
        ]

        fun pipelineTable(): List<Array<Any?>> = [
            arrayOf("MethodAB", [A, B], "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", [B, A], "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", [A, BASE], "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", [BASE, A], "(Lbounds/Base;)Lbounds/Base;"),
        ]
    }
}
