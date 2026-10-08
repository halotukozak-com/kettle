package dev.kettle.plugin

import dev.kettle.model.KettlePluginCoordinates
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar

// 1.9.x/2.0.x: CompilerPluginRegistrar.pluginId is a concrete, non-open property; `override` fails.
abstract class KettleCompilerPluginRegistrarBase : CompilerPluginRegistrar() {
    val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID
}
