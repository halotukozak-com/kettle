package halotukozak.kettle.gradle.spike

import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.io.path.name
import kotlin.streams.asSequence

/**
 * A real, multi-file (4 sources) sbt 1.10.7 consumer with the real
 * `kettle-sbt-plugin` compiles against `com.example:kettle-zincbump-fixture:1.0`, then is re-compiled
 * without clean after a bump to `1.1` in which exactly ONE Kotlin class (`Greeting`) changed. The
 * observable is Zinc's OWN recompile set -- the post-bump `last Compile / compileIncremental` debug log
 * AND a per-source `.tasty`/`.class` mtime diff -- never build success alone, and never
 * transform-cache-invalidation behavior (Pitfall 13). A no-Kettle control leg with the same 4-file layout
 * and the same bump measures Zinc's own baseline, so any extra recompilation on the Kettle leg is
 * attributable to Kettle or to Zinc, on evidence. A no-op re-compile on the Kettle leg (no bump) proves the
 * mtime observable has no false positives. The verdict is COMPUTED and RECORDED, never asserted; only
 * measurement validity is asserted.
 */
@Disabled("needs sbt/Mill/scala-cli launchers that the CI runner lacks; tracked as backlog 999.4")
class SbtZincRecompileSetProbeTest {
    @Test
    @Timeout(value = 45, unit = TimeUnit.MINUTES)
    @Suppress("ktlint:standard:max-line-length")
    fun `Zinc's own recompile set after a one-class dependency bump is measured on a Kettle leg and a no-Kettle control leg`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val pluginRepo = SbtPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo"))
        val v1Jar = Path.of(
            withClue(
                "kettle.zincBumpFixtureV1.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
            ) {
                System.getProperty("kettle.zincBumpFixtureV1.jar").shouldNotBeNull()
            }.substringBefore(File.pathSeparatorChar),
        )
        val v2Jar = Path.of(
            withClue(
                "kettle.zincBumpFixtureV2.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
            ) {
                System.getProperty("kettle.zincBumpFixtureV2.jar").shouldNotBeNull()
            }.substringBefore(File.pathSeparatorChar),
        )
        LocalMavenRepoFixture.publishJar(
            fixtureRepo,
            artifact = "kettle-zincbump-fixture",
            version = "1.0",
            jar = v1Jar,
        )
        LocalMavenRepoFixture.publishJar(
            fixtureRepo,
            artifact = "kettle-zincbump-fixture",
            version = "1.1",
            jar = v2Jar,
        )

        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()

        val kettleProjectDir = Files.createDirectories(temp.resolve("kettle-leg"))
        SbtPluginFixture.writeConsumer(
            projectDir = kettleProjectDir,
            pluginRepo = pluginRepo,
            scalaVersion = scalaVersion,
            buildSbtBody = zincBuildSbtBody(scalaVersion, kotlinVersion, "kettle-zinc-probe", fixtureRepo, "1.0"),
            extraSourceFiles = zincSourceFiles(kettleLeg = true),
        )
        val kettleIsolation = ExternalLauncher.isolationRoot(temp.resolve("kettle-isolation"))
        val kettleExtraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        val controlProjectDir = Files.createDirectories(temp.resolve("control-leg"))
        writeControlConsumer(
            controlProjectDir,
            zincBuildSbtBody(scalaVersion, kotlinVersion, "control-zinc-probe", fixtureRepo, "1.0"),
            zincSourceFiles(kettleLeg = false),
        )
        val controlIsolation = ExternalLauncher.isolationRoot(temp.resolve("control-isolation"))

        // Two SEPARATE project dirs / isolation roots; every runSbt call inside each leg is sequential, and
        // the Kettle leg runs entirely before the control leg starts -- never two sbt invocations at once.
        val kettleLeg = runZincLeg(
            legName = "kettle",
            projectName = "kettle-zinc-probe",
            projectDir = kettleProjectDir,
            isolation = kettleIsolation,
            extraEnv = kettleExtraEnv,
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
            fixtureRepo = fixtureRepo,
            isKettleLeg = true,
        )
        val controlLeg = runZincLeg(
            legName = "control",
            projectName = "control-zinc-probe",
            projectDir = controlProjectDir,
            isolation = controlIsolation,
            extraEnv = emptyMap(),
            scalaVersion = scalaVersion,
            kotlinVersion = kotlinVersion,
            fixtureRepo = fixtureRepo,
            isKettleLeg = false,
        )

