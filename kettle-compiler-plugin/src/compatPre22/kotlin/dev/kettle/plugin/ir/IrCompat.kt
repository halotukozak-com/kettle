package dev.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isNullable as irIsNullable
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME

// 1.9.x/2.0.x: pre-parameters-unification shape -- context parameters are the leading N entries of
// valueParameters, in source declaration order.
internal fun IrFunction.regularParameters(): List<IrValueParameter> =
    valueParameters.drop(contextReceiverParametersCount)

internal fun IrFunction.contextParameters(): List<IrValueParameter> =
    valueParameters.take(contextReceiverParametersCount)

internal fun IrFunction.extensionReceiver(): IrValueParameter? = extensionReceiverParameter

internal fun IrFunction.dispatchReceiver(): IrValueParameter? = dispatchReceiverParameter

internal fun IrType.isNullable(): Boolean = irIsNullable()

internal fun IrAnnotationContainer.hasJvmStatic(): Boolean = hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME)
