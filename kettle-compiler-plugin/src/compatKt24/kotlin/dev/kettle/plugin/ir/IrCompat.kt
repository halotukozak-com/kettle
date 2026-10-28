package dev.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.name.JvmStandardClassIds

// 2.2+: the unified IrFunction.parameters list, discriminated by IrParameterKind.
internal fun IrFunction.kettleRegularParameters(): List<IrValueParameter> =
    parameters.filter { it.kind == IrParameterKind.Regular }

internal fun IrFunction.kettleContextParameters(): List<IrValueParameter> =
    parameters.filter { it.kind == IrParameterKind.Context }

internal fun IrFunction.kettleExtensionReceiver(): IrValueParameter? =
    parameters.singleOrNull { it.kind == IrParameterKind.ExtensionReceiver }

internal fun IrFunction.kettleDispatchReceiver(): IrValueParameter? =
    parameters.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }

internal fun IrType.kettleIsNullable(): Boolean = this.isNullable()

internal fun IrAnnotationContainer.kettleHasJvmStatic(): Boolean = hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic)