        // Measurement-validity assertions ONLY -- never which sources recompiled.
        withClue("kettle leg cpBefore still contains the ORIGINAL fixture jar -- the plugin was not active") {
            kettleLeg.cpBefore.filter { it.endsWith("kettle-zincbump-fixture-1.0.jar") }.shouldBeEmpty()
        }
        val kettleDerivedBefore = findDerivedJar(kettleLeg.cpBefore)
        val kettleDerivedAfter = findDerivedJar(kettleLeg.cpAfter)

        controlLeg.cpBefore shouldExist { it.endsWith("kettle-zincbump-fixture-1.0.jar") }
        controlLeg.cpAfter shouldExist { it.endsWith("kettle-zincbump-fixture-1.1.jar") }

        val derivedJarPathChanged = kettleDerivedBefore.absolutePath != kettleDerivedAfter.absolutePath
        val ledgerTastyBefore = sha256OfEntry(kettleDerivedBefore, "kettle/zincbump/Ledger.tasty")
        val ledgerTastyAfter = sha256OfEntry(kettleDerivedAfter, "kettle/zincbump/Ledger.tasty")
        val greetingTastyBefore = sha256OfEntry(kettleDerivedBefore, "kettle/zincbump/Greeting.tasty")
        val greetingTastyAfter = sha256OfEntry(kettleDerivedAfter, "kettle/zincbump/Greeting.tasty")
        val ledgerIdentical = ledgerTastyBefore == ledgerTastyAfter

        val kettleBumpSet = kettleLeg.bumpRecompiled.toSet()
        val controlBumpSet = controlLeg.bumpRecompiled.toSet()
        val extraVsControl = (kettleBumpSet - controlBumpSet).toList()

        val verdict = when {
            "DirectUser" !in kettleBumpSet -> "NO-GO (under-invalidation)"
            "Independent" in kettleBumpSet || extraVsControl.isNotEmpty() -> "NO-GO (over-invalidation, Kettle-attributable)"
            else -> "GO"
        }

        val header =
            "sbt=${SbtPluginFixture.SBT_1X} scala=$scalaVersion kettle=$kettleVersion kotlin=$kotlinVersion\n\n"

        val evidence = buildString {
            append(header)
            appendLine(renderZincLegEvidence(kettleLeg, kettleProjectDir))
            appendLine()
            appendLine(renderZincLegEvidence(controlLeg, controlProjectDir))
            appendLine()
            appendLine("--- Kettle-leg derived jar comparison (before = 1.0, after = 1.1) ---")
            appendLine("before: ${kettleDerivedBefore.name} (${kettleDerivedBefore.absolutePath})")
            appendLine("after:  ${kettleDerivedAfter.name} (${kettleDerivedAfter.absolutePath})")
            appendLine("Ledger.tasty sha256 before:   $ledgerTastyBefore")
            appendLine("Ledger.tasty sha256 after:    $ledgerTastyAfter")
            appendLine("Greeting.tasty sha256 before: $greetingTastyBefore")
            appendLine("Greeting.tasty sha256 after:  $greetingTastyAfter")
            appendLine()
            appendLine("ZINC-KETTLE-NOOP-RECOMPILED: ${renderNames(kettleLeg.noopRecompiled ?: emptyList())}")
            appendLine("ZINC-KETTLE-BUMP-RECOMPILED: ${renderNames(kettleLeg.bumpRecompiled)}")
            appendLine("ZINC-CONTROL-BUMP-RECOMPILED: ${renderNames(controlLeg.bumpRecompiled)}")
            appendLine("ZINC-KETTLE-EXTRA-VS-CONTROL: ${renderNames(extraVsControl)}")
            appendLine("ZINC-KETTLE-DERIVED-JAR-PATH-CHANGED: ${if (derivedJarPathChanged) "yes" else "no"}")
            appendLine("ZINC-KETTLE-DERIVED-LEDGER-TASTY-IDENTICAL: ${if (ledgerIdentical) "yes" else "no"}")
            appendLine("ZINC-VERDICT: $verdict")
        }
        ExternalLauncher.recordErgonomicsEvidence("57-03-zinc-recompile-set.txt", evidence)
    }
}

/** The 4 consumer sources, shared by both legs' snapshot/name bookkeeping. */
private val ZINC_NAMES = ["DirectUser", "LedgerUser", "TransitiveUser", "Independent"]

private fun renderNames(names: List<String>): String = if (names.isEmpty()) "(none)" else names.joinToString(", ")

