// The file name is shared with the other compat source set on purpose; only one of the two is compiled per build.
@file:Suppress("ktlint:standard:filename")

package halotukozak.kettle.plugin

import halotukozak.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar

// 1.9.x-2.2.x: CompilerPluginRegistrar.pluginId is a concrete, non-open property; `override` fails.
abstract class KettleCompilerPluginRegistrarBase : CompilerPluginRegistrar() {
    val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID
}
