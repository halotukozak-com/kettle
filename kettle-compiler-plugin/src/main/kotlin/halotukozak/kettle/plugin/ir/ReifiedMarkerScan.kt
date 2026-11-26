package halotukozak.kettle.plugin.ir

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionReference
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName

/**
 * Whether this function's compiled host will call `Intrinsics.reifiedOperationMarker`, decided from the IR
 * body because the compiled bytes do not exist yet at extraction time. `null` for a function with no
 * reified type parameter and for one whose body is not visible; those count as marker-bearing downstream.
 *
 * A marker is only emitted when a reified parameter is used reifiedly: as the operand of a type operator
 * (`is`, `as`), in a class reference, or passed to a callee that itself has reified type parameters
 * (`typeOf`, a delegating inline call). Any such use, including one inside a followed delegation callee, or any
 * call to a reified function the scan cannot follow, answers `true`; everything else answers `false`.
 */
internal val IrSimpleFunction.hostHoldsReifiedMarker: Boolean?
    get() = reifiedUseScan()?.found

/**
 * Whether every reified use in the body is one the bytecode rewrite handles: `is`, `!is`, `as` and `as?` with the type
 * parameter itself as the operand (`T?` included), or a class reference to it. A lambda
 * passed to a plain parameter of an inline function is part of the body, because kotlinc inlines it; a smart cast to
 * the type parameter and an unchecked cast to a type that only mentions it in a type argument leave no marker. A call
 * to another inline reified function of the same module is followed into its body, which kotlinc inlines: each of
 * the callee's reified parameters must receive either a type that does not mention the caller's reified parameters
 * or exactly one of them, and the callee body must itself be simple under the inlined-lambda rules and reach no
 * `typeOf`. Anything the scan cannot classify from IR (a reified callee whose body is not visible, is suspend or
 * reaches `typeOf`; a lambda that is not inlined or an object expression, which kotlinc may regenerate; a `when`
 * inside an inlined lambda comparing against three or more Int-like, String or enum constants, which compiles to a
 * switch the rewrite cannot replay) answers `false`.
 */
internal val IrSimpleFunction.reifiedMarkersAreSimple: Boolean
    get() = reifiedUseScan()?.let {
        it.found && !it.unclassifiable && (!isSuspend || it.suspendCallsOnlyInTail(this))
    } == true

/**
 * The reified type parameters a direct `typeOf` call in the body mentions, in first-appearance order. A `typeOf`
 * reached through another reified function (a delegating helper) is not seen here; the scan then answers
 * [reifiedMarkersAreSimple] `false`.
 */
internal val IrSimpleFunction.reifiedTypeOfParameterNames: List<NonEmptyString>
    get() = reifiedUseScan()?.typeOfParameters.orEmpty().map { NES(it.owner.name.asString()) }

private fun IrSimpleFunction.reifiedUseScan(): ReifiedUseScan? {
    val reified = typeParameters.filter { it.isReified }.map { it.symbol }.toSet()
    if (reified.isEmpty() || body == null) return null
    val scan = ReifiedUseScan(reified)
    transformChildrenVoid(scan)
    return scan
}

/**
 * [inlinedBody] scans a delegation callee's body as kotlinc inlines it into the caller; [visiting] holds the callees
 * already being followed, so a cycle stays unclassifiable instead of looping.
 */
