// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Text and numbers go through a buffer, a byte string is hashed and
// encoded, and a file is written and read back.
import okio.*

@main def use(): Unit =
  val buffer = new Buffer()
  buffer.writeUtf8("hello")
  buffer.writeInt(42)
  assert(buffer.readUtf8(5L) == "hello")
  assert(buffer.readInt() == 42)
  assert(buffer.exhausted())

  val bytes = ByteString.encodeUtf8("okio")
  assert(bytes.utf8() == "okio")
  assert(bytes.hex() == "6f6b696f")
  assert(bytes.base64() == "b2tpbw==")
  assert(bytes.md5().hex() == "38cb8f463a53682a5295c79d0a6ad942")
  assert(ByteString.decodeHex("6f6b696f") == bytes)

  val path = Path.get("/tmp/okio-kettle-community.txt")(false)
  assert(path.name == "okio-kettle-community.txt")
  val fileSystem = FileSystem.SYSTEM
  val sink = Okio.buffer(fileSystem.sink(path))
  sink.writeUtf8("from scala")
  sink.close()
  val source = Okio.buffer(fileSystem.source(path))
  assert(source.readUtf8() == "from scala")
  source.close()
  fileSystem.delete(path)
  println("okio: ok")
