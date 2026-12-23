// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Bytes go into a buffer and come out again.
import kotlinx.io.*
import kotlinx.io.bytestring.ByteString

@main def use(): Unit =
  val buffer = new Buffer()
  buffer.writeInt(42)
  buffer.writeByte(7.toByte)
  assert(buffer.getSize() == 5L)
  assert(buffer.readInt() == 42)
  assert(buffer.readByte() == 7.toByte)
  assert(buffer.exhausted())

  val bytes = ByteString(Array[Byte](1, 2, 3))
  assert(bytes.getSize() == 3)
  assert(bytes.get(1) == 2.toByte)
  assert(bytes.substring(1, 3).getSize() == 2)
  println("kotlinx-io: ok")
