package dev.kettle.gradle.spike

import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 26 / TSPIKE-01 (Wave 0): writes the four scratch sbt builds every later probe plan
 * (26-02/03/04) drives via [ExternalLauncher]. Mirrors `dev.kettle.gradle.support.KettleConsumerSampleProject`'s
 * writer shape: `object`, public `write*(projectDir: Path, ...): Path` entry points, files written to a
 * JUnit `@TempDir` (throwaway, never published).
 */
object SbtScratchProject {
    /** The installed launcher's own version (`/opt/homebrew/bin/sbt` bootstraps whatever `sbt.version` names). */
    const val DEFAULT_SBT_1X: String = "1.10.7"

    /** 26-RESEARCH § "Standard Stack": current sbt 2.x head. */
    const val DEFAULT_SBT_2X: String = "2.0.4"

    const val FIXTURE_GROUP: String = "com.example"
    const val FIXTURE_NAME: String = "kettle-dataenum-fixture"
    const val FIXTURE_VERSION: String = "1.0"

    const val PROBE_PLUGIN_ORG: String = "dev.kettle.probe"
    const val PROBE_PLUGIN_NAME: String = "kettle-sbt-probe"
    const val PROBE_PLUGIN_VERSION: String = "0.1.0-SNAPSHOT"

    /**
     * `kettle.dataenum.Money`'s real Java-interop accessor, read off the actual fixture jar with
     * `javap -classpath <fixtureJar> kettle.dataenum.Money` (measured 2026-09-07, this repo's
     * `kettle-testkit` `dataEnumSealedFixture` build) -- NOT guessed. `data class Money(val amount: Int,
     * val currency: String)` compiles to a plain `getAmount()` getter, the default Kotlin property-accessor
     * naming convention.
     */
    const val MONEY_INTEROP_ACCESSOR: String = "getAmount()"

    /**
     * The sbt analogue of `KettleConsumerGradlePlugin`'s `detachedConfiguration` -- `dev.kettle:kettle-consumer`
     * resolves ONLY into a hidden Ivy configuration nothing on `Compile`/`Runtime` extends -- plus a genuine
     * forked `ConsumerMain` subprocess (`Fork.java`, never an in-process `run` task -- PITFALLS #9's
     * `sys.exit` caveat). When [fallbackToolJars] is non-empty, the tool classpath is pinned to those exact
     * jars (26-02's recorded Phase-27 fallback) instead of resolving `dev.kettle:kettle-consumer` from
     * [kettleTestRepo].
     */
    fun writeIsolationProbe(
        projectDir: Path,
        fixtureRepo: Path,
        kettleTestRepo: Path,
        kettleVersion: String,
        scalaVersion: String,
        sbtVersion: String = DEFAULT_SBT_1X,
        kotlinVersion: String,
        fallbackToolJars: List<Path> = emptyList(),
    ): Path {
        writeCommon(projectDir, sbtVersion)

        val fixtureRepoUri = fixtureRepo.toUri().toString()
        val kettleTestRepoUri = kettleTestRepo.toUri().toString()

        val toolClasspathLines =
            if (fallbackToolJars.isEmpty()) {
                """
                libraryDependencies += "dev.kettle" % "kettle-consumer" % "$kettleVersion" % KettleTool.name,
                kettleToolClasspath := Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data),
                """.trimIndent()
            } else {
                val fallbackFiles =
                    fallbackToolJars.joinToString(", ") { "file(\"${it.toAbsolutePath()}\")" }
                """
                // FALLBACK: sbt could not resolve dev.kettle:kettle-consumer's unique-versioned Gradle
                // snapshot from a file:// repo -- pinned to Gradle's own resolved kettleConsumerTool jars
                // instead (26-02's recorded Phase-27 finding).
                kettleToolClasspath := Seq($fallbackFiles),
                """.trimIndent()
            }

        val buildSbt =
            """
            // Phase 26 / TSPIKE-01: the sbt analogue of KettleConsumerGradlePlugin's detachedConfiguration --
            // kettle-consumer resolves ONLY into a hidden Ivy configuration nothing on Compile/Runtime extends.
            lazy val KettleTool = config("kettle-tool").hide

            lazy val kettleToolClasspath = taskKey[Seq[File]]("resolved kettle-consumer tool jars, isolated")
            lazy val kettleDerive = taskKey[File]("fork ConsumerMain over the fixture jar, out-of-process")

            ThisBuild / scalaVersion := "$scalaVersion"

            lazy val root = (project in file("."))
              .settings(
                name := "kettle-sbt-isolation-probe",
                ivyConfigurations += KettleTool,
                externalResolvers := Seq(
                  "fixture-repo" at "$fixtureRepoUri",
                  "kettle-test-repo" at "$kettleTestRepoUri",
                  Resolver.mavenCentral
                ),
                libraryDependencies += "$FIXTURE_GROUP" % "$FIXTURE_NAME" % "$FIXTURE_VERSION",
                libraryDependencies += "org.jetbrains.kotlin" % "kotlin-stdlib" % "$kotlinVersion",
                $toolClasspathLines
                kettleDerive := {
                  val tool = kettleToolClasspath.value
                  val cp = (Compile / externalDependencyClasspath).value.map(_.data)
                  val fixture = cp.find(_.getName.startsWith("$FIXTURE_NAME"))
                    .getOrElse(sys.error("fixture jar not on Compile/externalDependencyClasspath: " + cp.mkString(",")))
                  val out = target.value / "kettle-derived" / "$FIXTURE_NAME-$FIXTURE_VERSION-kettle-derived.jar"
                  IO.createDirectory(out.getParentFile)
                  val args = Seq("-cp", tool.map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
                    "dev.kettle.consumer.ConsumerMain", fixture.getAbsolutePath, out.getAbsolutePath) ++
                    cp.map(_.getAbsolutePath)
                  val exit = Fork.java(ForkOptions(), args)
                  if (exit != 0) sys.error("ConsumerMain exited " + exit)
                  out
                }
              )
            """.trimIndent() + "\n"
        write(projectDir.resolve("build.sbt"), buildSbt)

        val probeScala =
            """
            package probe

            /** Java-interop shape only: the fixture jar on this classpath is the PLAIN Kotlin jar (no TASTY), so a
             *  successful compile here proves the fixture resolved -- it is NOT a TASTY claim. */
            object Probe:
              def run(): Int = new kettle.dataenum.Money(5, "USD").$MONEY_INTEROP_ACCESSOR
            """.trimIndent() + "\n"
        write(projectDir.resolve("src/main/scala/probe/Probe.scala"), probeScala)

        return projectDir
    }

