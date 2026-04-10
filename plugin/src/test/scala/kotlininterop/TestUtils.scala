package kotlininterop

import java.io.File

object TestUtils:
  lazy val kotlinStdlibJar: String =
    // Try system property (set by sbt)
    val fromProp = Option(System.getProperty("kotlin.stdlib.jar"))
      .filter(p => new File(p).exists())

    // Try java.class.path
    val fromClasspath = System
      .getProperty("java.class.path", "")
      .split(File.pathSeparator)
      .find(p => p.contains("kotlin-stdlib") && p.endsWith(".jar") && !p.contains("metadata"))
      .filter(p => new File(p).exists())

    fromProp.orElse(fromClasspath).getOrElse {
      // Fallback: find in Coursier cache
      val home = System.getProperty("user.home")
      val dirs = List(
        new File(home, "Library/Caches/Coursier/v1"),
        new File(home, ".cache/coursier/v1"),
      )
      dirs.find(_.exists()) match
        case Some(dir) => findKotlinStdlib(dir)
        case None => sys.error("Cannot find kotlin-stdlib jar. Set -Dkotlin.stdlib.jar=...")
    }

  private def findKotlinStdlib(dir: File): String =
    import scala.jdk.CollectionConverters.*
    val files = java.nio.file.Files.walk(dir.toPath)
    try
      files
        .iterator()
        .asScala
        .map(_.toFile)
        .find(f =>
          f.getName.startsWith("kotlin-stdlib-2") && f.getName.endsWith(".jar") && !f.getName.contains("metadata") &&
            !f.getName.contains("sources") && !f.getName.contains("javadoc"),
        )
        .map(_.getAbsolutePath)
        .getOrElse(sys.error(s"kotlin-stdlib jar not found under $dir"))
    finally files.close()
