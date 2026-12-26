package halotukozak.kettle.plugin.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.resolve.annotations.JVM_STATIC_ANNOTATION_FQ_NAME
import org.jetbrains.kotlin.ir.types.isNullable as irIsNullable

/** Kotlin 2.0 to 2.2: the IR accessors from before the parameters unification, ir.types.isNullable and a generic IrConst. */
public object K20Compat : KettleCompat {
    public class Factory : KettleCompat.Factory {
        override val minVersion: CompilerVersion = CompilerVersion(2, 0, 0)

        override fun create(): KettleCompat = K20Compat
    }

    // The message collector lives under CommonConfigurationKeys, ungated.
    override fun messageCollector(configuration: CompilerConfiguration): MessageCollector =
        configuration[CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY] ?: MessageCollector.NONE

    override fun setMessageCollector(configuration: CompilerConfiguration, collector: MessageCollector) {
        configuration.put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, collector)
    }

    override fun createStringKey(name: String): CompilerConfigurationKey<String> = CompilerConfigurationKey.create(name)

    override fun registerIrExtension(
        storage: CompilerPluginRegistrar.ExtensionStorage,
        extension: IrGenerationExtension
    ) {
        with(storage) { IrGenerationExtension.registerExtension(extension) }
    }

    override fun isDelegatedMember(origin: IrDeclarationOrigin): Boolean = origin.toString() == "DELEGATED_MEMBER"

    override fun isLocalFunctionForLambda(origin: IrDeclarationOrigin): Boolean =
        origin.toString() == "LOCAL_FUNCTION_FOR_LAMBDA"

    // Before the parameters unification: context parameters are the leading entries of valueParameters, in source order.
    override fun regularParameters(function: IrFunction): List<IrValueParameter> =
        function.valueParameters.drop(function.contextReceiverParametersCount)

    override fun contextParameters(function: IrFunction): List<IrValueParameter> =
        function.valueParameters.take(function.contextReceiverParametersCount)

    override fun extensionReceiver(function: IrFunction): IrValueParameter? = function.extensionReceiverParameter

    override fun dispatchReceiver(function: IrFunction): IrValueParameter? = function.dispatchReceiverParameter

    override fun argumentsByParameter(call: IrCall): List<Pair<IrValueParameter, IrExpression?>> =
        call.symbol.owner.valueParameters
            .mapIndexed { index, parameter -> parameter to call.getValueArgument(index) }

    override fun firstTypeArgument(call: IrCall): IrType? =
        if (call.typeArgumentsCount > 0) call.getTypeArgument(0) else null

    override fun typeArgumentList(call: IrCall): List<IrType?> = List(call.typeArgumentsCount, call::getTypeArgument)

    override fun hasJvmStatic(container: IrAnnotationContainer): Boolean =
        container.hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME)

    override fun hasJvmField(container: IrAnnotationContainer): Boolean =
        container.hasAnnotation(FqName("kotlin.jvm.JvmField"))

    override fun isNullable(type: IrType): Boolean = type.irIsNullable()

    override fun firstConstantString(call: IrConstructorCall): String? =
        ((call.getValueArgument(0) as? IrConst<*>))?.value as? String

    override fun jvmNameOf(function: IrSimpleFunction): String? = function.annotations
        .firstOrNull { it.type.classFqName?.asString() == "kotlin.jvm.JvmName" }
        ?.let(::firstConstantString)

    override fun isHiddenDeprecated(function: IrSimpleFunction): Boolean {
        val deprecated = function.annotations.firstOrNull { it.type.classFqName == StandardNames.FqNames.deprecated }
        val level = deprecated?.let { it.getValueArgument(2) } as? IrGetEnumValue
        val levelName = level
            ?.symbol
            ?.owner
            ?.name
            ?.asString()
        return levelName == DeprecationLevel.HIDDEN.name
    }
}
