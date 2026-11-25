package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.ciSeededCoursierEnv
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.Timeout
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Measurement spike (no product change): can a plain scala-cli project consume a Kotlin library derived by
 * Kettle WITHOUT the `scala-cli export --sbt|--mill` redirect? scala-cli has no post-resolution extension
 * point, so the derive step is an explicit, separate `ConsumerMain` invocation (the build-tool-free entry
 * point of `DerivedJarAssembler`) and scala-cli's own levers carry the result:
 *
 *  - A: `//> using jar <derived>.jar` (or `--extra-jar`) with the original Kotlin jar removed from the graph.
 *  - B: the derived jar published to a `file://` Maven repo under DIFFERENT coordinates
 *    (`kettle.derived:<artifact>:<version>`), consumed with `//> using repository` + `//> using dep`.
 *
 * Libraries: Arrow core (`io.arrow-kt:arrow-core-jvm:2.2.3`, the library of `ArrowConsumerProofTest` and the
 * `arrow-either-swap` consumer fixture; its graph already carries arrow-atomic, arrow-annotations,
 * arrow-exception-utils and kotlin-stdlib) and Arrow FX coroutines (`io.arrow-kt:arrow-fx-coroutines-jvm:2.2.3`,
 * whose graph adds arrow-core, arrow-autoclose and kotlinx-coroutines-core: a Kotlin library chain in which a
 * TASTY-only construct from the transitive library (`Either.Left(..)` patterns) is used through the top one).
 *
 * Every scenario runs `scala-cli compile --print-classpath` (compile + the resolved classpath) and then
 * `scala-cli run`, against an isolated `SCALA_CLI_HOME` / `COURSIER_CACHE`, and the full per-scenario record
 * (directives, classpath, duplicate-class count, outputs) is written to the scala-cli evidence directory.
 * Outcomes are recorded, never asserted, unless noted: a NO-GO is a valid measurement.
 *
 * RESULT: derive step (ConsumerMain, one JVM start included): arrow-core 1371 ms, arrow-fx-coroutines 1501 ms.
 * RESULT: arrow-core-jvm 2.2.3: 164 classes / 746946 bytes plain -> 222 classes / 843811 bytes derived, 43 `.tasty`
 *   entries, patched=26 created=0 backed=68 skipped=4 (four `reified` try/catch members, as in the Arrow proof).
 *   arrow-fx-coroutines-jvm 2.2.3: 462 -> 495 classes, 23 `.tasty`, patched=11 backed=32 skipped=0.
 * RESULT: no derived entry mentions `halotukozak/kettle` (every entry of both derived jars scanned: 0 hits); every variant that
 *   passes ran on a classpath WITHOUT any Kettle jar: the derived jar needs no Kettle runtime on the classpath.
 * RESULT: control (plain Arrow dependency) fails: "Either.Left cannot be used as an extractor in a pattern because
 *   it lacks an unapply or unapplySeq method"; the same source compiles and prints KETTLE-SCALACLI-ARROW=99 below.
 * RESULT: A1 `//> using jar <derived>` with the original `//> using dep io.arrow-kt:arrow-core-jvm` still declared:
 *   FAILS with the control's error (the original wins; all 164 derived-jar classes duplicate the original's).
 *   `--extra-jar` on the command line behaves identically (FAILS).
 * RESULT: A3 `//> using dep io.arrow-kt:arrow-core-jvm:2.2.3,exclude=io.arrow-kt%arrow-core-jvm` plus the jar: FAILS;
 *   a coursier `exclude=` removes TRANSITIVE artifacts only, never the dependency it is attached to. `//> using exclude`
 *   and `--exclude` are source-file excludes, not dependency excludes.
 * RESULT: A2 derived jar via `//> using jar`, NO arrow-core dep, the 4 other graph jars (arrow-atomic-jvm,
 *   arrow-annotations-jvm, arrow-exception-utils-jvm, kotlin-stdlib) listed by hand as `//> using jar`: compiles in
 *   1898 ms, runs (2006 ms) and prints KETTLE-SCALACLI-ARROW=99; 0 duplicate class names on the classpath. GO, but the
 *   user must flatten the transitive graph by hand.
 * RESULT: chain A-exclude: `//> using dep io.arrow-kt:arrow-fx-coroutines-jvm:2.2.3,exclude=io.arrow-kt%arrow-core-jvm`
 *   plus `//> using jar <derived arrow-core>`: compiles, runs, KETTLE-SCALACLI-ARROW=99, 0 duplicates, 10 jars. The
 *   exclude lever works for a Kotlin library that is a TRANSITIVE dependency, keeping the rest of the graph automatic.
 * RESULT: chain A-both: derived fx + derived core as `//> using jar`, the other 7 graph jars by hand: compiles, runs,
 *   KETTLE-SCALACLI-FX=99,completed, 0 duplicates, 11 jars.
 * RESULT: B1 `//> using repository file://<repo>` + `//> using dep kettle.derived:arrow-core-jvm:2.2.3` with the
 *   original POM copied (Gradle-metadata marker comment removed, no `.module` file): compiles (2127 ms), runs, prints
 *   KETTLE-SCALACLI-ARROW=99; transitives (atomic, annotations, exception-utils, kotlin-stdlib) resolve automatically
 *   from Central, 0 duplicates, no original arrow-core on the classpath. GO.
 * RESULT: B-chain-1 only arrow-fx-coroutines-jvm derived and published (its POM still names the plain
 *   io.arrow-kt:arrow-core-jvm): FAILS with the control's error: the plain transitive arrow-core is on the classpath,
 *   so every Kotlin library on the path to a TASTY-only construct must be derived too.
 * RESULT: B-chain-2 both derived, both POMs rewritten to `kettle.derived` (original POM with the
 *   `<groupId>io.arrow-kt</groupId><artifactId>X</artifactId>` pairs of derived artifacts swapped): compiles, runs,
 *   KETTLE-SCALACLI-FX=99,completed, 0 duplicates, 11 jars, kotlin-stdlib exactly once. GO.
 * RESULT: scala-cli still queries Maven Central for `kettle/derived/<artifact>/maven-metadata.xml` (404, harmless,
 *   visible in the output): `//> using repository` ADDS a repository, it does not scope one to a group. A group id
 *   that someone could register on Central would be resolved from there; B needs a group the user controls.
 * RESULT: `scala-cli setup-ide` + a real BSP session (`bsp` argv from `.bsp/scala-cli.json`, `build/initialize`,
 *   `workspace/buildTargets`, `buildTarget/scalacOptions`) over B1: the target classpath carries the derived
 *   arrow-core-jvm (TASTY-carrying) and no original arrow-core. Metals reads exactly that classpath; only the
 *   classpath was observed, no editor was driven. A directive-driven A2/A-exclude project changes the same classpath.
 * RESULT: the derive step prints `Kettle: halotukozak.kettle.metadata.MetadataDiagnostic@<hash>` for each front-end
 *   diagnostic (9 for arrow-fx-coroutines, 10 for arrow-core): no readable message, an observation for a later fix.
 * RESULT: scala-cli 1.16.0, Scala 3.9.0 (the scalaOracle version), `--server=false`; isolated SCALA_CLI_HOME and
 *   COURSIER_CACHE; the scala-cli Bloop daemon fails to start when the isolation path is over ~100 characters
 *   (a macOS temp dir), so the test roots itself under /tmp.
 * Minimal user recipe (as measured): 1. resolve the original classpath (`scala-cli compile --print-classpath`);
 *   2. `java -cp <kettle-consumer tool classpath> halotukozak.kettle.consumer.ConsumerMain <plain.jar> <out.jar>
 *   <every classpath jar>...` for each Kotlin jar on the path to a TASTY-only construct; 3a. A: `//> using jar` per
 *   derived jar plus either a `,exclude=<org>%<name>` on the parent dependency (transitive case) or the whole graph by
 *   hand (direct case); 3b. B: publish each derived jar with its POM rewritten to `kettle.derived` into a
 *   `file://` repo, `//> using repository` and `//> using dep kettle.derived:<artifact>:<version>`.
 */
