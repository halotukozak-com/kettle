package kotlininterop

import java.io.File
import java.net.URLClassLoader

object TestUtils:
  lazy val kotlinStdlibJar: String = resolveFromClassloader("kotlin-stdlib") {
    // Fallback: search Coursier cache for kotlin-stdlib-2.1.x (project uses 2.1.x)
    resolveFromCoursierCache(f =>
      f.getName.startsWith("kotlin-stdlib-2.1.") && f.getName.endsWith(".jar") && !f.getName.contains("metadata") &&
        !f.getName.contains("sources") && !f.getName.contains("jdk"),
    ).getOrElse(sys.error("Cannot find kotlin-stdlib jar"))
  }

  /** Phase 15-02: additional jars for 4-jar production scope alignment in MilestoneGateTest. */
  lazy val arrowCoreJar: String = resolveFromClassloader("arrow-core-jvm") {
    resolveFromCoursierCache(f =>
      f.getName.startsWith("arrow-core-jvm-") && f.getName.endsWith(".jar") && !f.getName.contains("sources"),
    ).getOrElse(sys.error("Cannot find arrow-core-jvm jar"))
  }

  lazy val kotlinxDatetimeJar: String = resolveFromClassloader("kotlinx-datetime-jvm") {
    resolveFromCoursierCache(f =>
      f.getName.startsWith("kotlinx-datetime-jvm-") && f.getName.endsWith(".jar") && !f.getName.contains("sources"),
    ).getOrElse(sys.error("Cannot find kotlinx-datetime-jvm jar"))
  }

  lazy val kotlinxIoCoreJar: String = resolveFromClassloader("kotlinx-io-core-jvm-0.6") {
    resolveFromCoursierCache(f =>
      f.getName.startsWith("kotlinx-io-core-jvm-0.6") && f.getName.endsWith(".jar") && !f.getName.contains("sources"),
    ).getOrElse(sys.error("Cannot find kotlinx-io-core-jvm-0.6.x jar"))
  }

  /** Phase 36-01 (v2.6): 5th production-scope jar — KCI persistent collections. */
  lazy val kotlinxCollectionsImmutableJar: String = resolveFromClassloader("kotlinx-collections-immutable-jvm") {
    resolveFromCoursierCache(f =>
      f.getName.startsWith("kotlinx-collections-immutable-jvm-") && f.getName.endsWith(".jar") &&
        !f.getName.contains("sources"),
    ).getOrElse(sys.error("Cannot find kotlinx-collections-immutable-jvm jar"))
  }

  /** Resolve a jar from the URLClassLoader hierarchy (sbt puts test deps in the classloader, not java.class.path). */
  private def resolveFromClassloader(prefix: String)(fallback: => String): String =
    def extractUrls(cl: ClassLoader | Null): List[java.net.URL] = cl match
      case null => Nil
      case ucl: URLClassLoader => ucl.getURLs.toList ++ extractUrls(ucl.getParent)
      case other => extractUrls(other.getParent)

    val allUrls = extractUrls(Thread.currentThread().getContextClassLoader)
    val found = allUrls.find { url =>
      val name = new File(url.getFile).getName
      name.startsWith(prefix) && name.endsWith(".jar") && !name.contains("metadata") && !name.contains("sources") &&
      !name.contains("javadoc")
    }
    found.map(_.getFile).filter(p => new File(p).exists()).getOrElse(fallback)

  private def resolveFromCoursierCache(predicate: File => Boolean): Option[String] =
    val home = System.getProperty("user.home")
    val dirs = List(
      new File(home, "Library/Caches/Coursier/v1"),
      new File(home, ".cache/coursier/v1"),
    )
    dirs.find(_.exists()).flatMap(findJarInCache(_, predicate))

  private def findJarInCache(dir: File, predicate: File => Boolean): Option[String] =
    import scala.jdk.CollectionConverters.*
    val files = java.nio.file.Files.walk(dir.toPath)
    try
      files
        .iterator()
        .asScala
        .map(_.toFile)
        .find(predicate)
        .map(_.getAbsolutePath)
    finally files.close()
