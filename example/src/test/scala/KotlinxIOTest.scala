import kotlinx.io._ktInterop.*
import kotlinx.io.bytestring._ktInterop.*

class KotlinxIOTest extends munit.FunSuite:

  test("InputStream.asSource wraps as RawSource") {
    val bytes = "hello".getBytes("UTF-8")
    val is = new java.io.ByteArrayInputStream(bytes)
    val source = is.asSource().buffered()
    assertEquals(source.readString(), "hello")
    source.close()
  }

  test("OutputStream.asSink wraps as RawSink") {
    val baos = new java.io.ByteArrayOutputStream()
    val sink = baos.asSink().buffered()
    sink.writeString("world", 0, 5)
    sink.flush()
    assertEquals(baos.toString("UTF-8"), "world")
    sink.close()
  }

  test("Buffer readString and write roundtrip") {
    val buf = new kotlinx.io.Buffer()
    val sink = buf.asInstanceOf[kotlinx.io.Sink]
    sink.writeString("test data", 0, 9)
    assertEquals(buf.readString(), "test data")
  }

  test("Buffer snapshot returns ByteString") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeString("abc", 0, 3)
    val snap = buf.snapshot()
    assert(snap != null)
  }

  test("Source readLine reads up to newline") {
    val bytes = "line1\nline2\n".getBytes("UTF-8")
    val source = new java.io.ByteArrayInputStream(bytes).asSource().buffered()
    assertEquals(source.readLine(), "line1")
    assertEquals(source.readLine(), "line2")
    source.close()
  }

  test("Sink writeDecimalLong writes number as text") {
    val buf = new kotlinx.io.Buffer()
    val sink = buf.asInstanceOf[kotlinx.io.Sink]
    sink.writeDecimalLong(12345L)
    assertEquals(buf.readString(), "12345")
  }

  test("Source readDecimalLong parses number") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeString("99999", 0, 5)
    val source = buf.asInstanceOf[kotlinx.io.Source]
    assertEquals(source.readDecimalLong(), 99999L)
  }

  test("Sink writeFloat and Source readFloat roundtrip") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeFloat(3.14f)
    assertEquals(buf.asInstanceOf[kotlinx.io.Source].readFloat(), 3.14f)
  }

  test("Sink writeDouble and Source readDouble roundtrip") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeDouble(2.718281828)
    assertEquals(buf.asInstanceOf[kotlinx.io.Source].readDouble(), 2.718281828)
  }

  test("Source startsWith checks first byte") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeString("A", 0, 1)
    assert(buf.asInstanceOf[kotlinx.io.Source].startsWith('A'.toByte))
  }

  test("Source indexOf finds byte position") {
    val buf = new kotlinx.io.Buffer()
    buf.asInstanceOf[kotlinx.io.Sink].writeString("hello world", 0, 11)
    val pos = kotlinx.io.BuffersKt.indexOf(buf, ' '.toByte, 0L, 11L)
    assertEquals(pos, 5L)
  }

  test("RawSource.buffered wraps as Source") {
    val bytes = "buffered".getBytes("UTF-8")
    val raw = new java.io.ByteArrayInputStream(bytes).asSource()
    val src = raw.buffered()
    assertEquals(src.readString(), "buffered")
    src.close()
  }

  test("RawSink.buffered wraps as Sink") {
    val baos = new java.io.ByteArrayOutputStream()
    val raw = baos.asSink()
    val sink = raw.buffered()
    sink.writeString("buf", 0, 3)
    sink.flush()
    assertEquals(baos.toString("UTF-8"), "buf")
    sink.close()
  }