private fun zincBuildSbtBody(
    scalaVersion: String,
    kotlinVersion: String,
    projectName: String,
    fixtureRepo: Path,
    fixtureVersion: String,
): String = """
    ThisBuild / scalaVersion := "$scalaVersion"
    name := "$projectName"
    resolvers += "fixture-repo" at "${fixtureRepo.toUri()}"
    libraryDependencies += "com.example" % "kettle-zincbump-fixture" % "$fixtureVersion"
    libraryDependencies += "org.jetbrains.kotlin" % "kotlin-stdlib" % "$kotlinVersion"
    """.trimIndent()

private val KETTLE_DIRECT_USER = """
    package kettle.consumer.zinc

    import kettle.zincbump.Greeting

    object DirectUser {
      def describe: String = {
        Greeting("hi", 1).copy(volume = 2) match {
          case Greeting(text, volume) => text + ":" + volume
        }
      }
    }
""".trimIndent()

private val KETTLE_LEDGER_USER = """
    package kettle.consumer.zinc

    import kettle.zincbump.Ledger

    object LedgerUser {
      def count: Int = {
        Ledger(3) match {
          case Ledger(entries) => entries
        }
      }
    }
""".trimIndent()

private val CONTROL_DIRECT_USER = """
    package kettle.consumer.zinc

    object DirectUser {
      def describe: String = kettle.zincbump.Greeting("hi", 2).render()
    }
""".trimIndent()

private val CONTROL_LEDGER_USER = """
    package kettle.consumer.zinc

    object LedgerUser {
      def count: Int = kettle.zincbump.Ledger(3).total()
    }
""".trimIndent()

private val ZINC_TRANSITIVE_USER = """
    package kettle.consumer.zinc

    object TransitiveUser {
      def run: String = DirectUser.describe + "/done"
    }
""".trimIndent()

private val ZINC_INDEPENDENT = """
    package kettle.consumer.zinc

    object Independent {
      def value: Int = 42
    }
""".trimIndent()

private fun zincSourceFiles(kettleLeg: Boolean): Map<String, String> = mapOf(
    "src/main/scala/kettle/consumer/zinc/DirectUser.scala" to
        if (kettleLeg) KETTLE_DIRECT_USER else CONTROL_DIRECT_USER,
    "src/main/scala/kettle/consumer/zinc/LedgerUser.scala" to
        if (kettleLeg) KETTLE_LEDGER_USER else CONTROL_LEDGER_USER,
    "src/main/scala/kettle/consumer/zinc/TransitiveUser.scala" to ZINC_TRANSITIVE_USER,
    "src/main/scala/kettle/consumer/zinc/Independent.scala" to ZINC_INDEPENDENT,
)

/** Twin of [SbtPluginFixture.writeConsumer] for the control leg: NO `project/plugins.sbt` at all. */
private fun writeControlConsumer(
    projectDir: Path,
    buildSbtBody: String,
    sourceFiles: Map<String, String>,
) {
    Files.createDirectories(projectDir.resolve("project"))
    Files.writeString(projectDir.resolve("project/build.properties"), "sbt.version=${SbtPluginFixture.SBT_1X}\n")
    Files.writeString(projectDir.resolve("build.sbt"), buildSbtBody.trimEnd() + "\n")
    sourceFiles.forEach { (relativePath, content) ->
        val file = projectDir.resolve(relativePath)
        Files.createDirectories(file.parent)
        Files.writeString(file, content.trimEnd() + "\n")
    }
}

/** One `.tasty`/`.class` mtime pair per consumer source, nanosecond precision. */
private class ZincFileSnapshot(
    val name: String,
    val tastyNanos: Long,
    val classNanos: Long,
)

/** The single `classes` dir under `target/scala-<binary-version>` -- found rather than hard-coded (the
 *  scala-version-suffixed segment is derived from `scalaBinaryVersion`, not the literal `scalaVersion`
 *  string). */
private fun findClassesDir(projectDir: Path): Path {
    val targetDir = projectDir.resolve("target")
    val scalaDirs = Files.list(targetDir).use { stream ->
        stream.asSequence().filter { Files.isDirectory(it) && it.name.startsWith("scala-") }.toList()
    }
    withClue("expected exactly one target/scala-* dir under $targetDir") {
        scalaDirs shouldHaveSize 1
    }
    return scalaDirs.single().resolve("classes")
}

