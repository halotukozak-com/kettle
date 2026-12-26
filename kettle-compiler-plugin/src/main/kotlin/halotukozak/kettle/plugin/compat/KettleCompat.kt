package halotukozak.kettle.plugin.compat

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType

/**
 * Everything Kettle needs from the Kotlin compiler whose binary shape differs between Kotlin lines.
 *
 * The plugin's own code is compiled once, against the newest line, and calls the compiler only through the extension
 * functions in `CompatExtensions.kt`, which delegate here. Each implementation is compiled against the compiler of the
 * line it serves, so its calls link there. [KettleCompats] picks the implementation for the compiler that is running.
 */
public interface KettleCompat {
    public fun messageCollector(configuration: CompilerConfiguration): MessageCollector

    public fun setMessageCollector(configuration: CompilerConfiguration, collector: MessageCollector)

    /** A compiler-configuration key for a string; `CompilerConfigurationKey.create` is shaped differently from 2.4 on. */
    public fun createStringKey(name: String): CompilerConfigurationKey<String>

    public fun registerIrExtension(storage: CompilerPluginRegistrar.ExtensionStorage, extension: IrGenerationExtension)

    // Origins are compared by name: the IrDeclarationOrigin constants changed shape inside one line (2.3.0 to 2.3.20),
    // so a reference compiled against one patch fails to link on another.
    public fun isDelegatedMember(origin: IrDeclarationOrigin): Boolean

    public fun isLocalFunctionForLambda(origin: IrDeclarationOrigin): Boolean

    /** The parameters written in the parentheses of the declaration, without context parameters and receivers. */
    public fun regularParameters(function: IrFunction): List<IrValueParameter>

    public fun contextParameters(function: IrFunction): List<IrValueParameter>

    public fun extensionReceiver(function: IrFunction): IrValueParameter?

    public fun dispatchReceiver(function: IrFunction): IrValueParameter?

    /** Every parameter of the callee with the argument the call passes for it, `null` when there is none. */
    public fun argumentsByParameter(call: IrCall): List<Pair<IrValueParameter, IrExpression?>>

    public fun firstTypeArgument(call: IrCall): IrType?

    public fun typeArgumentList(call: IrCall): List<IrType?>

    public fun hasJvmStatic(container: IrAnnotationContainer): Boolean

    public fun hasJvmField(container: IrAnnotationContainer): Boolean

    public fun isNullable(type: IrType): Boolean

    public fun firstConstantString(call: IrConstructorCall): String?

    /** The name `@kotlin.jvm.JvmName` gives the function, or `null` when it has none. */
    public fun jvmNameOf(function: IrSimpleFunction): String?

    /** Whether the function is `@Deprecated(level = DeprecationLevel.HIDDEN)`: no caller can name it. */
    public fun isHiddenDeprecated(function: IrSimpleFunction): Boolean

    /** Registered in `META-INF/services`; the loader takes the one with the highest [minVersion] the compiler reaches. */
    public interface Factory {
        /** The oldest Kotlin version this implementation serves; it serves every newer one up to the next factory. */
        public val minVersion: CompilerVersion

        public fun create(): KettleCompat
    }
}
