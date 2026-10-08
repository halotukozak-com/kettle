package dev.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isNullable
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME

// 1.9.x/2.0.x: pre-parameters-unification shape -- context parameters are the leading N entries of
// valueParameters, in source declaration order.
internal fun IrFunction.kettleRegularParameters(): List<IrValueParameter> =
    valueParameters.drop(contextReceiverParametersCount)

internal fun IrFunction.kettleContextParameters(): List<IrValueParameter> =
    valueParameters.take(contextReceiverParametersCount)

internal fun IrFunction.kettleExtensionReceiver(): IrValueParameter? = extensionReceiverParameter

internal fun IrFunction.kettleDispatchReceiver(): IrValueParameter? = dispatchReceiverParameter

internal fun IrType.kettleIsNullable(): Boolean = isNullable()

internal fun IrAnnotationContainer.kettleHasJvmStatic(): Boolean =
    hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME)
