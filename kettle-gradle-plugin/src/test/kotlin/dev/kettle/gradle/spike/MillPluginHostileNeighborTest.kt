package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 28 / MILL-01's isolation measurement (28-03), ROADMAP SC1 -- closes the phase's one genuinely open
 * question (28-CONTEXT.md "The isolation question", 28-RESEARCH.md Pitfall 4 / Open Question 1): does
 * Mill's PERSISTENT daemon -- a single long-lived JVM handling every module's task bodies across MULTIPLE
 * separate `mill` CLI invocations -- defeat `Jvm.callProcess`'s documented subprocess isolation the way
 * sbt's per-invocation `-batch` model never had to worry about?
 *
 * UNUSUAL for this phase: BOTH tests below DELIBERATELY never pass a `--no-daemon` flag for their
 * daemon-persistence-critical invocations -- the opposite of every other Phase 28 test. Passing that flag
 * would start a fresh JVM per invocation, which is exactly sbt's ALREADY-MEASURED-PASS per-invocation shape
 * (26-SPIKE-VERDICT.md section 1) -- it would prove nothing new about Mill's own daemon model. A future
 * reader must not "fix" these calls back to the usual pattern.
 *
 * Test A is a hostile-neighbour negative control across TWO separate `mill` invocations sharing ONE
 * `MILL_HOME` (so the SAME persistent daemon handles both): a real, provably-resolved conflicting
 * `org.ow2.asm:asm:7.0` declared as a sibling module's `mvnDeps` in the first invocation must not
 * contaminate the `KettleModule`-mixed `probe` module's classpaths in the second. Test B is the decisive
 * fork-proof: a THIRD invocation against the SAME daemon that already performed a real derivation proves
 * `dev.kettle.consumer.ConsumerMain`/`kotlin.metadata.jvm.KotlinClassMetadata` are still not loadable from
 * the daemon's own classloader. `@Order` (module-wide `junit-platform.properties` orderer, mirroring
 * `SbtPluginHostileNeighborTest`'s own precedent) pins Test A before Test B so Test B can APPEND its own
 * section to the SAME evidence file Test A starts.
 */
class MillPluginHostileNeighborTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    @Test
    @Order(1)
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `a real conflicting ASM on a sibling module leaves the KettleModule probe tool-clean across two invocations sharing one persistent daemon`(
        @TempDir temp: Path,
    ) {
        val launcher = MillPluginFixture.millLauncher()
        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))
        val kettleVersion = requireNotNull(System.getProperty("kettle.version"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        MillPluginFixture.writeHostileNeighborConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        // ONE isolation Path for this ENTIRE test method, reused across EVERY runMill call below -- a
        // fresh isolation Path per call would mean a fresh MILL_HOME, hence a different daemon lock,
        // defeating the entire point of this measurement (28-CONTEXT.md).
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val env = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        fun run(args: List<String>, timeoutMinutes: Long = 25,) = ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = args,
            // Deliberately NO --no-daemon in extraFlags here -- see the class scaladoc.
            timeoutMinutes = timeoutMinutes,
            launcher = launcher,
            extraEnv = env,
        )

        // Invocation 1 -- the daemon starts here.
        val hostileCpResult =
            run(listOf("show", "hostile.compileClasspath")).requireSuccess("mill show hostile.compileClasspath")
        val hostileCp = MillPluginFixture.resolveClasspathPaths(hostileCpResult.output)
        val asm70Regex = Regex("asm-7\\.0")
        assertTrue(
            hostileCp.any { asm70Regex.containsMatchIn(it) },
            "hostile.compileClasspath does not contain a resolved asm-7.0 entry -- the hostile dependency " +
                "was not actually resolved, proving nothing. entries: $hostileCp",
        )

        // Invocation 2 -- SAME isolation object, so the SAME MILL_HOME, so the SAME daemon that just
        // resolved hostile's ASM 7.0 handles this invocation too. Still deliberately no --no-daemon.
        val probeCompileCpResult =
            run(listOf("show", "probe.compileClasspath"))
                .requireSuccess("mill show probe.compileClasspath (Test A, same daemon as hostile invocation)")
        val probeRunCpResult =
            run(listOf("show", "probe.runClasspath"))
                .requireSuccess("mill show probe.runClasspath (Test A, same daemon as hostile invocation)")
        val probeCompileCp = MillPluginFixture.resolveClasspathPaths(probeCompileCpResult.output)
        val probeRunCp = MillPluginFixture.resolveClasspathPaths(probeRunCpResult.output)

        var verdictYes = true
        val failures = StringBuilder()

        fun fail(message: String) {
            verdictYes = false
            failures.appendLine(message)
        }

        for ((targetName, cp) in listOf(
            "probe.compileClasspath" to probeCompileCp,
            "probe.runClasspath" to probeRunCp,
        )) {
            for (denied in TOOL_LEAK_DENYLIST) {
                val hits =
                    if (denied == "kettle-consumer") {
                        cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
                    } else {
                        cp.filter { it.contains(denied) }
                    }
                if (hits.isNotEmpty()) {
                    fail(
                        "[$targetName] TOOL_LEAK_DENYLIST entry '$denied' leaked with the hostile neighbour present: $hits",
                    )
                }
            }
            val tastyCoreHits = cp.filter { it.contains("tasty-core") }
            if (tastyCoreHits.isNotEmpty()) {
                fail("[$targetName] tasty-core leaked onto the classpath: $tastyCoreHits")
            }
            val hostileVersionHits = cp.filter { asm70Regex.containsMatchIn(it) }
            if (hostileVersionHits.isNotEmpty()) {
                fail(
                    "[$targetName] hostile's asm-7.0, resolved for the SIBLING module in the PRIOR " +
                        "invocation, leaked onto this SEPARATE invocation's classpath via daemon " +
                        "persistence: $hostileVersionHits",
                )
            }
            val derivedCandidates =
                cp.filter { it.endsWith(".jar") }
                    .map { File(it) }
                    .filter { f ->
                        f.isFile &&
                            ZipFile(f).use { zip ->
                                val names = zip.stream().map { it.name }.toList()
                                names.contains("kettle/dataenum/Money.class") && names.any { it.endsWith(".tasty") }
                            }
                    }
            if (derivedCandidates.size != 1) {
                fail(
                    "[$targetName] expected exactly one derived (TASTY-carrying) jar on the classpath, " +
                        "found ${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $cp",
                )
            }
        }

        val evidence = StringBuilder()
        evidence.appendLine("mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion kettle=$kettleVersion")
        evidence.appendLine(
            "shared MILL_HOME across BOTH invocations (same persistent daemon): ${isolation.resolve("millhome")}",
        )
        evidence.appendLine()
        evidence.appendLine("invocation 1: mill show hostile.compileClasspath")
        hostileCp.forEach { evidence.appendLine(it) }
        evidence.appendLine("invocation 1 END")
        evidence.appendLine()
        evidence.appendLine("invocation 2a: mill show probe.compileClasspath (SAME daemon as invocation 1)")
        probeCompileCp.forEach { evidence.appendLine(it) }
        evidence.appendLine("invocation 2a END")
        evidence.appendLine()
        evidence.appendLine("invocation 2b: mill show probe.runClasspath (SAME daemon as invocation 1)")
        probeRunCp.forEach { evidence.appendLine(it) }
        evidence.appendLine("invocation 2b END")
        evidence.appendLine()
        evidence.appendLine(
            "tool-leak-denylist + tasty-core + hostile-version (asm-7.0) hits on probe's classpaths: " +
                if (verdictYes) "(none)" else "see failure detail below",
        )
        evidence.appendLine()

        val verdictLine =
            "MILL-01 hostile-neighbor purity across a persistent daemon: " + if (verdictYes) "PASS" else "FAIL"
        evidence.appendLine(verdictLine)
        if (!verdictYes) {
            evidence.appendLine()
            evidence.appendLine("failure detail:")
            evidence.appendLine(failures.toString())
        }

        // Environmental hygiene: shut down the daemon THIS test deliberately started BEFORE asserting, so
        // a failing assertion still leaves no lingering Mill daemon process (27-GATE-EVIDENCE.md section 5).
        run(listOf("shutdown"), timeoutMinutes = 5).requireSuccess("mill shutdown after Test A")

        ExternalLauncher.recordMillEvidence("28-03-mill01-hostile-neighbor.txt", evidence.toString())

        assertTrue(verdictYes, "MILL-01 Test A (hostile-neighbor purity) failed -- see committed evidence:\n$failures")
    }

    @Test
    @Order(2)
    @Timeout(value = 30, unit = TimeUnit.MINUTES)
    fun `derivation runs out of process even inside a persistent daemon that already evaluated a hostile neighbor`(
        @TempDir temp: Path,
    ) {
        val launcher = MillPluginFixture.millLauncher()
        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        val projectDir = Files.createDirectories(temp.resolve("project"))
        MillPluginFixture.writeHostileNeighborConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )

        // A separate JUnit test method gets its own fresh @TempDir, so this is a genuinely SEPARATE daemon
        // instance from Test A's -- that is fine, the property under test is cross-INVOCATION persistence
        // WITHIN one daemon's lifetime, not cross-TEST persistence. ONE isolation Path for this entire
        // test method, reused across every runMill call below.
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val env = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        fun run(args: List<String>, timeoutMinutes: Long = 25,) = ExternalLauncher.runMill(
            projectDir = projectDir,
            isolation = isolation,
            args = args,
            // Deliberately NO --no-daemon in extraFlags here -- see the class scaladoc.
            timeoutMinutes = timeoutMinutes,
            launcher = launcher,
            extraEnv = env,
        )

        // Invocation 1 -- the daemon starts here; a REAL derivation runs as part of resolving
        // probe.compileClasspath to compile against.
        val compileResult = run(
            listOf("probe.compile"),
        ).requireSuccess("mill probe.compile (Test B, triggers a real derivation)")
        assertTrue(
            compileResult.output.contains("Kettle: derived "),
            "expected ConsumerMain's own banner 'Kettle: derived ' in the compile output -- the " +
                "produced-by-a-subprocess half of the proof is missing:\n${compileResult.output}",
        )

        // Invocation 2 -- SAME isolation object, so the SAME MILL_HOME, so the SAME daemon that JUST
        // performed the derivation above handles this invocation too. Still deliberately no --no-daemon.
        val forkProofResult =
            run(listOf("show", "probe.kettleForkProof"), timeoutMinutes = 15)
                .requireSuccess("mill show probe.kettleForkProof (Test B, same daemon that just derived)")

        val forkProofLine =
            forkProofResult.output.lines().map { it.trim() }.firstOrNull { it.contains("KETTLE-MILL-FORK-PROOF:") }
                ?: error(
                    "no 'KETTLE-MILL-FORK-PROOF:' line found in probe.kettleForkProof output -- the probe " +
                        "task itself may not have run:\n${forkProofResult.output}",
                )

        var verdictYes = true
        val failures = StringBuilder()

        fun fail(message: String) {
            verdictYes = false
            failures.appendLine(message)
        }

        if (!forkProofLine.contains("consumerMain=absent")) {
            // If consumerMain=present, the isolation is genuinely broken under Mill's daemon model --
            // record it (below) and let this assertion FAIL; never downgrade to a recording.
            fail(
                "MANDATORY: 'consumerMain=absent' not found in '$forkProofLine' -- " +
                    "dev.kettle.consumer.ConsumerMain is loadable from the Mill daemon's own classloader " +
                    "in a SECOND invocation, immediately after that SAME daemon performed a real derivation " +
                    "in a FIRST invocation. kettle-mill-plugin must stop leaking the tool coordinate onto a " +
                    "path the daemon's own classloader can reach.",
            )
        }
        if (!forkProofLine.contains("kotlinMetadata=absent")) {
            fail("MANDATORY: 'kotlinMetadata=absent' not found in '$forkProofLine'")
        }
        if (!forkProofLine.contains("consumerSupport=present")) {
            fail(
                "EXPECTED: 'consumerSupport=present' not found in '$forkProofLine' -- kettle-consumer-support " +
                    "is a real compile dependency of kettle-mill-plugin itself and should be loadable",
            )
        }

        // Static source guard: the production plugin must never use an in-process classloader shortcut or
        // a hand-rolled subprocess mechanism (28-02's own acceptance criteria already assert this via a
        // shell-level grep; this is a belt-and-braces in-test re-check against the SAME files, catching a
        // future regression even if someone edits the plan's own shell-level checks away).
        val pluginSrcRoot = MillPluginFixture.pluginDir().resolve("src")
        val scalaFiles = Files.walk(pluginSrcRoot).use { s -> s.filter { it.toString().endsWith(".scala") }.toList() }
        val scalaFileTexts = scalaFiles.associateWith { Files.readString(it) }
        val forbiddenPatterns = listOf("withClassLoader", "createClassLoader", "ProcessBuilder", "Runtime.getRuntime")
        val forbiddenHits =
            scalaFileTexts.flatMap { (path, text) ->
                forbiddenPatterns.filter { text.contains(it) }.map { pattern -> "'$pattern' found in $path" }
            }
        if (forbiddenHits.isNotEmpty()) {
            fail("static guard: forbidden in-process/classloader shortcuts found: $forbiddenHits")
        }

        // Environmental hygiene: shut down the daemon THIS test deliberately started.
        run(listOf("shutdown"), timeoutMinutes = 5).requireSuccess("mill shutdown after Test B")

        val evidenceFile = millEvidenceFile("28-03-mill01-hostile-neighbor.txt")
        val existing =
            if (Files.exists(evidenceFile)) {
                Files.readString(evidenceFile)
            } else {
                "(Test A evidence not found -- Test A may not have run first)\n"
            }

        val section =
            buildString {
                appendLine()
                appendLine(
                    "--- Test B: decisive fork-proof from inside the persistent daemon that already derived a jar ---",
                )
                appendLine("verbatim KETTLE-MILL-FORK-PROOF line:")
                appendLine(forkProofLine)
                appendLine()
                appendLine(
                    "'Kettle: derived ' banner present in probe.compile output: " +
                        compileResult.output.contains("Kettle: derived "),
                )
                appendLine()
                appendLine(
                    "static source guard -- kettle-mill-plugin/src/dev/kettle/mill/*.scala files inspected: " +
                        scalaFiles.joinToString(", ") { it.fileName.toString() },
                )
                appendLine(
                    "forbidden in-process shortcuts found: " +
                        if (forbiddenHits.isEmpty()) "(none)" else forbiddenHits.joinToString("; "),
                )
                appendLine()
                if (!verdictYes) {
                    appendLine("failure detail:")
                    appendLine(failures.toString())
                }
                appendLine(
                    "MILL-01 derivation is a genuine out-of-process fork, even across a persistent daemon: " +
                        if (verdictYes) "PASS" else "FAIL",
                )
            }

        ExternalLauncher.recordMillEvidence(
            "28-03-mill01-hostile-neighbor.txt",
            existing.trimEnd('\n') + "\n" + section,
        )

        assertTrue(
            verdictYes,
            "MILL-01 Test B (decisive fork-proof across a persistent daemon) failed -- see committed evidence:\n$failures",
        )
    }
}

/** `<kettle.millEvidence.dir>/<fileName>` -- read directly (never written to) so Test B can APPEND. */
private fun millEvidenceFile(fileName: String): Path {
    val dir =
        Path.of(
            requireNotNull(System.getProperty(ExternalLauncher.MILL_EVIDENCE_DIR_PROPERTY)) {
                "${ExternalLauncher.MILL_EVIDENCE_DIR_PROPERTY} is not set"
            },
        )
    return dir.resolve(fileName)
}
