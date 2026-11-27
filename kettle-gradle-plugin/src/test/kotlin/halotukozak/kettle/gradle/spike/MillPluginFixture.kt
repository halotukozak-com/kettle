package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirroredScript
import halotukozak.kettle.gradle.support.mavenCentralBase
import halotukozak.kettle.gradle.support.millDistLauncherScript
import halotukozak.kettle.gradle.support.millJvmVersion
import halotukozak.kettle.gradle.support.seedRepositoryDir
import halotukozak.kettle.gradle.support.writeFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.nulls.shouldNotBeNull
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.time.Duration
import kotlin.io.path.name

/**
 * A two-phase test topology, the same shape as the sbt fixture: [publishOnce] runs a real Mill publish
 * against the REAL, checked-in `kettle-mill-plugin/` module directory (NOT a `@TempDir`); [writeConsumer]
 * then writes a from-scratch consumer whose `build.mill` header-imports the resulting published
 * coordinate. [millLauncher] bootstraps a genuine self-bootstrapping Mill 1.1.10 launcher
 * (`com.lihaoyi:mill-dist:1.1.10`) -- the installed Homebrew `mill` (0.12.5) does NOT self-bootstrap other
 * pinned versions and would produce meaningless evidence if silently substituted.
 */
object MillPluginFixture {
    const val MILL_PLUGIN_DIR_PROPERTY = "kettle.millPluginDir"
    const val ORG = "com.halotukozak"
    const val NAME = "kettle-mill-plugin"
    const val VERSION = "0.1.0-SNAPSHOT"
    const val MILL_VERSION = "1.1.10"

    fun pluginDir(): Path = Path.of(
        withClue(
            { "$MILL_PLUGIN_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts" },
        ) {
            System.getProperty(MILL_PLUGIN_DIR_PROPERTY).shouldNotBeNull()
        },
    )

    @Volatile
    private var cachedLauncher: Path? = null

    /**
     * Installs (once per JVM, PERSISTENT under `build/`, never a `@TempDir`) the genuine self-bootstrapping
     * `mill-dist-1.1.10-mill.sh` launcher script ([millDistScript]). NEVER falls back to the installed
     * Homebrew 0.12.5 launcher -- `mvn"..."`/`Task{}`/`Seq[PathRef]` do not exist there and a silent 0.12
     * run would produce meaningless evidence. Throws (with the URL and status in the message) on a genuine
     * download failure; callers fail the test with that message.
     */
    @Synchronized
    fun millLauncher(): Path {
        cachedLauncher?.let { return it }
        val dest = kettleBuildDir().resolve("kettle-mill-launcher/mill")
        if (Files.isExecutable(dest)) {
            cachedLauncher = dest
            return dest
        }
        val script = millDistScript(MILL_VERSION)
        Files.createDirectories(dest.parent)
        Files.writeString(dest, ciMirroredScript(script))
        Files.setPosixFilePermissions(dest, PosixFilePermissions.fromString("rwxr-xr-x"))
        cachedLauncher = dest
        return dest
    }

