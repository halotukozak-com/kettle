package halotukozak.kettle.mill

import mill.*
import mill.scalalib.*
import halotukozak.kettle.consumer.support.{DerivedJarCache, KettleDoctorReport, MissingRuntimeWarning}

import scala.jdk.CollectionConverters.*

/**
 * A Scala 3 Mill module adds ONE build-header import line plus ONE trait mixin
 * (`with KettleModule`) and its plain Kotlin `mvnDeps` are substituted with Kettle-derived
 * (TASTY-carrying) jars on BOTH the compile-time and run-time classpaths.
 *
 * PER-MODULE, NOT PROJECT-WIDE: Mill has no auto-trigger concept for module
 * mixins. A consumer adds `with KettleModule` to EVERY Scala module in their build.mill -- unlike
 * sbt's AutoPlugin `trigger = allRequirements` or Gradle's plugin `apply`. This is a documented,
 * disclosed UX difference, not a shortcoming to hide.
 *
 * ISOLATION: `com.halotukozak:kettle-consumer` resolves ONLY into [kettleToolClasspath], a
 * separate resolution result that is NEVER added to the module's own compile- or run-classpath, and
 * derivation runs out-of-process. Mill's own docs (extending/running-jvm-code.html) state that a genuine
 * subprocess "isolates the execution from the main build, effectively preventing classpath
 * collisions," in explicit contrast to Mill's in-process classloader-based alternative, which the
 * same docs describe as offering "less isolation because the code executes within the same JVM
 * process" -- the reason no in-process classloader API is used anywhere in this module or its
 * classpath-override delegate.
 *
 * LOAD-BEARING: the ConsumerMain main-class name is a plain STRING, and no `halotukozak.kettle.consumer.*`
 * (other than `halotukozak.kettle.consumer.support.*`), `halotukozak.kettle.mapper.*`, `halotukozak.kettle.tasty.*`,
 * `org.objectweb.asm.*` or `kotlin.metadata.*` type is ever imported here. Turning it into a typed
 * reference would force kettle-consumer onto this plugin's own classpath and reintroduce the exact
 * isolation leak this guards against.
 */
trait KettleModule extends ScalaModule {

  /** Resolver URL the kettle tool artifacts resolve from; empty disables injection. */
  def kettleToolRepo: String =
    sys.env.getOrElse(
      "KETTLE_TOOL_REPO",
      sys.props.getOrElse("kettle.tool.repo", KettleBuildInfo.defaultToolRepo),
    )

  /** On-disk DerivedJarCache root. */
  def kettleCacheRoot: os.Path =
    sys.env
      .get("KETTLE_CACHE_DIR")
      .map(os.Path(_))
      .orElse(sys.props.get("kettle.cache.dir").map(os.Path(_)))
      .getOrElse(os.home / ".kettle" / "consumer-cache")

  /**
   * APPENDS the kettle tool repo to the consumer's own resolver chain -- never replaces it. Exactly
   * parallel to kettle-sbt-plugin's `resolvers ++=` (a replacing assignment
   * would break Maven Central resolution for the consumer's own dependencies).
   *
   * FALLBACK LADDER RUNG 2 (measured against real Mill 1.1.10): `CoursierModule.repositories`'s real
   * signature is `Task[Seq[String]]` (repository URL strings), NOT `Task[Seq[coursier.Repository]]` as
   * initially assumed -- the primary-rung form failed real compilation with "Found:
   * Seq[String | coursier.maven.MavenRepository] / Required: Task.Simple[Seq[String]]". build.mill's own
   * `repositories` override needed the identical fix.
   */
  override def repositories: Task.Simple[Seq[String]] = Task {
    if kettleToolRepo.isEmpty then super.repositories()
    else super.repositories() ++ Seq(kettleToolRepo)
  }

  /**
   * The ISOLATED tool classpath ConsumerMain runs on -- ConsumerMain plus its own ASM /
   * kotlin-metadata-jvm / engine transitives. Deliberately NOT part of the module's own compile- or
   * run-classpath; it is only ever passed to the out-of-process invocation.
   */
  def kettleToolClasspath: T[Seq[PathRef]] = Task {
    defaultResolver().classpath(
      Seq(mvn"com.halotukozak:kettle-consumer:${KettleBuildInfo.kettleVersion}"),
    )
  }

