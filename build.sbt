val scala3Version = "3.8.3"
val kotlinVersion = "2.1.20"

ThisBuild / version := "0.1.0-SNAPSHOT"
ThisBuild / scalaVersion := scala3Version
ThisBuild / organization := "io.github.halotukozak"

lazy val plugin = project
  .in(file("plugin"))
  .settings(
    name := "kettle-generator",
    scalacOptions += "-Yexplicit-nulls",
    // Published as Java artifact (no _3 suffix) so sbt plugin (Scala 2.12) can resolve it
    crossPaths := false,
    // Publish the fat jar as the main artifact
    Compile / packageBin := assembly.value,
    libraryDependencies ++= Seq(
      "org.jetbrains.kotlin" % "kotlin-metadata-jvm" % kotlinVersion,
      "org.ow2.asm" % "asm" % "9.7.1",
      "org.scalameta" %% "scalameta" % "4.15.2",
      "org.scala-lang" %% "scala3-compiler" % scala3Version,
      "org.scalameta" %% "munit" % "1.0.3" % Test,
      "org.jetbrains.kotlin" % "kotlin-stdlib" % kotlinVersion % Test,
      // Added in Phase 15-02 to enable Option 1 scope alignment in MilestoneGateTest
      // (scan all 4 production jars, matching sbt example/compile scope)
      "io.arrow-kt" % "arrow-core-jvm" % "2.1.2" % Test,
      "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.6.2" % Test,
      "org.jetbrains.kotlinx" % "kotlinx-io-core-jvm" % "0.6.0" % Test,
      "org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0" % Test,
      // Phase 40-01 (TASTY-01): tasty-core promoted from % Test to Compile scope. DriverEmissionHarness
      // (Plan 40-02) references TastyHeaderUnpickler / TastyFormat from main code paths. Already
      // transitively present via scala3-compiler_3:scala3Version; explicit declaration documents intent +
      // decouples from future scala3-compiler version drift.
      "org.scala-lang" %% "tasty-core" % scala3Version,
      // Phase 40-01 (TASTY-02): tasty-query for round-trip TASTy structural validation in tests.
      // 1.8.0 targets Scala 3.8.x classfile format. Smoke usage in DriverEmissionHarnessTest;
      // substantive round-trip parity tests land in Phase 44 PARITY-04.
      "ch.epfl.scala" %% "tasty-query" % "1.8.0" % Test,
    ),
    testFrameworks += new TestFramework("munit.Framework"),
    // Parallel test execution re-enabled in Phase 20 after @volatile state refactor.
    assembly / assemblyMergeStrategy := {
      case "plugin.properties" => MergeStrategy.first
      case PathList("META-INF", "services", _*) => MergeStrategy.concat
      case PathList("META-INF", _*) => MergeStrategy.discard
      case _ => MergeStrategy.first
    },
  )

lazy val runtime = project
  .in(file("runtime"))
  .settings(
    name := "kettle-runtime",
    libraryDependencies ++= Seq(
      "org.jetbrains.kotlin" % "kotlin-stdlib" % kotlinVersion,
      "org.scalameta" %% "munit" % "1.0.3" % Test,
      // Added Phase 29-03: ArrowOperatorTest exercises arrow.core.* statics via reflection
      "io.arrow-kt" % "arrow-core-jvm" % "2.1.2" % Test,
    ),
    testFrameworks += new TestFramework("munit.Framework"),
  )

lazy val arrow = project
  .in(file("arrow"))
  .dependsOn(runtime)
  .settings(
    name := "kettle-arrow",
    libraryDependencies ++= Seq(
      "io.arrow-kt" % "arrow-core-jvm" % "2.1.2",
    ),
  )

lazy val datetime = project
  .in(file("datetime"))
  .dependsOn(runtime)
  .settings(
    name := "kettle-datetime",
    libraryDependencies ++= Seq(
      "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.6.2",
    ),
  )

val generateKotlinExtensions = taskKey[Seq[File]]("Generate Scala extension methods from Kotlin jars")

// Phase 41-03 (DUAL-03): parallel TASTy-emit task. Runs GeneratorMain with
// -DkotlinInteropEmitMode=Tasty so the captured .tasty + .class pairs land under the
// user-supplied outputDir (relocation logic in GeneratorMain.relocateCaptures, Plan 41-03 Task 1).
// Wired into example project's Compile / unmanagedClasspath below so downstream consumers see
// TASTy artifacts during dual-emit transition. Phase 45 cutover criterion flips the default;
// until then, the legacy generateKotlinExtensions task remains the source-of-truth source-gen.
val generateKotlinTastyArtifacts = taskKey[Seq[File]]("Generate Scala extension methods as .tasty + .class via Driver-harvest")

