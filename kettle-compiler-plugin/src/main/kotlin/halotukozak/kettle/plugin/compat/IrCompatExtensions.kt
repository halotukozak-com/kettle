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

internal val IrDeclarationOrigin.isDelegatedMember: Boolean
    get() = KettleCompats.current.isDelegatedMember(this)

internal val IrDeclarationOrigin.isLocalFunctionForLambda: Boolean
    get() = KettleCompats.current.isLocalFunctionForLambda(this)

internal val IrFunction.regularParameters: List<IrValueParameter>
    get() = KettleCompats.current.regularParameters(this)

internal val IrFunction.contextParameters: List<IrValueParameter>
    get() = KettleCompats.current.contextParameters(this)

internal val IrFunction.extensionReceiver: IrValueParameter?
    get() = KettleCompats.current.extensionReceiver(this)

internal val IrFunction.dispatchReceiver: IrValueParameter?
    get() = KettleCompats.current.dispatchReceiver(this)

internal val IrCall.argumentsByParameter: List<Pair<IrValueParameter, IrExpression?>>
    get() = KettleCompats.current.argumentsByParameter(this)

internal val IrCall.firstTypeArgument: IrType?
    get() = KettleCompats.current.firstTypeArgument(this)

internal val IrCall.typeArgumentList: List<IrType?>
    get() = KettleCompats.current.typeArgumentList(this)

internal val IrAnnotationContainer.hasJvmStatic: Boolean
    get() = KettleCompats.current.hasJvmStatic(this)

internal val IrAnnotationContainer.hasJvmField: Boolean
    get() = KettleCompats.current.hasJvmField(this)

internal val IrType.isNullable: Boolean
    get() = KettleCompats.current.isNullable(this)

internal val IrSimpleFunction.jvmNameAnnotation: String?
    get() = KettleCompats.current.jvmNameOf(this)

internal val IrSimpleFunction.isHiddenDeprecated: Boolean
    get() = KettleCompats.current.isHiddenDeprecated(this)

internal val IrConstructorCall.firstConstantString: String?
    get() = KettleCompats.current.firstConstantString(this)
