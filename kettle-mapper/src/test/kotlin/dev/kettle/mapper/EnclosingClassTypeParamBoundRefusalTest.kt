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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.enclosingbound"

/** Reference to the type parameter named [name] of an enclosing declaration. */
private fun tp(name: String): KTypeRef = KTypeRef.typeParameter(name)

/**
 * Phase 31 / plan 05: proof that `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`'s guard fires for
 * EXACTLY one shape -- a METHOD (or constructor) type parameter whose upper bound references a type
 * parameter declared by an ENCLOSING CLASS (http4k's real `class LensInjector<IN, OUT> { fun <R : OUT>
 * invoke(v: R, t: IN): IN }`) -- and for NOTHING else: not an ordinary bound, not a SIBLING method type
 * parameter's bound (Arrow's real `Atomic.update <V, U : V, R>` shape), not an unbounded type parameter, not
 * a class-level bound, not a top-level function (no enclosing class at all), and not a method type parameter
 * that merely SHADOWS an enclosing class type parameter's name.
 *
 * Mirrors `NestedObjectSealedChildTest`'s `KModule`/`KClassDecl` construction style directly -- no kotlinc,
 * no real derivation; this is the mapper's own narrow-guard proof. `Http4kConsumerProofTest` (31-05 Task 2)
 * proves the resulting real-jar behaviour.
 */
class EnclosingClassTypeParamBoundRefusalTest {
    private fun fileWith(vararg classes: KClassDecl): KModule = KModule(listOf(KFileDecl(PKG, "Fixture.kt", classes = classes.toList())))

    private fun topLevelFileWith(fn: KFunctionDecl): KModule =
        KModule(listOf(KFileDecl(PKG, "Fixture.kt", topLevelFunctions = listOf(fn), jvmFacadeInternalName = "kettle/enclosingbound/FixtureKt")))

    private fun mapModule(module: KModule) = KotlinToScala3Mapper().map(module)

    private fun encRefusals(result: dev.kettle.mapper.MappedModule) =
        result.unsupported.filter { it.construct == UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND }

    // ---------------------------------------------------------------------------------------------------
    // POSITIVE: the exact crashing shape and its variants
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a class method type parameter bounded by the enclosing class's own type parameter is refused`() {
        // class C<IN, OUT> { fun <R : OUT> f(x: R): R }
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("R"),
                typeParameters = listOf(KTypeParam("R", upperBounds = listOf(tp("OUT")))),
                valueParameters = listOf(KValueParam("x", tp("R"))),
            )
        val decl =
            KClassDecl(
                PKG,
                "C",
                KDeclKind.CLASS,
                typeParameters = listOf(KTypeParam("IN"), KTypeParam("OUT")),
                functions = listOf(fn),
            )

        val result = mapModule(fileWith(decl))

        val refusals = encRefusals(result)
        assertEquals(1, refusals.size, "expected exactly one refusal, got: ${result.unsupported}")
        assertEquals("kettle.enclosingbound.C.f.R", refusals.single().declarationName)
        assertTrue(refusals.single().reason.contains("OUT"), "reason should name the offending bound: ${refusals.single().reason}")
        // the class itself still maps -- only the offending member is dropped.
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.none { it.name == "f" }, "the offending method must not survive into methods")
    }

    @Test
    fun `an interface method type parameter bounded by the enclosing interface's own type parameter is refused -- the real LensInjector shape`() {
        // interface L<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }
        val invokeFn =
            KFunctionDecl(
                name = "invoke",
                returnType = tp("IN"),
                typeParameters = listOf(KTypeParam("R", upperBounds = listOf(tp("OUT")))),
                valueParameters = listOf(KValueParam("v", tp("R")), KValueParam("t", tp("IN"))),
            )
        val decl =
            KClassDecl(
                PKG,
                "L",
                KDeclKind.INTERFACE,
                typeParameters = listOf(KTypeParam("IN"), KTypeParam("OUT")),
                functions = listOf(invokeFn),
            )

        val result = mapModule(fileWith(decl))

        val refusals = encRefusals(result)
        assertEquals(1, refusals.size, "expected exactly one refusal, got: ${result.unsupported}")
        assertEquals("kettle.enclosingbound.L.invoke.R", refusals.single().declarationName)
        assertTrue(refusals.single().reason.contains("OUT"))
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.isTrait)
        assertTrue(classDef.methods.none { it.name == "invoke" })
    }

    @Test
    fun `a bound referencing the enclosing class type parameter NESTED in a type argument is also refused`() {
        // class C<OUT> { fun <R : List<OUT>> f(x: R): R }
        val listOfOut = KTypeRef("kotlin.collections", "List", typeArguments = listOf(tp("OUT")))
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("R"),
                typeParameters = listOf(KTypeParam("R", upperBounds = listOf(listOfOut))),
                valueParameters = listOf(KValueParam("x", tp("R"))),
            )
        val decl =
            KClassDecl(
                PKG,
                "C",
                KDeclKind.CLASS,
                typeParameters = listOf(KTypeParam("OUT")),
                functions = listOf(fn),
            )

        val result = mapModule(fileWith(decl))

        val refusals = encRefusals(result)
        assertEquals(1, refusals.size, "a bound referencing OUT nested inside List<OUT> must still be refused: ${result.unsupported}")
        assertTrue(refusals.single().reason.contains("OUT"))
    }

    // ---------------------------------------------------------------------------------------------------
    // NEGATIVE: the guard must NOT fire for any of these
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a method type parameter bounded by an ordinary (non-enclosing) type is NOT refused`() {
        // class C<T> { fun <R : CharSequence> f(x: R): R }
        val charSequence = KTypeRef("kotlin", "CharSequence")
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("R"),
                typeParameters = listOf(KTypeParam("R", upperBounds = listOf(charSequence))),
                valueParameters = listOf(KValueParam("x", tp("R"))),
            )
        val decl =
            KClassDecl(PKG, "C", KDeclKind.CLASS, typeParameters = listOf(KTypeParam("T")), functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "f" }, "the ordinary-bounded method must survive")
    }

    @Test
    fun `a method type parameter bounded by a SIBLING method type parameter (Arrow's Atomic update shape) is NOT refused`() {
        // class C<T> { fun <V, U : V, R> update(...): R } -- Arrow's real Atomic.update<V, U : V, R> shape.
        // U's bound is V, ANOTHER METHOD type parameter of the SAME method -- not the enclosing class's T.
        val fn =
            KFunctionDecl(
                name = "update",
                returnType = tp("R"),
                typeParameters =
                    listOf(
                        KTypeParam("V"),
                        KTypeParam("U", upperBounds = listOf(tp("V"))),
                        KTypeParam("R"),
                    ),
                valueParameters = listOf(KValueParam("x", tp("U"))),
            )
        val decl =
            KClassDecl(PKG, "Atomic", KDeclKind.CLASS, typeParameters = listOf(KTypeParam("T")), functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(encRefusals(result).isEmpty(), "Arrow's sibling-bound shape must not be refused: ${result.unsupported}")
        assertTrue(
            result.unsupported.none { it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER },
            "the sibling bound must not be misclassified as self-referential either: ${result.unsupported}",
        )
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "update" }, "Atomic.update must survive")
    }

    @Test
    fun `an unbounded method type parameter is NOT refused`() {
        // class C<T> { fun <R> f(x: R): R }
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("R"),
                typeParameters = listOf(KTypeParam("R")),
                valueParameters = listOf(KValueParam("x", tp("R"))),
            )
        val decl =
            KClassDecl(PKG, "C", KDeclKind.CLASS, typeParameters = listOf(KTypeParam("T")), functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "f" })
    }

    @Test
    fun `a class-level type parameter's own bound is unaffected by this guard`() {
        // class C<T : CharSequence> -- no method at all; this is CLASS_LEVEL_APPLIED_FBOUND's territory,
        // untouched by ENCLOSING_CLASS_TYPE_PARAM_BOUND, which only ever fires for ownerIsMethod = true.
        val charSequence = KTypeRef("kotlin", "CharSequence")
        val decl =
            KClassDecl(PKG, "C", KDeclKind.CLASS, typeParameters = listOf(KTypeParam("T", upperBounds = listOf(charSequence))))

        val result = mapModule(fileWith(decl))

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        assertTrue(result.units.single().unit.classDef != null, "the class itself must still map")
    }

    @Test
    fun `a top-level function has no enclosing class and is NOT refused even with an OUT-named bound`() {
        // fun <R : SomeTopLevelType> topLevel(x: R): R -- at file-facade level, no enclosing class at all.
        // Deliberately reuses the name "OUT" for the bound's target to prove there is no enclosing-class
        // set to match against, not merely that this particular name is absent from some set.
        val someTopLevelType = KTypeRef(PKG, "OUT")
        val fn =
            KFunctionDecl(
                name = "topLevel",
                returnType = tp("R"),
                typeParameters = listOf(KTypeParam("R", upperBounds = listOf(someTopLevelType))),
                valueParameters = listOf(KValueParam("x", tp("R"))),
                jvmOwnerInternalName = "kettle/enclosingbound/FixtureKt",
            )

        val result = mapModule(topLevelFileWith(fn))

        assertTrue(encRefusals(result).isEmpty(), "a top-level function must never be refused by this guard: ${result.unsupported}")
    }

    @Test
    fun `a method type parameter that SHADOWS an enclosing class type parameter of the same name is NOT refused`() {
        // class C<T> { fun <T : CharSequence> f(x: T): T } -- the method's OWN "T" shadows the enclosing
        // class's "T"; the method's bound (CharSequence) does not actually reference the enclosing class's
        // T at all, and the guard must subtract the method's own type-param names before checking, or this
        // would misfire as if "T" referenced the enclosing class's "T".
        val charSequence = KTypeRef("kotlin", "CharSequence")
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("T"),
                typeParameters = listOf(KTypeParam("T", upperBounds = listOf(charSequence))),
                valueParameters = listOf(KValueParam("x", tp("T"))),
            )
        val decl =
            KClassDecl(PKG, "C", KDeclKind.CLASS, typeParameters = listOf(KTypeParam("T")), functions = listOf(fn))

        val result = mapModule(fileWith(decl))

        assertTrue(encRefusals(result).isEmpty(), "a shadowing method type parameter must not misfire the guard: ${result.unsupported}")
        val classDef = result.units.single().unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == "f" }, "the shadowing method must survive")
    }

    @Test
    fun `a method type parameter that shadows an enclosing class type parameter but ALSO references a DIFFERENT enclosing type parameter is still refused`() {
        // class C<IN, OUT> { fun <OUT : IN> f(x: OUT): OUT } -- the method's own "OUT" shadows the
        // enclosing class's "OUT", but its bound references the enclosing class's OTHER type parameter,
        // "IN", which is not shadowed -- must still be refused.
        val fn =
            KFunctionDecl(
                name = "f",
                returnType = tp("OUT"),
                typeParameters = listOf(KTypeParam("OUT", upperBounds = listOf(tp("IN")))),
                valueParameters = listOf(KValueParam("x", tp("OUT"))),
            )
        val decl =
            KClassDecl(
                PKG,
                "C",
                KDeclKind.CLASS,
                typeParameters = listOf(KTypeParam("IN"), KTypeParam("OUT")),
                functions = listOf(fn),
            )

        val result = mapModule(fileWith(decl))

        val refusals = encRefusals(result)
        assertEquals(1, refusals.size, "the reference to the enclosing class's un-shadowed 'IN' must still be refused: ${result.unsupported}")
        assertTrue(refusals.single().reason.contains("IN"))
    }
}
