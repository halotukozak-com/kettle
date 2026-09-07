package dev.kettle.gradle.spike

import dev.kettle.gradle.support.KettleConsumerSampleProject
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * Phase 27 / SBT-01..04: the two-phase test topology 27-RESEARCH § "Real-directory vs. scratch-directory
 * test topology" identified as the one genuinely new harness capability. [publishOnce] runs a real
 * `sbt publish` against the REAL, checked-in `kettle-sbt-plugin/` module directory (NOT a `@TempDir`);
 * [writeConsumer] then writes a from-scratch consumer that `addSbtPlugin`s the resulting artifact.
 */
object SbtPluginFixture {
    const val SBT_PLUGIN_DIR_PROPERTY = "kettle.sbtPluginDir"
    const val ORG = "dev.kettle"
    const val NAME = "kettle-sbt-plugin"

    /** sbt 1.x cross-version suffix, MEASURED in 26-03 (evidence/26-03-fc15-cross-major-resolution.txt). */
    const val CROSS_SUFFIX = "_2.12_1.0"
    const val VERSION = "0.1.0-SNAPSHOT"
    const val SBT_1X = "1.10.7"

    /** `dev.kettle:kettle-sbt-plugin_2.12_1.0:0.1.0-SNAPSHOT` -- the published, cross-versioned coordinate. */
    val publishedCoordinate: String get() = "$ORG:$NAME$CROSS_SUFFIX:$VERSION"

