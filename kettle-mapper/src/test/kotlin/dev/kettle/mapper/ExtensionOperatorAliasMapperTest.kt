package dev.kettle.mapper

import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val POINT_REF = KTypeRef(PKG, NES("Point"))
private val LOGGER_REF = KTypeRef(PKG, NES("Logger"))

/**
 * `mapFunction`'s own early-return (`KotlinToScala3Mapper.kt`, previously `if (fn.isAbstract ||
 * receiverParam != null || contextParams.isNotEmpty())`) blocked the operator-alias-building block for
 * EVERY extension function, unconditionally -- measured and quoted by `ExtensionContextParamProofTest`
 * test 5: `p1 + p2` fails with `value + is not a member of kettle.extctx.Point`, byte-identical both legs.
 * This test class proves the RELAXED early-return (now `if (fn.isAbstract || contextParams.isNotEmpty())`)
 * produces an `operatorAlias` `Scala3DefDef` for a top-level extension operator, scoped EXACTLY to that
 * case -- never wider (Test 3 pins the context-parameter + operator combination stays refused).
 *
 * MEASUREMENT (genuinely run before writing this fix -- not assumed): a throwaway probe test run against
 * the REAL `extContextFixtureJar` (`MetadataModuleExtractor.extractFrom` + `KotlinToScala3Mapper().map` +
 * `RuntimeBackingSpec.allFor`, deleted before this commit) found:
 *   1. `doubled()` (the PLAIN, non-operator extension function) DOES get a real Kettle-authored facade
 *      `Forwarder` on `Point$package$` (`INVOKESTATIC kettle/extctx/PointKt.doubled(Point)Point`) -- NOT "no
 *      forwarder needed at all" as previously assumed. That assumption is corrected by this measurement,
 *      though it does not change this fix's own scope: the operator-alias gap is real regardless.
 *   2. With ONLY this mapper relaxation applied (no emitter change), `facadeForwarders`'s existing
 *      `operatorAliases` builder (`RuntimeBackingSpec.kt`) reaches the new alias def and builds an
 *      `OperatorAlias(name="$plus", host=PointKt, real="plus", receiverSource=NONE,
 *      descriptor="(Lkettle/extctx/Point;)Lkettle/extctx/Point;")` -- a descriptor missing the receiver
 *      parameter entirely (1 arg, not 2), which will FAIL `OperatorAliasRuntimeBacking.verify` against the
 *      real `PointKt.plus(Point,Point)Point` method (2 args) -- exactly the predicted gap, now directly
 *      confirmed rather than assumed.
 *   3. The ALREADY-PROVEN-WORKING ordinary dot-syntax `Forwarder` for `plus` (already-proven rung-3
 *      evidence: `Point(1,1).plus(Point(2,2)).x == 3`) has descriptor
 *      `(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;` -- the receiver IS included, because
 *      `methodForwarders`' descriptor computation is `contextParams + receiverParam + params`, unlike
 *      `buildOperatorAlias`'s `params`-only computation.
 *
 * FIX DESIGN: reuse `RuntimeBackingSpec.Forwarder`, not a new `DefaultReceiverSource` variant. The
 * extension operator's real host method is STATIC with the receiver as an ordinary leading parameter --
 * structurally IDENTICAL to the ordinary top-level-function `Forwarder` shape (`hostIsStatic=true ->
 * INVOKESTATIC`, full `contextParams + receiverParam + params` descriptor) that `plus`'s own dot-syntax
 * forwarder already uses and already proved executes correctly end to end. This fix therefore needs ONLY
 * a composition change in `RuntimeBackingSpec.facadeForwarders` (route a `def.synthesis is Scala3OperatorAlias &&
 * def.receiverParam != null` entry into a `Forwarder`, not `buildOperatorAlias`'s `OperatorAlias`) -- zero new
 * `DefaultReceiverSource` variant, zero `OperatorAliasRuntimeBacking.kt`/`ModuleFacadeRuntimeBacking.kt`
 * changes, since the INVOKESTATIC-with-full-descriptor path already exists and is already real-class-file
 * verified by `ModuleFacadeRuntimeBacking.apply`'s existing `Forwarder` loop. This needs strictly less new
 * enum/data-class surface than an alternative design routing through a new `OperatorAlias` variant.
 */
