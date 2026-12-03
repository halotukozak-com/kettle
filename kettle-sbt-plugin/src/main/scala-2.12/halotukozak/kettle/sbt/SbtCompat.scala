package halotukozak.kettle.sbt

import sbt._
import scala.collection.JavaConverters._
import xsbti.FileConverter

/** The sbt 1.x side of the few APIs whose shape differs in sbt 2.x. */
private[sbt] object SbtCompat {
  type AnySetting = Setting[_]

  def managedJars(
    config: Configuration,
    types: Set[String],
    report: UpdateReport,
    converter: FileConverter,
  ): Seq[Attributed[File]] =
    Classpaths.managedJars(config, types, report)

  def toClasspath(entries: Seq[Attributed[File]], converter: FileConverter): Keys.Classpath = entries

  def javaList[A](xs: Seq[A]): java.util.List[A] = xs.asJava

  /** sbt 2 caches task results by default; these tasks fork processes and return files, so they opt out. */
  def uncached[A](a: => A): A = a
}