  /**
   * The un-substituted compile classpath, shared by the real override below and [[kettleDoctor]].
   *  `super.compileClasspath()` is pure dependency resolution (`resolvedMvnDeps` + local compile
   *  inputs) -- it never calls `compile()`, so reading it is always safe.
   */
  def kettleRawCompileClasspath: T[Seq[PathRef]] = Task(super.compileClasspath())

  /**
   * The un-substituted run classpath, used ONLY by the real override below. Includes this module's own
   *  compiled output (`localRunClasspath` pulls in `compile().classes`), so reading it triggers a real
   *  `compile()` -- fine here (an actual `runClasspath` request legitimately needs compiled output), but
   *  NOT safe for [[kettleDoctor]] to call: `compile()` needs [[compileClasspath]], the SUBSTITUTING
   *  override, which would silently derive as a side effect of a supposedly read-only doctor run. See
   *  [[kettleDoctorRunEntries]] for doctor's own compile-free alternative.
   */
  def kettleRawRunClasspath: T[Seq[PathRef]] = Task(super.runClasspath())

  /**
   * Third-party run-time dependency jars ONLY, with no compiled-output entries and no `compile()`
   *  anywhere in its dependency graph -- [[kettleDoctor]]'s own safe substitute for
   *  [[kettleRawRunClasspath]]. `resolvedRunMvnDeps` is JavaModule's pure runtime-scope resolution.
   */
  def kettleDoctorRunEntries: T[Seq[PathRef]] = Task(resolvedRunMvnDeps())

  /**
   * BOTH targets are wired from the start. ROADMAP SC1's explicit "BOTH `compileClasspath`
   * and `runClasspath`" bar exists because a compile-only override is the exact historical Gradle
   * mistake this project already made once, and later hit again on sbt (where `run`'s forked classpath
   * came from a different task pair than `compile`'s). There is deliberately no intermediate compile-only
   * state.
   *
   * Each override passes its OWN `Task.dest` (PITFALLS #7). The two targets therefore each land their
   * own copy of the derived jar; the SECOND one is a DerivedJarCache hit, not a second derivation, and
   * KettleClasspathOverride's `carriesTasty` guard makes a double-derivation impossible even if Mill
   * ever routes one target's output through the other.
   */
  override def compileClasspath: T[Seq[PathRef]] = Task {
    val substituted = KettleClasspathOverride.substitute(
      entries = kettleRawCompileClasspath(),
      toolClasspath = kettleToolClasspath().map(_.path),
      kettleVersion = KettleBuildInfo.kettleVersion,
      scalaVersion = scalaVersion(),
      cacheRoot = kettleCacheRoot,
      dest = Task.dest,
      targetName = "compileClasspath",
      log = Task.log,
      ctx = Task.ctx(),
    )
    val files = substituted.map(_.path.toIO).asJava
    Option(MissingRuntimeWarning.of(files, KettleBuildInfo.kettleVersion)).foreach(Task.log.warn(_))
    substituted
  }

  override def runClasspath: T[Seq[PathRef]] = Task {
    KettleClasspathOverride.substitute(
      entries = kettleRawRunClasspath(),
      toolClasspath = kettleToolClasspath().map(_.path),
      kettleVersion = KettleBuildInfo.kettleVersion,
      scalaVersion = scalaVersion(),
      cacheRoot = kettleCacheRoot,
      dest = Task.dest,
      targetName = "runClasspath",
      log = Task.log,
      ctx = Task.ctx(),
    )
  }

  /**
   * Prints which dependencies Kettle would substitute and why, without deriving anything. Reads the
   *  RAW (pre-substitution) classpaths, so running it never triggers derivation.
   */
  def kettleDoctor(): Command[Unit] = Task.Command {
    val cache = new DerivedJarCache(kettleCacheRoot.toIO)
    val version = scalaVersion()
    Seq("compile" -> kettleRawCompileClasspath(), "runtime" -> kettleDoctorRunEntries()).foreach {
      case (scope, entries) =>
        val files = entries.map(_.path.toIO).asJava
        println(KettleDoctorReport.report("mill", scope, files, KettleBuildInfo.kettleVersion, version, cache))
    }
  }
}

/** The main class invoked OUT OF PROCESS. A String, deliberately -- see the trait scaladoc. */
private[mill] object KettleConsumer {
  val MainClass: String = "halotukozak.kettle.consumer.ConsumerMain"
}
