package halotukozak.kettle.plugin.ir

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrCallableReference
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrContainerExpression
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFieldAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionReference
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.IrTry
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.isAny
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isNothing
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.isAnonymousObject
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
 * `typeOf`. An object expression is part of the body when the post-compile clone of its class can rebuild it: its
 * supertypes are interfaces, and its body holds only the simple operators above, no `typeOf` or reified callee, no
 * nested object, non-inlined lambda, callable reference, local function, suspend function or default value, and
 * reaches only public or internal members outside itself; the host holds it only as a supertype, never calling a
 * member of the object's own class or keeping it in a variable of that class. A non-suspend lambda in the host body
 * that kotlinc compiles into a class of the host's own (handed to a non-inline function or a `noinline` parameter,
 * or kept as a value) follows the object-expression rules, except that it may delegate to a reified callee as above.
 * A suspend host also needs every suspend call to be a plain tail call (`if`/`when` branches included) outside `try`.
 * Anything the scan cannot classify from IR (a reified
 * callee whose body is not visible, is suspend or reaches `typeOf`; a lambda passed to a `crossinline` parameter or
 * converted to a SAM type, a non-inlined lambda nested in an inlined lambda, a followed callee or a cloned class,
 * which kotlinc may regenerate; a `when` inside an inlined lambda or an object expression comparing
 * against three or more Int-like, String or enum constants, which compiles to a switch the rewrite cannot replay)
 * answers `false`.
 */
internal val IrSimpleFunction.reifiedMarkersAreSimple: Boolean
    get() = reifiedUseScan()?.let {
        it.found && !it.unclassifiable && (!isSuspend || !it.suspendCallOutsideTail)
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
    val scan = ReifiedUseScan(reified, host = this)
    transformChildrenVoid(scan)
    return scan
}

/**
 * [host] is the scanned function, `null` for a delegation callee; [inlinedBody] scans a delegation callee's body as
 * kotlinc inlines it into the caller; [visiting] holds the callees already being followed, so a cycle stays
 * unclassifiable instead of looping.
 */
