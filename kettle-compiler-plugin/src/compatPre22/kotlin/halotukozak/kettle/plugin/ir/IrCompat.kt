package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME

// 1.9.x-2.3.x: pre-parameters-unification shape -- context parameters are the leading N entries of
// valueParameters, in source declaration order.
internal val IrFunction.regularParameters: List<IrValueParameter>
    get() = valueParameters.drop(contextReceiverParametersCount)

internal val IrFunction.contextParameters: List<IrValueParameter>
    get() = valueParameters.take(contextReceiverParametersCount)

internal val IrFunction.extensionReceiver: IrValueParameter?
    get() = extensionReceiverParameter

internal val IrFunction.dispatchReceiver: IrValueParameter?
    get() = dispatchReceiverParameter

internal val IrCall.argumentsByParameter: List<Pair<IrValueParameter, IrExpression?>>
    get() = symbol.owner.valueParameters.mapIndexed { index, parameter -> parameter to getValueArgument(index) }

internal val IrCall.firstTypeArgument: IrType?
    get() = if (typeArgumentsCount > 0) getTypeArgument(0) else null

internal val IrCall.typeArgumentList: List<IrType?>
    get() = List(typeArgumentsCount, ::getTypeArgument)

internal val IrAnnotationContainer.hasJvmStatic: Boolean
    get() = hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME)

internal val IrAnnotationContainer.hasJvmField: Boolean
    get() = hasAnnotation(FqName("kotlin.jvm.JvmField"))

internal val IrDeclarationOrigin.isDelegatedMember: Boolean
    get() = this == IrDeclarationOrigin.DELEGATED_MEMBER

internal val IrDeclarationOrigin.isLocalFunctionForLambda: Boolean
    get() = this == IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA

/** The name given by `@kotlin.jvm.JvmName` on this function, or null when it carries none. */
internal val IrSimpleFunction.jvmNameAnnotation: String?
    get() = annotations
        .firstOrNull { it.type.classFqName?.asString() == "kotlin.jvm.JvmName" }
        ?.firstConstantString

/** Whether the function is `@Deprecated(level = DeprecationLevel.HIDDEN)`: no caller can name it. */
internal val IrSimpleFunction.isHiddenDeprecated: Boolean
    get() {
        val deprecated = annotations.firstOrNull { it.type.classFqName == StandardNames.FqNames.deprecated }
        val level = deprecated?.getValueArgument(2) as? IrGetEnumValue
        val levelName = level
            ?.symbol
            ?.owner
            ?.name
            ?.asString()
        return levelName == DeprecationLevel.HIDDEN.name
    }
