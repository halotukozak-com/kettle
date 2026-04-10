import kotlin.io.path._ktInterop.*
import java.nio.file.{Files, Path}

class KotlinPathTest extends munit.FunSuite:

  test("Path.extension") {
    assertEquals(Path.of("test.txt").extension(), "txt")
    assertEquals(Path.of("archive.tar.gz").extension(), "gz")
    assertEquals(Path.of("noext").extension(), "")
  }

  test("Path.nameWithoutExtension") {
    assertEquals(Path.of("test.txt").nameWithoutExtension(), "test")
    assertEquals(Path.of("a.b.c").nameWithoutExtension(), "a.b")
  }

  test("Path.name") {
    assertEquals(Path.of("/tmp/test.txt").name(), "test.txt")
  }

  test("Path / operator with String") {
    val result = Path.of("/tmp").div("sub")
    assertEquals(result.toString, "/tmp/sub")
  }

  test("Path / operator with Path") {
    val result = Path.of("/tmp").div(Path.of("a/b"))
    assertEquals(result.toString, "/tmp/a/b")
  }

  test("Path.readText and writeText round-trip") {
    val tmp = Files.createTempFile("kt-interop-path-", ".txt")
    tmp.toFile.deleteOnExit()
    tmp.writeText("path content", java.nio.charset.Charset.defaultCharset())
    val content = tmp.readText(java.nio.charset.Charset.defaultCharset())
    assertEquals(content, "path content")
  }

  test("Path.appendText") {
    val tmp = Files.createTempFile("kt-interop-path-", ".txt")
    tmp.toFile.deleteOnExit()
    val cs = java.nio.charset.Charset.defaultCharset()
    tmp.writeText("Hello", cs)
    tmp.appendText(" World", cs)
    assertEquals(tmp.readText(cs), "Hello World")
  }

  test("Path.absolute") {
    val rel = Path.of("relative/path")
    val abs = rel.absolute()
    assert(abs.isAbsolute)
  }

  test("Path.invariantSeparatorsPathString") {
    val p = Path.of("/tmp/test/file.txt")
    val s = p.invariantSeparatorsPathString()
    assert(s.contains("/"))
  }

  test("Path.createParentDirectories") {
    val tmp = Files.createTempDirectory("kt-interop-")
    val nested = tmp.resolve("a/b/c/file.txt")
    nested.createParentDirectories()
    assert(Files.exists(nested.getParent))
    // cleanup
    Files.walk(tmp).sorted(java.util.Comparator.reverseOrder()).forEach(Files.delete(_))
  }
