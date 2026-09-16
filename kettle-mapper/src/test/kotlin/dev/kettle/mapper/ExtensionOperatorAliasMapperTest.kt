package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val POINT_REF = KTypeRef(PKG, "Point")
private val LOGGER_REF = KTypeRef(PKG, "Logger")

/**
 * 22-02 Task 1 (FIDELITY-02 x EXT-01 composition): `mapFunction`'s own early-return
 * (`KotlinToScala3Mapper.kt`, previously `if (fn.isAbstract || receiverParam != null ||
 * contextParams.isNotEmpty())`) blocked FIDELITY-02's operator-alias-building block for EVERY extension
 * function, unconditionally -- measured and quoted by 22-01 (`ExtensionContextParamProofTest` test 5:
 * `p1 + p2` fails with `value + is not a member of kettle.extctx.Point`, byte-identical both legs). This test
 * class proves the RELAXED early-return (now `if (fn.isAbstract || contextParams.isNotEmpty())`) produces an
 * `operatorAlias` `Scala3DefDef` for a top-level extension operator, scoped EXACTLY to that case -- never
 * wider (Test 3 pins the context-parameter + operator combination stays refused).
 *
 * MEASUREMENT (22-02 Task 1, genuinely run before writing this fix -- not assumed): a throwaway probe test
 * run against the REAL 22-01 `extContextFixtureJar` (`MetadataModuleExtractor.extractFrom` +
 * `KotlinToScala3Mapper().map` + `RuntimeBackingSpec.allFor`, deleted before this commit, findings recorded
 * verbatim in `22-02-SUMMARY.md`) found:
 *   1. `doubled()` (the PLAIN, non-operator extension function) DOES get a real Kettle-authored facade
 *      `Forwarder` on `Point$package$` (`INVOKESTATIC kettle/extctx/PointKt.doubled(Point)Point`) -- NOT "no
 *      forwarder needed at all" as 22-RESEARCH.md's Pattern 2 claimed. Pattern 2's claim is corrected by this
 *      measurement (recorded in the SUMMARY), though it does not change this plan's own scope: the
 *      operator-alias gap Pattern 3 identified is real regardless.
 *   2. With ONLY this mapper relaxation applied (no emitter change), `facadeForwarders`'s existing
 *      `operatorAliases` builder (`RuntimeBackingSpec.kt`) reaches the new alias def and builds an
 *      `OperatorAlias(name="$plus", host=PointKt, real="plus", receiverSource=NONE,
 *      descriptor="(Lkettle/extctx/Point;)Lkettle/extctx/Point;")` -- a descriptor missing the receiver
 *      parameter entirely (1 arg, not 2), which will FAIL `OperatorAliasRuntimeBacking.verify` against the
 *      real `PointKt.plus(Point,Point)Point` method (2 args) -- exactly 22-RESEARCH.md Finding 3's predicted
 *      gap, now directly confirmed rather than assumed.
 *   3. The ALREADY-PROVEN-WORKING ordinary dot-syntax `Forwarder` for `plus` (22-01's own rung-3 evidence:
 *      `Point(1,1).plus(Point(2,2)).x == 3`) has descriptor
 *      `(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;` -- the receiver IS included, because
 *      `methodForwarders`' descriptor computation is `contextParams + receiverParam + params`, unlike
 *      `buildOperatorAlias`'s `params`-only computation.
 *
 * FIX DESIGN: (b) -- reuse `RuntimeBackingSpec.Forwarder`, not a new `DefaultReceiverSource` variant. The
 * extension operator's real host method is STATIC with the receiver as an ordinary leading parameter --
 * structurally IDENTICAL to the ordinary top-level-function `Forwarder` shape (`hostIsStatic=true ->
 * INVOKESTATIC`, full `contextParams + receiverParam + params` descriptor) that `plus`'s own dot-syntax
 * forwarder already uses and 22-01 already proved executes correctly end to end. Task 2 therefore needs ONLY
 * a composition change in `RuntimeBackingSpec.facadeForwarders` (route a `def.operatorAlias != null &&
 * def.receiverParam != null` entry into a `Forwarder`, not `buildOperatorAlias`'s `OperatorAlias`) -- zero new
 * `DefaultReceiverSource` variant, zero `OperatorAliasRuntimeBacking.kt`/`ModuleFacadeRuntimeBacking.kt`
 * changes, since the INVOKESTATIC-with-full-descriptor path already exists and is already real-class-file
 * verified by `ModuleFacadeRuntimeBacking.apply`'s existing `Forwarder` loop. This needs strictly less new
 * enum/data-class surface than design (a), per 22-RESEARCH.md Open Question 1's own explicit permission.
 */
