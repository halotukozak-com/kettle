package halotukozak.kettle.plugin.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.config.messageCollector
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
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
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.JvmStandardClassIds

/** Kotlin 2.4: the unified IR parameters, but annotations are still `IrConstructorCall`s. */
public object K24Compat : KettleCompat {
    public class Factory : KettleCompat.Factory {
        override val minVersion: CompilerVersion = CompilerVersion(2, 4, 0)

        override fun create(): KettleCompat = K24Compat
    }

    // 2.4.20+: CompilerConfiguration.messageCollector, gated by @MessageCollectorAccess.
    @OptIn(MessageCollectorAccess::class)
    override fun messageCollector(configuration: CompilerConfiguration): MessageCollector =
        configuration.messageCollector

    @OptIn(MessageCollectorAccess::class)
    override fun setMessageCollector(configuration: CompilerConfiguration, collector: MessageCollector) {
        configuration.messageCollector = collector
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

    // 2.2+: the unified IrFunction.parameters list, discriminated by IrParameterKind.
    override fun regularParameters(function: IrFunction): List<IrValueParameter> =
        function.parameters.filter { it.kind == IrParameterKind.Regular }

    override fun contextParameters(function: IrFunction): List<IrValueParameter> =
        function.parameters.filter { it.kind == IrParameterKind.Context }

    override fun extensionReceiver(function: IrFunction): IrValueParameter? =
        function.parameters.singleOrNull { it.kind == IrParameterKind.ExtensionReceiver }

    override fun dispatchReceiver(function: IrFunction): IrValueParameter? =
        function.parameters.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }

    override fun argumentsByParameter(call: IrCall): List<Pair<IrValueParameter, IrExpression?>> =
        call.symbol.owner.parameters
            .zip(call.arguments)

    override fun firstTypeArgument(call: IrCall): IrType? = call.typeArguments.firstOrNull()

    override fun typeArgumentList(call: IrCall): List<IrType?> = call.typeArguments

    override fun hasJvmStatic(container: IrAnnotationContainer): Boolean =
        container.hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic)

    override fun hasJvmField(container: IrAnnotationContainer): Boolean =
        container.hasAnnotation(FqName("kotlin.jvm.JvmField"))

    override fun isNullable(type: IrType): Boolean = type.isNullable()

    override fun firstConstantString(call: IrConstructorCall): String? =
        (call.arguments.firstOrNull() as? IrConst)?.value as? String

    override fun jvmNameOf(function: IrSimpleFunction): String? = function.annotations
        .firstOrNull { it.type.classFqName?.asString() == "kotlin.jvm.JvmName" }
        ?.let(::firstConstantString)

    override fun isHiddenDeprecated(function: IrSimpleFunction): Boolean {
        val deprecated = function.annotations.firstOrNull { it.type.classFqName == StandardNames.FqNames.deprecated }
        val level = deprecated?.let { it.arguments.getOrNull(2) } as? IrGetEnumValue
        val levelName = level
            ?.symbol
            ?.owner
            ?.name
            ?.asString()
        return levelName == DeprecationLevel.HIDDEN.name
    }
}
