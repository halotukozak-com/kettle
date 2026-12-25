// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A URI component is percent-encoded and a request is built and read back.
import fuel.{Request, UriCodec}

@main def use(): Unit =
  assert(UriCodec.encodeOrNull("a b&c") == "a%20b%26c")
  assert(UriCodec.encodeOrNull(null) == null)

  val request = new Request("https://example.com/items", null, java.util.Map.of("Accept", "text/plain"), null, "GET")
  assert(request.url == "https://example.com/items")
  assert(request.method == "GET")
  assert(request.headers == java.util.Map.of("Accept", "text/plain"))
  println("fuel: ok")
