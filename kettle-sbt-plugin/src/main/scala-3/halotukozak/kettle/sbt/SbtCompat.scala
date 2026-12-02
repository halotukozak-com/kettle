package halotukozak.kettle.sbt

import sbt.*
import scala.jdk.CollectionConverters.*
import xsbti.{FileConverter, HashedVirtualFileRef}

/** The sbt 2.x side of the few APIs whose shape differs in sbt 1.x: classpath entries are virtual file refs. */
private[sbt] object SbtCompat {
  type AnySetting = Setting[?]

  def managedJars(
    config: Configuration,
    types: Set[String],
    report: UpdateReport,
    converter: FileConverter,
  ): Seq[Attributed[File]] =
    Classpaths.managedJars(config, types, report, converter).map(_.map(ref => converter.toPath(ref).toFile))

  def toClasspath(entries: Seq[Attributed[File]], converter: FileConverter): Keys.Classpath =
    entries.map(_.map(file => converter.toVirtualFile(file.toPath): HashedVirtualFileRef))

  def javaList[A](xs: Seq[A]): java.util.List[A] = xs.asJava

  /** sbt 2 caches task results by default; these tasks fork processes and return files, so they opt out. */
  inline def uncached[A](inline a: A): A = Def.uncached(a)
}
