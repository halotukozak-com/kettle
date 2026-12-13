package halotukozak.kettle.model

/**
 * Identity of the Kettle Kotlin compiler plugin, shared by the compiler plugin and the Gradle plugin.
 *
 * The two modules must NOT depend on each other (the compiler plugin runs inside kotlinc's own
 * classloader and is referenced by the Gradle plugin only through `SubpluginArtifact` Maven coordinates),
 * so the shared id constants live here instead of being duplicated — a mismatch would make kotlinc
 * silently ignore every plugin option, with no diagnostic.
 */
public object KettlePluginCoordinates {
    public const val PLUGIN_ID: String = "com.halotukozak.kettle.kettle-compiler-plugin"
    public const val GROUP_ID: String = "com.halotukozak"
    public const val ARTIFACT_ID: String = "kettle-compiler-plugin"

    /** The id a consumer writes in `plugins { id("com.halotukozak.kettle") }`. */
    public const val GRADLE_PLUGIN_ID: String = "com.halotukozak.kettle"

    /** Artifact holding `TastyAttributionMain`, run out of process by the Gradle plugin's JavaExec task. */
    public const val EMITTER_ARTIFACT_ID: String = "kettle-tasty-emitter"

    /**
     * Name of the compiler-plugin option carrying the directory `.tasty` files are written to. A
     * *mismatched* option name never surfaces an error from kotlinc — the plugin silently falls back to
     * `JVMConfigurationKeys.OUTPUT_DIRECTORY` and the failure shows up as "no .tasty anywhere", far from
     * its cause — so this constant is shared rather than duplicated on both sides.
     */
    public const val OUTPUT_DIR_OPTION: String = "outputDir"

    /**
     * Name of the compiler-plugin option carrying [KettleFeatures.render]'s output. Shared for the same reason as
     * [OUTPUT_DIR_OPTION]: kotlinc ignores a mismatched option name without a diagnostic.
     */
    public const val FEATURES_OPTION: String = "features"
}
