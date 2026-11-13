package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.isNullable as irIsNullable

// 2.1.x-2.3.x: isNullable moved to org.jetbrains.kotlin.ir.util and the ir.types one is deprecated.
internal fun IrType.isNullable(): Boolean = irIsNullable()
