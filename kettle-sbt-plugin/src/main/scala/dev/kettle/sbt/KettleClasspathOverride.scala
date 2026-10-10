package dev.kettle.sbt

import sbt._
import dev.kettle.consumer.support.{DerivedJarCache, KotlinJarClassifier}

/**
 * The actual production substitution mechanism: given a classpath (a `Seq[Attributed[File]]`,
 * sbt's own classpath-entry shape), replace every plain-Kotlin-metadata-carrying jar with its
 * Kettle-derived (TASTY-carrying) counterpart. Shared by BOTH the `Compile` and `Runtime` overrides
 * wired in [[KettlePlugin]] -- see that object's `scopedOverride`.
 *
 * ORDER OF OPERATIONS mirrors `KettleDerivedJarTransform.transform()` (kettle-gradle-plugin, READ ONLY,
 * never copied): `isKotlinRuntimeJar` early return -> `carriesKotlinMetadata` early return -> derive via a
 * forked `ConsumerMain` with the FULL original classpath as `[classpathRoot...]` roots. Classification and
 * caching are DELEGATED to `kettle-consumer-support` -- never a second hand-rolled denylist or cache;
 * derivation runs via `sbt.Fork.java`, a genuine subprocess, never sbt's in-process `run` task (which would
 * share this build's own classloader and corrupt isolation) or a hand-rolled subprocess wrapper.
 */
private[sbt] object KettleClasspathOverride {

  /**
   * @param entries the classpath entries to substitute over (e.g. `externalDependencyClasspath`'s value)
   * @param toolClasspath the isolated `kettleToolClasspath` -- ConsumerMain + its own tool transitives,
   *                      resolved ONLY into the hidden `kettle-tool` Ivy config, kept separate from the
   *                      project's own dependency graph
   * @param scopeName "Compile" or "Runtime" -- log/evidence discrimination only, never a branching value
   */
  def substitute(
    entries: Seq[Attributed[File]],
    toolClasspath: Seq[File],
    kettleVersion: String,
    scalaVersion: String,
    cacheRoot: File,
    workDir: File,
    log: sbt.util.Logger,
    scopeName: String,
  ): Seq[Attributed[File]] = {
    val cache = new DerivedJarCache(cacheRoot)
    entries.map { entry =>
      val f = entry.data

      if (!f.isFile || !f.getName.endsWith(".jar")) {
        entry
      } else if (KotlinJarClassifier.INSTANCE.isKotlinRuntimeJar(f)) {
        // kotlin-stdlib and friends -- the shared denylist, called (never re-implemented) via
        // kettle-consumer-support. Pass through byte-unchanged.
        entry
      } else if (!KotlinJarClassifier.INSTANCE.carriesKotlinMetadata(f)) {
        // No @Metadata -- nothing to derive. Delivery is by substitution, so a jar with nothing to
        // derive stays the original jar unchanged (mirrors KettleDerivedJarTransform's own no-op path).
        entry
      } else {
        // `DerivedJarCache.Companion` alone is ambiguous under Scala 2.12 (a Kotlin companion object
        // mirrors as BOTH a static value and a nested class of the same name) -- an explicit type
        // ascription on the local binding disambiguates to the value.
        val companion: DerivedJarCache.Companion = DerivedJarCache.Companion
        val hash = companion.contentHash(f)
        val substituted = Option(cache.lookup(hash, kettleVersion, scalaVersion)) match {
          case Some(hit) =>
            log.info(s"Kettle: cache hit [$scopeName] ${f.getName} -> ${hit.getName}")
            hit
          case None =>
            log.info(s"Kettle: deriving [$scopeName] ${f.getName} (cache miss key=$hash)")
            val out = new File(workDir, s"$hash-$kettleVersion-$scalaVersion.jar")
            IO.createDirectory(workDir)
            val args = Seq(
              "-cp",
              toolClasspath.map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
              KettlePlugin.ConsumerMainClass, // a STRING -- never an imported type, since importing the
                                              // main class would pull the whole tool's dependency graph
                                              // onto this plugin's own classpath
              f.getAbsolutePath,
              out.getAbsolutePath,
            ) ++ entries.map(_.data.getAbsolutePath) // the FULL ORIGINAL classpath as ConsumerMain's roots
            val exit = Fork.java(ForkOptions(), args)
            if (exit != 0) sys.error(s"Kettle: ConsumerMain exited $exit deriving ${f.getName}")
            cache.store(hash, kettleVersion, scalaVersion, java.nio.file.Files.readAllBytes(out.toPath))
        }
        // The substituted entry IS the DerivedJarCache file (content-addressed <sha256>-<kettleVersion>-
        // <scalaVersion>.jar). Deliberately not a friendlier stable filename -- a stable name would let
        // Zinc treat an updated derived jar as unchanged and skip recompilation against the new content.
        entry.map(_ => substituted)
      }
    }
  }
}
