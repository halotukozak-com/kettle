package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isNullable as irIsNullable

// 1.9.x-2.0.x: isNullable lives in org.jetbrains.kotlin.ir.types.
internal fun IrType.isNullable(): Boolean = irIsNullable()

// 1.9.x-2.0.x: IrConst is generic.
internal fun IrConstructorCall.firstConstantString(): String? = (getValueArgument(0) as? IrConst<*>)?.value as? String

internal fun IrExpression.constantValue(): Any? = (this as? IrConst<*>)?.value
