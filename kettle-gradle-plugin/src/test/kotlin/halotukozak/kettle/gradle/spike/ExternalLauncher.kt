package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.spike.ExternalLauncher.launch
import halotukozak.kettle.gradle.support.ciCoursierMirrorEnv
import halotukozak.kettle.gradle.support.ciMillCoursierMirrorEnv
import halotukozak.kettle.gradle.support.ciMirroredLauncher
import halotukozak.kettle.gradle.support.ciSbtLauncherArgs
import halotukozak.kettle.gradle.support.ciSeededCoursierEnv
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** One external build-tool invocation: exit code + COMBINED stdout/stderr + whether it hit the timeout. */
class LaunchResult(
    val command: List<String>,
    val exitCode: Int,
    val output: String,
    val timedOut: Boolean,
) {
    val succeeded: Boolean get() = exitCode == 0 && !timedOut

    /** A probe that RAN and failed is data we must see, never a silent skip -- every failure message
     *  carries the full captured output. */
    @IgnorableReturnValue
    fun requireSuccess(context: String): LaunchResult {
        withClue(
            {
                "$context failed (exit=$exitCode, timedOut=$timedOut)\ncommand: ${
                    command.joinToString(" ")
                }\n--- output ---\n$output"
            },
        ) {
            succeeded.shouldBeTrue()
        }
        return this
    }
}

/**
 * The ONLY place a subprocess is spawned in these probes; every `SbtScratchProject` / `MillScratchProject`
 * build a probe runs goes through here. Uses `java.lang.ProcessBuilder` exclusively -- never the
 * sbt-idiomatic `sys.process` shim, never `Runtime#exec` -- and isolates every external-tool run with a
 * fresh per-run `sbt.global.base` / `sbt.boot.directory` / `sbt.ivy.home` / `COURSIER_CACHE` / `MILL_HOME`
 * / `XDG_CACHE_HOME` set, so probe runs never share state and mix up the isolation knob being measured.
 */
object ExternalLauncher {
    const val SBT_LAUNCHER_PROPERTY: String = "kettle.sbtLauncher"
    const val MILL_LAUNCHER_PROPERTY: String = "kettle.millLauncher"
    const val EVIDENCE_DIR_PROPERTY: String = "kettle.spikeEvidence.dir"

    /** A SEPARATE evidence dir from [EVIDENCE_DIR_PROPERTY]: that one's committed evidence files are cited
     *  verbatim elsewhere and must never be rewritten, so sbt delivery writes its own evidence here. */
    const val DELIVERY_EVIDENCE_DIR_PROPERTY: String = "kettle.deliveryEvidence.dir"

    /** A SEPARATE evidence dir from both [EVIDENCE_DIR_PROPERTY] and [DELIVERY_EVIDENCE_DIR_PROPERTY] --
     *  their committed evidence files are cited verbatim elsewhere and must never be rewritten. */
    const val MILL_EVIDENCE_DIR_PROPERTY: String = "kettle.millEvidence.dir"

    /** The real `scala-cli` launcher the export step shells out to. */
    const val SCALA_CLI_LAUNCHER_PROPERTY: String = "kettle.scalaCliLauncher"

    /** A SEPARATE evidence dir from [EVIDENCE_DIR_PROPERTY], [DELIVERY_EVIDENCE_DIR_PROPERTY] and
     *  [MILL_EVIDENCE_DIR_PROPERTY] -- their committed evidence files are cited verbatim elsewhere and
     *  must never be rewritten. */
    const val SCALA_CLI_EVIDENCE_DIR_PROPERTY: String = "kettle.scalaCliEvidence.dir"

    /** A SEPARATE evidence dir from every other `*_EVIDENCE_DIR_PROPERTY` above -- the BSP-export and Zinc
     *  recompile-set probes write here. */
    const val ERGONOMICS_EVIDENCE_DIR_PROPERTY: String = "kettle.ergonomicsEvidence.dir"
    const val DEFAULT_TIMEOUT_MINUTES: Long = 10L

    /** `null` when the system property is unset OR the path it names is not an executable file. */
    fun launcherOrNull(property: String): Path? {
        val raw = System.getProperty(property) ?: return null
        val path = Path.of(raw)
        return path.takeIf { Files.isExecutable(it) }
    }

    /**
     * Fails the test when the launcher binary is not installed. A launcher that exists but whose invocation
     * fails (offline bootstrap, resolution error) reaches the test as a failing [LaunchResult] and is recorded.
     */
    @IgnorableReturnValue
    fun requireLauncherPresent(property: String): Path {
        val launcher = launcherOrNull(property)
        return launcher ?: fail("$property does not point at an executable file -- launcher genuinely absent")
    }

