package halotukozak.kettle.plugin

import halotukozak.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar

// 2.3+: CompilerPluginRegistrar.pluginId is abstract and must be overridden. Older lines have it as a concrete property;
// the override still loads there, because the JVM method is not final in any of them.
internal abstract class KettleCompilerPluginRegistrarBase : CompilerPluginRegistrar() {
    override val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID
}
