package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.compat.KettleCompats
import org.jetbrains.kotlin.config.CompilerConfigurationKey

/**
 * Compiler-configuration keys Kettle's own plugin options land in.
 *
 * [OUTPUT_DIR] says where to write `.tasty` files. `JVMConfigurationKeys.OUTPUT_DIRECTORY` is not
 * guaranteed to be populated in every invocation mode (a Gradle build can drive kotlinc through a
 * destination-directory property instead), so a dedicated key avoids silently writing nothing.
 * [FEATURES] holds the rendered `KettleFeatures`, kept as a string so the key needs no per-line compat.
 */
internal object KettleConfigurationKeys {
    internal val OUTPUT_DIR: CompilerConfigurationKey<String> by lazy {
        KettleCompats.current.createStringKey("kettle .tasty output directory")
    }

    internal val FEATURES: CompilerConfigurationKey<String> by lazy {
        KettleCompats.current.createStringKey("kettle features")
    }
}
