package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isNullable as irIsNullable

// 1.9.x-2.0.x: isNullable lives in org.jetbrains.kotlin.ir.types.
internal fun IrType.isNullable(): Boolean = irIsNullable()
