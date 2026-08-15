package dev.kettle.plugin

import org.jetbrains.kotlin.config.CompilerConfigurationKey

/**
 * Compiler-configuration keys Kettle's own plugin options land in.
 *
 * Only one option exists in Phase 3: where to write `.tasty` files. It is needed because
 * `JVMConfigurationKeys.OUTPUT_DIRECTORY` is not guaranteed to be populated in every invocation mode
 * (a Gradle build can drive kotlinc through a destination-directory property instead), and a plugin that
 * silently writes nothing is exactly the failure this phase is closing.
 */
object KettleConfigurationKeys {
    val OUTPUT_DIR: CompilerConfigurationKey<String> =
        CompilerConfigurationKey.create("kettle .tasty output directory")
}
