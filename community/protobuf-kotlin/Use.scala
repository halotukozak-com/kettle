// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import com.google.protobuf.ByteString
import com.google.protobuf.kotlin.*

@main def use(): Unit =
  val hello = "hello".toByteStringUtf8()
  assert(hello.toStringUtf8 == "hello")
  assert(hello.isNotEmpty())
  assert(!ByteString.EMPTY.isNotEmpty())
  val bytes = Array[Byte](1, 2, 3).toByteString()
  assert(bytes.size == 3)
  println("protobuf-kotlin: ok")