@Tag("external-launcher")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ScalaCliDerivedJarProbeTest {
    private lateinit var root: Path
    private lateinit var isolation: Path
    private lateinit var seededEnv: Map<String, String>
    private lateinit var scalaVersion: String
    private lateinit var kettleVersion: String
    private lateinit var toolClasspath: List<Path>

    private lateinit var coreOriginalClasspath: List<String>
    private lateinit var fxOriginalClasspath: List<String>
    private lateinit var coreDerived: DerivedResult
    private lateinit var fxDerived: DerivedResult

    private class DerivedResult(
        val original: Path,
        val jar: Path,
        val output: String,
        val exitCode: Int,
        val millis: Long,
    )

    private class Scenario(
        val name: String,
        val directives: List<String>,
        val compile: LaunchResult,
        val run: LaunchResult?,
        val classpath: List<String>,
        val compileMillis: Long,
        val runMillis: Long,
    ) {
        val compiled: Boolean get() = compile.succeeded
        val ran: Boolean get() = run?.succeeded == true
    }

    @BeforeAll
    fun setUp() {
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SCALA_CLI_LAUNCHER_PROPERTY)
        // Short root on purpose: scala-cli's Bloop daemon binds a unix-domain socket under SCALA_CLI_HOME, and a
        // socket path over ~100 characters (macOS temp dirs get there) makes the server fail to start.
        root =
            Files.createTempDirectory(
                Path.of("/tmp").takeIf(Files::isDirectory) ?: Path.of(System.getProperty("java.io.tmpdir")),
                "ksc",
            )
        isolation = ExternalLauncher.isolationRoot(root.resolve("isolation"))
        seededEnv = ciSeededCoursierEnv(isolation)
        scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()
        val testRepo = Path.of(System.getProperty("kettle.testRepo").shouldNotBeNull())
        toolClasspath = ConsumerToolClasspathResolver.resolve(root.resolve("tool-probe"), testRepo, kettleVersion)

        coreOriginalClasspath = originalClasspath("core", "io.arrow-kt:arrow-core-jvm:$ARROW_VERSION")
        fxOriginalClasspath = originalClasspath("fx", "io.arrow-kt:arrow-fx-coroutines-jvm:$ARROW_VERSION")
        coreDerived =
            derive(coreOriginalClasspath.single { jarName(it).startsWith("arrow-core-jvm-") }, coreOriginalClasspath)
        fxDerived =
            derive(
                fxOriginalClasspath.single { jarName(it).startsWith("arrow-fx-coroutines-jvm-") },
                fxOriginalClasspath,
            )
    }

    @AfterAll
    fun tearDown() {
        root.toFile().deleteRecursively()
    }

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `control and variant A -- derived jar added with using jar or extra-jar`() {
        val evidence = StringBuilder()
        evidence.header()

        val control =
            scenario(
                "control: plain Arrow, no Kettle",
                ["//> using dep io.arrow-kt:arrow-core-jvm:$ARROW_VERSION"],
                CORE_SOURCE,
            )
        evidence.record(control)
        withClue("the plain Arrow dependency compiled a TASTY-only construct -- the whole probe would prove nothing") {
            control.compiled.shouldBeFalse()
        }

        val a1 = scenario(
            "A1: using jar <derived> + original arrow-core dep still present (no exclusion)",
            ["//> using dep io.arrow-kt:arrow-core-jvm:$ARROW_VERSION", "//> using jar ${coreDerived.jar}"],
            CORE_SOURCE,
        )
        evidence.record(a1)

        val a1Cli = scenario(
            "A1-cli: --extra-jar <derived> + original arrow-core dep still present",
            ["//> using dep io.arrow-kt:arrow-core-jvm:$ARROW_VERSION"],
            CORE_SOURCE,
            extraArgs = ["--extra-jar", coreDerived.jar.toString()],
        )
        evidence.record(a1Cli)

        val transitives =
            coreOriginalClasspath.filter {
                jarName(it).let { n ->
                    n.startsWith("arrow-") &&
                        !n.startsWith("arrow-core-jvm-")
                }
            } +
                coreOriginalClasspath.filter { jarName(it).startsWith("kotlin-stdlib-") }
        val a2 = scenario(
            "A2: using jar <derived> + NO arrow-core dep; the transitive Kotlin jars are listed by hand as using jar",
            ["//> using jar ${coreDerived.jar}"] + transitives.map { "//> using jar $it" },
            CORE_SOURCE,
        )
        evidence.record(a2)

        val a3 = scenario(
            "A3: using jar <derived> + arrow-core dep declared with a coursier exclude on itself (exclude only removes transitives)",
            [
                "//> using dep io.arrow-kt:arrow-core-jvm:$ARROW_VERSION,exclude=io.arrow-kt%arrow-core-jvm",
                "//> using jar ${coreDerived.jar}",
            ],
            CORE_SOURCE,
        )
        evidence.record(a3)
        // The measured outcomes are pinned so a scala-cli change that flips one fails the nightly loudly.
        withClue("A1 (using jar + original dep): scala-cli now lets the derived jar win -- update the recipe") {
            a1.compiled.shouldBeFalse()
            a1Cli.compiled.shouldBeFalse()
        }
        withClue("A3 (exclude on the dep itself): scala-cli now removes the dep itself -- update the recipe") {
            a3.compiled.shouldBeFalse()
        }
        withClue("A2 (derived jar, no original, transitives by hand) must compile and run:\n${a2.compile.output}") {
            a2.ran.shouldBeTrue()
            a2.run!!.output shouldContain "KETTLE-SCALACLI-ARROW=99"
        }
        evidence.record("derive step", deriveReport("arrow-core", coreDerived))
        ExternalLauncher.recordScalaCliEvidence("scala-cli-derived-jar-variant-a.txt", evidence.toString())
    }

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `variant A over a Kotlin library chain -- exclude of the transitive library plus using jar`() {
        val evidence = StringBuilder()
        evidence.header()
        val coordinate = "io.arrow-kt:arrow-fx-coroutines-jvm:$ARROW_VERSION"

        val control = scenario("chain control: plain fx-coroutines", ["//> using dep $coordinate"], FX_SOURCE)
        evidence.record(control)
        withClue("plain fx-coroutines compiled a TASTY-only construct") { control.compiled.shouldBeFalse() }

        val exclude = scenario(
            "chain A-exclude: fx dep with exclude=arrow-core, derived arrow-core as using jar, fx itself NOT derived",
            ["//> using dep $coordinate,exclude=io.arrow-kt%arrow-core-jvm", "//> using jar ${coreDerived.jar}"],
            CORE_ONLY_THROUGH_FX_SOURCE,
        )
        evidence.record(exclude)

        val both = scenario(
            "chain A-both: no arrow dependency at all; derived fx + derived core as using jar, plain remaining transitives as using jar",
            ["//> using jar ${fxDerived.jar}", "//> using jar ${coreDerived.jar}"] +
                fxOriginalClasspath
                    .filter { f ->
                        jarName(f).let { n ->
                            !n.startsWith("arrow-fx-coroutines-jvm-") &&
                                !n.startsWith("arrow-core-jvm-") &&
                                !n.startsWith("scala")
                        }
                    }.filter { it.endsWith(".jar") }
                    .map { "//> using jar $it" },
            FX_SOURCE,
        )
        evidence.record(both)
        withClue("chain A-exclude must compile and run:\n${exclude.compile.output}") {
            exclude.ran.shouldBeTrue()
            exclude.run!!.output shouldContain "KETTLE-SCALACLI-ARROW=99"
        }
        withClue("chain A-both must compile and run:\n${both.compile.output}") {
            both.ran.shouldBeTrue()
            both.run!!.output shouldContain "KETTLE-SCALACLI-FX=99,completed"
        }
        evidence.record("derive step", deriveReport("arrow-fx-coroutines", fxDerived))
        ExternalLauncher.recordScalaCliEvidence("scala-cli-derived-jar-variant-a-chain.txt", evidence.toString())
    }

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `variant B -- derived artifacts in a file repo under kettle derived coordinates`() {
        val evidence = StringBuilder()
        evidence.header()

        val repo = Files.createDirectories(root.resolve("derived-repo"))
        publishDerived(repo, coreDerived, setOf("arrow-core-jvm"), "arrow-core-jvm")
        val b1 = scenario(
            "B1: kettle.derived:arrow-core-jvm; POM copied from the original (transitives stay on io.arrow-kt / Central)",
            [
                "//> using repository ${repo.toUri()}",
                "//> using dep kettle.derived:arrow-core-jvm:$ARROW_VERSION",
            ],
            CORE_SOURCE,
        )
        evidence.record(b1)

        val derivedNames = ["arrow-core-jvm", "arrow-fx-coroutines-jvm"]
        val chainRepoOnlyFx = Files.createDirectories(root.resolve("derived-repo-fx-only"))
        publishDerived(chainRepoOnlyFx, fxDerived, emptySet(), "arrow-fx-coroutines-jvm")
        val c1 = scenario(
            "B-chain-1: only fx derived (kettle.derived); its POM still depends on the PLAIN io.arrow-kt:arrow-core-jvm",
            [
                "//> using repository ${chainRepoOnlyFx.toUri()}",
                "//> using dep kettle.derived:arrow-fx-coroutines-jvm:$ARROW_VERSION",
            ],
            FX_SOURCE,
        )
        evidence.record(c1)

        val chainRepoBoth = Files.createDirectories(root.resolve("derived-repo-chain"))
        publishDerived(chainRepoBoth, coreDerived, derivedNames.toSet(), "arrow-core-jvm")
        publishDerived(chainRepoBoth, fxDerived, derivedNames.toSet(), "arrow-fx-coroutines-jvm")
        val c2 = scenario(
            "B-chain-2: fx AND core derived, both POMs rewritten so every derived artifact points at kettle.derived",
            [
                "//> using repository ${chainRepoBoth.toUri()}",
                "//> using dep kettle.derived:arrow-fx-coroutines-jvm:$ARROW_VERSION",
            ],
            FX_SOURCE,
        )
        evidence.record(c2)
        withClue("B1 must compile and run:\n${b1.compile.output}") {
            b1.ran.shouldBeTrue()
            b1.run!!.output shouldContain "KETTLE-SCALACLI-ARROW=99"
        }
        withClue("B-chain-1 (transitive Kotlin library left plain) compiled -- the chain no longer needs deriving") {
            c1.compiled.shouldBeFalse()
        }
        withClue("B-chain-2 must compile and run:\n${c2.compile.output}") {
            c2.ran.shouldBeTrue()
            c2.run!!.output shouldContain "KETTLE-SCALACLI-FX=99,completed"
        }

        val bsp = bspProbe(root.resolve("scenario-b1"))
        evidence.record("BSP / setup-ide over B1", bsp)
        withClue("scala-cli's BSP server must report the derived jar (and not the original) for B1:\n$bsp") {
            bsp shouldContain "derived jar visible in BSP classpath: true; original arrow-core on it: false"
        }
        ExternalLauncher.recordScalaCliEvidence("scala-cli-derived-jar-variant-b.txt", evidence.toString())
    }

    // ---------------------------------------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------------------------------------

    private fun StringBuilder.header() {
        appendLine(
            "scala-cli=${System.getProperty(
                ExternalLauncher.SCALA_CLI_LAUNCHER_PROPERTY,
            )} scala=$scalaVersion kettle=$kettleVersion arrow=$ARROW_VERSION",
        )
        appendLine()
    }

    private fun StringBuilder.record(title: String, body: String) {
        appendLine("=== $title ===")
        appendLine(body)
        appendLine()
    }

    private fun StringBuilder.record(s: Scenario) {
        val classNames = s.classpath.filter { it.endsWith(".jar") }.map { it to classEntries(it) }
        val duplicates = classNames
            .flatMap { (jar, names) -> names.map { it to jar } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.distinct().size > 1 }
        val duplicatesBetweenJars = duplicates.values
            .map { it.distinct().map(::jarName).sorted() }
            .groupingBy { it }
            .eachCount()
        appendLine("=== ${s.name} ===")
        appendLine("directives:")
        s.directives.forEach { appendLine("  $it") }
        appendLine("compiled=${s.compiled} ran=${s.ran} compileMs=${s.compileMillis} runMs=${s.runMillis}")
        appendLine("classpath jars (${s.classpath.count { it.endsWith(".jar") }}):")
        s.classpath.forEach { appendLine("  ${jarName(it)}${if (isDerivedJar(it)) "   [carries .tasty]" else ""}") }
        appendLine("duplicate class names across classpath jars: ${duplicates.size}")
        duplicatesBetweenJars.forEach { (jars, n) -> appendLine("  $n classes in both: $jars") }
        appendLine("compile output (tail):")
        appendLine(
            s.compile.output
                .lines()
                .takeLast(25)
                .joinToString("\n"),
        )
        if (s.run != null) {
            appendLine("run output (tail):")
            appendLine(
                s.run.output
                    .lines()
                    .takeLast(15)
                    .joinToString("\n"),
            )
        }
        appendLine()
    }

    private fun scenario(
        name: String,
        directives: List<String>,
        source: String,
        extraArgs: List<String> = [],
    ): Scenario {
        val dir = Files.createDirectories(
            root.resolve("scenario-" + name.substringBefore(':').lowercase().replace(Regex("[^a-z0-9]+"), "-")),
        )
        val header = ["//> using scala $scalaVersion"] + directives
        Files.writeString(dir.resolve("Main.scala"), header.joinToString("\n") + "\n\n" + source)
        val compileStart = System.nanoTime()
        val compile = ExternalLauncher.runScalaCli(
            dir,
            isolation,
            listOf("compile", "--server=false", "--print-classpath") + extraArgs + dir.toString(),
            timeoutMinutes = 30,
            extraEnv = seededEnv,
        )
        val compileMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - compileStart)
        val runStart = System.nanoTime()
        val classpath = if (compile.succeeded) classpathLine(compile.output) else []
        val run = if (compile.succeeded) {
            ExternalLauncher.runScalaCli(
                dir,
                isolation,
                listOf("run", "--server=false") + extraArgs + dir.toString(),
                timeoutMinutes = 15,
                extraEnv = seededEnv,
            )
        } else {
            null
        }
        val runMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - runStart)
        return Scenario(name, directives + extraArgs, compile, run, classpath, compileMillis, runMillis)
    }

    /** Resolves [coordinate]'s original (plain Kotlin) classpath through scala-cli itself. */
    private fun originalClasspath(tag: String, coordinate: String): List<String> {
        val dir = Files.createDirectories(root.resolve("original-$tag"))
        Files.writeString(
            dir.resolve("Main.scala"),
            "//> using scala $scalaVersion\n//> using dep $coordinate\n@main def probe(): Unit = ()\n",
        )
        val result = ExternalLauncher
            .runScalaCli(
                dir,
                isolation,
                ["compile", "--server=false", "--print-classpath", dir.toString()],
                timeoutMinutes = 30,
                extraEnv = seededEnv,
            ).requireSuccess("scala-cli compile --print-classpath ($coordinate)")
        return classpathLine(result.output).filter { it.endsWith(".jar") && !jarName(it).startsWith("scala") }
    }

    private fun classpathLine(output: String): List<String> {
        val line = output.lines().map { it.trim() }.lastOrNull { it.startsWith("/") && ".jar" in it }
        withClue("no classpath-shaped line in scala-cli output:\n$output") { line.shouldNotBeNull() }
        return line!!.split(File.pathSeparatorChar).filter { it.isNotBlank() }
    }

    private fun derive(plainJar: String, roots: List<String>): DerivedResult {
        val outJar = root.resolve("derived").also { Files.createDirectories(it) }.resolve(jarName(plainJar))
        val command = listOf(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp",
            toolClasspath.joinToString(File.pathSeparator),
            "halotukozak.kettle.consumer.ConsumerMain",
            plainJar,
            outJar.toString(),
        ) + roots
        val started = System.nanoTime()
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        val millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        withClue("ConsumerMain failed ($exit):\n$output") { (exit == 0).shouldBeTrue() }
        return DerivedResult(Path.of(plainJar), outJar, output.trim(), exit, millis)
    }

    /**
     * Publishes [derived] as `kettle.derived:<artifact>:<version>`. The POM is the ORIGINAL artifact's POM with
     * the coordinates of every artifact named in [rewrite] moved to `kettle.derived` (its own header and any
     * dependency reference), and the Gradle-module-metadata marker removed (there is no `.module` file here).
     */
    private fun publishDerived(
        repo: Path,
        derived: DerivedResult,
        rewrite: Set<String>,
        artifact: String
    ) {
        LocalMavenRepoFixture.publishJar(
            repoRoot = repo,
            group = "kettle.derived",
            artifact = artifact,
            version = ARROW_VERSION,
            jar = derived.jar,
        )
        val originalPom = derived.original.resolveSibling(
            derived.original.fileName
                .toString()
                .removeSuffix(".jar") + ".pom",
        )
        var pom = Files.readString(originalPom).replace(Regex("<!--[^>]*published-with-gradle-metadata[^>]*-->"), "")
        for (name in rewrite) {
            pom = pom.replace(
                Regex("<groupId>io\\.arrow-kt</groupId>(\\s*)<artifactId>${Regex.escape(name)}</artifactId>"),
                "<groupId>kettle.derived</groupId>$1<artifactId>$name</artifactId>",
            )
        }
        val pomTarget = repo.resolve("kettle/derived/$artifact/$ARROW_VERSION/$artifact-$ARROW_VERSION.pom")
        Files.writeString(pomTarget, pom)
        Files.writeString(Path.of("$pomTarget.sha1"), LocalMavenRepoFixture.sha1(pomTarget))
        Files.deleteIfExists(Path.of("$pomTarget.md5"))
    }

    private fun bspProbe(projectDir: Path): String {
        val setup = ExternalLauncher.runScalaCli(
            projectDir,
            isolation,
            ["setup-ide", projectDir.toString()],
            timeoutMinutes = 15,
            extraEnv = seededEnv,
        )
        if (!setup.succeeded) return "setup-ide FAILED (exit=${setup.exitCode})\n${setup.output}"
        val bspJson = Files.readString(projectDir.resolve(".bsp/scala-cli.json"))
        val argv = Regex("\"argv\"\\s*:\\s*\\[(.*?)\\]", RegexOption.DOT_MATCHES_ALL)
            .find(bspJson)
            ?.groupValues
            ?.get(1)
            ?.let {
                Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
                    .findAll(it)
                    .map { m ->
                        m.groupValues[1].replace("\\\\", "\\")
                    }.toList()
            }.shouldNotBeNull()
        val builder = ProcessBuilder(argv).directory(projectDir.toFile())
        builder.environment()["COURSIER_CACHE"] = isolation.resolve("csr").toString()
        builder.environment()["SCALA_CLI_HOME"] = isolation.resolve("scalacli").toString()
        builder.environment().putAll(seededEnv)
        return BspStdioSession(builder).use { session ->
            session.request(
                1,
                "build/initialize",
                """{"displayName":"kettle-bsp-probe","version":"0.0.1","bspVersion":"2.1.0",""" +
                    """"rootUri":"${projectDir.toUri()}","capabilities":{"languageIds":["scala","java"]}}""",
            )
            session.notify("build/initialized", "{}")
            val targets = session.request(2, "workspace/buildTargets", "{}")
            val uris = Regex("\"uri\"\\s*:\\s*\"([^\"]+)\"").findAll(targets).map { it.groupValues[1] }.toList()
            val target = uris.first { !it.contains("-test") }
            val scalac = session.request(3, "buildTarget/scalacOptions", """{"targets":[{"uri":"$target"}]}""")
            val jars = jarUris(scalac)
            buildString {
                appendLine(".bsp/scala-cli.json argv: $argv")
                appendLine("build targets: $uris")
                appendLine("scalacOptions classpath jars (${jars.size}):")
                jars.forEach {
                    appendLine(
                        "  ${jarName(it)}${if (isDerivedJar(it.removePrefix("file:"))) "   [carries .tasty]" else ""}",
                    )
                }
                appendLine(
                    "derived jar visible in BSP classpath: ${jars.any { isDerivedJar(it.removePrefix("file:")) }}; " +
                        "original arrow-core on it: ${jars.any {
                            jarName(
                                it,
                            ).startsWith("arrow-core-jvm-") && !isDerivedJar(it.removePrefix("file:"))
                        }}",
                )
            }
        }
    }

    /** Derive timing, overlap with the original jar (every class a duplicate if both are on one classpath) and
     *  how many derived entries mention a Kettle class name (would need a Kettle runtime jar if non-zero). */
    private fun deriveReport(name: String, d: DerivedResult): String {
        val originalClasses = classEntries(d.original.toString())
        val derivedClasses = classEntries(d.jar.toString())
        val kettleReferencing = ZipFile(d.jar.toFile()).use { zip ->
            zip.entries().asSequence().filter { !it.isDirectory }.count { e ->
                String(zip.getInputStream(e).readAllBytes(), Charsets.ISO_8859_1).contains("halotukozak/kettle")
            }
        }
        val entryNames = ZipFile(d.jar.toFile()).use { zip ->
            zip
                .entries()
                .asSequence()
                .map { it.name }
                .toList()
        }
        return "$name: derive ${d.millis} ms (one JVM start included), exit ${d.exitCode}\n" +
            "original jar: ${d.original.fileName} ${Files.size(d.original)} bytes, ${originalClasses.size} classes\n" +
            "derived  jar: ${d.jar.fileName} ${Files.size(d.jar)} bytes, ${derivedClasses.size} classes, " +
            "${entryNames.count { it.endsWith(".tasty") }} .tasty entries\n" +
            "classes present in BOTH original and derived (duplicates if both are on one classpath): " +
            "${originalClasses.intersect(derivedClasses).size}\n" +
            "derived entries mentioning halotukozak/kettle: $kettleReferencing\n${d.output}"
    }

    private fun jarName(path: String): String = path.substringAfterLast('/')

    private fun classEntries(jar: String): Set<String> = ZipFile(jar).use { zip ->
        zip
            .entries()
            .asSequence()
            .map { it.name }
            .filter {
                it.endsWith(".class") && !it.startsWith("META-INF/") &&
                    !it.endsWith("module-info.class")
            }.toSet()
    }

    /** A jar is "derived" when it carries an Arrow `.tasty` entry: no plain Kotlin jar does (scala-library has
     *  `.tasty` entries of its own, hence the `arrow/` prefix). */
    private fun isDerivedJar(path: String): Boolean {
        if (!path.endsWith(".jar") || !File(path).isFile) return false
        return ZipFile(path).use { zip ->
            zip.entries().asSequence().any {
                it.name.startsWith("arrow/") &&
                    it.name.endsWith(".tasty")
            }
        }
    }

    private companion object {
        const val ARROW_VERSION = "2.2.3"

        val CORE_SOURCE = """
            import arrow.core.Either

            @main def run(): Unit =
              val swapped: Either[Int, String] = Either.Right[Int](99).swap()
              val n = swapped match
                case Either.Left(v) => v
                case Either.Right(_) => -1
              println("KETTLE-SCALACLI-ARROW=" + n)
        """.trimIndent() + "\n"

        val CORE_ONLY_THROUGH_FX_SOURCE = CORE_SOURCE

        val FX_SOURCE = """
            import arrow.core.Either
            import arrow.fx.coroutines.ExitCase

            @main def run(): Unit =
              val swapped: Either[Int, String] = Either.Right[Int](99).swap()
              val n = swapped match
                case Either.Left(v) => v
                case Either.Right(_) => -1
              val exit: ExitCase = ExitCase.Completed
              val tag = exit match
                case ExitCase.Completed => "completed"
                case _ => "other"
              println("KETTLE-SCALACLI-FX=" + n + "," + tag)
        """.trimIndent() + "\n"
    }
}
