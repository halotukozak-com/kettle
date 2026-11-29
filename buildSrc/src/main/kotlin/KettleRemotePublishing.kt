import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.specs.Spec

/** The public project page, used as the POM url and as the plugin portal website and VCS url. */
const val KETTLE_PROJECT_URL = "https://github.com/halotukozak-com/kettle"

private const val REMOTE_FLAG_PROPERTY = "kettle.publish.remote"

/** The guards that keep a remote upload from running; empty when the upload may run. */
fun remoteUploadBlockers(
    releaseVersion: String?,
    remoteFlag: String?,
    credentials: Map<String, String?>,
): List<String> = buildList {
    if (releaseVersion == null) add("-PreleaseVersion")
    if (remoteFlag != "true") add("-P$REMOTE_FLAG_PROPERTY=true")
    for ((name, value) in credentials) {
        if (value.isNullOrBlank()) add(name)
    }
}

fun remoteUploadSkipMessage(blockers: List<String>): String =
    "Remote upload skipped, missing: ${blockers.joinToString()}"

/**
 * Lets [task] upload only when a release version, `-Pkettle.publish.remote=true` and every credential are present;
 * otherwise it is skipped with a message naming what is missing. [uploadsNothing] marks a run that needs no guard,
 * such as a validation-only run.
 */
fun Project.guardRemoteUpload(
    task: Task,
    credentials: Map<String, String?>,
    uploadsNothing: Spec<Task>? = null,
) {
    val blockers = remoteUploadBlockers(
        releaseVersion = findTypedProperty<String>("releaseVersion"),
        remoteFlag = findTypedProperty<String>(REMOTE_FLAG_PROPERTY),
        credentials = credentials,
    )
    if (blockers.isEmpty()) return
    val message = remoteUploadSkipMessage(blockers)
    task.onlyIf(message) { guarded ->
        val runs = uploadsNothing?.isSatisfiedBy(guarded) == true
        if (!runs) guarded.logger.lifecycle("${guarded.path}: $message")
        runs
    }
}
