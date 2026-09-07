package dev.kettle.sbt

import sbt._
import sbt.Keys._

/**
 * SBT-01/02/03: a Scala 3 sbt project adds ONE `addSbtPlugin(...)` line and its plain Kotlin
 * dependencies are substituted with Kettle-derived (TASTY-carrying) jars on BOTH the Compile and
 * Runtime classpaths.
 *
 * ISOLATION (SBT-03, 26-SPIKE-VERDICT.md section 1, measured PASS): `dev.kettle:kettle-consumer`
 * resolves ONLY into the hidden `kettle-tool` Ivy configuration -- nothing on Compile/Runtime extends
 * it -- and derivation runs via a genuine `sbt.Fork.java` subprocess.
 *
 * LOAD-BEARING (27-RESEARCH Pitfall B): the ConsumerMain main-class name is a plain STRING, and no
 * `dev.kettle.consumer.*` / `dev.kettle.mapper.*` / `dev.kettle.tasty.*` / `org.objectweb.asm.*` /
 * `kotlin.metadata.*` type is ever imported here. Turning it into a typed reference would force
 * kettle-consumer onto this plugin's own meta-build classpath and reintroduce the exact leak SBT-03
 * exists to prevent.
 */
object KettlePlugin extends AutoPlugin {
  override def trigger = allRequirements

  object autoImport {
    val kettleToolClasspath = taskKey[Seq[File]]("resolved kettle-consumer tool jars, isolated")
    val kettleToolRepo = settingKey[String]("resolver URL the kettle tool artifacts resolve from; empty disables injection")
    val kettleCacheRoot = settingKey[File]("on-disk DerivedJarCache root")
  }
  import autoImport._

  val KettleTool: Configuration = config("kettle-tool").hide

  /** The main class invoked OUT OF PROCESS. A String, deliberately -- see the class KDoc. */
  private[sbt] val ConsumerMainClass: String = "dev.kettle.consumer.ConsumerMain"

  override lazy val projectSettings: Seq[Setting[_]] = Seq(
    ivyConfigurations += KettleTool,
    kettleToolRepo := sys.env.getOrElse("KETTLE_TOOL_REPO",
      sys.props.getOrElse("kettle.tool.repo", KettleBuildInfo.defaultToolRepo)),
    kettleCacheRoot := sys.env.get("KETTLE_CACHE_DIR").map(file)
      .orElse(sys.props.get("kettle.cache.dir").map(file))
      .getOrElse(new File(new File(System.getProperty("user.home")), ".kettle/consumer-cache")),
    // 27-RESEARCH Pitfall A: `resolvers ++=` APPENDS to the default chain; a `:=` on the full-resolver
    // key would REPLACE it and break Maven Central resolution for the consumer's own dependencies.
    resolvers ++= (if (kettleToolRepo.value.isEmpty) Seq.empty
                   else Seq("kettle-tool-repo" at kettleToolRepo.value)),
    libraryDependencies += "dev.kettle" % "kettle-consumer" % KettleBuildInfo.kettleVersion % KettleTool.name,
    kettleToolClasspath :=
      Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data),
  )
}