    fun pluginDir(): Path =
        Path.of(
            requireNotNull(System.getProperty(SBT_PLUGIN_DIR_PROPERTY)) {
                "$SBT_PLUGIN_DIR_PROPERTY is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        )

    /** `build/` -- the parent of `kettle.testRepo` (`build/kettle-test-repo`). */
    fun buildDir(): Path =
        Path.of(
            requireNotNull(System.getProperty("kettle.testRepo")) { "kettle.testRepo is not set" },
        ).parent

    @Volatile
    private var published: Path? = null

    /**
     * Runs a real `sbt publish` against the REAL [pluginDir]. Idempotent per JVM but ALWAYS publishes on
     * the first call -- never skips on "artifact already present" (a stale plugin jar silently passing is
     * the exact failure mode this guard prevents; the Gradle-side `inputs.dir(kettle-sbt-plugin/src)`
     * wiring makes the whole test task re-run when the module changes). Returns the `file://` repo root
     * the plugin was published into (`build/kettle-test-repo`, the module's own `publishTo` default).
     */
    @Synchronized
    fun publishOnce(): Path {
        published?.let { return it }
        val repo = buildDir().resolve("kettle-test-repo")
        // Persistent isolation under build/ (already gitignored) so sbt's boot/coursier dirs stay warm
        // across runs -- the ONE place in Phase 27 that deliberately does not use a per-run @TempDir.
        val isolation = ExternalLauncher.isolationRoot(buildDir().resolve("kettle-sbt-isolation"))
        ExternalLauncher.runSbt(
            projectDir = pluginDir(),
            isolation = isolation,
            commands = listOf("publish"),
            timeoutMinutes = 20,
        ).requireSuccess("sbt publish of the real kettle-sbt-plugin module")
        published = repo
        return repo
    }

    /**
     * The published plugin's own descriptor: a Maven `*.pom` under
     * `<repo>/dev/kettle/kettle-sbt-plugin_2.12_1.0/0.1.0-SNAPSHOT/`, falling back to any `ivy-*.xml`
     * under `<repo>/dev.kettle/kettle-sbt-plugin/...` if sbt published Ivy-style despite
     * `publishMavenStyle := true`. Which layout was produced is RECORDED by the caller, not branched over
     * silently.
     */
    fun publishedPomOrIvy(repo: Path): Path {
        val mavenDir = repo.resolve("dev/kettle/$NAME$CROSS_SUFFIX/$VERSION")
        if (Files.isDirectory(mavenDir)) {
            Files.list(mavenDir).use { stream ->
                val pom = stream.filter { it.name.endsWith(".pom") }.findFirst()
                if (pom.isPresent) return pom.get()
            }
        }
        val ivyRoot = repo.resolve("dev.kettle/$NAME")
        if (Files.isDirectory(ivyRoot)) {
            Files.walk(ivyRoot).use { stream ->
                val ivy =
                    stream.filter {
                        val n = it.name
                        n == "ivy.xml" || (n.startsWith("ivy-") && n.endsWith(".xml"))
                    }.findFirst()
                if (ivy.isPresent) return ivy.get()
            }
        }
        val devKettle = repo.resolve("dev/kettle")
        val listing =
            if (Files.isDirectory(devKettle)) {
                Files.walk(devKettle).use { s -> s.map { it.toString() }.sorted().toList().joinToString("\n") }
            } else {
                "(no dev/kettle dir under $repo)"
            }
        error("no published .pom or ivy-*.xml for $publishedCoordinate under $repo\n--- recursive listing of $devKettle ---\n$listing")
    }

    /** Recursive listing of `<repo>/dev/kettle/` for failure messages. */
    fun devKettleListing(repo: Path): String {
        val devKettle = repo.resolve("dev/kettle")
        if (!Files.isDirectory(devKettle)) return "(no dev/kettle dir under $repo)"
        return Files.walk(devKettle).use { s -> s.map { it.toString() }.sorted().toList().joinToString("\n") }
    }

    /**
     * Writes a from-scratch consumer: `project/build.properties` (`sbt.version=1.10.7`),
     * `project/plugins.sbt` (exactly one resolver line + one `addSbtPlugin` line + any [extraPluginsSbtLines]),
     * and `build.sbt` = exactly [buildSbtBody]. This writer does NOT police [buildSbtBody] for a `kettle`
     * substring -- the caller is responsible for SBT-01's "no other Kettle line" bar.
     *
     * [extraSourceFiles] writes additional source files (key = path relative to [projectDir], e.g.
     * `"src/main/scala/kettle/consumer/transform/TransformConsumer.scala"`) -- SBT-01's acceptance test
     * uses this for its TASTY-only Scala 3 construct + `@main`-style entry point.
     */
    fun writeConsumer(
        projectDir: Path,
        pluginRepo: Path,
        @Suppress("UNUSED_PARAMETER") scalaVersion: String,
        extraPluginsSbtLines: String = "",
        buildSbtBody: String,
        extraSourceFiles: Map<String, String> = emptyMap(),
    ): Path {
        write(projectDir.resolve("project/build.properties"), "sbt.version=$SBT_1X\n")
        val pluginsSbt =
            buildString {
                appendLine("""resolvers += "kettle-plugin-repo" at "${pluginRepo.toUri()}"""")
                appendLine("""addSbtPlugin("$ORG" % "$NAME" % "$VERSION")""")
                if (extraPluginsSbtLines.isNotBlank()) appendLine(extraPluginsSbtLines.trim())
            }
        write(projectDir.resolve("project/plugins.sbt"), pluginsSbt)
        write(projectDir.resolve("build.sbt"), buildSbtBody.trimEnd() + "\n")
        extraSourceFiles.forEach { (relativePath, content) ->
            write(projectDir.resolve(relativePath), content.trimEnd() + "\n")
        }
        return projectDir
    }

    /**
     * Phase 27 / SBT-02 & SBT-03: the SAME from-scratch `kettle-dataenum-fixture` consumer
     * [SbtPluginSubstitutionTest] (27-02) built inline for SBT-01 -- hoisted here so SBT-02's cache no-op
     * test and SBT-03's hostile-neighbour + fork-proof tests share ONE definition rather than two drifting
     * copies. Zero other Kettle lines in `build.sbt` beyond the fixture coordinate (SBT-01's bar,
     * preserved even though these callers don't re-assert it). `Compile / run / fork := true` forces a
     * genuinely separate JVM for `run`; `TransformMain` prints `KETTLE-SBT-RUN=8` on a real compile of a
     * TASTY-only Scala 3 construct (`Money.copy` + a `case Money(amount, _)` match) -- rung-3 real-JVM
     * evidence any caller that runs `run` can assert on.
     */
    fun writeDataEnumConsumer(
        projectDir: Path,
        pluginRepo: Path,
        fixtureRepo: Path,
        scalaVersion: String,
        kotlinVersion: String,
    ): Path {
        val transformSource =
            """
            package kettle.consumer.transform

            import kettle.dataenum.Money

            object TransformConsumer:
              def run: Int =
                val bumped = Money(5, "USD").copy(amount = 8)
                bumped match
                  case Money(amount, _) => amount

            object TransformMain:
              def main(args: Array[String]): Unit = println("KETTLE-SBT-RUN=" + TransformConsumer.run)
            """.trimIndent()

        val buildSbtBody =
            """
            ThisBuild / scalaVersion := "$scalaVersion"
            name := "kettle-sbt-delivery-dataenum-consumer"
            resolvers += "fixture-repo" at "${fixtureRepo.toUri()}"
            libraryDependencies += "com.example" % "kettle-dataenum-fixture" % "1.0"
            libraryDependencies += "org.jetbrains.kotlin" % "kotlin-stdlib" % "$kotlinVersion"
            Compile / run / fork := true
            """.trimIndent()

        return writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            scalaVersion = scalaVersion,
            buildSbtBody = buildSbtBody,
            extraSourceFiles =
                mapOf(
                    "src/main/scala/kettle/consumer/transform/TransformConsumer.scala" to transformSource,
                ),
        )
    }

    /**
     * Phase 27 / SBT-04: a from-scratch scratch-consumer that resolves the REAL published
     * `io.arrow-kt:arrow-core-jvm:2.2.3` from Maven Central (falling back to the plain `arrow-core`
     * coordinate if the JVM-suffixed one does not resolve -- SBT-04's literal wording, see
     * [SbtPluginArrowValidationTest]) plus the local `arrow-glue-fixture` glue library published by
     * [publishArrowGlue], compiles and forks a real JVM printing `KETTLE-SBT-ARROW=<ARROW_EXPECTED_RUN_OUTPUT>`.
     * The Scala source is [KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE] verbatim -- ONE definition,
     * shared with the shipped v1.2 Gradle `ArrowTransformAcceptanceTest`, never duplicated here.
     */
    fun writeArrowConsumer(
        projectDir: Path,
        pluginRepo: Path,
        glueRepo: Path,
        scalaVersion: String,
        arrowCoreCoordinate: String = KettleConsumerSampleProject.ARROW_CORE_JVM_COORDINATE,
    ): Path {
        val (arrowGroup, arrowArtifact, arrowVersion) = arrowCoreCoordinate.split(":").let { Triple(it[0], it[1], it[2]) }
        val (stdlibGroup, stdlibArtifact, stdlibVersion) =
            KettleConsumerSampleProject.ARROW_STDLIB_COORDINATE.split(":").let { Triple(it[0], it[1], it[2]) }

        val buildSbtBody =
            """
            ThisBuild / scalaVersion := "$scalaVersion"
            name := "sbt-plugin-arrow-probe"
            resolvers += "glue-repo" at "${glueRepo.toUri()}"
            // Real published Arrow, straight from Maven Central. sbt/Ivy has no Gradle variant selection, so the
            // JVM artifact Gradle variant-selects to is named directly -- the SAME published artifact, zero Kettle
            // involvement in Arrow's own build.
            libraryDependencies += "$arrowGroup" % "$arrowArtifact" % "$arrowVersion"
            libraryDependencies += "${KettleConsumerSampleProject.FIXTURE_GROUP}" % "${KettleConsumerSampleProject.ARROW_GLUE_NAME}" % "${KettleConsumerSampleProject.ARROW_GLUE_VERSION}"
            // Arrow declares kotlin-stdlib as a runtime-only dependency, so it is absent from the compile classpath
            // -- but Arrow's derived TASTY references kotlin.jvm.functions.FunctionN, which scalac must see as a
            // Java-interop class. KotlinJarClassifier passes this jar through byte-unchanged.
            libraryDependencies += "$stdlibGroup" % "$stdlibArtifact" % "$stdlibVersion"
            // NOT Kettle-specific: forces a genuinely separate JVM for `run` (rung-3 evidence).
            Compile / run / fork := true
            Compile / mainClass := Some("kettle.consumer.arrow.ArrowSbtMain")
            """.trimIndent()

        val arrowSbtMainSource =
            """
            package kettle.consumer.arrow

            object ArrowSbtMain:
              def main(args: Array[String]): Unit =
                println("KETTLE-SBT-ARROW=" + ArrowTransformConsumer.run())
            """.trimIndent()

        return writeConsumer(
            projectDir = projectDir,
            pluginRepo = pluginRepo,
            scalaVersion = scalaVersion,
            buildSbtBody = buildSbtBody,
            extraSourceFiles =
                mapOf(
                    "src/main/scala/kettle/consumer/arrow/ArrowTransformConsumer.scala" to
                        KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE,
                    "src/main/scala/kettle/consumer/arrow/ArrowSbtMain.scala" to arrowSbtMainSource,
                ),
        )
    }

    /**
     * Publishes the plain-kotlinc `com.example:arrow-glue-fixture:1.0` jar (the same one
     * [dev.kettle.gradle.ArrowTransformAcceptanceTest] consumes on the Gradle side) into [repoRoot] as a
     * local Maven-format repo, mirroring [publishFixture].
     */
    fun publishArrowGlue(repoRoot: Path): Path {
        val glueJar =
            Path.of(
                requireNotNull(System.getProperty("kettle.arrowGlueFixture.jar")) {
                    "kettle.arrowGlueFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
                }.substringBefore(File.pathSeparatorChar),
            )
        return LocalMavenRepoFixture.publishJar(
            repoRoot = repoRoot,
            group = KettleConsumerSampleProject.FIXTURE_GROUP,
            artifact = KettleConsumerSampleProject.ARROW_GLUE_NAME,
            version = KettleConsumerSampleProject.ARROW_GLUE_VERSION,
            jar = glueJar,
        )
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