private fun snapshotZincFiles(classesDir: Path, names: List<String>): List<ZincFileSnapshot> = names.map { name ->
    val tasty = classesDir.resolve("kettle/consumer/zinc/$name.tasty")
    val clazz = classesDir.resolve("kettle/consumer/zinc/$name\$.class")
    withClue("the measurement itself is broken") {
        tasty.shouldExist()
        clazz.shouldExist()
    }
    ZincFileSnapshot(
        name,
        Files.getLastModifiedTime(tasty).to(TimeUnit.NANOSECONDS),
        Files.getLastModifiedTime(clazz).to(TimeUnit.NANOSECONDS),
    )
}

private fun recompiledZincNames(before: List<ZincFileSnapshot>, after: List<ZincFileSnapshot>): List<String> = before
    .zip(after)
    .filter { (b, a) -> b.tastyNanos != a.tastyNanos || b.classNanos != a.classNanos }
    .map { it.first.name }

/** Lines from Zinc's own `last Compile / compileIncremental` debug replay that name what it invalidated,
 *  what it decided to (re)compile, and how it classified the changed dependency. */
private fun extractZincLog(output: String): List<String> {
    val markers = ["Invalidat", "invalidat", "source changes", "compiling", "Library", "library", "binary"]
    return output.lines().filter { line -> markers.any { it in line } }
}

private class ZincLegResult(
    val legName: String,
    val buildSbtV1: String,
    val buildSbtV2: String,
    val baselineResult: LaunchResult,
    val noopResult: LaunchResult?,
    val bumpResult: LaunchResult,
    val cpBefore: List<String>,
    val cpAfter: List<String>,
    val snapshotBaseline: List<ZincFileSnapshot>,
    val snapshotAfterNoop: List<ZincFileSnapshot>?,
    val snapshotFinal: List<ZincFileSnapshot>,
    val noopRecompiled: List<String>?,
    val bumpRecompiled: List<String>,
    val zincLog: List<String>,
)

private fun runZincLeg(
    legName: String,
    projectName: String,
    projectDir: Path,
    isolation: Path,
    extraEnv: Map<String, String>,
    scalaVersion: String,
    kotlinVersion: String,
    fixtureRepo: Path,
    isKettleLeg: Boolean,
): ZincLegResult {
    fun sbt(commands: List<String>) = ExternalLauncher.runSbt(
        projectDir,
        isolation,
        commands,
        timeoutMinutes = 25,
        extraEnv = extraEnv,
    )

    val buildSbtV1 = Files.readString(projectDir.resolve("build.sbt"))

    val baselineResult = sbt(["export Compile / fullClasspath", "compile"])
        .requireSuccess("$legName leg: sbt export Compile / fullClasspath, compile @ 1.0")
    val cpBefore = extractClasspathLine(baselineResult.output)
    val classesDir = findClassesDir(projectDir)
    val snapshotBaseline = snapshotZincFiles(classesDir, ZINC_NAMES)

    var noopResult: LaunchResult? = null
    var noopRecompiled: List<String>? = null
    var snapshotAfterNoop: List<ZincFileSnapshot>? = null
    var latestSnapshot = snapshotBaseline
    if (isKettleLeg) {
        Thread.sleep(1500)
        noopResult = sbt(["compile"]).requireSuccess("$legName leg: no-op sbt compile @ 1.0 (false-positive control)")
        snapshotAfterNoop = snapshotZincFiles(classesDir, ZINC_NAMES)
        noopRecompiled = recompiledZincNames(snapshotBaseline, snapshotAfterNoop)
        latestSnapshot = snapshotAfterNoop
    }

    Files.writeString(
        projectDir.resolve("build.sbt"),
        zincBuildSbtBody(scalaVersion, kotlinVersion, projectName, fixtureRepo, "1.1").trimEnd() + "\n",
    )
    val buildSbtV2 = Files.readString(projectDir.resolve("build.sbt"))
    Thread.sleep(1500)
    val bumpResult = sbt(["export Compile / fullClasspath", "compile", "last Compile / compileIncremental"])
        .requireSuccess("$legName leg: sbt export/compile/last-compileIncremental @ 1.1 (bump)")
    val cpAfter = extractClasspathLine(bumpResult.output)
    val snapshotFinal = snapshotZincFiles(classesDir, ZINC_NAMES)
    val bumpRecompiled = recompiledZincNames(latestSnapshot, snapshotFinal)
    val zincLog = extractZincLog(bumpResult.output)

    return ZincLegResult(
        legName = legName,
        buildSbtV1 = buildSbtV1,
        buildSbtV2 = buildSbtV2,
        baselineResult = baselineResult,
        noopResult = noopResult,
        bumpResult = bumpResult,
        cpBefore = cpBefore,
        cpAfter = cpAfter,
        snapshotBaseline = snapshotBaseline,
        snapshotAfterNoop = snapshotAfterNoop,
        snapshotFinal = snapshotFinal,
        noopRecompiled = noopRecompiled,
        bumpRecompiled = bumpRecompiled,
        zincLog = zincLog,
    )
}

