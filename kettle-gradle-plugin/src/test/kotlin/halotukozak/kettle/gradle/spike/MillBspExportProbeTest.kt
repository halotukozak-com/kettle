package halotukozak.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Does a real Mill 1.1.10 BSP server report Kettle's classpath substitution -- or
 * the ORIGINAL, unmodified jar? A positive control from the SAME project (`show probe.compileClasspath`)
 * proves any NOT_VISIBLE finding is attributable to the BSP path itself, not a broken plugin. The primary
 * observable is a real BSP JSON-RPC session over `mill --bsp`'s stdio -- `mill.bsp.BSP/install`/
 * `--bsp-install` and a `resolve probe._` scan are recorded as secondary, discovery-only observables.
 */
class MillBspExportProbeTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `a real Mill BSP session is classified for Kettle substitution visibility, cross-checked against compileClasspath`(
        @TempDir temp: Path,
    ) {
        val launcher = MillPluginFixture.millLauncher()
        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()

        val projectDir = Files.createDirectories(temp.resolve("project"))
        MillPluginFixture.writeDataEnumConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        @IgnorableReturnValue
        fun run(args: List<String>) = ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = args,
            extraFlags = ["--no-daemon"],
            timeoutMinutes = 30,
            launcher = launcher,
            extraEnv = extraEnv,
        )

        // (a) positive control -- the ONLY classification assertion in this test.
        val controlResult = run(["show", "probe.compileClasspath"])
            .requireSuccess("mill show probe.compileClasspath")
        val controlCp = MillPluginFixture.resolveClasspathPaths(controlResult.output)
        val controlVisibility = classifyKettleSubstitution(controlCp)
        withClue("positive control (show probe.compileClasspath) was not VISIBLE -- full classpath: $controlCp") {
            controlVisibility shouldEqual SubstitutionVisibility.VISIBLE
        }

        // (b) BSP install -- discovery only, neither attempt working is not fatal.
        val bspInstallFlagResult = run(["--bsp-install"])
        val bspInstallCommand = if (bspInstallFlagResult.succeeded) {
            "--bsp-install"
        } else {
            val taskResult = run(["mill.bsp.BSP/install"])
            if (taskResult.succeeded) "mill.bsp.BSP/install" else "none-worked"
        }
        val bspConnectionFile = projectDir.resolve(".bsp/mill-bsp.json")
        val bspConnectionText =
            if (Files.isRegularFile(bspConnectionFile)) Files.readString(bspConnectionFile) else "(absent)"

        // (c) Discovery -- a resolve scan for any BSP-shaped task, cross-checked with `show` if found.
        val resolveResult = run(["resolve", "probe._"])
        val bspTaskLines = resolveResult.output.lines().filter { it.contains("bsp", ignoreCase = true) }
        val bspTaskCandidate = bspTaskLines
            .map { it.trim() }
            .firstOrNull { it.contains("classpath", ignoreCase = true) }
        val bspTaskSection = if (bspTaskCandidate != null) {
            val showResult = run(["show", bspTaskCandidate])
            val classification = if (showResult.succeeded) {
                classifyKettleSubstitution(MillPluginFixture.resolveClasspathPaths(showResult.output)).name
            } else {
                "show-failed"
            }
            "$bspTaskCandidate -> $classification\n--- mill show $bspTaskCandidate output ---\n${showResult.output}"
        } else {
            "none-listed"
        }

        // (d) The primary observable: a real BSP JSON-RPC session over `mill --bsp`'s own stdio.
        val [primaryAttemptLabel, primarySession] = runMillBspSession(
            projectDir,
            isolation,
            extraEnv,
            [launcher.toString(), "--bsp"],
        )
        val [fallbackAttemptLabel, fallbackSession] = if (primarySession == null) {
            runMillBspSession(projectDir, isolation, extraEnv, [launcher.toString(), "--bsp", "--no-daemon"])
        } else {
            null to null
        }
        val session = withClue(
            {
                "neither `--bsp` nor `--bsp --no-daemon` produced a real BSP handshake -- the measurement itself is " +
                    "broken, not a NO-GO:\n$primaryAttemptLabel\n${fallbackAttemptLabel.orEmpty()}"
            },
        ) {
            (primarySession ?: fallbackSession).shouldNotBeNull()
        }
        val millVisibility = classifyKettleSubstitution(jarUris(session.scalacOptionsResponse))
        withClue(
            "Mill BSP layer: neither the original nor the derived jar appeared anywhere -- the measurement " +
                "itself is broken, not a NO-GO finding",
        ) {
            millVisibility shouldNotEqual SubstitutionVisibility.ABSENT
        }

        // Best-effort: never leave a Mill daemon outliving the test.
        run(["shutdown"])

        val buildMillText = Files.readString(projectDir.resolve("build.mill"))
        val header = "mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion kettle=$kettleVersion\n\n"

        val evidence = buildString {
            append(header)
            appendLine("--- build.mill ---")
            appendLine(buildMillText)
            appendLine()
            appendLine("--- (a) mill show probe.compileClasspath ---")
            appendLine(controlResult.output)
            appendLine()
            appendLine("--- (b) mill --bsp-install ---")
            appendLine(bspInstallFlagResult.output)
            appendLine()
            appendLine("--- (b) .bsp/mill-bsp.json ---")
            appendLine(bspConnectionText)
            appendLine()
            appendLine("--- (c) mill resolve probe._ ---")
            appendLine(resolveResult.output)
            appendLine()
            appendLine("--- (c) bsp-named task lines ---")
            if (bspTaskLines.isEmpty()) appendLine("(none)") else bspTaskLines.forEach { appendLine(it) }
            appendLine()
            appendLine("--- (c) bsp-shaped classpath task cross-check ---")
            appendLine(bspTaskSection)
            appendLine()
            appendLine("--- (d) real BSP JSON-RPC session: primary (--bsp) ---")
            appendLine(primaryAttemptLabel)
            if (fallbackAttemptLabel != null) {
                appendLine()
                appendLine("--- (d) real BSP JSON-RPC session: fallback (--bsp --no-daemon) ---")
                appendLine(fallbackAttemptLabel)
            }
            appendLine()
            appendLine("BSP-MILL-CONTROL-COMPILE-CLASSPATH: VISIBLE")
            appendLine("BSP-MILL-INSTALL-COMMAND: $bspInstallCommand")
            appendLine("BSP-MILL-TARGETS: ${session.targetUris.joinToString(",")}")
            appendLine("BSP-MILL: ${millVisibility.name}")
            appendLine("BSP-MILL-OBSERVABLE: json-rpc buildTarget/scalacOptions")
            appendLine(
                "BSP-MILL-TASK: $bspTaskCandidate".let {
                    if (bspTaskCandidate ==
                        null
                    ) {
                        "BSP-MILL-TASK: none-listed"
                    } else {
                        it
                    }
                },
            )
        }
        ExternalLauncher.recordErgonomicsEvidence("57-01-bsp-export-mill.txt", evidence)
    }
}