    /**
     * 26-RESEARCH § "Code Examples" -> "sbt: minimal plugin shell for the major-split probe" -- the
     * sbt-major split shell. `import sbt._` / `import sbt.Keys._` (underscore form) so this file compiles
     * on BOTH Scala 2.12 (sbt 1.x) and Scala 3 (sbt 2.x); the Scala-3-only wildcard-import syntax is NOT
     * used here since it would defeat the probe.
     */
    fun writePluginShell(
        projectDir: Path,
        sbtVersion: String,
        publishRepo: Path? = null,
    ): Path {
        writeCommon(projectDir, sbtVersion, pluginsSbt = "")

        val publishToLine =
            if (publishRepo != null) {
                """publishTo := Some("probe-repo" at "${publishRepo.toUri()}")"""
            } else {
                ""
            }

        val buildSbt =
            """
            ThisBuild / organization := "$PROBE_PLUGIN_ORG"
            ThisBuild / version := "$PROBE_PLUGIN_VERSION"

            sbtPlugin := true
            name := "$PROBE_PLUGIN_NAME"
            $publishToLine
            """.trimIndent() + "\n"
        write(projectDir.resolve("build.sbt"), buildSbt)

        // FORCED CORRECTION (26-03 / FC-1.5a, real sbt error): the original `Compile / externalDependencyClasspath
        // := (Compile / externalDependencyClasspath).value` setting compiled fine under sbt 1.10.7 but FAILED
        // under a real sbt 2.0.4 compile with "given evidence sjsonnew.JsonFormat[sbt.Keys.Classpath] is not
        // found; opt out of caching by annotating the key with @transient, or as foo := Def.uncached(...), or
        // provide a given value" -- sbt 2.x's new build-value persistent-caching model requires a JsonFormat
        // instance (or an explicit opt-out) for non-trivially-serializable task-value types. All three
        // sbt-suggested opt-outs are sbt-2.x-only syntax (macro-recognised `@transient`, `Def.uncached`, Scala-3
        // `given`) and would NOT compile under sbt 1.x's Scala-2.12 parser, so they cannot be added to a source
        // file meant to be byte-identical across both majors. Simplified to a plain String-typed setting
        // (`name := name.value`), which sjson-new already has a built-in JsonFormat for -- this sidesteps the
        // caching pitfall entirely while still exercising a real `AutoPlugin` / `projectSettings` task-value
        // reference, which is all FC-1.5a needs (major-split compile target, not classpath plumbing -- that is
        // 26-02's FC-1.1/1.2 concern).
        val pluginScala =
            """
            import sbt._
            import sbt.Keys._

            object KettleProbePlugin extends AutoPlugin {
              override def trigger = allRequirements
              override lazy val projectSettings = Seq(
                name := name.value
              )
            }
            """.trimIndent() + "\n"
        write(projectDir.resolve("src/main/scala/KettleProbePlugin.scala"), pluginScala)

        return projectDir
    }

