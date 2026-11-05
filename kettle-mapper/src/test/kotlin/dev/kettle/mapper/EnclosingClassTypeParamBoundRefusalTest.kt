package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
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

private val PKG = NES("kettle.enclosingbound")

/** Reference to the type parameter named [name] of an enclosing declaration. */
private fun tp(name: String): KTypeRef = KTypeRef.typeParameter(NES(name))

/**
 * `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`'s guard used to fire for EXACTLY one shape -- a
 * METHOD (or constructor) type parameter whose upper bound references a type parameter declared by an
 * ENCLOSING CLASS (http4k's real `class LensInjector<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }`) --
 * and for NOTHING else.
 *
 * That guard was a STOPGAP for a real pickler crash: `Scala3TreePickler.defDef` hardcoded `owner = null`
 * when pickling a method type parameter's upper bound, so a bound referencing the enclosing class's own
 * type parameter crashed `Scala3TreePickler.typeRef`'s `requireNotNull(owner)` guard, aborting the whole
 * jar (no per-unit catch existed at the time). The pickler was later fixed: `defDef` now threads its REAL
 * enclosing `Scala3ClassDef` through
 * `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked`, reusing `typeRef`'s
 * pre-existing `TYPEREF -> THIS -> TYPEREF <owner>` writer -- so this exact shape now emits a real,
 * scalac-accepted TASTY chain. The now-obsolete mapper-side refuse was removed; these tests now pin
 * SUPPORT, not refusal, for the four previously-POSITIVE shapes, following this project's convention of
 * flipping a pinned-refusal test to a pinned-support test rather than deleting it outright. The
 * `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` enum entry is RETAINED, unused, per
 * `UnsupportedFeature.kt`'s own retained-but-unused convention.
 *
 * The six NEGATIVE tests below are UNCHANGED -- they already proved the guard never misfired for an
 * ordinary bound, a SIBLING method type parameter's bound (Arrow's real `Atomic.update <V, U : V, R>`
 * shape), an unbounded type parameter, a class-level bound, a top-level function (no enclosing class at
 * all), or a method type parameter that merely SHADOWS an enclosing class type parameter's name -- and stay
 * true now that the guard is gone entirely.
 *
 * Mirrors `NestedObjectSealedChildTest`'s `KModule`/`KClassDecl` construction style directly -- no kotlinc,
 * no real derivation; this is the mapper's own narrow-shape proof. `Http4kConsumerProofTest` proves the
 * resulting real-jar behaviour.
 */
class EnclosingClassTypeParamBoundRefusalTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    private fun topLevelFileWith(fn: KFunctionDecl): KModule = KModule(
        [
            KFileDecl(
                PKG,
                NES("Fixture.kt"),
                topLevelFunctions = [fn],
                jvmFacadeInternalName = NES("kettle/enclosingbound/FixtureKt"),
            ),
        ],
    )

    private fun encRefusals(result: MappedModule) = result.unsupported.filter {
        it.construct == UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND
    }

    // ---------------------------------------------------------------------------------------------------
    // SUPPORTED: the exact shape that used to be refused is now representable end-to-end
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a class method type parameter bounded by the enclosing class's own type parameter is SUPPORTED (LENS-01, Phase 37)`() {
        // class C<IN, OUT> { fun <R : OUT> f(x: R): R }
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("R"),
            typeParameters = [KTypeParam(NES("R"), upperBounds = [tp("OUT")])],
            valueParameters = [KValueParam(NES("x"), tp("R"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("IN")), KTypeParam(NES("OUT"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "no ENCLOSING_CLASS_TYPE_PARAM_BOUND refusal expected: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val method = classDef.methods.single { it.name == NES("f") }
        val typeParam = method.typeParams.single()
        assertEquals(NES("OUT"), typeParam.upperBound.simpleName)
        assertTrue(
            typeParam.upperBound.isTypeParamRef,
            "the upper bound must be a type-parameter reference to the enclosing class's OUT",
        )
    }

    @Test
    fun `an interface method type parameter bounded by the enclosing interface's own type parameter is SUPPORTED -- the real LensInjector shape`() {
        // interface L<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }
        val invokeFn = KFunctionDecl(
            name = NES("invoke"),
            returnType = tp("IN"),
            typeParameters = [KTypeParam(NES("R"), upperBounds = [tp("OUT")])],
            valueParameters = [KValueParam(NES("v"), tp("R")), KValueParam(NES("t"), tp("IN"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("L"),
            shape = KInterface(),
            typeParameters = [KTypeParam(NES("IN")), KTypeParam(NES("OUT"))],
            functions = [invokeFn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "no ENCLOSING_CLASS_TYPE_PARAM_BOUND refusal expected: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.isTrait)
        val method = classDef.methods.single { it.name == NES("invoke") }
        val typeParam = method.typeParams.single()
        assertEquals(NES("OUT"), typeParam.upperBound.simpleName)
        assertTrue(
            typeParam.upperBound.isTypeParamRef,
            "the upper bound must be a type-parameter reference to the enclosing interface's OUT",
        )
    }

    @Test
    fun `a bound referencing the enclosing class type parameter NESTED in a type argument is also SUPPORTED`() {
        // class C<OUT> { fun <R : List<OUT>> f(x: R): R }
        val listOfOut =
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [tp("OUT")])
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("R"),
            typeParameters = [KTypeParam(NES("R"), upperBounds = [listOfOut])],
            valueParameters = [KValueParam(NES("x"), tp("R"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("OUT"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "a bound referencing OUT nested inside List<OUT> must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val method = classDef.methods.single { it.name == NES("f") }
        val typeParam = method.typeParams.single()
        assertTrue(typeParam.upperBound.isApplied, "the upper bound must be the applied List[OUT] shape")
        val typeArg = typeParam.upperBound.typeArguments.single()
        assertEquals(NES("OUT"), typeArg.simpleName)
        assertTrue(typeArg.isTypeParamRef, "the nested type argument must resolve to the enclosing class's own OUT")
    }

    // ---------------------------------------------------------------------------------------------------
    // NEGATIVE: the guard must NOT fire for any of these
    // ---------------------------------------------------------------------------------------------------

    @Test
    fun `a method type parameter bounded by an ordinary (non-enclosing) type is NOT refused`() {
        // class C<T> { fun <R : CharSequence> f(x: R): R }
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("R"),
            typeParameters = [KTypeParam(NES("R"), upperBounds = [KTypeRef.CHAR_SEQUENCE])],
            valueParameters = [KValueParam(NES("x"), tp("R"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == NES("f") }, "the ordinary-bounded method must survive")
    }

    @Test
    fun `a method type parameter bounded by a SIBLING method type parameter (Arrow's Atomic update shape) is NOT refused`() {
        // class C<T> { fun <V, U : V, R> update(...): R } -- Arrow's real Atomic.update<V, U : V, R> shape.
        // U's bound is V, ANOTHER METHOD type parameter of the SAME method -- not the enclosing class's T.
        val fn = KFunctionDecl(
            name = NES("update"),
            returnType = tp("R"),
            typeParameters = [
                KTypeParam(NES("V")),
                KTypeParam(NES("U"), upperBounds = [tp("V")]),
                KTypeParam(NES("R")),
            ],
            valueParameters = [KValueParam(NES("x"), tp("U"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Atomic"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "Arrow's sibling-bound shape must not be refused: ${result.unsupported}",
        )
        assertTrue(
            result.unsupported.none { it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER },
            "the sibling bound must not be misclassified as self-referential either: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == NES("update") }, "Atomic.update must survive")
    }

    @Test
    fun `an unbounded method type parameter is NOT refused`() {
        // class C<T> { fun <R> f(x: R): R }
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("R"),
            typeParameters = [KTypeParam(NES("R"))],
            valueParameters = [KValueParam(NES("x"), tp("R"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == NES("f") })
    }

    @Test
    fun `a class-level type parameter's own bound is unaffected by this guard`() {
        // class C<T : CharSequence> -- no method at all; this is CLASS_LEVEL_APPLIED_FBOUND's territory,
        // untouched by ENCLOSING_CLASS_TYPE_PARAM_BOUND, which only ever fires for ownerIsMethod = true.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [KTypeRef.CHAR_SEQUENCE])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(encRefusals(result).isEmpty(), "unexpected refusal: ${result.unsupported}")
        assertTrue(
            result.units
                .single()
                .unit.classDef != null,
            "the class itself must still map",
        )
    }

    @Test
    fun `a top-level function has no enclosing class and is NOT refused even with an OUT-named bound`() {
        // fun <R : SomeTopLevelType> topLevel(x: R): R -- at file-facade level, no enclosing class at all.
        // Deliberately reuses the name "OUT" for the bound's target to prove there is no enclosing-class
        // set to match against, not merely that this particular name is absent from some set.
        val someTopLevelType = KTypeRef(PKG, NES("OUT"))
        val fn = KFunctionDecl(
            name = NES("topLevel"),
            returnType = tp("R"),
            typeParameters = [KTypeParam(NES("R"), upperBounds = [someTopLevelType])],
            valueParameters = [KValueParam(NES("x"), tp("R"))],
            jvmOwnerInternalName = NES("kettle/enclosingbound/FixtureKt"),
        )

        val result = topLevelFileWith(fn).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "a top-level function must never be refused by this guard: ${result.unsupported}",
        )
    }

    @Test
    fun `a method type parameter that SHADOWS an enclosing class type parameter of the same name is NOT refused`() {
        // class C<T> { fun <T : CharSequence> f(x: T): T } -- the method's OWN "T" shadows the enclosing
        // class's "T"; the method's bound (CharSequence) does not actually reference the enclosing class's
        // T at all, and the guard must subtract the method's own type-param names before checking, or this
        // would misfire as if "T" referenced the enclosing class's "T".
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [KTypeRef.CHAR_SEQUENCE])],
            valueParameters = [KValueParam(NES("x"), tp("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "a shadowing method type parameter must not misfire the guard: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        assertTrue(classDef.methods.any { it.name == NES("f") }, "the shadowing method must survive")
    }

    @Test
    fun `a method type parameter that shadows an enclosing class type parameter but ALSO references a DIFFERENT enclosing type parameter is SUPPORTED`() {
        // class C<IN, OUT> { fun <OUT : IN> f(x: OUT): OUT } -- the method's own "OUT" shadows the
        // enclosing class's "OUT", but its bound references the enclosing class's OTHER type parameter,
        // "IN", which is not shadowed -- this shape is now supported like any other enclosing-class bound.
        val fn = KFunctionDecl(
            name = NES("f"),
            returnType = tp("OUT"),
            typeParameters = [KTypeParam(NES("OUT"), upperBounds = [tp("IN")])],
            valueParameters = [KValueParam(NES("x"), tp("OUT"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("C"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("IN")), KTypeParam(NES("OUT"))],
            functions = [fn],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            encRefusals(result).isEmpty(),
            "the reference to the enclosing class's un-shadowed 'IN' must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val method = classDef.methods.single { it.name == NES("f") }
        val typeParam = method.typeParams.single()
        assertEquals(NES("IN"), typeParam.upperBound.simpleName)
        assertTrue(
            typeParam.upperBound.isTypeParamRef,
            "the upper bound must be a type-parameter reference to the enclosing class's IN",
        )
    }
}
