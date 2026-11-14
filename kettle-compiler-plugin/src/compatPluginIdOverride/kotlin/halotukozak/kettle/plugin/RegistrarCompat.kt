@file:Suppress("ktlint:standard:filename")

package halotukozak.kettle.plugin

import halotukozak.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar

// 2.3+: CompilerPluginRegistrar.pluginId is abstract and must be overridden.
abstract class KettleCompilerPluginRegistrarBase : CompilerPluginRegistrar() {
    override val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID
}
