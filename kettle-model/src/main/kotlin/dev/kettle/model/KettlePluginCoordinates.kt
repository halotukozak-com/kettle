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
}