/** The derived (TASTY-carrying) jar entry: contains BOTH `kettle/zincbump/Greeting.class` and a `.tasty`
 *  entry -- mirrors [SbtPluginSubstitutionTest]'s own derived-jar identification, scoped to this fixture. */
private fun findDerivedJar(cp: List<String>): File {
    val candidates = cp
        .filter { it.endsWith(".jar") }
        .map { File(it) }
        .filter { f ->
            f.isFile &&
                ZipFile(f).use { zip ->
                    val names = zip.names
                    "kettle/zincbump/Greeting.class" in names && names.any { it.endsWith(".tasty") }
                }
        }
    withClue("expected exactly one derived (TASTY-carrying) jar -- full classpath: $cp") {
        candidates shouldHaveSize 1
    }
    return candidates.single()
}

private fun sha256OfEntry(jar: File, entryName: String): String = ZipFile(jar).use { zip ->
    val bytes = withClue("no entry $entryName in $jar") { zip.getBytes(entryName).shouldNotBeNull() }
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

private fun renderZincSnapshotTable(
    title: String,
    before: List<ZincFileSnapshot>,
    after: List<ZincFileSnapshot>,
): String = buildString {
    appendLine(title)
    appendLine("name            before(tasty ns, class ns)          after(tasty ns, class ns)           changed")
    before.zip(after).forEach { (b, a) ->
        val changed = b.tastyNanos != a.tastyNanos || b.classNanos != a.classNanos
        appendLine(
            "${b.name.padEnd(15)} ${(b.tastyNanos.toString() + "," + b.classNanos).padEnd(36)} " +
                "${(a.tastyNanos.toString() + "," + a.classNanos).padEnd(36)} $changed",
        )
    }
}

private fun renderZincLegEvidence(leg: ZincLegResult, projectDir: Path): String = buildString {
    appendLine("=== ${leg.legName} leg ===")
    appendLine("--- build.sbt @ 1.0 ---")
    appendLine(leg.buildSbtV1)
    appendLine("--- build.sbt @ 1.1 ---")
    appendLine(leg.buildSbtV2)
    ZINC_NAMES.forEach { name ->
        val source = Files.readString(projectDir.resolve("src/main/scala/kettle/consumer/zinc/$name.scala"))
        appendLine("--- src/main/scala/kettle/consumer/zinc/$name.scala ---")
        appendLine(source)
    }
    appendLine("--- baseline @ 1.0: ${leg.baselineResult.command.joinToString(" ")} ---")
    appendLine(leg.baselineResult.output)
    leg.noopResult?.let {
        appendLine("--- no-op false-positive control: ${it.command.joinToString(" ")} ---")
        appendLine(it.output)
    }
    appendLine("--- bump to 1.1: ${leg.bumpResult.command.joinToString(" ")} ---")
    appendLine(leg.bumpResult.output)
    if (leg.snapshotAfterNoop != null) {
        appendLine(
            renderZincSnapshotTable(
                "--- no-op snapshot (baseline vs after no-op compile) ---",
                leg.snapshotBaseline,
                leg.snapshotAfterNoop,
            ),
        )
    }
    appendLine(
        renderZincSnapshotTable(
            "--- bump snapshot (${if (leg.snapshotAfterNoop != null) "after no-op" else "baseline"} vs after bump) ---",
            leg.snapshotAfterNoop ?: leg.snapshotBaseline,
            leg.snapshotFinal,
        ),
    )
    appendLine("--- zincLog (lines containing Invalidat/invalidat/source changes/compiling/Library/library/binary) ---")
    leg.zincLog.forEach { appendLine(it) }
    appendLine()
    appendLine("cpBefore:")
    leg.cpBefore.forEach { appendLine(it) }
    appendLine("cpAfter:")
    leg.cpAfter.forEach { appendLine(it) }
}
