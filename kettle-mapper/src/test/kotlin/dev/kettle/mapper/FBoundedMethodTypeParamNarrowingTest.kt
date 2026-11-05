package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("dev.kettle.mapper.fbound")

/** Reference to the type parameter named [name] of an enclosing declaration. */
private fun tp(name: String): KTypeRef = KTypeRef.typeParameter(NES(name))

/**
 * This file exists ONLY to pin the narrowing boundary of `KotlinToScala3Mapper.mapTypeParam`'s
 * `FBOUNDED_METHOD_TYPE_PARAMETER` guard: a full deletion of that guard would silently un-refuse the
 * MULTI-bound self-referencing case too, turning "refused with a diagnostic" into "silently broken at
 * runtime": Kotlin erases a multi-bound method type parameter to its FIRST bound, while Scala's
 * `TypeErasure.erasedGlb` uses a lexicographic tie-break (`Comparable & Serializable` -> `Serializable` in
 * Scala, `Comparable` in Kotlin) -- so the module-facade forwarder's descriptor would still mismatch
 * kotlinc's real method. The multi-bound case below is deliberately, permanently still refused. Anyone
 * tempted to delete the guard entirely (rather than narrow it) must understand this divergence first --
 * narrow, never delete.
 *
 * Mirrors `EnclosingClassTypeParamBoundRefusalTest`'s `KModule`/`KClassDecl` construction style and its
 * `encRefusals(result)`-style filtering helper directly -- no kotlinc, no real derivation; this is the
 * mapper's own narrow-shape proof.
 */
class FBoundedMethodTypeParamNarrowingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    private fun fboundRefusals(result: dev.kettle.mapper.MappedModule) = result.unsupported.filter {
        it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER
    }

    @Test
    fun `a SINGLE-bound self-referencing method type parameter is SUPPORTED (FBOUND-01, Phase 37)`() {
        // class Holder { fun <T : Comparable<T>> maxOf(a: T, b: T): T = a }
        val comparableOfT = KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [tp("T")])
        val fn = KFunctionDecl(
            name = NES("maxOf"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT])],
            valueParameters = [KValueParam(NES("a"), tp("T")), KValueParam(NES("b"), tp("T"))],
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Holder"),
                shape = KPlainClass(),
                functions = [fn],
            )

        val result = fileWith(decl).mapped()

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "a single-bound self-referencing type parameter must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val method = classDef.methods.single { it.name == NES("maxOf") }
        val typeParam = method.typeParams.single()
        assertEquals(NES("Comparable"), typeParam.upperBound.simpleName)
    }

    @Test
    fun `a MULTI-bound self-referencing method type parameter is STILL refused (erasedGlb divergence, v2)`() {
        // class Holder { fun <T> pick(a: T): T where T : Comparable<T>, T : java.io.Serializable = a }
        val comparableOfT = KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [tp("T")])
        val serializable = KTypeRef(NES("java.io"), NES("Serializable"))
        val fn = KFunctionDecl(
            name = NES("pick"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT, serializable])],
            valueParameters = [KValueParam(NES("a"), tp("T"))],
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Holder"),
                shape = KPlainClass(),
                functions = [fn],
            )

        val result = fileWith(decl).mapped()

        val refusals = fboundRefusals(result)
        assertEquals(
            1,
            refusals.size,
            "exactly one FBOUNDED_METHOD_TYPE_PARAMETER refusal expected: ${result.unsupported}",
        )
        assertEquals(NES("$PKG.Holder.pick.T"), refusals.single().declarationName)
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(
            classDef.methods.none {
                it.name == NES("pick")
            },
            "the multi-bound self-referencing method must NOT survive",
        )
    }

    @Test
    fun `a method type parameter bounded by an ordinary NON-self-referencing type is NOT refused`() {
        // interface Named; class Holder { fun <T : Named> greet(t: T): String = "" }
        val named = KTypeRef(PKG, NES("Named"))
        val fn = KFunctionDecl(
            name = NES("greet"),
            returnType = KTypeRef.STRING,
            typeParameters = [KTypeParam(NES("T"), upperBounds = [named])],
            valueParameters = [KValueParam(NES("t"), tp("T"))],
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Holder"),
                shape = KPlainClass(),
                functions = [fn],
            )

        val result = fileWith(decl).mapped()

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "an ordinary non-self-referencing bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(
            classDef.methods.any { it.name == NES("greet") },
            "the ordinary-bounded method must survive",
        )
    }

    @Test
    fun `a SIBLING-bounded method type parameter (Arrow's Atomic update shape) is NOT refused`() {
        // class Holder { fun <V, U : V, R> update(v: V, u: U): R? = null }
        val fn = KFunctionDecl(
            name = NES("update"),
            returnType = tp("R").copy(isNullable = true),
            typeParameters = listOf(
                KTypeParam(NES("V")),
                KTypeParam(NES("U"), upperBounds = listOf(tp("V"))),
                KTypeParam(NES("R")),
            ),
            valueParameters = listOf(
                KValueParam(NES("v"), tp("V")),
                KValueParam(NES("u"), tp("U")),
            ),
        )
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Holder"),
                shape = KPlainClass(),
                functions = listOf(fn),
            )

        val result = fileWith(decl).mapped()

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "Arrow's sibling-bound shape must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == NES("update") }, "Atomic.update must survive")
    }
}
