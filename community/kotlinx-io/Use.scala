// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import kotlinx.io.Buffer

@main def use(): Unit =
  val buffer = new Buffer()
  buffer.writeInt(42)
  buffer.writeByte(7.toByte)
  assert(buffer.readInt() == 42)
  assert(buffer.readByte() == 7.toByte)
  println("kotlinx-io: ok")
