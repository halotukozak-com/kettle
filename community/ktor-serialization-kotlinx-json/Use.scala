// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import io.ktor.serialization.kotlinx.KotlinxSerializationConverter
import io.ktor.serialization.kotlinx.json.DefaultJson

@main def use(): Unit =
  assert(DefaultJson.getConfiguration.getEncodeDefaults)
  assert(DefaultJson.getConfiguration.isLenient)
  val converter = new KotlinxSerializationConverter(DefaultJson)
  assert(converter != null)
  println("ktor-serialization-kotlinx-json: ok")