    /**
     * The text of `mill-dist-<version>-mill.sh`: read from the prefetched seed when `KETTLE_MAVEN_SEED_REPO` names one,
     * downloaded from the Maven Central mirror otherwise (only a developer's run without a seed gets here). A seed
     * that lacks the file, or no seed in GitHub Actions, fails with a message naming what is missing.
     */
    fun millDistScript(version: String): String {
        val seeded = millDistLauncherScript(
            seedRepositoryDir(System.getenv()),
            version,
            inGithubActions = System.getenv("GITHUB_ACTIONS") == "true",
        )
        if (seeded != null) return Files.readString(seeded)
        val url = "$mavenCentralBase/com/lihaoyi/mill-dist/$version/mill-dist-$version-mill.sh"
        val client = HttpClient
            .newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
        val request = HttpRequest
            .newBuilder(URI.create(url))
            .timeout(Duration.ofMinutes(2))
            .GET()
            .build()
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        } catch (e: Exception) {
            throw IllegalStateException("failed to download mill-dist $version launcher from $url: ${e.message}", e)
        }
        withClue({ "failed to download mill-dist $version launcher from $url: HTTP ${response.statusCode()}" }) {
            response.statusCode() shouldEqual 200
            response.body().shouldNotBeEmpty()
        }
        return String(response.body(), Charsets.UTF_8)
    }

    @Volatile
    private var published: PublishResult? = null

    /**
     * Runs a real Mill publish against the REAL [pluginDir]. Idempotent per JVM but ALWAYS publishes on the
     * first call -- never skips on "artifact already present" (a stale plugin jar silently passing is the
     * exact failure mode this guard prevents; the Gradle-side `inputs.dir(kettle-mill-plugin/src)` wiring
     * makes the whole test task re-run when the module changes). Walks the CONCRETE LADDER below, stopping
     * at the first rung that produces a resolvable artifact under `<build>/kettle-test-repo`. The
     * artifactName is NEVER assumed from a `platformSuffix` guess -- it is read off the real published
     * directory listing.
     */
    @Synchronized
    fun publishOnce(): PublishResult {
        published?.let { return it }

        val repo = kettleBuildDir().resolve("kettle-test-repo")
        val devKettle = repo.resolve("com/halotukozak")
        // Persistent isolation under build/ (already gitignored) so Mill's coursier/home dirs stay warm
        // across runs -- the same discipline SbtPluginFixture.publishOnce uses.
        val isolation = ExternalLauncher.isolationRoot(kettleBuildDir().resolve("kettle-mill-isolation"))
        val launcher = millLauncher()
        val log = StringBuilder()

        fun run(args: List<String>) = ExternalLauncher.runMill(
            projectDir = pluginDir(),
            isolation = isolation,
            args = args,
            extraFlags = ["--no-daemon"],
            timeoutMinutes = 25,
            launcher = launcher,
        )

        fun recordRung(rung: String, result: LaunchResult,) {
            log.appendLine("--- rung $rung ---")
            log.appendLine("command: ${result.command.joinToString(" ")}")
            log.appendLine("exit=${result.exitCode} timedOut=${result.timedOut}")
            log.appendLine(result.output.trimEnd())
            log.appendLine()
        }

        // Rung 1: publishM2Local --m2RepoPath <build/kettle-test-repo> -- confirmed working on real Mill
        // 1.1.10: the task's real signature is `--m2RepoPath <str>`, a NAMED flag, not a positional
        // argument.
        val rung1Args = ["publishM2Local", "--m2RepoPath", repo.toString()]
        val rung1 = run(rung1Args)
        recordRung("publishM2Local-arg", rung1)
        if (rung1.succeeded) {
            val artifactName = discoverArtifactName(devKettle)
            if (artifactName != null) {
                val result = PublishResult(
                    repo,
                    "$ORG:$artifactName:$VERSION",
                    artifactName,
                    "publishM2Local-arg",
                    log.toString(),
                )
                published = result
                return result
            }
            log.appendLine(
                "publishM2Local-arg reported success but no com/halotukozak/$NAME* directory was found under $devKettle",
            )
        }

        // Rung 2: publishM2Local (bare) -> ~/.m2/repository, then copy the whole version dir over.
        val rung2Args = ["publishM2Local"]
        val rung2 = run(rung2Args)
        recordRung("publishM2Local-bare", rung2)
        if (rung2.succeeded) {
            val m2DevKettle = Path.of(System.getProperty("user.home"), ".m2", "repository", "com", "halotukozak")
            val artifactName = discoverArtifactName(m2DevKettle)
            if (artifactName != null) {
                val srcDir = m2DevKettle.resolve(artifactName).resolve(VERSION)
                val destDir = devKettle.resolve(artifactName).resolve(VERSION)
                Files.createDirectories(destDir)
                Files.list(srcDir).use { s ->
                    s.forEach { f -> Files.copy(f, destDir.resolve(f.name), StandardCopyOption.REPLACE_EXISTING) }
                }
                val result = PublishResult(
                    repo,
                    "$ORG:$artifactName:$VERSION",
                    artifactName,
                    "publishM2Local-bare",
                    log.toString(),
                )
                published = result
                return result
            }
            log.appendLine(
                "publishM2Local-bare reported success but no com/halotukozak/$NAME* directory was found under $m2DevKettle",
            )
        }

        // Rung 3: artifact-copy -- `show jar` / `show pom` / `show artifactName`, hand-assembled into a
        // Maven-layout directory (with matching .sha1 checksums, LocalMavenRepoFixture-style).
        val nameArgs = ["show", "artifactName"]
        val nameResult = run(nameArgs)
        recordRung("artifact-copy (show artifactName)", nameResult)
        val jarArgs = ["show", "jar"]
        val jarResult = run(jarArgs)
        recordRung("artifact-copy (show jar)", jarResult)
        val pomArgs = ["show", "pom"]
        val pomResult = run(pomArgs)
        recordRung("artifact-copy (show pom)", pomResult)

        withClue({ "every publish rung failed for the real kettle-mill-plugin module -- see full log below:\n$log" }) {
            nameResult.succeeded.shouldBeTrue()
            jarResult.succeeded.shouldBeTrue()
            pomResult.succeeded.shouldBeTrue()
        }
        val artifactName = parseShowSingleString(nameResult.output)
        val jarPath = Path.of(parseShowSingleString(jarResult.output))
        val pomPath = Path.of(parseShowSingleString(pomResult.output))
        val destDir = devKettle.resolve(artifactName).resolve(VERSION)
        Files.createDirectories(destDir)
        val destJar = destDir.resolve("$artifactName-$VERSION.jar")
        val destPom = destDir.resolve("$artifactName-$VERSION.pom")
        Files.copy(jarPath, destJar, StandardCopyOption.REPLACE_EXISTING)
        Files.copy(pomPath, destPom, StandardCopyOption.REPLACE_EXISTING)
        Files.writeString(destDir.resolve("$artifactName-$VERSION.jar.sha1"), LocalMavenRepoFixture.sha1(destJar))
        Files.writeString(destDir.resolve("$artifactName-$VERSION.pom.sha1"), LocalMavenRepoFixture.sha1(destPom))
        val result = PublishResult(repo, "$ORG:$artifactName:$VERSION", artifactName, "artifact-copy", log.toString())
        published = result
        return result
    }

    /**
     * Lists [devKettleDir] and returns the single subdirectory whose name starts with [NAME] -- the
     * MEASURED (never assumed) artifact name, since Mill's `platformSuffix = "_mill1"` combined with a
     * Scala-3 `ScalaModule` may append a Scala-binary-version suffix on top of it.
     */
    private fun discoverArtifactName(devKettleDir: Path): String? {
        if (!Files.isDirectory(devKettleDir)) return null
        val candidates = Files.list(devKettleDir).use { s ->
            s.filter { Files.isDirectory(it) && it.name.startsWith(NAME) }.map { it.name }.toList()
        }
        return candidates.singleOrNull()
    }

    /** `mill show <singleValueTask>` prints one JSON-quoted string (no bracket block) -- unwrap it. */
    private fun parseShowSingleString(output: String): String {
        val match = withClue({ "no quoted string found in mill show output:\n$output" }) {
            Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").find(output).shouldNotBeNull()
        }
        return match.groupValues[1]
    }

    /**
     * Writes a from-scratch consumer: `.mill-version` (`1.1.10-jvm`) and `build.mill` = a `//| repositories`
     * header line + a `//| mvnDeps` header line (the Mill analogue of sbt's `project/plugins.sbt`) +
     * [extraHeaderLines] + `package build` + the two `import mill.*`/`import mill.scalalib.*` lines +
     * [moduleBody]. This writer does NOT police [moduleBody] for a `kettle` substring -- the caller owns
     * the "no other Kettle setting" bar, exactly as `SbtPluginFixture.writeConsumer` does.
     */
    @IgnorableReturnValue
    fun writeConsumer(
        projectDir: Path,
        pluginRepo: Path,
        publishedCoordinate: String,
        moduleBody: String,
        extraHeaderLines: List<String> = [],
        extraSourceFiles: Map<String, String> = emptyMap(),
    ): Path {
        writeFile(projectDir.resolve(".mill-version"), millJvmVersion(MILL_VERSION) + "\n")
        val buildMill = buildString {
            appendLine("""//| repositories: ["${pluginRepo.toUri()}"]""")
            appendLine("""//| mvnDeps: ["$publishedCoordinate"]""")
            extraHeaderLines.forEach { appendLine(it) }
            appendLine("package build")
            appendLine()
            appendLine("import mill.*")
            appendLine("import mill.scalalib.*")
            appendLine("import halotukozak.kettle.mill.KettleModule")
            appendLine()
            appendLine(moduleBody.trimEnd())
        }
        writeFile(projectDir.resolve("build.mill"), buildMill)
        for ([relativePath, content] in extraSourceFiles) {
            writeFile(projectDir.resolve(relativePath), content.trimEnd() + "\n")
        }
        return projectDir
    }

    /**
     * The Mill twin of `SbtPluginFixture.writeDataEnumConsumer` -- hoisted here so other tests share ONE
     * definition rather than authoring drifting copies. Writes a `probe` `ScalaModule with KettleModule`
     * consuming the plain-Kotlin `com.example:kettle-dataenum-fixture:1.0` fixture plus `kotlin-stdlib`,
     * with `mainClass` set to the TASTY-only `TransformMain` entry point (`kettle.dataenum.Money.copy` +
     * a `case Money(amount, _)` match -- unreachable via Java interop). [extraModules] lets a caller (e.g.
     * a cache no-op test) append additional sibling modules to the SAME `build.mill` without re-authoring
     * this method.
     *
     * Mill's default source directory for a module named `probe` is `<projectDir>/probe/src`; if a later
     * Mill version changes it, `mill show probe.sources` is the ground truth to re-check against.
     */
    @IgnorableReturnValue
    fun writeDataEnumConsumer(
        projectDir: Path,
        pluginRepo: Path,
        publishedCoordinate: String,
        fixtureRepo: Path,
        scalaVersion: String,
        kotlinVersion: String,
        extraModules: String = "",
    ): Path {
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
              def main(args: Array[String]): Unit = println("KETTLE-MILL-RUN=" + TransformConsumer.run)
            }
        """.trimIndent()

        val moduleBody = buildString {
            appendLine("object probe extends ScalaModule, KettleModule {")
            appendLine("""  def scalaVersion = "$scalaVersion"""")
            appendLine("""  override def repositories = super.repositories() ++ Seq("${fixtureRepo.toUri()}")""")
            appendLine("  def mvnDeps = Seq(")
            appendLine("""    mvn"com.example:kettle-dataenum-fixture:1.0",""")
            appendLine("""    mvn"org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",""")
            appendLine("  )")
            appendLine("""  def mainClass = Some("kettle.consumer.transform.TransformMain")""")
            appendLine("}")
            if (extraModules.isNotBlank()) {
                appendLine()
                appendLine(extraModules.trimEnd())
            }
        }

        return writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            publishedCoordinate = publishedCoordinate,
            moduleBody = moduleBody,
            extraSourceFiles = mapOf(
                "probe/src/kettle/consumer/transform/TransformConsumer.scala" to transformSource,
            ),
        )
    }

    /**
     * An isolation probe: the Mill twin of `SbtPluginFixture.writeHostileNeighborConsumer`'s shape (READ
     * ONLY, never copied -- different build tool). Writes ONE `build.mill` with TWO top-level modules --
     * Mill's own multi-module-per-file idiom, no separate file needed:
     *   - `hostile`: an unrelated sibling `ScalaModule` declaring a real, OLD, conflicting
     *     `org.ow2.asm:asm:7.0` as a plain compile dependency. It has no source files (Mill's own default
     *     empty `hostile/src`) -- only its `compileClasspath` is ever queried, never `hostile.compile`.
     *   - `probe`: the SAME `ScalaModule with KettleModule` shape [writeDataEnumConsumer] writes, PLUS a
     *     `kettleForkProof` task (a `Class.forName`-based probe run FROM INSIDE the Mill Task's own
     *     execution -- i.e. from whichever JVM, daemon or otherwise, is currently evaluating the build --
     *     printing a `KETTLE-MILL-FORK-PROOF:` line and returning it as the task's own `T[String]` result).
     */
    @IgnorableReturnValue
    fun writeHostileNeighborConsumer(
        projectDir: Path,
        pluginRepo: Path,
        publishedCoordinate: String,
        fixtureRepo: Path,
        scalaVersion: String,
        kotlinVersion: String,
    ): Path {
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
              def main(args: Array[String]): Unit = println("KETTLE-MILL-RUN=" + TransformConsumer.run)
            }
        """.trimIndent()

        val moduleBody = buildString {
            appendLine(
                "// hostile is a real, unrelated sibling module in the SAME build graph,",
            )
            appendLine(
                "// declaring an OLD, conflicting ASM version as a plain compile dependency -- proving Mill's persistent",
            )
            appendLine(
                "// daemon evaluating BOTH modules' tasks does not leak hostile's classpath into probe's, and does not",
            )
            appendLine(
                "// leak Kettle's OWN tool classpath (ASM 9.x / kotlin-metadata-jvm) into hostile's either.",
            )
            appendLine("object hostile extends ScalaModule {")
            appendLine("""  def scalaVersion = "$scalaVersion"""")
            appendLine("""  def mvnDeps = Seq(mvn"org.ow2.asm:asm:7.0")""")
            appendLine("}")
            appendLine()
            appendLine("object probe extends ScalaModule, KettleModule {")
            appendLine("""  def scalaVersion = "$scalaVersion"""")
            appendLine("""  override def repositories = super.repositories() ++ Seq("${fixtureRepo.toUri()}")""")
            appendLine("  def mvnDeps = Seq(")
            appendLine("""    mvn"com.example:kettle-dataenum-fixture:1.0",""")
            appendLine("""    mvn"org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",""")
            appendLine("  )")
            appendLine("""  def mainClass = Some("kettle.consumer.transform.TransformMain")""")
            appendLine()
            appendLine(
                "  // Persistent-daemon fork-proof: Class.forName probes run FROM INSIDE this Mill Task's",
            )
            appendLine(
                "  // own execution -- i.e. from whichever JVM (daemon or otherwise) is currently evaluating this build.",
            )
            appendLine("  def kettleForkProof: T[String] = Task {")
            appendLine("    def probeClass(fqn: String): String = {")
            appendLine("""      try { Class.forName(fqn, false, getClass.getClassLoader); "present" }""")
            appendLine("""      catch { case _: Throwable => "absent" }""")
            appendLine("    }")
            appendLine(
                """    val line = "KETTLE-MILL-FORK-PROOF: consumerMain=" + probeClass("halotukozak.kettle.consumer.ConsumerMain") +""",
            )
            appendLine(
                """      " kotlinMetadata=" + probeClass("kotlin.metadata.jvm.KotlinClassMetadata") +""",
            )
            appendLine(
                """      " asm=" + probeClass("org.objectweb.asm.ClassWriter") +""",
            )
            appendLine(
                """      " consumerSupport=" + probeClass("halotukozak.kettle.consumer.support.KotlinJarClassifier")""",
            )
            appendLine("    println(line)")
            appendLine("    line")
            appendLine("  }")
            appendLine("}")
        }

        return writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            publishedCoordinate = publishedCoordinate,
            moduleBody = moduleBody,
            extraSourceFiles = mapOf(
                "probe/src/kettle/consumer/transform/TransformConsumer.scala" to transformSource,
            ),
        )
    }

    /**
     * The Mill twin of `SbtPluginFixture.writeArrowConsumer`'s shape (READ ONLY, never copied -- different
     * build tool). Writes a `probe` `ScalaModule with KettleModule` consumer resolving the REAL published
     * `io.arrow-kt:arrow-core-jvm:2.2.3` from Maven Central (Mill's own coursier resolver has no Gradle
     * variant selection, so the JVM artifact Gradle itself variant-selects to is named directly -- the
     * SAME published artifact, zero Kettle involvement in Arrow's own build) plus the local
     * `arrow-glue-fixture` glue library published by [publishArrowGlue] and `kotlin-stdlib`. The Scala
     * source is [KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE] verbatim -- ONE definition, shared with
     * the Gradle `ArrowTransformAcceptanceTest` and sbt's `SbtPluginArrowValidationTest`, never duplicated
     * here.
     *
     * The `repositories` override uses the bare-expression `super.repositories() ++ Seq("<uri>")` form
     * (plain URL strings), not a `Task.Anon { ... coursier.maven.MavenRepository(...) }` form -- that form
     * fails to compile against real Mill 1.1.10 (`CoursierModule.repositories` is `Task.Simple[Seq[String]]`,
     * not `Seq[coursier.Repository]`) -- the same already-working form [writeDataEnumConsumer] uses.
     */
    @IgnorableReturnValue
    fun writeArrowConsumer(
        projectDir: Path,
        pluginRepo: Path,
        publishedCoordinate: String,
        glueRepo: Path?,
        scalaVersion: String,
        arrowCoreCoordinate: String = KettleConsumerSampleProject.ARROW_CORE_JVM_COORDINATE,
        additionalArrowCoordinates: List<String> = [],
        consumerSource: String = KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE,
        consumerObject: String = "ArrowTransformConsumer",
    ): Path {
        val kotlinVersion = withClue("system property kettle.kotlinVersion is not set") {
            System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        }
        val arrowMillMainSource = """
            package kettle.consumer.arrow

            object ArrowMillMain {
              def main(args: Array[String]): Unit = {
                println("KETTLE-MILL-ARROW=" + $consumerObject.run())
              }
            }
        """.trimIndent()

        val moduleBody = buildString {
            appendLine("object probe extends ScalaModule, KettleModule {")
            appendLine("""  def scalaVersion = "$scalaVersion"""")
            if (glueRepo != null) {
                appendLine("""  override def repositories = super.repositories() ++ Seq("${glueRepo.toUri()}")""")
            }
            appendLine(
                "  // Real published Arrow, straight from Maven Central. coursier (Mill's own resolver) has no Gradle",
            )
            appendLine(
                "  // variant selection, so the JVM artifact Gradle itself variant-selects to is named directly -- the",
            )
            appendLine("  // SAME published artifact, zero Kettle involvement in Arrow's own build.")
            appendLine("  def mvnDeps = Seq(")
            for (coordinate in [arrowCoreCoordinate] + additionalArrowCoordinates) {
                appendLine("""    mvn"$coordinate",""")
            }
            if (glueRepo != null) {
                appendLine(
                    """    mvn"${KettleConsumerSampleProject.FIXTURE_GROUP}:${KettleConsumerSampleProject.ARROW_GLUE_NAME}:${KettleConsumerSampleProject.ARROW_GLUE_VERSION}",""",
                )
            }
            appendLine(
                "    // Arrow declares kotlin-stdlib as a runtime-only dependency, so it may be absent from Mill's",
            )
            appendLine(
                "    // resolved compile-scope classpath on its own -- but Arrow's derived TASTY references",
            )
            appendLine(
                "    // kotlin.jvm.functions.FunctionN, which scalac must see as a Java-interop class.",
            )
            appendLine("    // KotlinJarClassifier passes this jar through byte-unchanged, it does not derive it.")
            appendLine("""    mvn"org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",""")
            appendLine("  )")
            appendLine("""  def mainClass = Some("kettle.consumer.arrow.ArrowMillMain")""")
            appendLine("}")
        }

        return writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            publishedCoordinate = publishedCoordinate,
            moduleBody = moduleBody,
            extraSourceFiles = mapOf(
                "probe/src/kettle/consumer/arrow/$consumerObject.scala" to consumerSource,
                "probe/src/kettle/consumer/arrow/ArrowMillMain.scala" to arrowMillMainSource,
            ),
        )
    }

    /**
     * Publishes the plain-kotlinc `com.example:arrow-glue-fixture:1.0` jar (the same one
     * [halotukozak.kettle.gradle.ArrowTransformAcceptanceTest] and `SbtPluginFixture.publishArrowGlue` consume)
     * into [repoRoot] as a local Maven-format repo, mirroring this plugin's own `publishFixture`.
     */
    @IgnorableReturnValue
    fun publishArrowGlue(repoRoot: Path): Path = publishArrowGlueFixture(repoRoot)

    /**
     * Reimplements `extractJsonArrayEntries` (private in `MillClasspathOverrideProbeTest`, not reused
     * directly): the substring between the first `[` and the last `]`, then every double-quoted string
     * in it.
     */
    fun showJsonEntries(output: String): List<String> {
        val start = output.indexOf('[')
        val end = output.lastIndexOf(']')
        withClue({ "no JSON array bracket block in mill show output:\n$output" }) {
            start shouldBeInRange 0..<end
        }
        val block = output.substring(start, end + 1)
        return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(block).map { it.groupValues[1] }.toList()
    }

    /** `ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>` -- Mill's own `PathRef` JSON serialization form. */
    private val PATH_REF_ENTRY = Regex("^q?ref:v\\d+:[0-9a-fA-F]+:(/.*)$")

    /**
     * A `show <module>.compileClasspath`/`runClasspath` JSON array's entries are `PathRef`s, serialized as
     * `ref:v0:<hash>:<path>` (or `qref:v1:...` for a "quick" ref) -- NOT the bare filesystem path
     * [showJsonEntries] alone would suggest. Resolves each entry down to its underlying [path], for
     * File/ZipFile-based content inspection. A raw `File(rawEntry).isFile` check is always false on the
     * un-resolved ref-string, which otherwise silently hides the derived entry from a naive filename-based
     * filter.
     */
    fun resolveClasspathPaths(output: String): List<String> = showJsonEntries(output).map { entry ->
        PATH_REF_ENTRY.find(entry)?.groupValues?.get(1) ?: entry
    }
}

class PublishResult(
    val repo: Path,
    val coordinate: String,
    val artifactName: String,
    val rung: String,
    val log: String,
)
