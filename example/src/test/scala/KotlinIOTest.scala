import kotlin.io._ktInterop.*
import java.io.{File, StringReader, ByteArrayInputStream, ByteArrayOutputStream}

class KotlinIOTest extends munit.FunSuite:

  // ── File extensions ────────────────────────────────────────

  test("File.extension extracts file extension") {
    assertEquals(File("test.txt").extension(), "txt")
    assertEquals(File("archive.tar.gz").extension(), "gz")
    assertEquals(File("noext").extension(), "")
  }

  test("File.nameWithoutExtension") {
    assertEquals(File("test.txt").nameWithoutExtension(), "test")
    assertEquals(File("archive.tar.gz").nameWithoutExtension(), "archive.tar")
  }

  test("File.resolve with string") {
    val base = File("/tmp")
    val resolved = base.resolve("child")
    assertEquals(resolved.getPath, "/tmp/child")
  }

  test("File.resolve with File") {
    val base = File("/tmp")
    val resolved = base.resolve(File("sub/dir"))
    assertEquals(resolved.getPath, "/tmp/sub/dir")
  }

  test("File.resolveSibling with string") {
    val f = File("/tmp/old.txt")
    val sibling = f.resolveSibling("new.txt")
    assertEquals(sibling.getPath, "/tmp/new.txt")
  }

  test("File.invariantSeparatorsPath") {
    val f = File("/tmp/test/file.txt")
    val path = f.invariantSeparatorsPath()
    assert(path.contains("/"))
    assert(!path.contains("\\"))
  }

  test("File.startsWith and endsWith") {
    val f = File("/tmp/test/file.txt")
    assert(f.startsWith("/tmp"))
    assert(f.endsWith("file.txt"))
  }

  test("File.normalize") {
    val f = File("/tmp/./test/../test/file.txt")
    val normalized = f.normalize()
    assert(!normalized.getPath.contains(".."))
    assert(!normalized.getPath.contains("/."))
  }

  private val UTF8 = java.nio.charset.StandardCharsets.UTF_8

  test("File.writeText and readText round-trip") {
    val tmp = File.createTempFile("kotlin-interop-test", ".txt")
    tmp.deleteOnExit()
    tmp.writeText("Hello, Kotlin from Scala!", UTF8)
    val content = tmp.readText(UTF8)
    assertEquals(content, "Hello, Kotlin from Scala!")
  }

  test("File.appendText") {
    val tmp = File.createTempFile("kotlin-interop-test", ".txt")
    tmp.deleteOnExit()
    tmp.writeText("Hello", UTF8)
    tmp.appendText(" World", UTF8)
    assertEquals(tmp.readText(UTF8), "Hello World")
  }

  test("File.readLines") {
    val tmp = File.createTempFile("kotlin-interop-test", ".txt")
    tmp.deleteOnExit()
    tmp.writeText("line1\nline2\nline3", UTF8)
    val lines = tmp.readLines(UTF8)
    assertEquals(lines.size(), 3)
    assertEquals(lines.get(0), "line1")
    assertEquals(lines.get(2), "line3")
  }

  test("File.copyTo") {
    val src = File.createTempFile("kotlin-interop-src", ".txt")
    val dst = File.createTempFile("kotlin-interop-dst", ".txt")
    src.deleteOnExit()
    dst.deleteOnExit()
    dst.delete() // copyTo requires target not to exist
    src.writeText("copy me", UTF8)
    src.copyTo(dst, false, 8192)
    assertEquals(dst.readText(UTF8), "copy me")
  }

  // ── Stream extensions ──────────────────────────────────────

  test("InputStream.reader creates reader") {
    val is = ByteArrayInputStream("hello".getBytes)
    val reader = is.reader(java.nio.charset.Charset.defaultCharset())
    val text = reader.readText()
    assertEquals(text, "hello")
  }

  test("InputStream.copyTo") {
    val input = ByteArrayInputStream("data".getBytes)
    val output = ByteArrayOutputStream()
    input.copyTo(output, 8192)
    assertEquals(output.toString, "data")
  }

  test("Reader.readText") {
    val reader = StringReader("hello world")
    val text = reader.readText()
    assertEquals(text, "hello world")
  }

  test("Reader.readLines") {
    val reader = StringReader("a\nb\nc")
    val lines = reader.readLines()
    assertEquals(lines.size(), 3)
    assertEquals(lines.get(1), "b")
  }

  test("String.reader") {
    import kotlin.io._ktInterop.*
    val reader = "test content".reader()
    assertEquals(reader.readText(), "test content")
  }

  test("BufferedReader.lineSequence") {
    val br = java.io.BufferedReader(StringReader("x\ny\nz"))
    val seq = br.lineSequence()
    val it = seq.iterator()
    assertEquals(it.next(), "x")
    assertEquals(it.next(), "y")
    assertEquals(it.next(), "z")
  }
