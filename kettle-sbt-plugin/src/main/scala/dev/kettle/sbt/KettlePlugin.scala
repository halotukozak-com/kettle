package dev.kettle.sbt

import sbt._
import sbt.Keys._
import dev.kettle.consumer.support.{DerivedJarCache, KettleDoctorReport}

import scala.collection.JavaConverters._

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
    val kettleToolRepo =
      settingKey[String]("resolver URL the kettle tool artifacts resolve from; empty disables injection")
    val kettleCacheRoot = settingKey[File]("on-disk DerivedJarCache root")
    val kettleDoctor =
      taskKey[Unit]("prints which dependencies Kettle would substitute and why, without deriving anything")
  }
  import autoImport._

  val KettleTool: Configuration = config("kettle-tool").hide

  /** The main class invoked OUT OF PROCESS. A String, deliberately -- see the class KDoc. */
  private[sbt] val ConsumerMainClass: String = "dev.kettle.consumer.ConsumerMain"

  /**
   * SBT-01's substitution wiring for a single Ivy configuration (`Compile` or `Runtime`).
   *
   * CYCLE HAZARD (27-RESEARCH's own illustrative example is cyclic and fails at sbt load -- do NOT
   * write `config / externalDependencyClasspath := substitute((config / externalDependencyClasspath).value, ...)`,
   * a key defined in terms of its own `.value`).
   *
   * MEASURED (real sbt 1.10.7 run): the primary form this KDoc originally described -- overriding the
   * downstream `dependencyClasspath` key -- compiled and loaded with NO cyclic-reference error, and DID
   * correctly feed `compile` (which reads `dependencyClasspath` directly). It did NOT, however, reach
   * `run`'s forked classpath: `inspect tree Runtime / run` shows the fork task depends on
   * `Runtime / fullClasspathAsJars` -> `Runtime / dependencyClasspathAsJars`, a SEPARATE task pair that
   * reads `externalDependencyClasspath` + `managedClasspath` directly, bypassing `dependencyClasspath`
   * entirely -- a real `KETTLE-SBT-RUN=8` run failed with `NoClassDefFoundError: kettle/dataenum/Money$`
   * against the unsubstituted plain jar even though `compile` (same invocation) had already substituted.
   *
   * FIX (still non-cyclic, one level lower): override `managedClasspath` instead, reading a FRESH
   * `Classpaths.managedJars(config, classpathTypes.value, update.value)` call (never `.value` on
   * `managedClasspath` itself -- no self-reference, so no cycle) -- the exact same construction
   * `kettleToolClasspath` already uses for the hidden `kettle-tool` config below. `managedClasspath` is
   * the common input BOTH `externalDependencyClasspath` (-> `dependencyClasspath` -> `compile`) AND
   * `dependencyClasspathAsJars` (-> `fullClasspathAsJars` -> `run`'s fork) are built from, so substituting
   * at this one point propagates to `compile`, `run` and `test` alike WITHOUT double-deriving (a second
   * substitution pass over an already-derived, still-`@Metadata`-carrying jar would be a real bug -- this
   * single override point makes that impossible by construction).
   *
   * BOTH `Compile` and `Runtime` are mandatory (ARCHITECTURE.md Anti-Pattern 2 / ROADMAP SC1's explicit
   * "BOTH" bar) -- wiring only `Compile` is the exact historical Gradle mistake 23-RESEARCH Q4 recorded.
   */
  private def scopedOverride(config: Configuration): Setting[_] =
    config / managedClasspath := {
      val raw = Classpaths.managedJars(config, classpathTypes.value, update.value)
      KettleClasspathOverride.substitute(
        entries = raw,
        toolClasspath = kettleToolClasspath.value,
        kettleVersion = KettleBuildInfo.kettleVersion,
        scalaVersion = scalaVersion.value,
        cacheRoot = kettleCacheRoot.value,
        workDir = target.value / "kettle-derived",
        log = streams.value.log,
        scopeName = config.name,
      )
    }

  /**
   * `sbt kettleDoctor`: read-only, print-only. Reads a FRESH `Classpaths.managedJars(config, ...)` call --
   * exactly [[scopedOverride]]'s own construction -- so it never touches `managedClasspath.value` and
   * never triggers substitution/derivation itself.
   */
  private def kettleDoctorSetting: Setting[_] =
    kettleDoctor := {
      val types = classpathTypes.value
      val report = update.value
      val log = streams.value.log
      val cache = new DerivedJarCache(kettleCacheRoot.value)
      val version = scalaVersion.value
      Seq(Compile -> "compile", Runtime -> "runtime").foreach { case (config, scope) =>
        val files = Classpaths.managedJars(config, types, report).map(_.data)
        KettleDoctorReport
          .report("sbt", scope, files.asJava, KettleBuildInfo.kettleVersion, version, cache)
          .split("\n")
          .foreach(log.info(_))
      }
    }

  override lazy val projectSettings: Seq[Setting[_]] = Seq(
    ivyConfigurations += KettleTool,
    kettleToolRepo :=
      sys.env.getOrElse("KETTLE_TOOL_REPO", sys.props.getOrElse("kettle.tool.repo", KettleBuildInfo.defaultToolRepo)),
    kettleCacheRoot :=
      sys.env
        .get("KETTLE_CACHE_DIR")
        .map(file)
        .orElse(sys.props.get("kettle.cache.dir").map(file))
        .getOrElse(new File(new File(System.getProperty("user.home")), ".kettle/consumer-cache")),
    // 27-RESEARCH Pitfall A: `resolvers ++=` APPENDS to the default chain; a `:=` on the full-resolver
    // key would REPLACE it and break Maven Central resolution for the consumer's own dependencies.
    resolvers ++=
      (if (kettleToolRepo.value.isEmpty) Seq.empty
       else Seq("kettle-tool-repo".at(kettleToolRepo.value))),
    libraryDependencies += "dev.kettle" % "kettle-consumer" % KettleBuildInfo.kettleVersion % KettleTool.name,
    kettleToolClasspath := Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data),
    scopedOverride(Compile),
    scopedOverride(Runtime),
    kettleDoctorSetting,
  )
}
