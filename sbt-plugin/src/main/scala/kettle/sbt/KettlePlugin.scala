package kettle.sbt

import sbt._
import sbt.Keys._

object KettlePlugin extends AutoPlugin {

  override def trigger = noTrigger

  object autoImport {
    val kotlinVersion = settingKey[String]("Kotlin stdlib version")
    val kettleVersion = settingKey[String]("kettle library version")
    val kettlePluginJar = taskKey[File]("Path to the kettle generator fat jar")
    val kettleGenerate = taskKey[Seq[File]]("Generate Scala extensions from Kotlin jars")
    val kettleExtraJarPatterns = settingKey[Seq[String]](
      "Extra jar name patterns to scan (e.g. Seq(\"arrow\", \"kotlinx\")). " +
      "Jars with 'kotlin' in the name are always included."
    )
    val kettleArrow = settingKey[Boolean]("Add arrow-kt interop module (default: false)")
    val kettleDatetime = settingKey[Boolean]("Add kotlinx-datetime interop module (default: false)")
  }

  import autoImport._

  override def projectSettings: Seq[Setting[_]] = Seq(
    kotlinVersion := "2.1.20",
    kettleVersion := "0.1.0-SNAPSHOT",
    kettleExtraJarPatterns := Seq("arrow", "kotlinx"),
    kettleArrow := false,
    kettleDatetime := false,

    libraryDependencies ++= {
      val kv = kotlinVersion.value
      val iv = kettleVersion.value
      val base = Seq(
        "org.jetbrains.kotlin" % "kotlin-stdlib" % kv,
        "io.github.halotukozak" %% "kettle-runtime" % iv
      )
      val arrowDeps = if (kettleArrow.value) Seq(
        "io.github.halotukozak" %% "kettle-arrow" % iv,
        "io.arrow-kt" % "arrow-core-jvm" % "2.1.2"
      ) else Nil
      val datetimeDeps = if (kettleDatetime.value) Seq(
        "io.github.halotukozak" %% "kettle-datetime" % iv,
        "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.6.2"
      ) else Nil
      base ++ arrowDeps ++ datetimeDeps
    },

    kettlePluginJar := {
      // Try to resolve from local ivy/maven first (published generator jar)
      val org = "io.github.halotukozak"
      val name = "kettle-generator"
      val ver = kettleVersion.value
      val ivyHome = Path.userHome / ".ivy2" / "local" / org / name / ver / "jars" / s"$name.jar"
      val m2Home = Path.userHome / ".m2" / "repository" /
        org.replace('.', '/') / name / ver / s"$name-$ver.jar"

      if (ivyHome.exists()) ivyHome
      else if (m2Home.exists()) m2Home
      else {
        // Fall back to local project build
        val base = (LocalRootProject / baseDirectory).value
        val candidates = Seq(
          base / "lib" / "kettle-plugin.jar",
          base / "plugin" / "target" / "scala-3.6.4" / "kettle-generator-assembly-0.1.0-SNAPSHOT.jar",
          base / "plugin" / "target" / "scala-3.6.4" / "kettle-plugin-assembly-0.1.0-SNAPSHOT.jar"
        )
        candidates.find(_.exists()).getOrElse {
          sys.error(
            s"""kettle generator jar not found.
               |Run: sbt plugin/publishLocal
               |Or place it at: lib/kettle-plugin.jar""".stripMargin
          )
        }
      }
    },

    kettleGenerate := {
      val log = streams.value.log
      val outputDir = (Compile / sourceManaged).value / "kettle"
      val pluginJar = kettlePluginJar.value
      val cp = (Compile / dependencyClasspath).value.files
      val extraPatterns = kettleExtraJarPatterns.value
      val kotlinJars = cp.filter { f =>
        f.getName.endsWith(".jar") && (
          f.getName.contains("kotlin") ||
          extraPatterns.exists(p => f.getName.contains(p))
        )
      }

      log.info(s"[kettle] Generating extensions from ${kotlinJars.size} Kotlin jar(s)")

      val forkOpts = ForkOptions()
        .withRunJVMOptions(Vector.empty)
        .withOutputStrategy(OutputStrategy.LoggedOutput(log))

      val args = Seq(
        "-cp", (pluginJar +: kotlinJars).map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
        "kotlininterop.GeneratorMain",
        outputDir.getAbsolutePath
      ) ++ kotlinJars.map(_.getAbsolutePath)

      val exitCode = Fork.java(forkOpts, args)
      if (exitCode != 0) sys.error(s"kettle generator failed with exit code $exitCode")

      (outputDir ** "*.scala").get
    },

    Compile / sourceGenerators += kettleGenerate.taskValue
  )
}