private class MillBspSessionResult(val targetUris: List<String>, val scalacOptionsResponse: String)

/**
 * Drives the session script against a real `mill --bsp` (or `--bsp --no-daemon`) subprocess:
 * `build/initialize` -> `build/initialized` -> `workspace/buildTargets` -> `buildTarget/scalacOptions` for
 * the target whose URI ends with `/probe` (or, failing that, whichever contains "probe"). Returns `null`
 * as the second element (with the full transcript as the label) when the handshake itself never completes
 * -- a distinct condition from a successful session that merely classifies NOT_VISIBLE.
 */
private fun runMillBspSession(
    projectDir: Path,
    isolation: Path,
    extraEnv: Map<String, String>,
    command: List<String>,
): Pair<String, MillBspSessionResult?> {
    val builder = ExternalLauncher.millProcessBuilder(projectDir, isolation, command, extraEnv)
    val session = BspStdioSession(builder)
    return try {
        session.request(
            1,
            "build/initialize",
            """{"displayName":"kettle-bsp-probe","version":"0.0.1","bspVersion":"2.1.0",""" +
                """"rootUri":"${projectDir.toUri()}","capabilities":{"languageIds":["scala","java"]}}""",
        )
        session.notify("build/initialized", "{}")
        val targetsResponse = session.request(2, "workspace/buildTargets", "{}")
        val targetUris = Regex(""""uri"\s*:\s*"([^"]+)"""")
            .findAll(targetsResponse)
            .map { it.groupValues[1] }
            .toList()
        val targetUri = targetUris.firstOrNull { it.endsWith("/probe") }
            ?: targetUris.firstOrNull { it.contains("probe") }
            ?: targetUris.first()
        val scalacResponse = session.request(3, "buildTarget/scalacOptions", """{"targets":[{"uri":"$targetUri"}]}""")
        val label = "command: $command\ntarget picked: $targetUri (all targets: $targetUris)\n" +
            "transcript:\n${session.transcript}\n--- stderr ---\n${session.stderr}"
        label to MillBspSessionResult(targetUris, scalacResponse)
    } catch (e: Exception) {
        val label =
            "command: $command\nFAILED: ${e.message}\ntranscript:\n${session.transcript}\n--- stderr ---\n${session.stderr}"
        label to null
    } finally {
        session.close()
    }
}
