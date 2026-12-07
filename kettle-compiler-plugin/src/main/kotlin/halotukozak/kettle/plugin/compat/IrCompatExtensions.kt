package halotukozak.kettle.plugin.ir

import halotukozak.kettle.plugin.compat.KettleCompats
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType

// The IR extractor reads the compiler's IR through these names; each forwards to the KettleCompat implementation for the
// running compiler.

internal fun IrDeclarationOrigin.isDelegatedMember(): Boolean = KettleCompats.current.isDelegatedMember(this)

internal fun IrDeclarationOrigin.isLocalFunctionForLambda(): Boolean =
    KettleCompats.current.isLocalFunctionForLambda(this)

internal fun IrFunction.regularParameters(): List<IrValueParameter> = KettleCompats.current.regularParameters(this)

internal fun IrFunction.contextParameters(): List<IrValueParameter> = KettleCompats.current.contextParameters(this)

internal fun IrFunction.extensionReceiver(): IrValueParameter? = KettleCompats.current.extensionReceiver(this)

internal fun IrFunction.dispatchReceiver(): IrValueParameter? = KettleCompats.current.dispatchReceiver(this)

internal fun IrCall.argumentsByParameter(): List<Pair<IrValueParameter, IrExpression?>> =
    KettleCompats.current.argumentsByParameter(this)

internal fun IrCall.firstTypeArgument(): IrType? = KettleCompats.current.firstTypeArgument(this)

internal fun IrCall.typeArgumentList(): List<IrType?> = KettleCompats.current.typeArgumentList(this)

internal fun IrAnnotationContainer.hasJvmStatic(): Boolean = KettleCompats.current.hasJvmStatic(this)

internal fun IrType.isNullable(): Boolean = KettleCompats.current.isNullable(this)

internal fun IrSimpleFunction.jvmNameAnnotation(): String? = KettleCompats.current.jvmNameOf(this)

internal fun IrConstructorCall.firstConstantString(): String? = KettleCompats.current.firstConstantString(this)
