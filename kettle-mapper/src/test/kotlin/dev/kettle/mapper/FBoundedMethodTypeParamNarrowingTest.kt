package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "dev.kettle.mapper.fbound"

/** Reference to the type parameter named [name] of an enclosing declaration. */
private fun tp(name: String): KTypeRef = KTypeRef.typeParameter(name)

/**
 * This file exists ONLY to pin FBOUND-01's narrowing boundary (37-RESEARCH.md Pitfall 2): a full deletion
 * of `KotlinToScala3Mapper.mapTypeParam`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard (mirroring LENS-01's clean
 * deletion in plan 37-03) would silently un-refuse the MULTI-bound self-referencing case too, turning
 * "refused with a diagnostic" into "silently broken at runtime": Kotlin erases a multi-bound method type
 * parameter to its FIRST bound, while Scala's `TypeErasure.erasedGlb` uses a lexicographic tie-break
 * (`Comparable & Serializable` -> `Serializable` in Scala, `Comparable` in Kotlin) -- so the module-facade
 * forwarder's descriptor would still mismatch kotlinc's real method, exactly the divergence
 * `15-02-SUMMARY.md` "Problem A" descoped to v2. The multi-bound case below is deliberately, permanently
 * still refused. Anyone tempted to delete the guard entirely (rather than narrow it, as plan 37-06 Task 2
 * does) must read that pitfall first -- narrow, never delete.
 *
 * Mirrors `EnclosingClassTypeParamBoundRefusalTest`'s `KModule`/`KClassDecl` construction style and its
 * `encRefusals(result)`-style filtering helper directly -- no kotlinc, no real derivation; this is the
 * mapper's own narrow-shape proof.
 */
class FBoundedMethodTypeParamNarrowingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, "Fixture.kt", classes = classes.toList())))

    private fun mapModule(module: KModule) = KotlinToScala3Mapper().map(module)

    private fun fboundRefusals(result: dev.kettle.mapper.MappedModule) =
        result.unsupported.filter { it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER }

    @Test
    fun `a SINGLE-bound self-referencing method type parameter is SUPPORTED (FBOUND-01, Phase 37)`() {
        // class Holder { fun <T : Comparable<T>> maxOf(a: T, b: T): T = a }
        val comparableOfT = KTypeRef("kotlin", "Comparable", typeArguments = listOf(tp("T")))
        val fn =
            KFunctionDecl(
                name = "maxOf",
                returnType = tp("T"),
                typeParameters = listOf(KTypeParam("T", upperBounds = listOf(comparableOfT))),
                valueParameters = listOf(KValueParam("a", tp("T")), KValueParam("b", tp("T"))),
            )
        val decl = KClassDecl(PKG, "Holder", KDeclKind.CLASS, functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "a single-bound self-referencing type parameter must not be refused: ${result.unsupported}",
        )
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        val method = classDef.methods.single { it.name == "maxOf" }
        val typeParam = method.typeParams.single()
        assertEquals("Comparable", typeParam.upperBound.simpleName)
    }

    @Test
    fun `a MULTI-bound self-referencing method type parameter is STILL refused (erasedGlb divergence, v2)`() {
        // class Holder { fun <T> pick(a: T): T where T : Comparable<T>, T : java.io.Serializable = a }
        val comparableOfT = KTypeRef("kotlin", "Comparable", typeArguments = listOf(tp("T")))
        val serializable = KTypeRef("java.io", "Serializable")
        val fn =
            KFunctionDecl(
                name = "pick",
                returnType = tp("T"),
                typeParameters = listOf(KTypeParam("T", upperBounds = listOf(comparableOfT, serializable))),
                valueParameters = listOf(KValueParam("a", tp("T"))),
            )
        val decl = KClassDecl(PKG, "Holder", KDeclKind.CLASS, functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        val refusals = fboundRefusals(result)
        assertEquals(
            1,
            refusals.size,
            "exactly one FBOUNDED_METHOD_TYPE_PARAMETER refusal expected: ${result.unsupported}",
        )
        assertEquals("$PKG.Holder.pick.T", refusals.single().declarationName)
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(
            classDef.methods.none {
                it.name == "pick"
            },
            "the multi-bound self-referencing method must NOT survive",
        )
    }

    @Test
    fun `a method type parameter bounded by an ordinary NON-self-referencing type is NOT refused`() {
        // interface Named; class Holder { fun <T : Named> greet(t: T): String = "" }
        val named = KTypeRef(PKG, "Named")
        val fn =
            KFunctionDecl(
                name = "greet",
                returnType = KTypeRef("kotlin", "String"),
                typeParameters = listOf(KTypeParam("T", upperBounds = listOf(named))),
                valueParameters = listOf(KValueParam("t", tp("T"))),
            )
        val decl = KClassDecl(PKG, "Holder", KDeclKind.CLASS, functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "an ordinary non-self-referencing bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "greet" }, "the ordinary-bounded method must survive")
    }

    @Test
    fun `a SIBLING-bounded method type parameter (Arrow's Atomic update shape) is NOT refused`() {
        // class Holder { fun <V, U : V, R> update(v: V, u: U): R? = null }
        val fn =
            KFunctionDecl(
                name = "update",
                returnType = tp("R").copy(isNullable = true),
                typeParameters =
                    listOf(
                        KTypeParam("V"),
                        KTypeParam("U", upperBounds = listOf(tp("V"))),
                        KTypeParam("R"),
                    ),
                valueParameters = listOf(KValueParam("v", tp("V")), KValueParam("u", tp("U"))),
            )
        val decl = KClassDecl(PKG, "Holder", KDeclKind.CLASS, functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(
            fboundRefusals(result).isEmpty(),
            "Arrow's sibling-bound shape must not be refused: ${result.unsupported}",
        )
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "update" }, "Atomic.update must survive")
    }
}