    /** The negative control for the cross-suffix split: a consumer build on the OTHER sbt major `addSbtPlugin`s the shell. */
    fun writeConsumerWithPlugin(
        projectDir: Path,
        sbtVersion: String,
        pluginRepo: Path,
        scalaVersion: String,
    ): Path {
        val pluginRepoUri = pluginRepo.toUri().toString()
        writeCommon(
            projectDir,
            sbtVersion,
            pluginsSbt =
                """
                resolvers += "probe-repo" at "$pluginRepoUri"
                addSbtPlugin("$PROBE_PLUGIN_ORG" % "$PROBE_PLUGIN_NAME" % "$PROBE_PLUGIN_VERSION")
                """.trimIndent() + "\n",
        )

        val buildSbt =
            """
            ThisBuild / scalaVersion := "$scalaVersion"
            name := "kettle-sbt-plugin-consumer-probe"
            """.trimIndent() + "\n"
        write(projectDir.resolve("build.sbt"), buildSbt)

        return projectDir
    }

    /**
     * 26-RESEARCH § "Code Examples" -> "Local shadow Maven repo fixture". When [shadowRepo] is `null` the
     * `"shadow"` resolver entry is omitted -- that is probe C's cold first half (warm-cache variant).
     *
     * FORCED CORRECTION (26-04 / FC-2.1 & FC-2.2, real sbt error): the original template set
     * `externalResolvers := Seq("shadow" at ..., "original" at ...)` with NO Central entry at all,
     * intending "nothing but these two repos can win". Measured: a real sbt 1.10.7 run then FAILED at
     * `update` with `sbt.librarymanagement.ResolveException: Error downloading
     * org.scala-lang:scala3-library_3:<v> ... Not found` in both local repos -- the scratch project's own
     * Scala 3 standard library (pulled in transitively by `ThisBuild / scalaVersion`) is on Maven Central,
     * not in either `file://` repo, so replacing all resolvers broke the build before the shadow-vs-original
     * question could even be asked. Corrected: `Resolver.mavenCentral` is APPENDED after shadow and
     * original. `com.example:foo:1.0` does not exist on Central (404), so Central only ever services the
     * Scala toolchain; the shadow-still-prepended-before-original ordering remains the sole determinant of
     * which `foo-1.0.jar` wins -- the measurement is intact.
     */
    fun writeShadowRepoProbe(
        projectDir: Path,
        originalRepo: Path,
        shadowRepo: Path?,
        coursierCache: Path,
        scalaVersion: String,
        sbtVersion: String = DEFAULT_SBT_1X,
    ): Path {
        writeCommon(projectDir, sbtVersion)

        val originalUri = originalRepo.toUri().toString()
        val localResolvers =
            if (shadowRepo != null) {
                val shadowUri = shadowRepo.toUri().toString()
                """"shadow" at "$shadowUri", "original" at "$originalUri""""
            } else {
                """"original" at "$originalUri""""
            }

        val buildSbt =
            """
            ThisBuild / scalaVersion := "$scalaVersion"

            lazy val root = (project in file("."))
              .settings(
                name := "kettle-shadow-repo-probe",
                // shadow PREPENDED before original; Resolver.mavenCentral appended LAST purely so the
                // scratch project's own scala3-library_3 can resolve -- com.example:foo:1.0 is not on
                // Central, so shadow-vs-original ordering is still the only thing that decides which
                // foo-1.0.jar wins. No ~/.ivy2 (externalResolvers replaces the default chain entirely).
                externalResolvers := Seq($localResolvers, Resolver.mavenCentral),
                csrCacheDirectory := file("${coursierCache.toAbsolutePath()}"),
                libraryDependencies += "com.example" % "foo" % "1.0"
              )
            """.trimIndent() + "\n"
        write(projectDir.resolve("build.sbt"), buildSbt)

        return projectDir
    }

    /** `project/build.properties` is always written as `sbt.version=<sbtVersion>`; `project/plugins.sbt` is
     *  always written (possibly empty) so the scratch build never inherits anything ambient. */
    private fun writeCommon(
        projectDir: Path,
        sbtVersion: String,
        pluginsSbt: String = "",
    ) {
        write(projectDir.resolve("project/build.properties"), "sbt.version=$sbtVersion\n")
        write(projectDir.resolve("project/plugins.sbt"), pluginsSbt)
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
