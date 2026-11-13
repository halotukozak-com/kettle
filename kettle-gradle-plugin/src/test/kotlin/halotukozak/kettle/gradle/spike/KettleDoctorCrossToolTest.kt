package halotukozak.kettle.gradle.spike

import halotukozak.kettle.consumer.support.KettleDoctorReport
import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import org.gradle.testkit.runner.GradleRunner
import org.gradle.util.GradleVersion
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * The real three-tool proof for ROADMAP SC4: Gradle, sbt and Mill each report the SAME
 * would-substitute/would-skip decisions and cache status, for the SAME real dependency set (the
 * dataenum fixture jar + kotlin-stdlib), all rendered through the one shared [KettleDoctorReport] --
 * never a per-tool reimplementation of the decision or the line format.
 */
@Disabled("needs sbt/Mill/scala-cli launchers that the CI runner lacks; tracked as backlog 999.4")
class KettleDoctorCrossToolTest {
    private val rowPattern = Regex(KettleDoctorReport.ROW_PATTERN)

    @Test
    @Timeout(value = 45, unit = TimeUnit.MINUTES)
    fun `gradle, sbt and mill print an identical-shaped kettle doctor report for the same real dependencies`(
        @TempDir temp: Path,
    ) {
        // The sbt launcher is the ONLY genuinely-optional dependency here -- Mill self-bootstraps its
        // own pinned launcher via MillPluginFixture.millLauncher(), never falling back to a skip.
        val sbtLauncher = ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)
        val millLauncher = MillPluginFixture.millLauncher()

        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()
        val stdlibCoordinate = "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"

        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }

        // --- Gradle -----------------------------------------------------------------------------
        val gradleDir = Files.createDirectories(temp.resolve("gradle"))
        KettleConsumerSampleProject.write(gradleDir, extraImplementationCoordinates = [stdlibCoordinate])
        val gradleResult = GradleRunner
            .create()
            .withProjectDir(gradleDir.toFile())
            .withArguments(*ciMirrorArgs, "kettleDoctor", "--stacktrace")
            .forwardOutput()
            .build()
        gradleResult shouldHaveSucceeded ":kettleDoctor"
        val gradleRun = DoctorRun("gradle", "gradle", gradleResult.output)

        // --- sbt --------------------------------------------------------------------------------
        val sbtPluginRepo = SbtPluginFixture.publishOnce()
        val sbtDir = Files.createDirectories(temp.resolve("sbt"))
        SbtPluginFixture.writeDataEnumConsumer(
            projectDir = sbtDir,
            pluginRepo = sbtPluginRepo,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )
        val sbtIsolation = ExternalLauncher.isolationRoot(temp.resolve("sbt-isolation"))
        val sbtCacheDir = temp.resolve("sbt-cache")
        val sbtEnv = mapOf("KETTLE_CACHE_DIR" to sbtCacheDir.toString())

        // Three SEPARATE, SEQUENTIAL sbt invocations sharing ONE isolation root -- never two at once.
        val sbtDoctor1 = ExternalLauncher
            .runSbt(sbtDir, sbtIsolation, ["kettleDoctor"], timeoutMinutes = 30, extraEnv = sbtEnv)
            .requireSuccess("sbt kettleDoctor (before compile)")
        val sbtCacheJarsAfterDoctor1 = jarsUnder(sbtCacheDir)
        val sbtCompile = ExternalLauncher
            .runSbt(sbtDir, sbtIsolation, ["compile"], timeoutMinutes = 30, extraEnv = sbtEnv)
            .requireSuccess("sbt compile")
        val sbtDoctor2 = ExternalLauncher
            .runSbt(sbtDir, sbtIsolation, ["kettleDoctor"], timeoutMinutes = 30, extraEnv = sbtEnv)
            .requireSuccess("sbt kettleDoctor (after compile)")

        val sbtRun1 = DoctorRun("sbt", "sbt (before compile)", sbtDoctor1.output)
        val sbtRun2 = DoctorRun("sbt", "sbt (after compile)", sbtDoctor2.output)

        // --- Mill -------------------------------------------------------------------------------
        val millPublish = MillPluginFixture.publishOnce()
        val millDir = Files.createDirectories(temp.resolve("mill"))
        MillPluginFixture.writeDataEnumConsumer(
            projectDir = millDir,
            pluginRepo = millPublish.repo,
            publishedCoordinate = millPublish.coordinate,
            fixtureRepo = fixtureRepo,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
        )
        val millIsolation = ExternalLauncher.isolationRoot(temp.resolve("mill-isolation"))
        val millCacheDir = temp.resolve("mill-cache")
        val millEnv = mapOf("KETTLE_CACHE_DIR" to millCacheDir.toString())

        fun runMill(args: List<String>) = ExternalLauncher.runMill(
            projectDir = millDir,
            isolation = millIsolation,
            args = args,
            extraFlags = ["--no-daemon"],
            timeoutMinutes = 30,
            launcher = millLauncher,
            extraEnv = millEnv,
        )

        // Three SEPARATE, SEQUENTIAL Mill invocations sharing ONE isolation root -- never two at once.
        val millDoctor1 = runMill(["probe.kettleDoctor"]).requireSuccess("mill probe.kettleDoctor (before compile)")
        val millCacheJarsAfterDoctor1 = jarsUnder(millCacheDir)
        val millCompile = runMill(["probe.compile"]).requireSuccess("mill probe.compile")
        val millDoctor2 = runMill(["probe.kettleDoctor"]).requireSuccess("mill probe.kettleDoctor (after compile)")

        val millRun1 = DoctorRun("mill", "mill (before compile)", millDoctor1.output)
        val millRun2 = DoctorRun("mill", "mill (after compile)", millDoctor2.output)

        val allRuns = [gradleRun, sbtRun1, sbtRun2, millRun1, millRun2]

        // (a) exactly one header per scope, correct tool name, on every doctor run.
        allRuns.forAll(::assertHeaders)

        // (b) every kettle-doctor row line, from every tool, matches the shared ROW_PATTERN.
        allRuns.forAll(::assertRowsMatchPattern)

        // (c) same DECISION for the fixture jar and kotlin-stdlib, on all three tools, both scopes;
        // (d) cache status: Gradle always TOOL_MANAGED, sbt/Mill MISS before compile, HIT after,
        //     kotlin-stdlib always NOT_APPLICABLE.
        for (scope in ["compile", "runtime"]) {
            val fixtureRows = mapOf(
                "gradle" to gradleRun.rowFor(scope, "kettle-dataenum-fixture"),
                "sbt (before compile)" to sbtRun1.rowFor(scope, "kettle-dataenum-fixture"),
                "sbt (after compile)" to sbtRun2.rowFor(scope, "kettle-dataenum-fixture"),
                "mill (before compile)" to millRun1.rowFor(scope, "kettle-dataenum-fixture"),
                "mill (after compile)" to millRun2.rowFor(scope, "kettle-dataenum-fixture"),
            )
            withClue("[$scope] fixture rows: $fixtureRows") {
                fixtureRows.mapValues { (_, row) -> decisionOf(row) } shouldBe
                    fixtureRows.mapValues { "WOULD_SUBSTITUTE" }
                fixtureRows.mapValues { (_, row) -> cacheOf(row) } shouldBe
                    mapOf(
                        "gradle" to "TOOL_MANAGED",
                        "sbt (before compile)" to "MISS",
                        "sbt (after compile)" to "HIT",
                        "mill (before compile)" to "MISS",
                        "mill (after compile)" to "HIT",
                    )
            }

            val stdlibRows = mapOf(
                "gradle" to gradleRun.rowFor(scope, "kotlin-stdlib-"),
                "sbt" to sbtRun1.rowFor(scope, "kotlin-stdlib-"),
                "mill" to millRun1.rowFor(scope, "kotlin-stdlib-"),
            )
            withClue("[$scope] stdlib rows: $stdlibRows") {
                stdlibRows.mapValues { (_, row) -> decisionOf(row) } shouldBe
                    stdlibRows.mapValues { "WOULD_SKIP_KOTLIN_RUNTIME" }
                stdlibRows.mapValues { (_, row) -> cacheOf(row) } shouldBe
                    stdlibRows.mapValues { "NOT_APPLICABLE" }
            }
        }

        // (e) the FIRST sbt/Mill doctor run derived nothing: empty cache dir, no derivation banner.
        sbtCacheJarsAfterDoctor1.shouldBeEmpty()
        millCacheJarsAfterDoctor1.shouldBeEmpty()
        sbtDoctor1.output shouldNotContain "Kettle: deriving"
        sbtDoctor1.output shouldNotContain "Kettle: derived "
        millDoctor1.output shouldNotContain "Kettle: deriving"
        millDoctor1.output shouldNotContain "Kettle: derived "

        // Every assertion above passed -- only now is the evidence file written, ending with the
        // DOCTOR-SHAPE-IDENTICAL banner the acceptance criteria greps for.
        val header = "date=${Instant.now()} gradle=${GradleVersion.current().version} " +
            "sbt=${SbtPluginFixture.SBT_1X} mill=${MillPluginFixture.MILL_VERSION} scala=$scalaVersion " +
            "kotlin=$kotlinVersion kettle=$kettleVersion sbtLauncher=$sbtLauncher millLauncher=$millLauncher\n\n"

        val comparisonTable = buildComparisonTable(gradleRun, sbtRun1, sbtRun2, millRun1, millRun2)

        val evidence = buildString {
            append(header)
            appendLine("--- gradle kettleDoctor output ---")
            appendLine(gradleResult.output)
            appendLine()
            appendLine("--- sbt kettleDoctor output (before compile, cache=MISS expected) ---")
            appendLine(sbtDoctor1.output)
            appendLine()
            appendLine("--- sbt compile output ---")
            appendLine(sbtCompile.output)
            appendLine()
            appendLine("--- sbt kettleDoctor output (after compile, cache=HIT expected) ---")
            appendLine(sbtDoctor2.output)
            appendLine()
            appendLine("--- mill probe.kettleDoctor output (before compile, cache=MISS expected) ---")
            appendLine(millDoctor1.output)
            appendLine()
            appendLine("--- mill probe.compile output ---")
            appendLine(millCompile.output)
            appendLine()
            appendLine("--- mill probe.kettleDoctor output (after compile, cache=HIT expected) ---")
            appendLine(millDoctor2.output)
            appendLine()
            appendLine("--- comparison table (tool x scope x file -> decision/cache) ---")
            append(comparisonTable)
            appendLine()
            appendLine("DOCTOR-SHAPE-IDENTICAL: yes")
        }

        val evidenceFile = Path.of("build/doctor-evidence/58-06-doctor-cross-tool.txt")
        Files.createDirectories(evidenceFile.parent)
        Files.writeString(evidenceFile, evidence)
    }

    // --- shared assertions ------------------------------------------------------------------------

    private fun assertHeaders(run: DoctorRun) {
        withClue("[${run.label}] headers in output:\n${run.output}") {
            run.headers shouldHaveSize 2
            ["compile", "runtime"].forAll { scope -> run.headers.count { "scope=$scope" in it } shouldBe 1 }
            run.headers.forAll { it shouldContain "tool=${run.tool}" }
        }
    }

    private fun assertRowsMatchPattern(run: DoctorRun) {
        withClue("[${run.label}] kettle-doctor rows in output:\n${run.output}") {
            run.rows.shouldNotBeEmpty()
            run.rows.forAll { it shouldMatch rowPattern }
        }
    }

    private fun decisionOf(row: String): String = row.split(" | ")[3]

    private fun cacheOf(row: String): String = row.split(" | ")[4].removePrefix("cache=")

    private fun buildComparisonTable(
        gradleRun: DoctorRun,
        sbtRun1: DoctorRun,
        sbtRun2: DoctorRun,
        millRun1: DoctorRun,
        millRun2: DoctorRun,
    ): String = buildString {
        for (scope in ["compile", "runtime"]) {
            appendLine(comparisonRow("gradle", scope, "fixture", gradleRun.rowFor(scope, "kettle-dataenum-fixture")))
            appendLine(comparisonRow("gradle", scope, "stdlib", gradleRun.rowFor(scope, "kotlin-stdlib-")))
            appendLine(
                comparisonRow(
                    "sbt",
                    scope,
                    "fixture(pre-compile)",
                    sbtRun1.rowFor(scope, "kettle-dataenum-fixture"),
                ),
            )
            appendLine(
                comparisonRow(
                    "sbt",
                    scope,
                    "fixture(post-compile)",
                    sbtRun2.rowFor(scope, "kettle-dataenum-fixture"),
                ),
            )
            appendLine(comparisonRow("sbt", scope, "stdlib", sbtRun1.rowFor(scope, "kotlin-stdlib-")))
            appendLine(
                comparisonRow(
                    "mill",
                    scope,
                    "fixture(pre-compile)",
                    millRun1.rowFor(scope, "kettle-dataenum-fixture"),
                ),
            )
            appendLine(
                comparisonRow(
                    "mill",
                    scope,
                    "fixture(post-compile)",
                    millRun2.rowFor(scope, "kettle-dataenum-fixture"),
                ),
            )
            appendLine(comparisonRow("mill", scope, "stdlib", millRun1.rowFor(scope, "kotlin-stdlib-")))
        }
    }

    private fun comparisonRow(
        tool: String,
        scope: String,
        label: String,
        row: String,
    ): String = "%-6s %-8s %-22s decision=%-27s cache=%s".format(tool, scope, label, decisionOf(row), cacheOf(row))

    private fun jarsUnder(dir: Path): List<Path> = if (Files.isDirectory(dir)) {
        Files.walk(dir).use { stream -> stream.filter { it.toString().endsWith(".jar") }.toList() }
    } else {
        []
    }
}

