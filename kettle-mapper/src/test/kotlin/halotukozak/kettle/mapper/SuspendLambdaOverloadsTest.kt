package halotukozak.kettle.mapper

import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3SuspendLambdaInline
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

class SuspendLambdaOverloadsTest {
    private fun methods(fn: KFunctionDecl, features: KettleFeatures): List<Scala3DefDef> =
        KModule([KFileDecl(PKG, NES("Lambdas.kt"), topLevelFunctions = [fn])])
            .mapped(features)
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods

    private fun applyTwice(result: KTypeRef) = KFunctionDecl(
        NES("applyTwice"),
        KTypeRef.INT,
        valueParameters = [
            KValueParam(NES("x"), KTypeRef.INT),
            KValueParam(NES("block"), KTypeRef.suspendFunction([KTypeRef.INT], result, isNullable = false)),
        ],
    )

    @Test
    fun `a suspend lambda parameter gets an inline twin taking a function returning Suspend`() {
        val twin = methods(applyTwice(KTypeRef.INT), KettleFeatures(suspendLambdaOverloads = true))
            .single { it.synthesis is Scala3SuspendLambdaInline }

        (twin.synthesis as Scala3SuspendLambdaInline)
            .adapters
            .single()
            .adapter
            .toString() shouldEqual "suspend"
        twin.params
            .last()
            .type.dottedName
            .toString() shouldEqual "scala.Function1"
        twin.params
            .first()
            .type.dottedName
            .toString() shouldEqual "scala.Int"
    }

    @Test
    fun `without the feature no twin is mapped`() {
        methods(applyTwice(KTypeRef.INT), KettleFeatures())
            .filter { it.synthesis is Scala3SuspendLambdaInline }
            .shouldBeEmpty()
    }

    @Test
    fun `a lambda returning Unit gets a twin`() {
        methods(applyTwice(KTypeRef.UNIT), KettleFeatures(suspendLambdaOverloads = true))
            .filter { it.synthesis is Scala3SuspendLambdaInline }
            .shouldHaveSize(1)
    }

    @Test
    fun `a suspend lambda without parameters gets a twin taking a Function0`() {
        val fn = KFunctionDecl(
            NES("once"),
            KTypeRef.INT,
            valueParameters = [
                KValueParam(
                    NES("block"),
                    KTypeRef.suspendFunction([], KTypeRef.UNIT, isNullable = false),
                ),
            ],
        )
        val twin = methods(fn, KettleFeatures(suspendLambdaOverloads = true))
            .single { it.synthesis is Scala3SuspendLambdaInline }

        (twin.synthesis as Scala3SuspendLambdaInline)
            .adapters
            .single()
            .adapter
            .toString() shouldEqual "suspend0"
        twin.params
            .single()
            .type.dottedName
            .toString() shouldEqual "scala.Function0"
    }

    @Test
    fun `the curried twin of a suspend lambda gets a curried twin taking a function returning Suspend`() {
        val twin = methods(
            applyTwice(KTypeRef.INT),
            KettleFeatures(curriedInline = true, suspendLambdaOverloads = true),
        ).single { (it.synthesis as? Scala3CurriedInline)?.suspendAdapter != null }

        (twin.synthesis as Scala3CurriedInline)
            .declaredTrailing.type.dottedName
            .toString() shouldEqual
            "scala.Function1"
    }
}
