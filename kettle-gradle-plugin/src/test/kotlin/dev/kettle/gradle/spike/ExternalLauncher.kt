package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assumptions
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** One external build-tool invocation: exit code + COMBINED stdout/stderr + whether it hit the timeout. */
data class LaunchResult(
    val command: List<String>,
    val exitCode: Int,
    val output: String,
    val timedOut: Boolean,
) {
    val succeeded: Boolean get() = exitCode == 0 && !timedOut

    /**
     * Phase 26 / PITFALLS #6: a probe that RAN and failed is data we must see, never a silent skip.
     * Every failure message carries the full captured output.
     */
    fun requireSuccess(context: String): LaunchResult {
        check(succeeded) {
            "$context failed (exit=$exitCode, timedOut=$timedOut)\ncommand: ${command.joinToString(" ")}\n--- output ---\n$output"
        }
        return this
    }
}

/**
 * Phase 26 / TSPIKE-01/02 (Wave 0): the ONLY place a subprocess is spawned in this phase's probes; every
 * `SbtScratchProject` / `MillScratchProject` build a later probe runs goes through here. Uses
 * `java.lang.ProcessBuilder` exclusively -- never the sbt-idiomatic `sys.process` shim, never `Runtime#exec` -- and isolates
 * every external-tool run with a fresh per-run `sbt.global.base` / `sbt.boot.directory` / `sbt.ivy.home` /
 * `COURSIER_CACHE` / `MILL_HOME` / `XDG_CACHE_HOME` set (26-RESEARCH.md PITFALLS #11: sharing these across
 * probe runs would mix up the isolation knob each probe is trying to measure).
 */
object ExternalLauncher {
    const val SBT_LAUNCHER_PROPERTY: String = "kettle.sbtLauncher"
    const val MILL_LAUNCHER_PROPERTY: String = "kettle.millLauncher"
    const val EVIDENCE_DIR_PROPERTY: String = "kettle.spikeEvidence.dir"

    /**
     * Phase 27 / SBT-01..04: a SEPARATE evidence dir from [EVIDENCE_DIR_PROPERTY]. Phase 26's committed
     * evidence files are cited verbatim by `26-SPIKE-VERDICT.md` and must never be rewritten, so Phase 27
     * writes its own evidence under `.planning/phases/27-sbt-delivery/evidence/` instead.
     */
    const val DELIVERY_EVIDENCE_DIR_PROPERTY: String = "kettle.deliveryEvidence.dir"

    /**
     * Phase 28 / MILL-01..03: a SEPARATE evidence dir from both [EVIDENCE_DIR_PROPERTY] (Phase 26) and
     * [DELIVERY_EVIDENCE_DIR_PROPERTY] (Phase 27) -- their committed evidence files are cited verbatim by
     * `26-SPIKE-VERDICT.md` / `27-GATE-EVIDENCE.md` and must never be rewritten.
     */
    const val MILL_EVIDENCE_DIR_PROPERTY: String = "kettle.millEvidence.dir"

    /** Phase 29 / SCALACLI-01: the real `scala-cli` launcher the export step shells out to. */
    const val SCALA_CLI_LAUNCHER_PROPERTY: String = "kettle.scalaCliLauncher"

    /**
     * Phase 29 / SCALACLI-01: a SEPARATE evidence dir from [EVIDENCE_DIR_PROPERTY] (Phase 26),
     * [DELIVERY_EVIDENCE_DIR_PROPERTY] (Phase 27) and [MILL_EVIDENCE_DIR_PROPERTY] (Phase 28) -- their
     * committed evidence files are cited verbatim by `26-SPIKE-VERDICT.md` / `27-GATE-EVIDENCE.md` /
     * `28-GATE-EVIDENCE.md` and must never be rewritten.
     */
    const val SCALA_CLI_EVIDENCE_DIR_PROPERTY: String = "kettle.scalaCliEvidence.dir"
    const val CONSUMER_TOOL_CLASSPATH_PROPERTY: String = "kettle.consumerTool.classpath"
    const val DEFAULT_TIMEOUT_MINUTES: Long = 10L