class ExtensionOperatorAliasMapperTest {
    @Test
    fun `a top-level extension operator function gets an operatorAlias Scala3DefDef with its receiver clause intact`() {
        val plus = KFunctionDecl(
            NES("plus"),
            POINT_REF,
            valueParameters = [KValueParam(NES("other"), POINT_REF)],
            extensionReceiver = KValueParam(NES("self"), POINT_REF),
            isOperator = true,
        )
        val file = KFileDecl(PKG, NES("Point.kt"), topLevelFunctions = [plus])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plus", "+"), methods.map { it.name.toString() })

        val alias = methods.single { it.name == NES("+") }
        assertEquals(NES("plus"), (alias.synthesis as Scala3OperatorAlias).realMethodName)
        assertEquals(
            "self",
            alias.receiverParam?.name?.toString(),
            "the alias must carry the SAME receiver clause as the primary",
        )
        assertEquals(listOf("other"), alias.params.map { it.name.toString() })
        assertTrue(alias.hasParamClause, "a binary/infix alias keeps its ordinary () parameter clause")

        val primary = methods.single { it.name == NES("plus") }
        assertEquals("self", primary.receiverParam?.name?.toString(), "the plain, dot-syntax primary is unaffected")
    }

    @Test
    fun `the SAME module's plain doubled extension function is unchanged -- no operatorAlias is synthesized for a non-operator function`() {
        val plus = KFunctionDecl(
            NES("plus"),
            POINT_REF,
            valueParameters = listOf(KValueParam(NES("other"), POINT_REF)),
            extensionReceiver = KValueParam(NES("self"), POINT_REF),
            isOperator = true,
        )
        val doubled =
            KFunctionDecl(
                NES("doubled"),
                POINT_REF,
                extensionReceiver = KValueParam(NES("self"), POINT_REF),
            )
        val file = KFileDecl(PKG, NES("Point.kt"), topLevelFunctions = listOf(doubled, plus))
        val result = KModule(listOf(file)).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("doubled", "plus", "+"), methods.map { it.name.toString() })
        val doubledMapped = methods.single { it.name == NES("doubled") }
        assertTrue(
            doubledMapped.synthesis !is Scala3OperatorAlias,
            "a non-operator extension function must never get an alias",
        )
    }

    @Test
    fun `an extension function with BOTH a context parameter and the operator flag is still refused entirely -- the early-return relaxation is scoped exactly to receiver-present, no-context-params`() {
        val contextualOperator = KFunctionDecl(
            NES("plus"),
            POINT_REF,
            valueParameters = listOf(KValueParam(NES("other"), POINT_REF)),
            extensionReceiver = KValueParam(NES("self"), POINT_REF),
            contextParameters = listOf(KValueParam(NES("l"), LOGGER_REF)),
            isOperator = true,
        )
        val file = KFileDecl(PKG, NES("Point.kt"), topLevelFunctions = listOf(contextualOperator))
        val result = KModule(listOf(file)).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(
            listOf("plus"),
            methods.map {
                it.name.toString()
            },
            "no alias -- the early-return still fires whenever a context parameter is present",
        )
        assertTrue(methods.single().synthesis !is Scala3OperatorAlias)
    }

    @Test
    fun `an abstract extension-shaped operator (defense in depth, unreachable from a real Kotlin extension) still returns only the primary`() {
        // A real Kotlin extension function can never be `abstract` -- this hand-built fixture exercises
        // the OTHER early-return guard directly, exactly the
        // way ExtensionMappingTest's own collision test exercises an otherwise-unreachable KFunctionDecl
        // invariant.
        val abstractOperator = KFunctionDecl(
            NES("plus"),
            POINT_REF,
            valueParameters = [KValueParam(NES("other"), POINT_REF)],
            extensionReceiver = KValueParam(NES("self"), POINT_REF),
            isOperator = true,
            isAbstract = true,
        )
        val file = KFileDecl(PKG, NES("Point.kt"), topLevelFunctions = [abstractOperator])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plus"), methods.map { it.name.toString() })
    }
}
