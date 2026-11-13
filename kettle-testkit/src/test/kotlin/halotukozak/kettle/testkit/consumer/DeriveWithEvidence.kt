package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path

/**
 * Runs [derive] and records a transcript through [record] BEFORE rethrowing, so a failing derivation or a
 * later failing assertion never loses its evidence. The transcript is the Scala leg, [header], then either
 * [summary] of the derived jar or the full stack trace of what [derive] threw.
 */
internal fun deriveWithEvidence(
    baseName: String,
    record: (baseName: String, content: String) -> Any,
    header: StringBuilder.() -> Unit,
    summary: StringBuilder.(DerivedJarAssembler.DerivedJar) -> Unit = { appendDerivationSummary(it) },
    derive: () -> DerivedJarAssembler.DerivedJar,
): DerivedJarAssembler.DerivedJar {
    val outcome = runCatching(derive)
    val report = buildString {
        appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
        header()
        outcome.fold(
            onSuccess = { d ->
                appendLine("RESULT: derivation SUCCEEDED")
                summary(d)
            },
            onFailure = { e ->
                appendLine("RESULT: derivation THREW ${e::class.qualifiedName}: ${e.message}")
                appendLine()
                appendLine(e.stackTraceToString())
            },
        )
    }
    val _ = record(baseName, report)
    return outcome.getOrThrow()
}

/** Diagnostics, skips, attribution/backing counts, mapper refusals and the sorted derived `.tasty` entries. */
internal fun StringBuilder.appendDerivationSummary(d: DerivedJarAssembler.DerivedJar) {
    appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
    d.frontEndDiagnostics.forEach { appendLine("  $it") }
    appendLine("skipped (${d.skipped.size}): ${d.skipped}")
    appendLine(
        "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
            "alreadyAttributed=${d.report.alreadyAttributed.size} " +
            "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
            "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
    )
    appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
    d.mapperUnsupported.forEach { appendLine("  $it") }
    appendLine(
        "derived .tasty entries: " +
            DerivedTastyInspector.tastyEntries(d.jar).keys.sorted(),
    )
}

/** Writes `<dir>/<baseName>-scala-<version>.txt` into the directory named by [dirProperty] and returns the path. */
@IgnorableReturnValue
internal fun recordEvidence(
    dirProperty: String,
    baseName: String,
    content: String
): Path {
    val dirValue = withClue({ "$dirProperty is not set -- see tasks.test in kettle-testkit/build.gradle.kts" }) {
        System.getProperty(dirProperty).shouldNotBeNull()
    }
    val dir = Path.of(dirValue)
    Files.createDirectories(dir)
    val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
    Files.writeString(file, content)
    return file
}