private class ReifiedUseScan(
    private val reified: Set<IrTypeParameterSymbol>,
    inlinedBody: Boolean = false,
    private val visiting: Set<IrSimpleFunction> = emptySet(),
) : IrElementTransformerVoid() {
    var found = false
        private set

    /** Set by a reified use or a construct whose marker shape cannot be told from IR; see [reifiedMarkersAreSimple]. */
    var unclassifiable = false
        private set

    /** The reified parameters mentioned by the type argument of a direct `typeOf` call. */
    val typeOfParameters = linkedSetOf<IrTypeParameterSymbol>()

    private val inlinedLambdas = mutableSetOf<IrFunctionExpression>()
    private var inlinedLambdaDepth = if (inlinedBody) 1 else 0
    private var suspendCalls = 0

    /**
     * A suspend host is rewritable only without a state machine: the body is `return <suspend call>` and holds no
     * other suspend call, so nothing runs after the callee may have returned `COROUTINE_SUSPENDED`.
     */
    fun suspendCallsOnlyInTail(function: IrSimpleFunction): Boolean {
        if (suspendCalls == 0) return true
        val tail = ((function.body as? IrBlockBody)?.statements?.lastOrNull() as? IrReturn)?.value as? IrCall
        return suspendCalls == 1 && tail?.symbol?.owner?.isSuspend == true
    }

    override fun visitTypeOperator(expression: IrTypeOperatorCall): IrExpression {
        if (expression.typeOperand.classifierOrNull in reified && expression.operator != IrTypeOperator.IMPLICIT_CAST) {
            found = true
            unclassifiable = unclassifiable || expression.operator !in SIMPLE_OPERATORS
        }
        return super.visitTypeOperator(expression)
    }

    override fun visitClassReference(expression: IrClassReference): IrExpression {
        if (expression.classType.classifierOrNull in reified) found = true
        return super.visitClassReference(expression)
    }

    override fun visitCall(expression: IrCall): IrExpression {
        val callee = expression.symbol.owner
        when {
            callee.kotlinFqName == TYPE_OF -> expression.firstTypeArgument()?.let { argument ->
                val mentioned = argument.reifiedMentions()
                found = found || mentioned.isNotEmpty()
                typeOfParameters += mentioned
            }

            callee.hasReifiedTypeParameter -> followDelegation(expression, callee)
        }
        inlinedLambdas += expression.inlinedLambdaArguments()
        if (expression.symbol.owner.isSuspend) suspendCalls++
        return super.visitCall(expression)
    }

    override fun visitConstructorCall(expression: IrConstructorCall): IrExpression {
        markReifiedCallee(expression.symbol.owner.hasReifiedTypeParameter)
        return super.visitConstructorCall(expression)
    }

    override fun visitFunctionReference(expression: IrFunctionReference): IrExpression {
        markReifiedCallee(expression.symbol.owner.hasReifiedTypeParameter)
        return super.visitFunctionReference(expression)
    }

    override fun visitFunctionExpression(expression: IrFunctionExpression): IrExpression {
        if (expression !in inlinedLambdas) {
            unclassifiable = true
            return super.visitFunctionExpression(expression)
        }
        inlinedLambdaDepth++
        try {
            return super.visitFunctionExpression(expression)
        } finally {
            inlinedLambdaDepth--
        }
    }

    override fun visitWhen(expression: IrWhen): IrExpression {
        if (inlinedLambdaDepth > 0 &&
            expression.branches.sumOf { it.condition.switchConstants() } >= MIN_SWITCH_BRANCHES
        ) {
            unclassifiable = true
        }
        return super.visitWhen(expression)
    }

    override fun visitClass(declaration: IrClass): IrStatement {
        unclassifiable = true
        return super.visitClass(declaration)
    }

    /**
     * The constants a branch condition compares the subject against with `==`, counting through `||` for a
     * multi-constant branch. Only Int-like, String and enum constants make kotlinc emit a switch; `when { cond }`
     * and `is` branches stay an if-chain.
     */
    private fun IrExpression.switchConstants(): Int = when {
        this is IrCall && origin == IrStatementOrigin.EQEQ ->
            if (argumentsByParameter().any { (_, argument) -> argument.isSwitchConstant }) 1 else 0

        this is IrWhen && (origin == IrStatementOrigin.OROR || origin == IrStatementOrigin.WHEN_COMMA) ->
            branches.sumOf { it.condition.switchConstants() + it.result.switchConstants() }

        else -> 0
    }

    private val IrExpression?.isSwitchConstant: Boolean
        get() = this is IrGetEnumValue ||
            this?.constantValue().let { it is Int || it is Char || it is Short || it is Byte || it is String }

    private fun IrCall.inlinedLambdaArguments(): List<IrFunctionExpression> {
        if (!symbol.owner.isInline) return emptyList()
        return argumentsByParameter().mapNotNull { (parameter, argument) ->
            (argument as? IrFunctionExpression)?.takeUnless { parameter.isNoinline || parameter.isCrossinline }
        }
    }

    /**
     * Scans the body of [callee], a reified function [call] reaches, with its reified parameters bound to this
     * scan's; a callee that binds none of them, or that the scan cannot follow, counts as an unclassifiable use.
     */
    private fun followDelegation(call: IrCall, callee: IrSimpleFunction) {
        val bound = call.boundReifiedParameters(callee)
        if (bound.isNullOrEmpty() || !callee.isInline || callee.isSuspend || callee.body == null ||
            callee in visiting
        ) {
            markReifiedCallee(true)
            return
        }
        val nested = ReifiedUseScan(bound, inlinedBody = true, visiting = visiting + callee)
        callee.transformChildrenVoid(nested)
        found = found || nested.found
        unclassifiable = unclassifiable || nested.unclassifiable || nested.typeOfParameters.isNotEmpty()
        suspendCalls += nested.suspendCalls
    }

    /**
     * The callee's reified parameters that receive one of this scan's reified parameters, `null` when one receives
     * a type that only mentions them (`List<T>`, `T?`).
     */
    private fun IrCall.boundReifiedParameters(callee: IrSimpleFunction): Set<IrTypeParameterSymbol>? {
        val bound = mutableSetOf<IrTypeParameterSymbol>()
        for ((parameter, argument) in callee.typeParameters.zip(typeArgumentList())) {
            if (!parameter.isReified || argument?.mentionsReified != true) continue
            if (!argument.isBareReified) return null
            bound += parameter.symbol
        }
        return bound
    }

    private fun markReifiedCallee(reifiedCallee: Boolean) {
        found = found || reifiedCallee
        unclassifiable = unclassifiable || reifiedCallee
    }

    private companion object {
        const val MIN_SWITCH_BRANCHES = 3
        val TYPE_OF = FqName("kotlin.reflect.typeOf")
        val SIMPLE_OPERATORS = setOf(
            IrTypeOperator.INSTANCEOF,
            IrTypeOperator.NOT_INSTANCEOF,
            IrTypeOperator.CAST,
            IrTypeOperator.SAFE_CAST,
        )
    }

    private val IrFunction.hasReifiedTypeParameter: Boolean
        get() = typeParameters.any { it.isReified }

    private fun IrType.reifiedMentions(): List<IrTypeParameterSymbol> {
        val own = (classifierOrNull as? IrTypeParameterSymbol)?.takeIf { it in reified }
        val nested = (this as? IrSimpleType)?.arguments.orEmpty().flatMap { it.typeOrNull?.reifiedMentions().orEmpty() }
        return listOfNotNull(own) + nested
    }

    private val IrType.isBareReified: Boolean
        get() = classifierOrNull in reified && !isMarkedNullable() && (this as? IrSimpleType)?.arguments.isNullOrEmpty()

    private val IrType.mentionsReified: Boolean
        get() = classifierOrNull in reified || (this as? IrSimpleType)?.arguments.orEmpty().any {
            it.typeOrNull?.mentionsReified == true
        }
}