/**
 * One doctor invocation's parsed output: [rows]/[headers] are extracted by locating
 * [KettleDoctorReport.LINE_PREFIX] within each line (dropping any tool-specific prefix -- sbt's
 * `[info] `, Mill's `[<taskId>] `) and keeping everything from there on, verbatim.
 */
private class DoctorRun(
    val tool: String,
    val label: String,
    val output: String
) {
    private val prefixedLines: List<String> = output.lines().mapNotNull { line ->
        val idx = line.indexOf(KettleDoctorReport.LINE_PREFIX)
        if (idx < 0) null else line.substring(idx)
    }

    val headers: List<String> = prefixedLines.filter { it.startsWith("${KettleDoctorReport.LINE_PREFIX}:") }
    val rows: List<String> = prefixedLines.filter { it.startsWith("${KettleDoctorReport.LINE_PREFIX} |") }

    /** The unique row for [scope] whose file field starts with [fileNamePrefix] (e.g. the fixture jar's
     *  name or `kotlin-stdlib-`) -- doctor always reports the ORIGINAL file name, substituted or not. */
    fun rowFor(scope: String, fileNamePrefix: String): String {
        val matches = rows.filter { row ->
            val fields = row.split(" | ")
            fields.size >= 3 && fields[1] == "scope=$scope" && fields[2].startsWith(fileNamePrefix)
        }
        withClue(
            {
                "[$label] expected exactly one scope=$scope row starting with '$fileNamePrefix', found " +
                    "${matches.size}: $matches\nfull output:\n$output"
            },
        ) {
            matches shouldHaveSize 1
        }
        return matches.single()
    }
}
