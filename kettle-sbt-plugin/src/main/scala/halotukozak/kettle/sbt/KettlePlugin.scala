package halotukozak.kettle.sbt

import sbt._
import sbt.Keys._
import halotukozak.kettle.consumer.support.{DerivedJarCache, KettleDoctorReport, MissingRuntimeWarning}

/**
 * A Scala 3 sbt project adds ONE `addSbtPlugin(...)` line and its plain Kotlin
 * dependencies are substituted with Kettle-derived (TASTY-carrying) jars on BOTH the Compile and
 * Runtime classpaths.
 *
 * ISOLATION (measured PASS): `com.halotukozak:kettle-consumer` resolves ONLY into the hidden `kettle-tool`
 * Ivy configuration -- nothing on Compile/Runtime extends it -- and derivation runs via a genuine
 * `sbt.Fork.java` subprocess.
 *
 * LOAD-BEARING: the ConsumerMain main-class name is a plain STRING, and no
 * `halotukozak.kettle.consumer.*` / `halotukozak.kettle.mapper.*` / `halotukozak.kettle.tasty.*` / `org.objectweb.asm.*` /
 * `kotlin.metadata.*` type is ever imported here. Turning it into a typed reference would force
 * kettle-consumer onto this plugin's own meta-build classpath and reintroduce the exact isolation leak
 * this guards against.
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
  private[sbt] val ConsumerMainClass: String = "halotukozak.kettle.consumer.ConsumerMain"

  /**
   * Substitution wiring for a single Ivy configuration (`Compile` or `Runtime`).
   *
   * CYCLE HAZARD: do NOT write `config / externalDependencyClasspath :=
   * substitute((config / externalDependencyClasspath).value, ...)` -- a key defined in terms of its own
   * `.value` is cyclic and fails at sbt load.
   *
   * MEASURED (real sbt 1.10.7 run): overriding the downstream `dependencyClasspath` key compiled and
   * loaded with no cyclic-reference error, and correctly fed `compile` (which reads `dependencyClasspath`
   * directly) -- but did NOT reach `run`'s forked classpath: `inspect tree Runtime / run` shows the fork
   * task depends on `Runtime / fullClasspathAsJars` -> `Runtime / dependencyClasspathAsJars`, a SEPARATE
   * task pair reading `externalDependencyClasspath` + `managedClasspath` directly, bypassing
   * `dependencyClasspath` entirely -- a real run failed with `NoClassDefFoundError: kettle/dataenum/Money$`
   * against the unsubstituted plain jar even though `compile` in the same invocation had already
   * substituted.
   *
   * FIX (still non-cyclic, one level lower): override `managedClasspath` instead, reading a FRESH
   * `Classpaths.managedJars(config, classpathTypes.value, update.value)` call (never `.value` on
   * `managedClasspath` itself -- no self-reference, so no cycle), the same construction
   * `kettleToolClasspath` already uses for the hidden `kettle-tool` config below. `managedClasspath` is
   * the common input BOTH `externalDependencyClasspath` (-> `dependencyClasspath` -> `compile`) AND
   * `dependencyClasspathAsJars` (-> `fullClasspathAsJars` -> `run`'s fork) are built from, so substituting
   * at this one point propagates to `compile`, `run` and `test` alike without double-deriving (a second
   * substitution pass over an already-derived, still-`@Metadata`-carrying jar would be a real bug -- this
   * single override point makes that impossible by construction).
   *
   * BOTH `Compile` and `Runtime` are mandatory, per `docs/contributing/architecture.md`'s anti-pattern note -- wiring
   * only `Compile` was the exact historical mistake on the Gradle side.
   */
  private def scopedOverride(config: Configuration): SbtCompat.AnySetting =
    config / managedClasspath := SbtCompat.uncached {
      val converter = fileConverter.value
      val log = streams.value.log
      val raw = SbtCompat.managedJars(config, classpathTypes.value, update.value, converter)
      val substituted = KettleClasspathOverride.substitute(
        entries = raw,
        toolClasspath = kettleToolClasspath.value,
        kettleVersion = KettleBuildInfo.kettleVersion,
        scalaVersion = scalaVersion.value,
        cacheRoot = kettleCacheRoot.value,
        workDir = target.value / "kettle-derived",
        log = log,
        scopeName = config.name,
      )
      if (config == Compile) {
        val files = SbtCompat.javaList(substituted.map(_.data))
        Option(MissingRuntimeWarning.of(files, KettleBuildInfo.kettleVersion)).foreach(log.warn(_))
      }
      SbtCompat.toClasspath(substituted, converter)
    }

  /**
   * `sbt kettleDoctor`: read-only, print-only. Reads a FRESH `Classpaths.managedJars(config, ...)` call --
   * exactly [[scopedOverride]]'s own construction -- so it never touches `managedClasspath.value` and
   * never triggers substitution/derivation itself.
   */
  private def kettleDoctorSetting: SbtCompat.AnySetting =
    kettleDoctor := SbtCompat.uncached {
      val types = classpathTypes.value
      val report = update.value
      val converter = fileConverter.value
      val log = streams.value.log
      val cache = new DerivedJarCache(kettleCacheRoot.value)
      val version = scalaVersion.value
      Seq(Compile -> "compile", Runtime -> "runtime").foreach { case (config, scope) =>
        val files = SbtCompat.managedJars(config, types, report, converter).map(_.data)
        KettleDoctorReport
          .report("sbt", scope, SbtCompat.javaList(files), KettleBuildInfo.kettleVersion, version, cache)
          .split("\n")
          .foreach(log.info(_))
      }
    }

  override lazy val projectSettings: Seq[SbtCompat.AnySetting] = Seq(
    ivyConfigurations += KettleTool,
    kettleToolRepo :=
      sys.env.getOrElse("KETTLE_TOOL_REPO", sys.props.getOrElse("kettle.tool.repo", KettleBuildInfo.defaultToolRepo)),
    kettleCacheRoot :=
      sys.env
        .get("KETTLE_CACHE_DIR")
        .map(file)
        .orElse(sys.props.get("kettle.cache.dir").map(file))
        .getOrElse(new File(new File(System.getProperty("user.home")), ".kettle/consumer-cache")),
    // `resolvers ++=` APPENDS to the default chain; a `:=` on the full-resolver
    // key would REPLACE it and break Maven Central resolution for the consumer's own dependencies.
    resolvers ++=
      (if (kettleToolRepo.value.isEmpty) Seq.empty
       else Seq("kettle-tool-repo".at(kettleToolRepo.value))),
    libraryDependencies += "com.halotukozak" % "kettle-consumer" % KettleBuildInfo.kettleVersion % KettleTool.name,
    kettleToolClasspath := SbtCompat.uncached {
      SbtCompat.managedJars(KettleTool, classpathTypes.value, update.value, fileConverter.value).map(_.data)
    },
    scopedOverride(Compile),
    scopedOverride(Runtime),
    kettleDoctorSetting,
  )
}