    /** `null` when the system property is unset OR the path it names is not an executable file. */
    fun launcherOrNull(property: String): Path? {
        val raw = System.getProperty(property) ?: return null
        val path = Path.of(raw)
        return path.takeIf { Files.isExecutable(it) }
    }

    /**
     * The ONLY sanctioned skip in this phase: the launcher binary is genuinely not installed. A launcher
     * that exists but whose invocation fails (offline bootstrap, resolution error) MUST reach the test as
     * a failing [LaunchResult] and be recorded -- see 26-CONTEXT.md "a recorded finding, never a silent skip".
     */
    fun assumeLauncherPresent(property: String): Path {
        val launcher = launcherOrNull(property)
        Assumptions.assumeTrue(launcher != null, "$property does not point at an executable file -- launcher genuinely absent")
        return launcher!!
    }

    /** Per-run isolation dirs: gb/ boot/ ivy/ csr/ millhome/ xdg/ scalacli/ -- created under [temp]. */
    fun isolationRoot(temp: Path): Path {
        listOf("gb", "boot", "ivy", "csr", "millhome", "xdg", "scalacli").forEach { sub ->
            Files.createDirectories(temp.resolve(sub))
        }
        return temp
    }

    fun runSbt(
        projectDir: Path,
        isolation: Path,
        commands: List<String>,
        timeoutMinutes: Long = DEFAULT_TIMEOUT_MINUTES,
        extraEnv: Map<String, String> = emptyMap(),
    ): LaunchResult {
        val launcher = assumeLauncherPresent(SBT_LAUNCHER_PROPERTY)
        val command =
            listOf(
                launcher.toString(),
                "-Dsbt.color=false",
                "-Dsbt.supershell=false",
                "-Dsbt.ci=true",
                "-Dsbt.global.base=${isolation.resolve("gb")}",
                "-Dsbt.boot.directory=${isolation.resolve("boot")}",
                "-Dsbt.ivy.home=${isolation.resolve("ivy")}",
                "-batch",
            ) + commands
        val builder =
            ProcessBuilder(command)
                .directory(projectDir.toFile())
                .redirectErrorStream(true)
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment().remove("SBT_OPTS")
        builder.environment().remove("JAVA_OPTS")
        builder.environment().remove("SBT_CREDENTIALS")
        // Phase 27: per-run overrides (e.g. KETTLE_CACHE_DIR) supplied as ENVIRONMENT, never as a build
        // setting -- so a from-scratch consumer's own build.sbt stays free of any Kettle-specific line.
        extraEnv.forEach { (k, v) -> builder.environment()[k] = v }
        return launch(command, builder, timeoutMinutes)
    }

    fun runMill(
        projectDir: Path,
        isolation: Path,
        args: List<String>,
        extraFlags: List<String> = emptyList(),
        timeoutMinutes: Long = DEFAULT_TIMEOUT_MINUTES,
        // Phase 28: when non-null, used INSTEAD of assumeLauncherPresent(MILL_LAUNCHER_PROPERTY) -- lets
        // MillPluginFixture point at a real self-bootstrapped Mill 1.0.6 launcher rather than the installed
        // Homebrew 0.12.5 (which does not self-bootstrap other pinned versions).
        launcher: Path? = null,
        // Phase 28: per-run overrides (e.g. KETTLE_CACHE_DIR) supplied as ENVIRONMENT, never as a build
        // setting -- so a from-scratch consumer's own build.mill stays free of any Kettle-specific line.
        extraEnv: Map<String, String> = emptyMap(),
    ): LaunchResult {
        val resolved = launcher ?: assumeLauncherPresent(MILL_LAUNCHER_PROPERTY)
        val command = listOf(resolved.toString()) + extraFlags + args
        val builder =
            ProcessBuilder(command)
                .directory(projectDir.toFile())
                .redirectErrorStream(true)
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment()["MILL_HOME"] = isolation.resolve("millhome").toString()
        builder.environment()["XDG_CACHE_HOME"] = isolation.resolve("xdg").toString()
        builder.environment().remove("MILL_VERSION")
        extraEnv.forEach { (k, v) -> builder.environment()[k] = v }
        return launch(command, builder, timeoutMinutes)
    }

