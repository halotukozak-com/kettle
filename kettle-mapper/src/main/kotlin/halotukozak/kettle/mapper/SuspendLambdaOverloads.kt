package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3SuspendAdapter
import halotukozak.kettle.model.scala3.Scala3SuspendLambdaInline
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toNonEmptyOrNull

/*
 * kotlinc compiles a `suspend (A) -> R` parameter to `Function2[A, Continuation[R], Object]`, which a Scala lambda
 * `_ * 2` cannot satisfy. With the `suspendLambdaOverloads` feature on, such a method also gets an `inline` overload
 * that takes `A => Suspend[R]` and wraps the lambda with kettle-runtime's `suspend`/`suspend2`/`suspend3`.
 */

private val RUNTIME_PACKAGE: NonEmptyString = NES("halotukozak.kettle.runtime")
private val FUNCTION_PACKAGE: NonEmptyString = NES("kotlin.jvm.functions")
private val SUSPEND_ADAPTERS: Map<Int, NonEmptyString> =
    mapOf(2 to NES("suspend"), 3 to NES("suspend2"), 4 to NES("suspend3"))

/** The `Suspend[R]` alias of kettle-runtime, which is `Continuation[R] ?=> R | CoroutineSuspended`. */
internal fun suspendAlias(result: Scala3TypeRef): Scala3TypeRef = Scala3TypeRef.Alias(
    RUNTIME_PACKAGE,
    NES("Suspend"),
    aliasExpansion = Scala3TypeRef.TopLevel(NES("scala"), NES("Function1")),
    aliasModule = $$"suspend$package",
    typeArguments = [result],
)

/** The bound a wildcard type argument stands for: what a lambda has to accept or return. */
private fun Scala3TypeRef.unwrapped(): Scala3TypeRef = when (this) {
    is Scala3TypeRef.BoundedWildcard -> if (lowerBound == Scala3TypeRef.NOTHING) upperBound else lowerBound
    else -> this
}

private class SuspendLambdaShape(
    val parameters: List<Scala3TypeRef>,
    val result: Scala3TypeRef,
    val adapter: NonEmptyString
)

private fun Scala3TypeRef.suspendLambdaShape(): SuspendLambdaShape? {
    val arity = (this as? Scala3TypeRef.TopLevel)
        ?.takeIf { packageName == FUNCTION_PACKAGE && simpleName.startsWith("Function") }
        ?.simpleName
        ?.removePrefix("Function")
        ?.toString()
        ?.toIntOrNull()
    val adapter = SUSPEND_ADAPTERS[arity]
    val args = typeArguments
    val continuation = args.getOrNull((arity ?: 0) - 1)?.unwrapped() as? Scala3TypeRef.TopLevel
    val result = continuation
        ?.takeIf { it.packageName == NES("kotlin.coroutines") && it.simpleName == NES("Continuation") }
        ?.typeArguments
        ?.singleOrNull()
        ?.unwrapped()
    val shape = if (adapter == null || arity == null || args.size != arity + 1 || result == null) {
        null
    } else {
        SuspendLambdaShape(args.take(arity - 1).map { it.unwrapped() }, result, adapter)
    }
    return shape?.takeUnless { it.result.isUnit }
}

private val Scala3TypeRef.isUnit: Boolean
    get() = simpleName == NES("Unit") && (packageName == NES("scala") || packageName == NES("kotlin"))

/**
 * The `inline` overload of [flat] that takes `A => Suspend[R]` where [flat] takes a `suspend (A) -> R`, or null when
 * the feature is off or no parameter has that shape. Only a plain method qualifies, as for the curried twin, and a
 * lambda that returns `Unit` is skipped: Scala's `()` is not the `kotlin.Unit` a Kotlin lambda yields.
 */
internal fun Scala3DefDef.synthesizeSuspendLambdaInline(jvmOwnerIsStatic: Boolean): Scala3DefDef? {
    val shapes = params.map { it.type.suspendLambdaShape() }
    val adapters = shapes
        .mapIndexedNotNull { index, shape ->
            shape?.let { Scala3SuspendAdapter(index, it.adapter, it.parameters + it.result) }
        }.toNonEmptyOrNull()
    val qualifies = adapters != null && (receiverParam == null || jvmOwnerIsStatic) && isPlainForTwin
    return if (qualifies) {
        copy(
            params = params.zip(shapes) { param, shape -> shape?.let { param.copy(type = it.lambdaType()) } ?: param },
            synthesis = Scala3SuspendLambdaInline(params, adapters),
            targetName = NES(name.toString() + SUSPEND_TARGET_NAME_SUFFIX),
            directBridgeParamIndices = emptySet(),
        )
    } else {
        null
    }
}

private fun SuspendLambdaShape.lambdaType(): Scala3TypeRef = Scala3TypeRef.TopLevel(
    NES("scala"),
    NES("Function${parameters.size}"),
    parameters + suspendAlias(result),
)

private val Scala3DefDef.isPlainForTwin: Boolean
    get() = contextParams.isEmpty() && suspendClause == null &&
        reifiedClassParams.isEmpty() && reifiedTagParams.isEmpty() && !isAbstract && !valueClassMangledHost &&
        !valueClassMemberBridge && !hasDirectBridge && targetName == null && hasParamClause &&
        (synthesis == null || synthesis is Scala3DefaultForward) && params.none { it.isVararg }

private const val SUSPEND_TARGET_NAME_SUFFIX: String = "\$suspendLambda"
