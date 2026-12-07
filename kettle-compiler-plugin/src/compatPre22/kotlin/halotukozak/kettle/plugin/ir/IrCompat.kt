package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME

// 1.9.x-2.3.x: pre-parameters-unification shape -- context parameters are the leading N entries of
// valueParameters, in source declaration order.
internal fun IrFunction.regularParameters(): List<IrValueParameter> =
    valueParameters.drop(contextReceiverParametersCount)

internal fun IrFunction.contextParameters(): List<IrValueParameter> =
    valueParameters.take(contextReceiverParametersCount)

internal fun IrFunction.extensionReceiver(): IrValueParameter? = extensionReceiverParameter

internal fun IrFunction.dispatchReceiver(): IrValueParameter? = dispatchReceiverParameter

internal fun IrCall.argumentsByParameter(): List<Pair<IrValueParameter, IrExpression?>> =
    symbol.owner.valueParameters.mapIndexed { index, parameter -> parameter to getValueArgument(index) }

internal fun IrCall.firstTypeArgument(): IrType? = if (typeArgumentsCount > 0) getTypeArgument(0) else null

internal fun IrCall.typeArgumentList(): List<IrType?> = List(typeArgumentsCount, ::getTypeArgument)

internal fun IrAnnotationContainer.hasJvmStatic(): Boolean = hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME)

internal fun org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin.isDelegatedMember(): Boolean =
    this == org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin.DELEGATED_MEMBER

internal fun org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin.isLocalFunctionForLambda(): Boolean =
    this == org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA

/** The name given by `@kotlin.jvm.JvmName` on this function, or null when it carries none. */
internal fun org.jetbrains.kotlin.ir.declarations.IrSimpleFunction.jvmNameAnnotation(): String? = annotations
    .firstOrNull { it.type.classFqName?.asString() == "kotlin.jvm.JvmName" }
    ?.firstConstantString()
