package halotukozak.kettle.plugin.ir

import halotukozak.kettle.metadata.InlineCalleeFacts
import halotukozak.kettle.metadata.InlineCalleeReader
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toNonEmptyOrNull
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrCallableReference
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrContainerExpression
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFieldAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionReference
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrTry
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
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
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.isAnonymousObject
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.load.kotlin.JvmPackagePartSource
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
internal fun IrSimpleFunction.hostHoldsReifiedMarker(callees: InlineCalleeReader?): Boolean? =
    reifiedUseScan(callees)?.found

/**
 * Whether every reified use in the body is one the bytecode rewrite handles: `is`, `!is`, `as` and `as?` with the type
 * parameter itself as the operand (`T?` included), a class reference to it, `arrayOf`, `arrayOfNulls`, `enumValues`
 * or `enumValueOf` of it, or a `typeOf` outside a cloned class. A lambda
 * passed to a plain parameter of an inline function is part of the body, because kotlinc inlines it; a smart cast to
 * the type parameter, the null check of a platform-typed result and an unchecked cast to a type that only mentions it
 * in a type argument leave no marker. A call to another inline reified function is followed into its body, which
 * kotlinc inlines: of the same module from the IR, of another module from its compiled body on the compile
 * classpath ([InlineCalleeReader]). Each of
 * the callee's reified parameters must receive either a type that does not mention the caller's reified parameters
 * or exactly one of them, and the callee body must itself be simple under the inlined-lambda rules; a parameter that
 * receives a type only mentioning them (`List<T>`, `T?`) may reach nothing but `typeOf`. An object expression is
 * part of the body when the post-compile clone of its class can rebuild it: its
 * supertypes are interfaces, and its body holds only the simple operators above, no `typeOf` or reified callee, no
 * nested object, callable reference, local function, suspend function that suspends or default value, and
 * reaches only public or internal members outside itself; the host may call its members but not keep it in a
 * variable of the object's own class. A non-suspend lambda in the host body
 * that kotlinc compiles into a class of the host's own (handed to a non-inline function or a `noinline` parameter,
 * converted to a SAM type, or kept as a value) follows the object-expression rules, except that it may delegate to a reified callee as above.
 * A suspend host also needs every suspend call to be a plain tail call (`if`/`when` branches included) outside `try`,
 * unless every suspend call is a plain call without lambda arguments (a tail call among them): the post-compile
 * rewrite then gives it a state machine of its own.
 * Anything the scan cannot classify (a reified
 * callee whose body is not visible, not readable on the classpath or suspend; a non-inlined lambda nested in an inlined lambda or a followed callee,
 * which kotlinc may regenerate) answers `false`.
 */
internal fun IrSimpleFunction.reifiedMarkersAreSimple(callees: InlineCalleeReader?): Boolean =
    reifiedUseScan(callees)?.let {
        it.found && !it.unclassifiable &&
            (!isSuspend || !it.suspendCallOutsideTail || it.isStatefulSuspension)
    } == true

/**
 * The reified type parameters a `typeOf` call in the body mentions, directly or through a followed delegation callee,
 * in first-appearance order.
 */
internal fun IrSimpleFunction.reifiedTypeOfParameterNames(callees: InlineCalleeReader?): List<NonEmptyString> =
    reifiedUseScan(callees)?.typeOfParameters.orEmpty().map { NES(it.owner.name.asString()) }

private fun IrSimpleFunction.reifiedUseScan(callees: InlineCalleeReader?): ReifiedUseScan? {
    val reified = typeParameters.filter { it.isReified }.map { it.symbol }.toSet()
    if (reified.isEmpty() || body == null) return null
    val scan = ReifiedUseScan(reified, callees, host = this)
    transformChildrenVoid(scan)
    return scan
}

/**
 * [host] is the scanned function, `null` for a delegation callee; [inlinedBody] scans a delegation callee's body as
 * kotlinc inlines it into the caller; [typeOfOnly] holds the parameters of [reified] that received a type only
 * mentioning the caller's, whose only rewritable use is `typeOf`; [arrayClassOnly] holds those of them that received an
 * array of one of the caller's, which may also be used in a class reference; [visiting] holds the callees already being
 * followed, so a cycle stays unclassifiable instead of looping.
 */
