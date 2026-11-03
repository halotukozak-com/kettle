package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import dev.kettle.util.invoke
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * Pins [JvmErasure]'s bound-aware erasure to kotlinc's real javap descriptors for multi-bound method type
 * parameters. `JvmDescriptorsTest` pins the same strings; the two tables must stay in sync.
 */
/*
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
        val t = Scala3TypeRef.typeParam(Name("T"))
        val typeParamBounds = bound?.let { mapOf(Name("T") to it) } ?: emptyMap()
        val actual = "(" + JvmErasure.descriptorOf(t, typeParamBounds, emptyMap()) + ")" +
            JvmErasure.descriptorOf(t, typeParamBounds, emptyMap())
        assertEquals(expected, actual, name)
    }

    @ParameterizedTest
    @MethodSource("pipelineTable")
    fun `the real mapper pipeline reproduces the same descriptor for each multi-bound shape`(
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
            .single { it.name == Name("pick" )}
        val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
        val actual =
            "(" + def.params.joinToString("") { JvmErasure.descriptorOf(it.type, typeParamBounds, emptyMap()) } +
                ")" + JvmErasure.descriptorOf(def.returnType, typeParamBounds, emptyMap())
        assertEquals(expected, actual, shapeName)
    }

    // JvmDescriptorsTest pins the same bounded-array-element cases for the kettle-tasty-emitter copy; this
    // mirrors them for the hand-synced duplicate, even though no production caller passes a non-empty
    // bounds map into this table's Array branch today.
    @Test
    fun `a bounded type parameter used as an array element erases to its bound's bracketed descriptor`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val comparableOfT = Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = listOf(tRef))
        assertEquals(
            Name("[Ljava/lang/Comparable;"),
            JvmErasure.descriptorOf(Scala3TypeRef.array(tRef), mapOf(Name("T") to comparableOfT), emptyMap()),
        )
    }

    @Test
    fun `an array element bounded by a non-self-referencing type erases to that bound`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        val bound = Scala3TypeRef.CHAR_SEQUENCE
        assertEquals(
            Name("[Ljava/lang/CharSequence;"),
            JvmErasure.descriptorOf(Scala3TypeRef.array(tRef), mapOf(Name("T") to bound), emptyMap()),
        )
    }

    @Test
    fun `an unbounded type parameter array element still erases to bracketed Object`() {
        val tRef = Scala3TypeRef.typeParam(Name("T"))
        assertEquals(
            Name("[Ljava/lang/Object;"),
            JvmErasure.descriptorOf(Scala3TypeRef.array(tRef), emptyMap(), emptyMap()),
        )
    }

    @Test
    fun `an array element whose bound is itself a bare type parameter does not infinitely recurse`() {
        val uRef = Scala3TypeRef.typeParam(Name("U"))
        assertEquals(
            Name("[Ljava/lang/Object;"),
            JvmErasure.descriptorOf(Scala3TypeRef.array(uRef), mapOf(Name("U") to uRef), emptyMap()),
        )
    }

    @Test
    fun `without interface flags the interface-first mixed bound erases to the interface, proving the class-first sort is load-bearing`() {
        val result = mapPickShape(
            "MethodMixedInterfaceFirstNoFlags",
            listOf(KTypeRef(Name("bounds"), Name("A")), KTypeRef(Name("bounds"), Name("Base"))),
        )
        assertTrue(result.unsupported.isEmpty(), "unexpected refusal: ${result.unsupported}")
        val def = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == Name("pick" )}
        val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
        val actual =
            "(" + def.params.joinToString("") { JvmErasure.descriptorOf(it.type, typeParamBounds, emptyMap()) } +
                ")" + JvmErasure.descriptorOf(def.returnType, typeParamBounds, emptyMap())
        assertEquals("(Lbounds/A;)Lbounds/A;", actual)
    }

    // scalac 3.9.0's own erasure (javap-measured on scala-library-3.9.0) -- this table models the facade's
    // own overload identity, which is always scalac-side, so it must never follow a kotlinc-host-only flip.
    @Test
    fun `scala Nothing and scala Null keep scalac's own erasure for the facade overload key`() {
        assertEquals(
            Name("Lscala/runtime/Nothing\$;"),
            JvmErasure.descriptorOf(Scala3TypeRef.NOTHING, emptyMap(), emptyMap()),
        )
        assertEquals(
            Name("Lscala/runtime/Null\$;"),
            JvmErasure.descriptorOf(Scala3TypeRef.NULL, emptyMap(), emptyMap()),
        )
    }

    @Test
    fun `the mapper still refuses the F-bound-plus-interface shape with FBOUNDED_METHOD_TYPE_PARAMETER`() {
        val comparableOfT = KTypeRef(Name("kotlin"),
            Name("Comparable"),
            typeArguments = [KTypeRef.typeParameter(Name("T"))],
            isInterface = true,
        )
        val result = mapPickShape("MethodFBoundPlusInterface", [comparableOfT, A])

        val refusals = result.unsupported.filter { it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER }
        assertEquals(1, refusals.size, "expected exactly one refusal: ${result.unsupported}")
        assertTrue(
            result.units
                .single()
                .unit.classDef!!
                .methods
                .none { it.name == Name("pick" )},
            "the refused method must not survive",
        )
    }

    companion {
        private val A = KTypeRef(Name("bounds"), Name("A"), isInterface = true)
        private val B = KTypeRef(Name("bounds"), Name("B"), isInterface = true)
        private val BASE = KTypeRef(Name("bounds"), Name("Base"), isInterface = false)

        private fun mapPickShape(shapeName: String, bounds: List<KTypeRef>): MappedModule {
            val fn = KFunctionDecl(
                name = Name("pick"),
                returnType = KTypeRef.typeParameter(Name("T")),
                typeParameters = [KTypeParam(Name("T"), upperBounds = bounds)],
                valueParameters = [KValueParam(Name("t"), KTypeRef.typeParameter(Name("T")))],
            )
            val decl = KClassDecl(
                packageName = Name("bounds"),
                simpleName = Name(shapeName),
                shape = KPlainClass(),
                functions = [fn],
            )
            val module = KModule([KFileDecl(Name("bounds"), Name("$shapeName.kt"), classes = [decl])])
            return module.mapped()
        }

        fun boundTable(): List<Array<Any?>> = [
            arrayOf("MethodAB", Scala3TypeRef(Name("bounds"), Name("A")), "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", Scala3TypeRef(Name("bounds"), Name("B")), "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", Scala3TypeRef(Name("bounds"), Name("Base")), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", Scala3TypeRef(Name("bounds"), Name("Base")), "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf(
                "MethodFBoundPlusInterface",
                Scala3TypeRef(Name("java.lang"), Name("Comparable"), typeArguments = [Scala3TypeRef.typeParam(Name("T"))]),
                "(Ljava/lang/Comparable;)Ljava/lang/Comparable;",
            ),
            arrayOf("ControlUnbounded", null, "(Ljava/lang/Object;)Ljava/lang/Object;"),
            arrayOf("ControlSingleBound", Scala3TypeRef(Name("bounds"), Name("A")), "(Lbounds/A;)Lbounds/A;"),
        ]

        fun pipelineTable(): List<Array<Any?>> = [
            arrayOf("MethodAB", [A, B], "(Lbounds/A;)Lbounds/A;"),
            arrayOf("MethodBA", [B, A], "(Lbounds/B;)Lbounds/B;"),
            arrayOf("MethodMixedInterfaceFirst", [A, BASE], "(Lbounds/Base;)Lbounds/Base;"),
            arrayOf("MethodMixedClassFirst", [BASE, A], "(Lbounds/Base;)Lbounds/Base;"),
        ]
    }
}
