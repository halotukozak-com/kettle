package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.ciMirroredScript
import halotukozak.kettle.gradle.support.writeMillVersionFiles
import halotukozak.kettle.gradle.testing.shouldNotLeakToolEntry
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotStartWith
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit

/**
 * The Mill twin of [ScalaCliExportSbtTest]: a real `scala-cli export --mill`, retrofitted with the real
 * published `kettle-mill-plugin`, compiles a TASTY-only Scala 3 construct and executes it on a real JVM.
 * No negative control here: it was already MEASURED separately that this exact construct against this
 * exact fixture cannot compile without the Kettle plugin -- this test's own subject is the export shape
 * and the retrofit, not re-establishing that the construct is TASTY-only.
 */
@Tag("external-launcher")
class ScalaCliExportMillTest {
    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `scala-cli export --mill, retrofitted with kettle-mill-plugin, compiles a TASTY-only construct and runs on a real JVM`(
        @TempDir temp: Path,
    ) {
        // Skip ONLY when scala-cli is genuinely absent -- never guard on MILL_LAUNCHER_PROPERTY (this test
        // uses the EXPORTED project's own self-bootstrapping launcher, never the installed Homebrew Mill).
        ExternalLauncher.requireLauncherPresent(ExternalLauncher.SCALA_CLI_LAUNCHER_PROPERTY)

        val publish = MillPluginFixture.publishOnce()
        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo")).also { publishFixture(it) }
        val scalaVersion = System.getProperty("kettle.scalaOracle.version").shouldNotBeNull()
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        val kettleVersion = System.getProperty("kettle.version").shouldNotBeNull()

        // The real scala-cli project -- Java-interop level ON PURPOSE (getAmount(), no copy/unapply): scala-cli
        // itself has no Kettle, so the pre-export source must be compilable by plain scalac. EXACTLY the shape
        // ScalaCliExportSbtTest uses -- do not invent a second variant.
        val scalaCliSrc = Files.createDirectories(temp.resolve("scalacli-src"))
        val baseSource = """
            //> using scala "$scalaVersion"
            //> using repository "${fixtureRepo.toUri()}"
            //> using dep "com.example:kettle-dataenum-fixture:1.0"
            //> using dep "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion"

            import kettle.dataenum.Money

            @main def run(): Unit =
              val m = Money(5, "USD")
              println("KETTLE-SCALACLI-EXPORT-BASE=" + m.getAmount())
        """.trimIndent()
        Files.writeString(scalaCliSrc.resolve("Main.scala"), baseSource.trimEnd() + "\n")

        // One real scala-cli invocation -- exportDir must NOT be pre-created, scala-cli creates it.
        // --power: scala-cli's `export` sub-command is power-gated and the isolated per-run SCALA_CLI_HOME set
        // by runScalaCli does not inherit any global `power` config (29-01 measured this for --sbt; identical
        // here). This invocation additionally downloads the generic mill/mill.bat launcher pair from GitHub.
        val exportDir = temp.resolve("exported-mill")
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val exportResult = ExternalLauncher
            .runScalaCli(
                projectDir = scalaCliSrc,
                isolation = isolation,
                args = ["export", "--power", "--mill", "-o", exportDir.toString(), scalaCliSrc.toString()],
                timeoutMinutes = 15,
            ).requireSuccess("scala-cli export --mill")

        // Assert + record the measured export shape.
        exportDir.resolve(".mill-version").shouldExist()
        exportDir.resolve("build.mill").shouldExist()
        exportDir.resolve("mill").shouldExist()
        exportDir.resolve("project/src/Main.scala").shouldExist()

        val exportedTree = Files.walk(exportDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .map { exportDir.relativize(it).toString() }
                .sorted()
                .toList()
        }
        // Capture the exported artifacts VERBATIM before any of the two edits overwrite them.
        val exportedMillVersion = Files.readString(exportDir.resolve(".mill-version")).trim()
        val exportedBuildMill = Files.readString(exportDir.resolve("build.mill"))
        val exportedMainScala = Files.readString(exportDir.resolve("project/src/Main.scala"))
        withClue(
            "scala-cli now exports Mill $exportedMillVersion (== the ${MillPluginFixture.MILL_VERSION} line " +
                "kettle-mill-plugin targets) -- the documented Mill-major-mismatch pitfall in docs/guide/usage.md no " +
                "longer applies and must be updated",
        ) {
            exportedMillVersion shouldNotStartWith MillPluginFixture.MILL_VERSION
        }

        // Edit 1 -- the Mill version pin (the exact `-jvm` suffix MillPluginFixture.writeConsumer uses).
        writeMillVersionFiles(exportDir, MillPluginFixture.MILL_VERSION)
        val exportedMill = exportDir.resolve("mill")
        Files.writeString(exportedMill, ciMirroredScript(Files.readString(exportedMill)))
        if (!Files.isExecutable(exportedMill)) {
            Files.setPosixFilePermissions(exportedMill, PosixFilePermissions.fromString("rwxr-xr-x"))
        }

        // Edit 2 -- rewrite build.mill (full overwrite). scala-cli's generated `repositories` override uses
        // the bare `coursier.maven.MavenRepository(...)` form, MEASURED not to compile on Mill 1.1.10;
        // `super.repositories()` (function-call form, plain URI strings) is the measured-working idiom
        // MillPluginFixture uses everywhere. The module MUST stay named `project` -- scala-cli's own exported
        // module name, with sources at project/src/.
        val rewrittenBuildMill = """
            //| repositories: ["${publish.repo.toUri()}"]
            //| mvnDeps: ["${publish.coordinate}"]
            package build

            import mill.*
            import mill.scalalib.*
            import halotukozak.kettle.mill.KettleModule

            object project extends ScalaModule, KettleModule {
              def scalaVersion = "$scalaVersion"
              override def repositories = super.repositories() ++ Seq("${fixtureRepo.toUri()}")
              def mvnDeps = Seq(
                mvn"com.example:kettle-dataenum-fixture:1.0",
                mvn"org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",
              )
              def mainClass = Some("kettle.consumer.transform.TransformMain")
            }
        """.trimIndent()
        Files.writeString(exportDir.resolve("build.mill"), rewrittenBuildMill.trimEnd() + "\n")

        // Replace the exported entry point -- scala-cli's @main top-level function has no Mill mainClass
        // wiring.
        Files.delete(exportDir.resolve("project/src/Main.scala"))
        val transformSource = """
            package kettle.consumer.transform

            import kettle.dataenum.Money

            object TransformConsumer {
              def run: Int = {
                val bumped = Money(5, "USD").copy(amount = 8)
                bumped match {
                  case Money(amount, _) => amount
                }
              }
            }

            object TransformMain {
              def main(args: Array[String]): Unit = println("KETTLE-SCALACLI-MILL-RUN=" + TransformConsumer.run)
            }
        """.trimIndent()
        val transformFile = exportDir.resolve("project/src/kettle/consumer/transform/TransformConsumer.scala")
        Files.createDirectories(transformFile.parent)
        Files.writeString(transformFile, transformSource.trimEnd() + "\n")

        // Two real, SEQUENTIAL Mill invocations against the EXPORTED project, using the EXPORTED launcher --
        // the documented user path; the generic exported script self-bootstraps whatever .mill-version names
        // (Edit 1 set that to 1.1.10-jvm). `--no-daemon` on BOTH, always.
        val extraEnv = mapOf("KETTLE_CACHE_DIR" to temp.resolve("kettle-cache").toString())

        fun mill(args: List<String>, ctx: String) = ExternalLauncher
            .runMill(
                projectDir = exportDir,
                isolation = isolation,
                args = args,
                extraFlags = ["--no-daemon"],
                timeoutMinutes = 30,
                launcher = exportedMill,
                extraEnv = extraEnv,
            ).requireSuccess(ctx)

        val cpResult = mill(["show", "project.runClasspath"], "mill show project.runClasspath")
        val runResult = mill(["project.run"], "mill project.run")

        // Classpath assertions on the resolved PathRef entries -- resolveClasspathPaths strips Mill's own
        // `ref:v0:<hash>:` / `qref:v1:<hash>:` prefix; a naive File(entry) on the raw ref-string is never a
        // real file.
        val runCp = MillPluginFixture.resolveClasspathPaths(cpResult.output)
        runCp.filter { it.endsWith("kettle-dataenum-fixture-1.0.jar") }.shouldBeEmpty()
        val derivedCandidates = runCp
            .filter { it.endsWith(".jar") }
            .map { File(it) }
            .filter { f ->
                f.isFile &&
                    ZipFile(f).use { zip ->
                        val names = zip.names
                        "kettle/dataenum/Money.class" in names && names.any { it.endsWith(".tasty") }
                    }
            }
        withClue(
            "expected exactly one derived (TASTY-carrying) jar on project.runClasspath, found " +
                "${derivedCandidates.size}: ${derivedCandidates.map { it.name }} -- full classpath: $runCp",
        ) {
            derivedCandidates shouldHaveSize 1
        }
        val derivedJar = derivedCandidates.single()

        val kotlinStdlibProbeJar = Path.of(
            System
                .getProperty("kettle.kotlinStdlibProbe.jar")
                .shouldNotBeNull()
                .substringBefore(File.pathSeparatorChar),
        )
        val kotlinStdlibSha256 = LocalMavenRepoFixture.sha256(kotlinStdlibProbeJar)
        val kotlinStdlibEntries = runCp.filter { "kotlin-stdlib" in it }
        withClue("kotlin-stdlib missing from project.runClasspath: $runCp") { kotlinStdlibEntries.shouldNotBeEmpty() }
        withClue(
            "kotlin-stdlib entries must be byte-identical to the probe jar -- " +
                "KotlinJarClassifier.isKotlinRuntimeJar must pass them through unchanged",
        ) {
            kotlinStdlibEntries.forAll { LocalMavenRepoFixture.sha256(Path.of(it)) shouldEqual kotlinStdlibSha256 }
        }
        TOOL_LEAK_DENYLIST.forAll { denied ->
            runCp.filter { denied in it }.shouldNotLeakToolEntry(denied, "project.runClasspath")
        }

        // Run assertion -- substring, NOT an exact line match (Mill prefixes forked output lines with its own
        // "[<taskId>] " marker, MEASURED in 28-02).
        runResult.output shouldContain "KETTLE-SCALACLI-MILL-RUN=8"
        val bothOutputs = [cpResult.output, runResult.output]
        withClue(
            "neither 'Kettle: derived ' nor 'Kettle: cache hit ' appeared across the two Mill outputs -- " +
                "cp output:\n${cpResult.output}\n\nrun output:\n${runResult.output}",
        ) {
            bothOutputs shouldExist { "Kettle: derived " in it || "Kettle: cache hit " in it }
        }

        val header = "scala-cli export --mill; mill=1.1.10-jvm (exported launcher) scala=$scalaVersion " +
            "kettle=$kettleVersion coordinate=${publish.coordinate}\n\n"

        ExternalLauncher.recordScalaCliEvidence(
            "29-02-export-mill-tree.txt",
            buildString {
                append(header)
                appendLine("--- exported tree (sorted relative paths) ---")
                exportedTree.forEach { appendLine(it) }
                appendLine()
                appendLine("--- exported .mill-version (verbatim) ---")
                appendLine(exportedMillVersion)
                appendLine()
                appendLine(
                    "--- exported build.mill (verbatim -- scala-cli's generated repositories override uses the " +
                        "coursier.maven.MavenRepository form that fails to compile on Mill 1.1.10) ---",
                )
                append(exportedBuildMill)
                if (!exportedBuildMill.endsWith("\n")) appendLine()
                appendLine()
                appendLine("--- exported project/src/Main.scala (verbatim) ---")
                append(exportedMainScala)
                if (!exportedMainScala.endsWith("\n")) appendLine()
                appendLine()
                appendLine("--- scala-cli export --mill output ---")
                append(exportResult.output)
            },
        )

        val derivedJarEntries = ZipFile(derivedJar).names
        ExternalLauncher.recordScalaCliEvidence(
            "29-02-export-mill-run-output.txt",
            buildString {
                append(header)
                appendLine("--- .mill-version (patched) ---")
                appendLine("1.1.10-jvm")
                appendLine()
                appendLine("--- build.mill (rewritten) ---")
                appendLine(rewrittenBuildMill)
                appendLine()
                appendLine("--- project/src/kettle/consumer/transform/TransformConsumer.scala (new) ---")
                appendLine(transformSource)
                appendLine()
                appendLine("--- project.runClasspath entries (resolved) ---")
                runCp.forEach { appendLine(it) }
                appendLine()
                appendLine("--- derived jar zip entries (sorted) ---")
                derivedJarEntries.sorted().forEach { appendLine(it) }
                appendLine()
                appendLine("--- mill show project.runClasspath output ---")
                appendLine(cpResult.output)
                appendLine("--- mill project.run output ---")
                appendLine(runResult.output)
                appendLine(
                    "Mill redirect (real scala-cli export --mill -> kettle-mill-plugin applied -> " +
                        "real JVM run): PASS",
                )
            },
        )
    }
}