lazy val example = project
  .in(file("example"))
  .dependsOn(runtime, arrow, datetime)
  .settings(
    publish / skip := true,
    libraryDependencies ++= Seq(
      "org.jetbrains.kotlin" % "kotlin-stdlib" % kotlinVersion,
      "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.6.2",
      "org.jetbrains.kotlinx" % "kotlinx-io-core-jvm" % "0.6.0",
      "org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0",
      "io.arrow-kt" % "arrow-core-jvm" % "2.1.2",
      "io.ktor" % "ktor-server-core-jvm" % "3.0.3",
      "io.ktor" % "ktor-server-netty-jvm" % "3.0.3",
      "io.ktor" % "ktor-client-core-jvm" % "3.0.3",
      "io.ktor" % "ktor-client-cio-jvm" % "3.0.3",
      "org.scalameta" %% "munit" % "1.0.3" % Test,
    ),
    testFrameworks += new TestFramework("munit.Framework"),
    generateKotlinExtensions := {
      val log = streams.value.log
      val outputDir = (Compile / sourceManaged).value / "kotlin-interop"
      val pluginJar = (plugin / assembly).value
      val cp = (Compile / dependencyClasspath).value.files
      val kotlinJars = cp.filter { f =>
        val n = f.getName
        val isCandidate = n.endsWith(".jar") && (n.contains("kotlin") || n.contains("arrow"))
        // kotlinx-coroutines and ktor are excluded — see note below. They contain suspend
        // functions (v2.1 Out of Scope) and Sealed class Mirror types with unresolved type
        // parameters that break Scala 3 compilation.
        val isExcluded = n.contains("kotlinx-coroutines") || n.contains("ktor") ||
          n.contains("kotlinx-serialization") || n.contains("kotlin-reflect")
        isCandidate && !isExcluded
      }
      // Note: Ktor + kotlinx-coroutines intentionally excluded from kettle extension generation:
      //   (1) Ktor transitively pulls kotlinx.coroutines which uses extensive suspend functions
      //       (v2.1 Out of Scope per PROJECT.md) and Sealed class Mirror types with unresolved
      //       type parameters (v3 SealedClassGenerator concern).
      //   (2) Ktor's primary API surface is classes (HttpClient, embeddedServer, Application),
      //       not extension functions — Scala can use them directly without kettle wrappers.

      log.info(s"[kotlin-interop] Generating extensions from ${kotlinJars.size} Kotlin jar(s)")

      val exitCode = Fork.java(
        ForkOptions()
          .withRunJVMOptions(Vector.empty)
          .withOutputStrategy(OutputStrategy.LoggedOutput(log)),
        Seq(
          "-cp", (pluginJar +: kotlinJars).map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
          "kotlininterop.GeneratorMain",
          outputDir.getAbsolutePath
        ) ++ kotlinJars.map(_.getAbsolutePath)
      )
      if (exitCode != 0) sys.error(s"Generator failed with exit code $exitCode")

      (outputDir ** "*.scala").get
    },
    Compile / sourceGenerators += generateKotlinExtensions.taskValue,
    generateKotlinTastyArtifacts := {
      val log = streams.value.log
      val outputDir = (Compile / target).value / "kotlin-interop-tasty"
      val pluginJar = (plugin / assembly).value
      val cp = (Compile / dependencyClasspath).value.files
      val kotlinJars = cp.filter { f =>
        val n = f.getName
        val isCandidate = n.endsWith(".jar") && (n.contains("kotlin") || n.contains("arrow"))
        val isExcluded = n.contains("kotlinx-coroutines") || n.contains("ktor") ||
          n.contains("kotlinx-serialization") || n.contains("kotlin-reflect")
        isCandidate && !isExcluded
      }
      log.info(s"[kotlin-interop] Generating TASTy artifacts from ${kotlinJars.size} Kotlin jar(s)")
      IO.createDirectory(outputDir)
      val exitCode = Fork.java(
        ForkOptions()
          .withRunJVMOptions(Vector("-DkotlinInteropEmitMode=Tasty"))
          .withOutputStrategy(OutputStrategy.LoggedOutput(log)),
        Seq(
          "-cp", (pluginJar +: kotlinJars).map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
          "kotlininterop.GeneratorMain",
          outputDir.getAbsolutePath
        ) ++ kotlinJars.map(_.getAbsolutePath)
      )
      if (exitCode != 0) sys.error(s"TASTy generator failed with exit code $exitCode")
      // Return all .tasty + .class files under outputDir (relocateCaptures in GeneratorMain
      // copies them here from temp captures). May be empty if the small-corpus surface produces
      // no successful captures yet — Phase 42+ will expand coverage; the empty case is permitted
      // until then per CONTEXT.md "informational, non-gating".
      ((outputDir ** "*.tasty").get ++ (outputDir ** "*.class").get).toSeq
    },
    // Wire the TASTy artifact directory into example/Compile/unmanagedClasspath. We point at the
    // static outputDir (NOT generateKotlinTastyArtifacts.value) to avoid a cyclic build-graph
    // dependency: unmanagedClasspath ← Compile/dependencyClasspath ← generateKotlinTastyArtifacts
    // (which reads Compile/dependencyClasspath internally to find Kotlin jars). The task is
    // invoked explicitly (`sbt example/generateKotlinTastyArtifacts`) and populates the dir;
    // unmanagedClasspath then exposes whatever .tasty + .class artifacts live there to the
    // example project's Compile classpath. Empty dir is permitted in Phase 41-03 per CONTEXT.md.
    Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty"),
  )

lazy val root = project
  .in(file("."))
  .aggregate(plugin, runtime, arrow, datetime, example)
  .settings(
    publish / skip := true,
  )