class ExtensionOperatorAliasMapperTest {
    private fun mapModule(module: KModule) = module.map()

    @Test
    fun `a top-level extension operator function gets an operatorAlias Scala3DefDef with its receiver clause intact`() {
        val plus = KFunctionDecl(
            "plus",
            POINT_REF,
            valueParameters = listOf(KValueParam("other", POINT_REF)),
            extensionReceiver = KValueParam("self", POINT_REF),
            isOperator = true,
        )
        val file = KFileDecl(PKG, "Point.kt", topLevelFunctions = listOf(plus))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plus", "+"), methods.map { it.name })

        val alias = methods.single { it.name == "+" }
        assertEquals("plus", alias.operatorAlias)
        assertEquals("self", alias.receiverParam?.name, "the alias must carry the SAME receiver clause as the primary")
        assertEquals(listOf("other"), alias.params.map { it.name })
        assertTrue(alias.hasParamClause, "a binary/infix alias keeps its ordinary () parameter clause")

        val primary = methods.single { it.name == "plus" }
        assertEquals("self", primary.receiverParam?.name, "the plain, dot-syntax primary is unaffected")
    }

    @Test
    fun `the SAME module's plain doubled extension function is unchanged -- no operatorAlias is synthesized for a non-operator function`() {
        val plus = KFunctionDecl(
            "plus",
            POINT_REF,
            valueParameters = listOf(KValueParam("other", POINT_REF)),
            extensionReceiver = KValueParam("self", POINT_REF),
            isOperator = true,
        )
        val doubled = KFunctionDecl("doubled", POINT_REF, extensionReceiver = KValueParam("self", POINT_REF))
        val file = KFileDecl(PKG, "Point.kt", topLevelFunctions = listOf(doubled, plus))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("doubled", "plus", "+"), methods.map { it.name })
        val doubledMapped = methods.single { it.name == "doubled" }
        assertNull(doubledMapped.operatorAlias, "a non-operator extension function must never get an alias")
    }

    @Test
    fun `an extension function with BOTH a context parameter and the operator flag is still refused entirely -- the early-return relaxation is scoped exactly to receiver-present, no-context-params`() {
        val contextualOperator = KFunctionDecl(
            "plus",
            POINT_REF,
            valueParameters = listOf(KValueParam("other", POINT_REF)),
            extensionReceiver = KValueParam("self", POINT_REF),
            contextParameters = listOf(KValueParam("l", LOGGER_REF)),
            isOperator = true,
        )
        val file = KFileDecl(PKG, "Point.kt", topLevelFunctions = listOf(contextualOperator))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(
            listOf("plus"),
            methods.map {
                it.name
            },
            "no alias -- the early-return still fires whenever a context parameter is present",
        )
        assertNull(methods.single().operatorAlias)
    }

    @Test
    fun `an abstract extension-shaped operator (defense in depth, unreachable from a real Kotlin extension) still returns only the primary`() {
        // A real Kotlin extension function can never be `abstract` (06-RESEARCH.md's own established
        // invariant) -- this hand-built fixture exercises the OTHER early-return guard directly, exactly the
        // way ExtensionMappingTest's own collision test exercises an otherwise-unreachable KFunctionDecl
        // invariant.
        val abstractOperator = KFunctionDecl(
            "plus",
            POINT_REF,
            valueParameters = listOf(KValueParam("other", POINT_REF)),
            extensionReceiver = KValueParam("self", POINT_REF),
            isOperator = true,
            isAbstract = true,
        )
        val file = KFileDecl(PKG, "Point.kt", topLevelFunctions = listOf(abstractOperator))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plus"), methods.map { it.name })
    }
}