private class ReifiedUseScan(
    private val reified: Set<IrTypeParameterSymbol>,
    private val host: IrSimpleFunction? = null,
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

    /** Lambdas kotlinc compiles into a class of another function's (a crossinline argument) or a SAM wrapper. */
    private val regeneratedLambdas = mutableSetOf<IrFunctionExpression>()

    /** The object expression or the host-level lambda whose class the post-compile rewrite clones. */
    private var clonedScope: IrDeclaration? = null
    private var inlinedLambdaDepth = if (inlinedBody) 1 else 0
    private var tryDepth = 0

    /** Suspend calls whose value a `return` from [host] outside every `try` and inlined lambda hands back directly. */
    private val tailCalls = mutableSetOf<IrCall>()

    /**
     * A suspend host is rewritable only without a state machine, so every suspend call must be a tail call that kotlinc
     * compiles to `call; areturn` with the host's own continuation: nothing may run after the callee returned
     * `COROUTINE_SUSPENDED`, and no handler may expect a failure delivered on resumption.
     */
    var suspendCallOutsideTail = false
        private set

    override fun visitReturn(expression: IrReturn): IrExpression {
        if (expression.returnTargetSymbol == host?.symbol && tryDepth == 0 && inlinedLambdaDepth == 0) {
            tailCalls += expression.value.returnedCalls()
        }
        return super.visitReturn(expression)
    }

    override fun visitTry(aTry: IrTry): IrExpression {
        tryDepth++
        try {
            return super.visitTry(aTry)
        } finally {
            tryDepth--
        }
    }

    /** The calls whose result is the value of this expression, through `if`/`when` branches and plain blocks. */
    private fun IrExpression.returnedCalls(): List<IrCall> = when (this) {
        is IrCall -> [this]

        is IrWhen -> branches.flatMap { it.result.returnedCalls() }

        is IrContainerExpression ->
            if (origin == null) (statements.lastOrNull() as? IrExpression)?.returnedCalls().orEmpty() else []

        else -> []
    }

    /**
     * kotlinc passes the host's continuation straight to the callee and returns its result unchanged only for a
     * non-inline callee that takes every argument: an inline one is inlined with a placeholder continuation and an
     * omitted argument routes the call through `$default`. A `Unit` result is popped and replaced by `Unit`, a
     * `Nothing` result is followed by a throw, and a value class result is unboxed and boxed again.
     */
    private val IrCall.isPlainTailCall: Boolean
        get() = this in tailCalls && !symbol.owner.isInline &&
            argumentsByParameter().none { (_, argument) -> argument == null } && !type.isUnit() &&
            !type.isNothing() && type.classOrNull?.owner?.isValue != true

    override fun visitTypeOperator(expression: IrTypeOperatorCall): IrExpression {
        if (expression.typeOperand.classifierOrNull in reified && expression.operator != IrTypeOperator.IMPLICIT_CAST) {
            found = true
            unclassifiable = unclassifiable || expression.operator !in SIMPLE_OPERATORS
        }
        if (expression.operator == IrTypeOperator.SAM_CONVERSION) {
            (expression.argument as? IrFunctionExpression)?.let { regeneratedLambdas += it }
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
                if (clonedScope == null) {
                    typeOfParameters += mentioned
                } else {
                    markUnclassifiable(mentioned.isNotEmpty())
                }
            }

            callee.hasReifiedTypeParameter && clonedScope is IrClass -> markReifiedCallee(true)

            callee.hasReifiedTypeParameter -> followDelegation(expression, callee)
        }
        markUnreachable(callee)
        markObjectMemberUse(callee)
        inlinedLambdas += expression.inlinedLambdaArguments()
        regeneratedLambdas += expression.crossinlineLambdaArguments()
        if (callee.isSuspend && !expression.isPlainTailCall) suspendCallOutsideTail = true
        return super.visitCall(expression)
    }

    override fun visitConstructorCall(expression: IrConstructorCall): IrExpression {
        markReifiedCallee(expression.symbol.owner.hasReifiedTypeParameter)
        markUnreachable(expression.symbol.owner)
        return super.visitConstructorCall(expression)
    }

    override fun visitFunctionReference(expression: IrFunctionReference): IrExpression {
        markReifiedCallee(expression.symbol.owner.hasReifiedTypeParameter)
        return super.visitFunctionReference(expression)
    }

    override fun visitCallableReference(expression: IrCallableReference<*>): IrExpression {
        markUnclassifiable(clonedScope != null)
        return super.visitCallableReference(expression)
    }

    override fun visitFieldAccess(expression: IrFieldAccessExpression): IrExpression {
        markUnreachable(expression.symbol.owner)
        markObjectMemberUse(expression.symbol.owner)
        return super.visitFieldAccess(expression)
    }

    override fun visitFunctionExpression(expression: IrFunctionExpression): IrExpression {
        if (expression in inlinedLambdas) {
            inlinedLambdaDepth++
            try {
                return super.visitFunctionExpression(expression)
            } finally {
                inlinedLambdaDepth--
            }
        }
        if (clonedScope != null || inlinedLambdaDepth > 0 || expression in regeneratedLambdas) {
            unclassifiable = true
            return super.visitFunctionExpression(expression)
        }
        return inClonedScope(expression.function) { super.visitFunctionExpression(expression) }
    }

    override fun visitWhen(expression: IrWhen): IrExpression {
        val mayBeSwitch = inlinedLambdaDepth > 0 || clonedScope != null
        markUnclassifiable(
            mayBeSwitch && expression.branches.sumOf { it.condition.switchConstants() } >= MIN_SWITCH_BRANCHES,
        )
        return super.visitWhen(expression)
    }

    override fun visitClass(declaration: IrClass): IrStatement {
        markUnclassifiable(clonedScope != null || !declaration.isClonableObjectExpression)
        return inClonedScope(declaration) { super.visitClass(declaration) }
    }

    private inline fun <R> inClonedScope(scope: IrDeclaration, body: () -> R): R {
        val outer = clonedScope
        clonedScope = scope
        try {
            return body()
        } finally {
            clonedScope = outer
        }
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

    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
        if (clonedScope != null) {
            val local = declaration.parent !is IrClass &&
                declaration.origin != IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA
            markUnclassifiable(
                local || declaration.isSuspend || declaration.regularParameters().any { it.defaultValue != null },
            )
        }
        return super.visitSimpleFunction(declaration)
    }

    override fun visitVariable(declaration: IrVariable): IrStatement {
        val objectClass = declaration.type.classOrNull?.owner
        markUnclassifiable(objectClass?.isAnonymousObject == true)
        return super.visitVariable(declaration)
    }

    private val IrClass.isClonableObjectExpression: Boolean
        get() = isAnonymousObject && superTypes.all { it.isAny() || it.isInterfaceType() }

    /**
     * Inside an object expression or a host-level lambda, the clone copies the class body into another class, which
     * reaches a member declared outside it only when the JVM sees it public: Kotlin public or internal, in such classes.
     */
    private fun markUnreachable(target: IrDeclarationWithVisibility) {
        val container = clonedScope ?: return
        if (target.isInside(container)) return
        markUnclassifiable(!target.isJvmPublic || target.parentClasses().any { !it.isJvmPublic })
    }

    /**
     * The host's rewrite redirects only the instantiation of an object expression to its clone, so the host may
     * hold the object only as one of its supertypes: no member call or field access on the object's own class.
     */
    private fun markObjectMemberUse(target: IrDeclaration) {
        if (clonedScope == null) markUnclassifiable((target.parent as? IrClass)?.isAnonymousObject == true)
    }

    private fun IrDeclarationWithVisibility.isInside(container: IrDeclaration): Boolean =
        generateSequence(parent) { (it as? IrDeclaration)?.parent }.any { it == container }

    private fun IrDeclarationWithVisibility.parentClasses(): Sequence<IrClass> =
        generateSequence(parent as? IrClass) { it.parent as? IrClass }

    private val IrDeclarationWithVisibility.isJvmPublic: Boolean
        get() = visibility == DescriptorVisibilities.PUBLIC || visibility == DescriptorVisibilities.INTERNAL

    private fun IrCall.inlinedLambdaArguments(): List<IrFunctionExpression> {
        if (!symbol.owner.isInline) return emptyList()
        return argumentsByParameter().mapNotNull { (parameter, argument) ->
            (argument as? IrFunctionExpression)?.takeUnless { parameter.isNoinline || parameter.isCrossinline }
        }
    }

    private fun IrCall.crossinlineLambdaArguments(): List<IrFunctionExpression> {
        if (!symbol.owner.isInline) return emptyList()
        return argumentsByParameter().mapNotNull { (parameter, argument) ->
            (argument as? IrFunctionExpression)?.takeIf { parameter.isCrossinline }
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
        suspendCallOutsideTail = suspendCallOutsideTail || nested.suspendCallOutsideTail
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
        markUnclassifiable(reifiedCallee)
    }

    private fun markUnclassifiable(condition: Boolean) {
        unclassifiable = unclassifiable || condition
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
