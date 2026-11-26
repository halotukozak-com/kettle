package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.isNullable as irIsNullable

// 2.1.x-2.3.x: isNullable moved to org.jetbrains.kotlin.ir.util and the ir.types one is deprecated.
internal fun IrType.isNullable(): Boolean = irIsNullable()

// 2.1.x-2.3.x: IrConst is no longer generic.
internal fun IrConstructorCall.firstConstantString(): String? = (getValueArgument(0) as? IrConst)?.value as? String

internal fun IrExpression.constantValue(): Any? = (this as? IrConst)?.value