    /**
     * Phase 29 / SCALACLI-01: a real `scala-cli` invocation -- used ONLY for the `export` subcommand
     * (`export --sbt|--mill`); everything downstream of the export is driven by [runSbt]/[runMill] against
     * the EXPORTED project directory. scala-cli is itself coursier-based, so `COURSIER_CACHE` isolation
     * applies exactly as it does for sbt/Mill; `SCALA_CLI_HOME` (confirmed via `scala-cli export
     * --help-env`) is scala-cli's own state directory and is isolated per run for the same reason.
     */
    fun runScalaCli(
        projectDir: Path,
        isolation: Path,
        args: List<String>,
        timeoutMinutes: Long = DEFAULT_TIMEOUT_MINUTES,
        extraEnv: Map<String, String> = emptyMap(),
    ): LaunchResult {
        val launcher = assumeLauncherPresent(SCALA_CLI_LAUNCHER_PROPERTY)
        val command = listOf(launcher.toString()) + args
        val builder =
            ProcessBuilder(command)
                .directory(projectDir.toFile())
                .redirectErrorStream(true)
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment()["SCALA_CLI_HOME"] = isolation.resolve("scalacli").toString()
        builder.environment().remove("JAVA_OPTS")
        extraEnv.forEach { (k, v) -> builder.environment()[k] = v }
        return launch(command, builder, timeoutMinutes)
    }

    private fun launch(
        command: List<String>,
        builder: ProcessBuilder,
        timeoutMinutes: Long,
    ): LaunchResult {
        val process = builder.start()
        // redirectErrorStream(true) merges stderr into stdout -- read the single combined stream fully
        // BEFORE waitFor, or a process that fills its output buffer while we block on waitFor() deadlocks.
        val output = process.inputStream.bufferedReader().readText()
        val finished = process.waitFor(timeoutMinutes, TimeUnit.MINUTES)
        if (!finished) {
            process.destroyForcibly()
            return LaunchResult(command, exitCode = -1, output = output, timedOut = true)
        }
        return LaunchResult(command, exitCode = process.exitValue(), output = output, timedOut = false)
    }

    /** Writes [content] to `<kettle.spikeEvidence.dir>/<fileName>`; errors loudly if the property is unset. */
    fun recordEvidence(
        fileName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(EVIDENCE_DIR_PROPERTY)) {
                "$EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /**
     * Phase 27 twin of [recordEvidence] that writes to `<kettle.deliveryEvidence.dir>/<fileName>` instead
     * -- keeps Phase 27's evidence out of Phase 26's verdict-cited `kettle.spikeEvidence.dir`.
     */
    fun recordDeliveryEvidence(
        fileName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DELIVERY_EVIDENCE_DIR_PROPERTY)) {
                "$DELIVERY_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /**
     * Phase 28 twin of [recordEvidence] that writes to `<kettle.millEvidence.dir>/<fileName>` instead --
     * keeps Phase 28's evidence out of both Phase 26's and Phase 27's verdict-cited evidence dirs.
     */
    fun recordMillEvidence(
        fileName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(MILL_EVIDENCE_DIR_PROPERTY)) {
                "$MILL_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /**
     * Phase 29 twin of [recordEvidence] that writes to `<kettle.scalaCliEvidence.dir>/<fileName>` instead
     * -- keeps Phase 29's evidence out of Phase 26/27/28's verdict-cited evidence dirs.
     */
    fun recordScalaCliEvidence(
        fileName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(SCALA_CLI_EVIDENCE_DIR_PROPERTY)) {
                "$SCALA_CLI_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /** Ground-truth `dev.kettle:kettle-consumer` tool jars resolved by Gradle (`-Dkettle.consumerTool.classpath`). */
    fun consumerToolClasspath(): List<Path> {
        val raw =
            requireNotNull(System.getProperty(CONSUMER_TOOL_CLASSPATH_PROPERTY)) {
                "$CONSUMER_TOOL_CLASSPATH_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            }
        return raw.split(File.pathSeparatorChar).filter { it.isNotBlank() }.map { Path.of(it) }
    }
}
