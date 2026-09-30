package dev.kettle.mill

import mill.*
import dev.kettle.consumer.support.{DerivedJarCache, KotlinJarClassifier}

import scala.util.Using

/**
 * MILL-01's actual production substitution mechanism: given a resolved classpath (a `Seq[PathRef]`,
 * Mill's own classpath-entry shape), replace every plain-Kotlin-metadata-carrying jar with its
 * Kettle-derived (TASTY-carrying) counterpart. Shared by BOTH the `compileClasspath` and
 * `runClasspath` overrides wired in [[KettleModule]].
 *
 * ORDER OF OPERATIONS mirrors kettle-sbt-plugin's KettleClasspathOverride.substitute (READ ONLY,
 * never copied -- different language, different build-tool API), with ONE addition Mill's two-override
 * shape forces:
 *   0. alreadyDerived early return  <-- MILL-ONLY, LOAD-BEARING (see below)
 *   1. isKotlinRuntimeJar early return
 *   2. !carriesKotlinMetadata early return
 *   3. DerivedJarCache lookup -> on miss, out-of-process ConsumerMain -> store
 *   4. copy into Task.dest and return PathRef(dest / name)
 *
 * STEP 0 IS LOAD-BEARING, NOT DEFENSIVE. Unlike sbt (where 27-02 found ONE shared upstream override
 * point, `managedClasspath`, that feeds compile+run+test), Mill's `compileClasspath` and
 * `runClasspath` are two separate overrides that may each see the same artifact. A Kettle-derived jar
 * still carries the original Kotlin `@Metadata` annotations, so `carriesKotlinMetadata` returns TRUE
 * for it -- and its content hash differs from the original's, so DerivedJarCache would report a MISS
 * and genuinely re-derive an already-derived jar. The `.tasty`-entry check is the content-based guard
 * that makes double-derivation impossible by construction.
 *
 * PITFALLS #7: every substituted entry is a PathRef rooted in the CALLING Task's own `dest`. A PathRef
 * outside that boundary is silently dropped by Mill's own caching machinery.
 *
 * MILL-02 / 28-RESEARCH Pitfall 6 (per-artifact cache granularity): measured, not assumed -- 28-04's
 * MillPluginCacheNoOpTest confirms the monolithic per-classpath Task already satisfies the "second
 * consecutive build is a no-op" bar, and the measurement went FURTHER than merely confirming that bar:
 * Mill's OWN disk-based, project-scoped Task-level evaluator cache skips re-executing this entire
 * `substitute` call on an unchanged warm run (neither "Kettle: deriving" nor "Kettle: cache hit" is
 * logged at all -- the Task body never runs), one layer ABOVE DerivedJarCache (Phase 25), which only
 * ever gets consulted when Mill's own cache decides the surrounding Task must re-run in the first place.
 * The two layers are complementary, not redundant (28-CONTEXT.md): Mill's Task-level cache answers "does
 * this Task need to re-run at all" (whole-Task granularity, unaffected by this object's internal shape);
 * DerivedJarCache independently answers "has THIS jar already been derived, ever" with real per-artifact
 * granularity whenever the surrounding Task DOES re-run (e.g. a new sibling dependency added) --
 * already-processed entries inside a re-executed monolithic Task still hit DerivedJarCache instantly,
 * regardless of whether the Task is monolithic or per-jar-decomposed. A genuine `Task.traverse`-per-jar
 * decomposition was measured to add real API-surface cost (per-task `Task.dest` isolation, an extracted
 * `substituteOne`) without a corresponding OBSERVABLE caching benefit for either layer's bar -- so the
 * monolithic form here is RETAINED. Revisit if a future multi-dependency consumer (MILL-03's Arrow) is
 * measured to force whole-Task re-derivation-CHECKING (not re-derivation itself) often enough to matter.
 */
private[mill] object KettleClasspathOverride {

  /**
   * @param entries       the resolved classpath entries to substitute over
   * @param toolClasspath the isolated kettleToolClasspath -- ConsumerMain plus its own tool-side
   *                      classification/metadata-reading engine transitives, resolved separately and
   *                      NEVER added to the module's own compile- or run-classpath
   * @param dest          the calling Task's own `Task.dest` (PITFALLS #7)
   * @param targetName    "compileClasspath" or "runClasspath" -- log/evidence discrimination only,
   *                      never a branching value
   */
  def substitute(
    entries: Seq[PathRef],
    toolClasspath: Seq[os.Path],
    kettleVersion: String,
    scalaVersion: String,
    cacheRoot: os.Path,
    dest: os.Path,
    targetName: String,
    log: mill.api.daemon.Logger,
    ctx: mill.api.TaskCtx,
  ): Seq[PathRef] = {
    val cache = new DerivedJarCache(cacheRoot.toIO)
    // ConsumerMain's ClasspathIndex treats a root as a directory (Files.isDirectory) or else opens it
    // as a ZipFile -- a root that is neither (e.g. Mill's `compile-resources` PathRef for a module with
    // no resources, which may point at a directory Mill never actually creates) throws a real
    // NoSuchFileException. Filter to roots that genuinely exist on disk (mirrors sbt's classpath, whose
    // entries are always pre-created directories/jars, so kettle-sbt-plugin's sister never needed this).
    val roots = entries.map(_.path).filter(os.exists(_)).map(_.toString)
    entries.map { pr =>
      val p = pr.path
      val f = p.toIO
      if !os.isFile(p) || !p.last.endsWith(".jar") then {
        pr
      } else if carriesTasty(p) then {
        // Already a Kettle-derived jar -- see the object scaladoc, step 0. Never re-derive.
        pr
      } else if KotlinJarClassifier.INSTANCE.isKotlinRuntimeJar(f) then {
        // kotlin-stdlib and friends -- pass through byte-unchanged.
        pr
      } else if !KotlinJarClassifier.INSTANCE.carriesKotlinMetadata(f) then {
        // No @Metadata -- nothing to derive.
        pr
      } else {
        val companion: DerivedJarCache.Companion = DerivedJarCache.Companion
        val hash = companion.contentHash(f)
        val cached = Option(cache.lookup(hash, kettleVersion, scalaVersion)) match {
          case Some(hit) =>
            log.info(s"Kettle: cache hit [$targetName] ${p.last} -> ${hit.getName}")
            hit
          case None =>
            log.info(s"Kettle: deriving [$targetName] ${p.last} (cache miss key=$hash)")
            val out = dest / "work" / s"$hash-$kettleVersion-$scalaVersion.jar"
            os.makeDir.all(out / os.up)
            mill.util.Jvm.callProcess(
              mainClass = KettleConsumer.MainClass, // a STRING -- never an imported type
              classPath = toolClasspath,
              mainArgs = Seq(p.toString, out.toString) ++ roots,
            )(using ctx)
            cache.store(hash, kettleVersion, scalaVersion, os.read.bytes(out))
        }
        // PITFALLS #7: the returned PathRef MUST live under this Task's own dest.
        val landed = dest / cached.getName
        os.copy.over(os.Path(cached), landed, createFolders = true)
        log.info(s"Kettle: derived [$targetName] ${p.last} -> ${landed.last}")
        PathRef(landed)
      }
    }
  }

  /** True iff [jar] contains at least one `.tasty` entry -- the content-based already-derived guard. */
  private def carriesTasty(jar: os.Path): Boolean = {
    Using.resource(new java.util.zip.ZipFile(jar.toIO)) { zf =>
      val e = zf.entries()
      var found = false
      while !found && e.hasMoreElements do {
        if e.nextElement().getName.endsWith(".tasty") then found = true
      }
      found
    }
  }
}
