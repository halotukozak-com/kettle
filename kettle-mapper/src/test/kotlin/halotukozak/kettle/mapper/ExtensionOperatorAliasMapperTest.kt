package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus", "+")

        val alias = methods.single { it.name == NES("+") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("plus")
        alias.receiverParam?.name?.toString() shouldEqual "self"
        alias.params.map { it.name.toString() } shouldEqual listOf("other")
        alias.hasParamClause.shouldBeTrue()

        val primary = methods.single { it.name == NES("plus") }
        primary.receiverParam?.name?.toString() shouldEqual "self"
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
        val doubled = KFunctionDecl(
            NES("doubled"),
            POINT_REF,
            extensionReceiver = KValueParam(NES("self"), POINT_REF),
        )
        val file = KFileDecl(PKG, NES("Point.kt"), topLevelFunctions = listOf(doubled, plus))
        val result = KModule(listOf(file)).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("doubled", "plus", "+")
        val doubledMapped = methods.single { it.name == NES("doubled") }
        (doubledMapped.synthesis is Scala3OperatorAlias).shouldBeFalse()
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

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        withClue("no alias -- the early-return still fires whenever a context parameter is present") {
            methods.map { it.name.toString() } shouldEqual listOf("plus")
        }
        (methods.single().synthesis is Scala3OperatorAlias).shouldBeFalse()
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

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus")
    }

    @Test
    fun `an operator extension over a bridged generic value class gets a symbolic alias that follows its primary`() {
        val box = KTypeRef(
            PKG,
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.STRING],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val plus = KFunctionDecl(
            NES("plus"),
            box,
            valueParameters = [KValueParam(NES("other"), box)],
            extensionReceiver = KValueParam(NES("self"), box),
            isOperator = true,
        )
        val result = KModule([KFileDecl(PKG, NES("Box.kt"), topLevelFunctions = [plus])]).mapped()

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus", "+")
        val primary = methods.single { it.name == NES("plus") }
        val alias = methods.single { it.name == NES("+") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("plus")
        alias.valueClassMangledHost.shouldBeTrue()
        alias.directBridgeReceiver.shouldBeTrue()
        alias.directBridgeParamIndices shouldEqual primary.directBridgeParamIndices
        alias.directBridgeReturn.shouldBeTrue()
        alias.directBridgeUnderlying shouldEqual primary.directBridgeUnderlying
    }

    @Test
    fun `an operator member of a plain class taking a bridged generic value class gets a symbolic alias that follows its primary`() {
        val box = KTypeRef(
            PKG,
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.STRING],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val ledger = KClassDecl(
            packageName = PKG,
            simpleName = NES("Ledger"),
            shape = KPlainClass(),
            functions = [
                KFunctionDecl(
                    NES("plus"),
                    KTypeRef(PKG, NES("Ledger")),
                    valueParameters = [KValueParam(NES("t"), box)],
                    isOperator = true,
                ),
            ],
        )
        val result = KModule([KFileDecl(PKG, NES("Ledger.kt"), classes = [ledger])]).mapped()

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus", "+")
        val alias = methods.single { it.name == NES("+") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("plus")
        alias.valueClassMangledHost.shouldBeTrue()
        alias.directBridgeParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `an operator member of a generic value class taking its own class gets a symbolic alias marked as a member bridge`() {
        val box = KTypeRef(
            PKG,
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.STRING],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val boxClass = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = [KTypeParam(NES("T"))],
            primaryConstructorParams = [KValueParam(NES("v"), KTypeRef.typeParameter(NES("T")))],
            functions = [
                KFunctionDecl(
                    NES("plus"),
                    box,
                    valueParameters = [KValueParam(NES("other"), box)],
                    isOperator = true,
                    hasDispatchableTwin = false,
                ),
            ],
        )
        val result = KModule([KFileDecl(PKG, NES("Box.kt"), classes = [boxClass])]).mapped()

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus", "+")
        val alias = methods.single { it.name == NES("+") }
        (alias.synthesis as Scala3OperatorAlias).realMethodName shouldEqual NES("plus")
        alias.valueClassMemberBridge.shouldBeTrue()
        alias.directBridgeParamIndices shouldEqual setOf(0)
        alias.directBridgeReturn.shouldBeTrue()
    }
}
