package dev.kettle.model

/**
 * Identity of the Kettle Kotlin compiler plugin, shared by the compiler plugin and the Gradle plugin.
 *
 * These two modules must NOT depend on each other: the compiler plugin runs inside kotlinc's own
 * classloader and is referenced by the Gradle plugin only through `SubpluginArtifact` Maven coordinates
 * (ARCHITECTURE.md Anti-Pattern 3). Duplicating the id string in both would be a silent-failure trap —
 * a mismatch makes kotlinc ignore every plugin option with no diagnostic — so it lives here, in the one
 * dependency-pure module both are allowed to see.
 */
object KettlePluginCoordinates {
    const val PLUGIN_ID: String = "dev.kettle.kettle-compiler-plugin"
    const val GROUP_ID: String = "dev.kettle"
    const val ARTIFACT_ID: String = "kettle-compiler-plugin"

    /**
     * The id a consumer writes in `plugins { id("dev.kettle") }`.
     *
     * Declared in `kettle-gradle-plugin/build.gradle.kts`'s `gradlePlugin { }` block, which cannot read this
     * constant (it is a build script, compiled before this module). `KettleGradlePluginTest` closes that gap
     * by asserting the generated `META-INF/gradle-plugins/<id>.properties` descriptor exists for exactly
     * this string.
     */
    const val GRADLE_PLUGIN_ID: String = "dev.kettle"

    /** Artifact holding `TastyAttributionMain`, run out of process by the Gradle plugin's JavaExec task. */
    const val EMITTER_ARTIFACT_ID: String = "kettle-tasty-emitter"

    /**
     * Name of the compiler-plugin option carrying the directory `.tasty` files are written to.
     *
     * The Gradle plugin passes it as a `SubpluginOption` and the compiler plugin reads it through
     * `KettleCommandLineProcessor`. kotlinc reports an unknown option, but a *mismatched* option name simply
     * never arrives — the plugin would fall back to `JVMConfigurationKeys.OUTPUT_DIRECTORY` and the failure
     * would surface as "no .tasty anywhere", far from its cause. One constant, both sides.
     */
    const val OUTPUT_DIR_OPTION: String = "outputDir"
}
