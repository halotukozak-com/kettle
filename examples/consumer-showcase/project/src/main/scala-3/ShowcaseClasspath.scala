import sbt.*
import xsbti.{FileConverter, HashedVirtualFileRef}

/** Wraps plain jar files as classpath entries; the entry type differs between sbt 1.x and 2.x. */
object ShowcaseClasspath {
  def classpath(files: Seq[File], converter: FileConverter): Keys.Classpath =
    files.map(file => Attributed.blank(converter.toVirtualFile(file.toPath): HashedVirtualFileRef))
}
