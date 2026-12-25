// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A loader is built from an empty builder and a property source, and a
// configuration failure is reported as the library's own exception.
import com.sksamuel.hoplite.*

@main def use(): Unit =
  val builder = ConfigLoaderBuilder.Companion.empty()
  val loader = builder.addSource(PropertySource.Companion.map(java.util.Map.of("name", "kettle"))).build()
  assert(loader != null)

  val failure = new ConfigException("no such key", null)
  assert(failure.getMessage == "no such key")
  println("hoplite-core: ok")