private class ReifiedUseScan(
    private val reified: Set<IrTypeParameterSymbol>,
    private val callees: InlineCalleeReader?,
    private val host: IrSimpleFunction? = null,
    private val tailTarget: IrSimpleFunction? = host,
    inlinedBody: Boolean = false,
    private val typeOfOnly: Set<IrTypeParameterSymbol> = emptySet(),
    private val arrayClassOnly: Set<IrTypeParameterSymbol> = emptySet(),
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

    /** Lambdas kotlinc compiles into a class of another function's: a crossinline argument. */
    private val regeneratedLambdas = mutableSetOf<IrFunctionExpression>()

    /** The object expression or the host-level lambda whose class the post-compile rewrite clones. */
    private var clonedScope: IrDeclaration? = null

    /** How many object expressions the scan is inside; their classes cannot hold a `typeOf`. */
    private var clonedClassDepth = 0

    /** Whether the cloned scope is a suspend lambda outside every object expression, whose class holds a `typeOf`. */
    private val isInsideSuspendLambda: Boolean
        get() = clonedClassDepth == 0 && (clonedScope as? IrSimpleFunction)?.isSuspend == true
    private val followedBodyDepth = if (inlinedBody) 1 else 0
    private var inlinedLambdaDepth = followedBodyDepth
    private var tryDepth = 0

    /** Suspend calls whose value a `return` from [host] outside every `try` and inlined lambda hands back directly. */
    private val tailCalls = mutableSetOf<IrCall>()

    /** Tail calls of an inline suspend callee that [followDelegation] scans in place of a plain call. */
    private val followedTailCalls = mutableSetOf<IrCall>()

    /** Calls of an inline suspend callee whose result is used; only the suspend calls of its body count. */
    private val followedConsumedCalls = mutableSetOf<IrCall>()

    init {
        tailCalls += tailTarget?.implicitUnitTail().orEmpty()
    }

    /**
     * A suspend host is rewritable only without a state machine, so every suspend call must be a tail call that kotlinc
     * compiles to `call; areturn` with the host's own continuation: nothing may run after the callee returned
     * `COROUTINE_SUSPENDED`, and no handler may expect a failure delivered on resumption.
     */
    var suspendCallOutsideTail = false
        private set

    private var suspendCallCount = 0
    private var statefulCallRefused = false
    private var suspendCallInTry = false
    private val unitLambdaResultCalls = mutableSetOf<IrCall>()

    /**
     * Whether every suspend call is one whose result is used: the rewrite builds a state
     * machine for it, so it need not be a tail call.
     */
    val isStatefulSuspension: Boolean
        get() = suspendCallCount >= 1 && !statefulCallRefused

    private fun IrCall.isStatefulShape(): Boolean = argumentsByParameter.none { (_, argument) -> argument == null } &&
        argumentsByParameter.none { (_, argument) ->
            (argument is IrFunctionExpression && symbol.owner.isInline) || argument is IrCallableReference<*>
        } &&
        !type.isNothing() && type.classOrNull?.owner?.isValue != true && this !in unitLambdaResultCalls

    private fun IrCall.isStatefulCandidate(): Boolean = !symbol.owner.isInline && isStatefulShape()

    override fun visitReturn(expression: IrReturn): IrExpression {
        val inTailScope = tryDepth == 0 && inlinedLambdaDepth == followedBodyDepth
        if (expression.returnTargetSymbol == tailTarget?.symbol && inlinedLambdaDepth > followedBodyDepth) {
            suspendCallOutsideTail = true
            statefulCallRefused = true
        }
        if (expression.returnTargetSymbol == tailTarget?.symbol && inTailScope) {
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

    /**
     * The `Unit` calls that end an inlined lambda: kotlinc pops their result and builds a fresh `Unit`, a shape the
     * variant undoes only when it is the host's own return.
     */
    private fun IrSimpleFunction.unitResultCalls(): List<IrCall> {
        val last = (body as? IrBlockBody)?.statements?.lastOrNull()
        val value = if (last is IrReturn) last.value else last as? IrExpression
        return value?.returnedCalls().orEmpty().filter { it.type.isUnit() }
    }

    /** The last statement of a `Unit` block body is returned without a `return` in the IR. */
    private fun IrSimpleFunction.implicitUnitTail(): List<IrCall> {
        val last = (body as? IrBlockBody)?.statements?.lastOrNull() as? IrExpression
        return if (returnType.isUnit()) last?.returnedCalls().orEmpty() else []
    }

    /**
     * The calls whose result is the value of this expression, through `if`/`when` branches, plain blocks and an `as T`
     * to a reified parameter, which the variant applies to the resumed value too.
     */
    private fun IrExpression.returnedCalls(): List<IrCall> = when (this) {
        is IrCall -> [this]

        is IrWhen -> branches.flatMap { it.result.returnedCalls() }

        is IrTypeOperatorCall -> when {
            operator == IrTypeOperator.CAST && typeOperand.classifierOrNull in reified -> argument.returnedCalls()
            else -> []
        }

        is IrContainerExpression ->
            if (origin == null) (statements.lastOrNull() as? IrExpression)?.returnedCalls().orEmpty() else []

        else -> []
    }

    /**
     * kotlinc passes the host's continuation straight to the callee and returns its result unchanged only for a
     * non-inline callee that takes every argument: an inline one is inlined with a placeholder continuation and an
     * omitted argument routes the call through `$default`. A `Unit` result is popped and replaced by `Unit`, which the
     * variant undoes by returning the callee's result; a `Nothing` result is followed by a throw, and a value class
     * result is unboxed and boxed again.
     */
    private val IrCall.isPlainTailCall: Boolean
        get() = isTailCall && !symbol.owner.isInline

    private val IrCall.isTailCall: Boolean
        get() = this in tailCalls && argumentsByParameter.none { (_, argument) -> argument == null } &&
            !type.isNothing() && type.classOrNull?.owner?.isValue != true

    override fun visitTypeOperator(expression: IrTypeOperatorCall): IrExpression {
        val operand = expression.typeOperand.classifierOrNull
        if (operand in reified && expression.operator !in MARKER_FREE_OPERATORS) {
            found = true
            markUnclassifiable(expression.operator !in SIMPLE_OPERATORS || operand in typeOfOnly)
        }
        return super.visitTypeOperator(expression)
    }

    override fun visitClassReference(expression: IrClassReference): IrExpression {
        val classifier = expression.classType.classifierOrNull
        if (classifier in reified) found = true
        markUnclassifiable(classifier in typeOfOnly && classifier !in arrayClassOnly)
        return super.visitClassReference(expression)
    }

    override fun visitCall(expression: IrCall): IrExpression {
        val callee = expression.symbol.owner
        when {
            callee.kotlinFqName == TYPE_OF -> expression.firstTypeArgument?.let { addTypeOf(it.reifiedMentions()) }

            // The `!!` intrinsic declares a reified type parameter but compiles to a plain null check.
            callee.kotlinFqName == CHECK_NOT_NULL -> Unit

            callee.kotlinFqName in ELEMENT_TYPE_INTRINSICS -> useElementTypeIntrinsic(expression)

            callee.hasReifiedTypeParameter && clonedScope is IrClass -> markReifiedCallee(true)

            callee.hasReifiedTypeParameter -> followDelegation(expression, callee)
        }
        markUnreachable(callee)
        inlinedLambdas += expression.inlinedLambdaArguments()
        regeneratedLambdas += expression.crossinlineLambdaArguments()
        if (clonedScope == null && callee.isSuspend) noteSuspendCall(expression)
        return super.visitCall(expression)
    }

    private fun noteSuspendCall(expression: IrCall) {
        if (expression in followedConsumedCalls) return
        if (expression.followsInlineSuspendBody()) {
            followInlineSuspendBody(expression.symbol.owner)
            return
        }
        suspendCallCount++
        if (tryDepth > 0) suspendCallInTry = true
        if (!expression.isPlainTailCall && expression !in followedTailCalls &&
            !expression.returnsHeldValueAfterSuspension()
        ) {
            suspendCallOutsideTail = true
            if (!expression.isStatefulCandidate()) statefulCallRefused = true
        } else if (!expression.isPlainTailCall || !expression.isStatefulShape()) {
            statefulCallRefused = true
        }
    }

    /**
     * A tail call of an inline suspend function whose body suspends once, drops the result and returns a value it held
     * before (`init(state); return state`), through any number of such inline callees. kotlinc compiles that to a
     * call whose result is popped and a local returned, which the variant turns into a continuation that resumes the
     * caller with the held value.
     */
    private fun IrCall.returnsHeldValueAfterSuspension(): Boolean {
        val callee = symbol.owner
        return isTailCall && callee.isSuspend && callee.isInline && callee.returnsHeldValue(depth = 0)
    }

    /**
     * A call of a same-module inline suspend callee without reified parameters whose arguments are plain values: kotlinc
     * inlines its body into the host, so the suspend calls in that body are the host's own. The held-value shape
     * stays with [returnsHeldValueAfterSuspension].
     */
    private fun IrCall.followsInlineSuspendBody(): Boolean {
        val callee = symbol.owner
        return callee.isInline && callee.body != null && !callee.hasReifiedTypeParameter &&
            callee !in visiting && visiting.size < MAX_FOLLOWED_CALLS &&
            isStatefulShape() && !returnsHeldValueAfterSuspension()
    }

    /**
     * Scans [callee] in place of the call. It must make exactly one suspend call, a plain call or a function-value
     * invoke with plain arguments, outside `try` and not its tail call, and the call itself must sit outside `try`.
     */
    private fun followInlineSuspendBody(callee: IrSimpleFunction) {
        val nested = ReifiedUseScan(
            emptySet(),
            callees,
            tailTarget = callee,
            inlinedBody = true,
            visiting = visiting + callee,
        )
        callee.transformChildrenVoid(nested)
        markUnclassifiable(nested.unclassifiable)
        suspendCallOutsideTail = true
        suspendCallCount += nested.suspendCallCount
        suspendCallInTry = suspendCallInTry || tryDepth > 0
        statefulCallRefused = statefulCallRefused || tryDepth > 0 || nested.statefulCallRefused ||
            nested.suspendCallInTry || nested.suspendCallCount != 1 || !nested.suspendCallOutsideTail
    }

    private fun IrSimpleFunction.returnsHeldValue(depth: Int): Boolean {
        val statements = (body as? IrBlockBody)?.statements ?: return false
        val value = (statements.lastOrNull() as? IrReturn)?.value
        val before = statements.dropLast(1)
        return when {
            value is IrGetValue ->
                before.lastOrNull().isPlainSuspendingStatement() &&
                    before.dropLast(1).none { it.containsSuspendingCall() }

            value is IrCall && depth < MAX_FOLLOWED_CALLS -> {
                val next = value.symbol.owner
                next.isSuspend && next.isInline && next.returnsHeldValue(depth + 1) &&
                    before.none { it.containsSuspendingCall() }
            }

            else -> false
        }
    }

    private fun IrStatement?.isPlainSuspendingStatement(): Boolean =
        this is IrCall && symbol.owner.let { it.isSuspend && !it.isInline }

    private fun IrStatement.containsSuspendingCall(): Boolean {
        var calls = this is IrCall && symbol.owner.isSuspend
        transformChildrenVoid(object : IrElementTransformerVoid() {
            override fun visitCall(expression: IrCall): IrExpression {
                if (expression.symbol.owner.isSuspend) calls = true
                return super.visitCall(expression)
            }
        })
        return calls
    }

    /**
     * `arrayOf`, `arrayOfNulls`, `enumValues` and `enumValueOf` have no body to read: kotlinc replaces the call by
     * an array creation or an enum lookup of the type argument, behind a marker of its own, when that argument is
     * one of the reified parameters. Any other argument leaves no marker.
     */
    private fun useElementTypeIntrinsic(call: IrCall) {
        val argument = call.firstTypeArgument?.classifierOrNull ?: return
        if (argument !in reified) return
        found = true
        markUnclassifiable(argument in typeOfOnly)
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
        return super.visitFieldAccess(expression)
    }

    override fun visitFunctionExpression(expression: IrFunctionExpression): IrExpression {
        if (expression in inlinedLambdas) {
            unitLambdaResultCalls += expression.function.unitResultCalls()
            inlinedLambdaDepth++
            try {
                return super.visitFunctionExpression(expression)
            } finally {
                inlinedLambdaDepth--
            }
        }
        if (clonedScope != null && expression !in regeneratedLambdas) return visitNestedLambda(expression)
        if (inlinedLambdaDepth > followedBodyDepth && !expression.function.isSuspend) {
            unclassifiable = true
            return super.visitFunctionExpression(expression)
        }
        return inClonedScope(expression.function) { super.visitFunctionExpression(expression) }
    }

    /**
     * A lambda inside a cloned class compiles into a class of its own that the clone instantiates, and clones in
     * turn, so its body follows the rules of the class around it.
     */
    private fun visitNestedLambda(expression: IrFunctionExpression): IrExpression {
        inClonedScope(expression.function) { expression.transformChildrenVoid(this) }
        return expression
    }

    override fun visitClass(declaration: IrClass): IrStatement {
        markUnclassifiable(clonedScope != null || !declaration.isClonableObjectExpression)
        clonedClassDepth++
        try {
            return inClonedScope(declaration) { super.visitClass(declaration) }
        } finally {
            clonedClassDepth--
        }
    }

    private fun addTypeOf(mentioned: List<IrTypeParameterSymbol>) {
        found = found || mentioned.isNotEmpty()
        if (clonedScope == null || isInsideSuspendLambda) {
            typeOfParameters += mentioned
        } else {
            markUnclassifiable(mentioned.isNotEmpty())
        }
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

    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
        if (clonedScope != null) {
            val local = declaration.parent !is IrClass &&
                !declaration.origin.isLocalFunctionForLambda
            val ownSuspendLambda = declaration.isSuspend && declaration == clonedScope
            markUnclassifiable(
                local || (declaration.isSuspend && !ownSuspendLambda && declaration.suspends()) ||
                    declaration.regularParameters.any { it.defaultValue != null },
            )
        }
        return super.visitSimpleFunction(declaration)
    }

    /** Whether the body calls a suspend function, which makes kotlinc compile it into a state machine. */
    private fun IrSimpleFunction.suspends(): Boolean {
        var calls = false
        transformChildrenVoid(object : IrElementTransformerVoid() {
            override fun visitCall(expression: IrCall): IrExpression {
                if (expression.symbol.owner.isSuspend) calls = true
                return super.visitCall(expression)
            }
        })
        return calls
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

    private fun IrDeclarationWithVisibility.isInside(container: IrDeclaration): Boolean =
        generateSequence(parent) { (it as? IrDeclaration)?.parent }.any { it == container }

    private fun IrDeclarationWithVisibility.parentClasses(): Sequence<IrClass> =
        generateSequence(parent as? IrClass) { it.parent as? IrClass }

    private val IrDeclarationWithVisibility.isJvmPublic: Boolean
        get() = visibility == DescriptorVisibilities.PUBLIC || visibility == DescriptorVisibilities.INTERNAL

    private fun IrCall.inlinedLambdaArguments(): List<IrFunctionExpression> {
        if (!symbol.owner.isInline) return emptyList()
        return argumentsByParameter.mapNotNull { (parameter, argument) ->
            (argument as? IrFunctionExpression)?.takeUnless { parameter.isNoinline || parameter.isCrossinline }
        }
    }

    private fun IrCall.crossinlineLambdaArguments(): List<IrFunctionExpression> {
        if (!symbol.owner.isInline) return emptyList()
        return argumentsByParameter.mapNotNull { (parameter, argument) ->
            (argument as? IrFunctionExpression)?.takeIf { parameter.isCrossinline }
        }
    }

    /**
     * Scans the body of [callee], a reified function [call] reaches, with its reified parameters bound to this
     * scan's; a callee that binds none of them is called with concrete types, which kotlinc resolves when it inlines
     * the call, so it leaves no marker for this function; one the scan cannot follow counts as an unclassifiable use. A
     * `typeOf` in the callee counts as one here, naming the parameters of this scan its type argument mentions.
     */
    private fun followDelegation(call: IrCall, callee: IrSimpleFunction) {
        val bound = call.boundReifiedArguments(callee)
        if (bound.isEmpty()) return
        val consumed = callee.isSuspend && !call.isTailCall && clonedScope == null
        if (!call.canBeFollowed(callee, consumed)) {
            markReifiedCallee(true)
            return
        }
        if (callee.isSuspend && !consumed) followedTailCalls += call
        if (consumed) followedConsumedCalls += call
        val typeOfOnly = bound.filterValues { !it.isBareReified || it.classifierOrNull in typeOfOnly }.keys
        val arrayClassOnly = bound.filterValues { it.isArrayOfReified }.keys
        if (callee.body == null) {
            followCompiledBody(callee, bound, typeOfOnly, arrayClassOnly)
            return
        }
        val nested = ReifiedUseScan(
            bound.keys,
            callees,
            tailTarget = callee.takeIf { it.isSuspend },
            inlinedBody = true,
            typeOfOnly = typeOfOnly,
            arrayClassOnly = arrayClassOnly,
            visiting = visiting + callee,
        )
        callee.transformChildrenVoid(nested)
        found = found || nested.found
        markUnclassifiable(nested.unclassifiable)
        addTypeOf(nested.typeOfParameters.flatMap { bound.getValue(it).reifiedMentions() })
        if (clonedScope == null) absorbSuspensions(nested, consumed)
    }

    private fun IrCall.canBeFollowed(callee: IrSimpleFunction, consumed: Boolean): Boolean =
        callee.isInline && (!consumed || isStatefulShape()) && callee !in visiting

    /** What the followed callee's body adds to the suspend calls of this scan: its calls, its `try`, its non-tail calls. */
    private fun absorbSuspensions(nested: ReifiedUseScan, consumed: Boolean) {
        val consumedSuspension = consumed && nested.suspendCallCount > 0
        suspendCallOutsideTail = suspendCallOutsideTail || consumedSuspension || nested.suspendCallOutsideTail
        suspendCallCount += nested.suspendCallCount
        statefulCallRefused = statefulCallRefused || nested.suspendCallOutsideTail ||
            (consumedSuspension && nested.suspendCallCount != 1)
    }

    /**
     * Follows [callee], an inline function of another module whose body is not in the IR, through its compiled body
     * on the compile classpath: the markers it holds for the parameters in [bound] are the ones kotlinc puts in the
     * host when it inlines the call. A callee whose class file cannot be read counts as an unclassifiable use.
     */
    private fun followCompiledBody(
        callee: IrSimpleFunction,
        bound: Map<IrTypeParameterSymbol, IrType>,
        typeOfOnly: Set<IrTypeParameterSymbol>,
        arrayClassOnly: Set<IrTypeParameterSymbol>,
    ) {
        val facts = callee.compiledFacts(callees)
        if (facts == null || !facts.markersAreSimple) {
            markReifiedCallee(true)
            return
        }
        for ((parameter, argument) in bound) {
            val declared = facts.markerKinds[parameter.owner.name.asString()].orEmpty()
            val kinds = if (argument.erasesToClass) declared intersect setOf(TYPE_OF_MARKER_KIND) else declared
            if (kinds.isEmpty()) continue
            found = true
            if (TYPE_OF_MARKER_KIND in kinds) addTypeOf(argument.reifiedMentions())
            val allowed = if (parameter in arrayClassOnly) {
                setOf(TYPE_OF_MARKER_KIND, CLASS_LITERAL_MARKER_KIND)
            } else {
                setOf(TYPE_OF_MARKER_KIND)
            }
            markUnclassifiable(parameter in typeOfOnly && (kinds - allowed).isNotEmpty())
        }
    }

    /** The callee's reified parameters whose type argument mentions one of this scan's reified parameters. */
    private fun IrCall.boundReifiedArguments(callee: IrSimpleFunction): Map<IrTypeParameterSymbol, IrType> =
        callee.typeParameters
            .zip(typeArgumentList)
            .mapNotNull { (parameter, argument) ->
                argument?.takeIf { parameter.isReified && it.mentionsReified }?.let { parameter.symbol to it }
            }.toMap()

    private fun markReifiedCallee(reifiedCallee: Boolean) {
        found = found || reifiedCallee
        markUnclassifiable(reifiedCallee)
    }

    private fun markUnclassifiable(condition: Boolean) {
        unclassifiable = unclassifiable || condition
    }

    private companion object {
        val TYPE_OF = FqName("kotlin.reflect.typeOf")

        /** The `reifiedOperationMarker` kind of `typeOf<T>()`. */
        const val TYPE_OF_MARKER_KIND = 6

        /** The `reifiedOperationMarker` kind of a class literal, `T::class` or `Array<T>::class`. */
        const val CLASS_LITERAL_MARKER_KIND = 4
        val ELEMENT_TYPE_INTRINSICS = setOf(
            FqName("kotlin.arrayOf"),
            FqName("kotlin.arrayOfNulls"),
            FqName("kotlin.enumValues"),
            FqName("kotlin.enumValueOf"),
        )
        val ARRAY = FqName("kotlin.Array")
        val CHECK_NOT_NULL = FqName("kotlin.internal.ir.CHECK_NOT_NULL")

        /** How many inline suspend callees deep a tail call is followed for the value its body returns. */
        const val MAX_FOLLOWED_CALLS = 4

        /**
         * Operators on a value of a reified type that kotlinc compiles without a marker: a smart cast, and the null
         * check of a platform-typed Java result (`Class<T>.cast`, `Mockito.mock`) that becomes `T`.
         */
        val MARKER_FREE_OPERATORS = setOf(IrTypeOperator.IMPLICIT_CAST, IrTypeOperator.IMPLICIT_NOTNULL)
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

    /** The parameter itself or `T?`, which the markers name `T?` and the variant treats as `T`. */
    private val IrType.isBareReified: Boolean
        get() = classifierOrNull in reified && (this as? IrSimpleType)?.arguments.isNullOrEmpty()

    /** `Array<T>` of a bare reified `T` of this scan, nested to any depth: kotlinc names it `[T` in a class literal. */
    private val IrType.isArrayOfReified: Boolean
        get() {
            val simple = this as? IrSimpleType ?: return false
            if (classOrNull?.owner?.kotlinFqName != ARRAY || isMarkedNullable()) return false
            val element = simple.arguments.singleOrNull()?.typeOrNull ?: return false
            return element.isBareReified || element.isArrayOfReified
        }

    /**
     * A class type, `List<T>` or `Array<List<T>>`: kotlinc resolves every marker of it but `typeOf` to the erased class
     * and leaves none behind. An array of a bare reified parameter, at any depth, still leaves one.
     */
    private val IrType.erasesToClass: Boolean
        get() = classifierOrNull is IrClassSymbol && !isArrayOfReified

    private val IrType.mentionsReified: Boolean
        get() = classifierOrNull in reified || (this as? IrSimpleType)?.arguments.orEmpty().any {
            it.typeOrNull?.mentionsReified == true
        }
}

/**
 * The compiled body of this inline function of another module, read off the compile classpath: its class is the one
 * its container source names for a top-level function, or the class that declares it for a member.
 */
private fun IrSimpleFunction.compiledFacts(callees: InlineCalleeReader?): InlineCalleeFacts? {
    val owner = compiledOwner() ?: return null
    val parameterCount = regularParameters.size + contextParameters.size + (if (extensionReceiver != null) 1 else 0)
    val jvmName = (jvmNameAnnotation ?: name.asString()).toNonEmptyOrNull() ?: return null
    return callees?.factsOf(owner, jvmName, parameterCount)
}

private fun IrSimpleFunction.compiledOwner(): JvmInternalName? = when (val container = parent) {
    is IrClass ->
        container.classId
            ?.asString()
            ?.replace('.', '$')
            ?.let(::JvmInternalName)

    else -> (containerSource as? JvmPackagePartSource)?.className?.internalName?.let(::JvmInternalName)
}
