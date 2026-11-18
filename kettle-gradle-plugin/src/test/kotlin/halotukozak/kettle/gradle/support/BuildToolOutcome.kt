package halotukozak.kettle.gradle.support

import org.junit.jupiter.api.Assumptions
import java.nio.file.Files
import java.nio.file.Path

/**
 * Records, per build tool and Arrow module, whether a real resolve-derive-compile-run succeeded. A line is
 * written before a failure propagates, so a failing tool still leaves a cause behind for the dashboard, and an
 * absent launcher is its own state instead of reading as a pass.
 *
 * Line format, one per `<tool>-<artifact>.tsv` file:
 * `<tool>\t<artifact>\t<release>\t<outcome>\t<cause>\t<detail>`.
 */
object BuildToolOutcome {
    val DEFAULT_DIR: Path = Path.of("build/arrow-build-tools")

    val CAUSES: List<String> = ["resolve", "derive", "scala-compile", "run", "timeout", "other"]

    private val causeRules: List<Pair<String, Regex>> = [
        "timeout" to Regex("timedout=true|timed out|timeout", RegexOption.IGNORE_CASE),
        "derive" to Regex("failed to transform|kettle derive|derivation failed|consumermain", RegexOption.IGNORE_CASE),
        "resolve" to Regex(
            "could not resolve|unresolved dependency|resolveexception|not found: |resolution failed",
            RegexOption.IGNORE_CASE,
        ),
        "scala-compile" to Regex(
            "compilescala|sbt compile|mill \\S*compile|scalac|-- \\[E\\d+|compilation failed",
            RegexOption.IGNORE_CASE,
        ),
        "run" to Regex("sbt run|mill \\S*run|run output|executed|forked run", RegexOption.IGNORE_CASE),
    ]

    @IgnorableReturnValue
    fun <T> record(
        tool: String,
        artifacts: List<String>,
        release: String,
        dir: Path = DEFAULT_DIR,
        body: () -> T,
    ): T = try {
        body().also { write(dir, tool, artifacts, release, "ok", "-", "-") }
    } catch (failure: Throwable) {
        val message = failure.message.orEmpty()
        write(dir, tool, artifacts, release, "failed", causeOf(message), detailOf(message))
        throw failure
    }

    fun launcherMissing(
        tool: String,
        artifacts: List<String>,
        release: String,
        dir: Path = DEFAULT_DIR,
        launcherProperty: String,
    ): Nothing {
        write(dir, tool, artifacts, release, "launcher-missing", "-", launcherProperty)
        Assumptions.abort<Nothing>("$launcherProperty does not point at an executable file")
        error("unreachable")
    }

    private fun causeOf(message: String): String =
        causeRules.firstOrNull { (_, pattern) -> pattern.containsMatchIn(message) }?.first ?: "other"

    private fun detailOf(message: String): String = message
        .lineSequence()
        .firstOrNull()
        .orEmpty()
        .replace('\t', ' ')
        .ifBlank { "-" }

    private fun write(
        dir: Path,
        tool: String,
        artifacts: List<String>,
        release: String,
        outcome: String,
        cause: String,
        detail: String,
    ) {
        Files.createDirectories(dir)
        for (artifact in artifacts) {
            val line = listOf(tool, artifact, release, outcome, cause, detail).joinToString("\t")
            Files.writeString(dir.resolve("$tool-$artifact.tsv"), line + "\n")
        }
    }
}
