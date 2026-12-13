package halotukozak.kettle.gradle.consumer

import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Attribute

/**
 * Maps the file name of each jar on the compile and runtime classpaths to its `group:artifact`, for the [wanted]
 * coordinates only. A transform sees a jar and not the dependency it came from, so this is how a per-library setting
 * finds its jar.
 *
 * It resolves a copy of each classpath with the derived attribute off, so no transform runs while the real
 * classpath is still being resolved. Nothing is resolved when no library has a setting of its own.
 *
 * A wanted coordinate that no classpath contains is reported once with a warning rather than failing the build: a
 * dependency that was removed or swapped should not break a build whose other settings are fine, and the warning
 * names the exact coordinate that did nothing.
 */
internal fun Project.libraryCoordinatesByFile(
    kettleDerived: Attribute<Boolean>,
    wanted: Set<String>,
): Map<String, String> {
    if (wanted.isEmpty()) return emptyMap()
    val byFile = HashMap<String, String>()
    for (name in ["compileClasspath", "runtimeClasspath"]) {
        val classpath = configurations.findByName(name) ?: continue
        val copy = classpath.copyRecursive()
        copy.attributes.attribute(kettleDerived, false)
        val artifacts = copy.incoming
            .artifactView { it.isLenient = true }
            .artifacts.artifacts
        for (artifact in artifacts) {
            val id = artifact.id.componentIdentifier as? ModuleComponentIdentifier ?: continue
            val coordinates = "${id.group}:${id.module}"
            if (coordinates in wanted) byFile[artifact.file.name] = coordinates
        }
    }
    for (unmatched in wanted - byFile.values.toSet()) {
        logger.warn(
            "Kettle: kettle { library(\"$unmatched\") } matches no dependency on the compile or runtime classpath, " +
                "so its settings change nothing. Check the group and artifact.",
        )
    }
    return byFile
}
