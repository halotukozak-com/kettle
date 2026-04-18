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
    ),
    testFrameworks += new TestFramework("munit.Framework"),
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
    ),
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

lazy val example = project
  .in(file("example"))
  .dependsOn(runtime, arrow, datetime)
  .settings(
    publish / skip := true,
    libraryDependencies ++= Seq(
      "org.jetbrains.kotlin" % "kotlin-stdlib" % kotlinVersion,
      "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.6.2",
      "org.jetbrains.kotlinx" % "kotlinx-io-core-jvm" % "0.6.0",
      "io.arrow-kt" % "arrow-core-jvm" % "2.1.2",
      "org.scalameta" %% "munit" % "1.0.3" % Test,
    ),
    testFrameworks += new TestFramework("munit.Framework"),
    generateKotlinExtensions := {
      val log = streams.value.log
      val outputDir = (Compile / sourceManaged).value / "kotlin-interop"
      val pluginJar = (plugin / assembly).value
      val cp = (Compile / dependencyClasspath).value.files
      val kotlinJars = cp.filter(f =>
        f.getName.endsWith(".jar") && (f.getName.contains("kotlin") || f.getName.contains("arrow"))
      )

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
  )

lazy val root = project
  .in(file("."))
  .aggregate(plugin, runtime, arrow, datetime, example)
  .settings(
    publish / skip := true,
  )