    /** Per-run isolation dirs: gb/ boot/ ivy/ csr/ millhome/ xdg/ scalacli/ -- created under [temp]. */
    fun isolationRoot(temp: Path): Path {
        ["gb", "boot", "ivy", "csr", "millhome", "xdg", "scalacli"].forEach { sub ->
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
        sbtVersion: String? = null,
    ): LaunchResult {
        val launcher = requireLauncherPresent(SBT_LAUNCHER_PROPERTY)
        val isSbt2 = (sbtVersion ?: pinnedSbtVersion(projectDir))?.startsWith("2.") == true
        // sbt 2 defaults to a thin client that joins its arguments with spaces and hides a forked run's output;
        // --server keeps a plain batch run, and the server socket path must stay short.
        val sbt2Args = if (isSbt2) listOf("--server") else emptyList()
        val versionArgs = if (sbtVersion != null) listOf("-Dsbt.version=$sbtVersion") else emptyList()
        val command = listOf(
            launcher.toString(),
            "-Dsbt.color=false",
            "-Dsbt.supershell=false",
            "-Dsbt.ci=true",
            "-Dsbt.global.base=${isolation.resolve("gb")}",
            "-Dsbt.boot.directory=${isolation.resolve("boot")}",
            "-Dsbt.ivy.home=${isolation.resolve("ivy")}",
        ) + versionArgs + sbt2Args + ciSbtLauncherArgs(isolation) + listOf("-batch") + commands
        val builder = ProcessBuilder(command)
            .directory(projectDir.toFile())
            .redirectErrorStream(true)
        if (isSbt2) {
            val serverDir = Files.createTempDirectory(Path.of("/tmp"), "ks2-")
            builder.environment()["SBT_GLOBAL_SERVER_DIR"] = serverDir.toString()
        }
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment().putAll(ciSeededCoursierEnv(isolation))
        builder.environment().remove("SBT_OPTS")
        builder.environment().remove("JAVA_OPTS")
        builder.environment().remove("SBT_CREDENTIALS")
        // Per-run overrides (e.g. KETTLE_CACHE_DIR) supplied as ENVIRONMENT, never as a build setting --
        // so a from-scratch consumer's own build.sbt stays free of any Kettle-specific line.
        for ([k, v] in extraEnv) {
            builder.environment()[k] = v
        }
        return launch(command, builder, timeoutMinutes)
    }

    private fun pinnedSbtVersion(projectDir: Path): String? {
        val properties = projectDir.resolve("project/build.properties")
        if (!Files.isRegularFile(properties)) return null
        return Files
            .readAllLines(properties)
            .firstOrNull { it.startsWith("sbt.version=") }
            ?.substringAfter('=')
            ?.trim()
    }

    fun runMill(
        projectDir: Path,
        isolation: Path,
        args: List<String>,
        extraFlags: List<String> = [],
        timeoutMinutes: Long = DEFAULT_TIMEOUT_MINUTES,
        // When non-null, used INSTEAD of requireLauncherPresent(MILL_LAUNCHER_PROPERTY) -- lets
        // MillPluginFixture point at a real self-bootstrapped Mill 1.1.10 launcher rather than the installed
        // Homebrew 0.12.5 (which does not self-bootstrap other pinned versions).
        launcher: Path? = null,
        // Per-run overrides (e.g. KETTLE_CACHE_DIR) supplied as ENVIRONMENT, never as a build setting --
        // so a from-scratch consumer's own build.mill stays free of any Kettle-specific line.
        extraEnv: Map<String, String> = emptyMap(),
    ): LaunchResult {
        val resolved = ciMirroredLauncher(launcher ?: requireLauncherPresent(MILL_LAUNCHER_PROPERTY), isolation)
        val command = listOf(resolved.toString()) + extraFlags + args
        val builder = millProcessBuilder(projectDir, isolation, command, extraEnv)
        return launch(command, builder, timeoutMinutes)
    }

    /** The `ProcessBuilder` half of [runMill], extracted so a caller needing direct control over the
     *  process (e.g. a long-lived BSP session speaking JSON-RPC over stdin/stdout) can reuse the same
     *  isolation/env wiring without going through [launch]'s combined-stream read-then-waitFor shape. */
    fun millProcessBuilder(
        projectDir: Path,
        isolation: Path,
        command: List<String>,
        extraEnv: Map<String, String> = emptyMap(),
    ): ProcessBuilder {
        val builder = ProcessBuilder(command)
            .directory(projectDir.toFile())
            .redirectErrorStream(true)
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment()["MILL_HOME"] = isolation.resolve("millhome").toString()
        builder.environment()["XDG_CACHE_HOME"] = isolation.resolve("xdg").toString()
        builder.environment().putAll(ciMillCoursierMirrorEnv(isolation))
        builder.environment().remove("MILL_VERSION")
        for ([k, v] in extraEnv) {
            builder.environment()[k] = v
        }
        return builder
    }

    /**
     * A real `scala-cli` invocation -- used ONLY for the `export` subcommand (`export --sbt|--mill`);
     * everything downstream of the export is driven by [runSbt]/[runMill] against the EXPORTED project
     * directory. scala-cli is itself coursier-based, so `COURSIER_CACHE` isolation applies exactly as it
     * does for sbt/Mill; `SCALA_CLI_HOME` (confirmed via `scala-cli export --help-env`) is scala-cli's own
     * state directory and is isolated per run for the same reason.
     */
    fun runScalaCli(
        projectDir: Path,
        isolation: Path,
        args: List<String>,
        timeoutMinutes: Long = DEFAULT_TIMEOUT_MINUTES,
        extraEnv: Map<String, String> = emptyMap(),
    ): LaunchResult {
        val launcher = requireLauncherPresent(SCALA_CLI_LAUNCHER_PROPERTY)
        val command = listOf(launcher.toString()) + args
        val builder = ProcessBuilder(command)
            .directory(projectDir.toFile())
            .redirectErrorStream(true)
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment()["SCALA_CLI_HOME"] = isolation.resolve("scalacli").toString()
        builder.environment().putAll(ciCoursierMirrorEnv(isolation))
        builder.environment().remove("JAVA_OPTS")
        for ([k, v] in extraEnv) {
            builder.environment()[k] = v
        }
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
    @IgnorableReturnValue
    fun recordEvidence(fileName: String, content: String): Path {
        val dirProperty = withClue(
            { "$EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts" },
        ) {
            System.getProperty(EVIDENCE_DIR_PROPERTY).shouldNotBeNull()
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /** Twin of [recordEvidence] that writes to `<kettle.deliveryEvidence.dir>/<fileName>` instead --
     *  keeps sbt delivery's evidence out of the verdict-cited `kettle.spikeEvidence.dir`. */
    @IgnorableReturnValue
    fun recordDeliveryEvidence(fileName: String, content: String): Path {
        val dirProperty = withClue(
            { "$DELIVERY_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts" },
        ) {
            System.getProperty(DELIVERY_EVIDENCE_DIR_PROPERTY).shouldNotBeNull()
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /** Twin of [recordEvidence] that writes to `<kettle.millEvidence.dir>/<fileName>` instead -- keeps
     *  Mill's evidence out of the other verdict-cited evidence dirs. */
    @IgnorableReturnValue
    fun recordMillEvidence(fileName: String, content: String): Path {
        val dirProperty = withClue(
            { "$MILL_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts" },
        ) {
            System.getProperty(MILL_EVIDENCE_DIR_PROPERTY).shouldNotBeNull()
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /** Twin of [recordEvidence] that writes to `<kettle.scalaCliEvidence.dir>/<fileName>` instead -- keeps
     *  scala-cli's evidence out of the other verdict-cited evidence dirs. */
    @IgnorableReturnValue
    fun recordScalaCliEvidence(fileName: String, content: String): Path {
        val dirProperty = withClue(
            {
                "$SCALA_CLI_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in " +
                    "kettle-gradle-plugin/build.gradle.kts"
            },
        ) {
            System.getProperty(SCALA_CLI_EVIDENCE_DIR_PROPERTY).shouldNotBeNull()
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }

    /** Twin of [recordEvidence] that writes to `<kettle.ergonomicsEvidence.dir>/<fileName>` instead --
     *  keeps this evidence out of the other verdict-cited evidence dirs. */
    @IgnorableReturnValue
    fun recordErgonomicsEvidence(fileName: String, content: String): Path {
        val dirProperty = withClue(
            {
                "$ERGONOMICS_EVIDENCE_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        ) {
            System.getProperty(ERGONOMICS_EVIDENCE_DIR_PROPERTY).shouldNotBeNull()
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve(fileName)
        Files.writeString(file, content)
        return file
    }
}
