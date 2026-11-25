package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.ir.util.isNullable as irIsNullable

// 2.2+: the unified IrFunction.parameters list, discriminated by IrParameterKind.
internal fun IrFunction.regularParameters(): List<IrValueParameter> = parameters.filter {
    it.kind == IrParameterKind.Regular
}

internal fun IrFunction.contextParameters(): List<IrValueParameter> = parameters.filter {
    it.kind == IrParameterKind.Context
}

internal fun IrFunction.extensionReceiver(): IrValueParameter? = parameters.singleOrNull {
    it.kind == IrParameterKind.ExtensionReceiver
}

internal fun IrFunction.dispatchReceiver(): IrValueParameter? = parameters.singleOrNull {
    it.kind == IrParameterKind.DispatchReceiver
}

internal fun IrCall.argumentsByParameter(): List<Pair<IrValueParameter, IrExpression?>> =
    symbol.owner.parameters.zip(arguments)

internal fun IrCall.firstTypeArgument(): IrType? = typeArguments.firstOrNull()

internal fun IrCall.typeArgumentList(): List<IrType?> = typeArguments

internal fun IrType.isNullable(): Boolean = this.irIsNullable()

internal fun IrAnnotationContainer.hasJvmStatic(): Boolean = hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic)

internal fun IrConstructorCall.firstConstantString(): String? = (arguments.firstOrNull() as? IrConst)?.value as? String

internal fun IrExpression.constantValue(): Any? = (this as? IrConst)?.value
