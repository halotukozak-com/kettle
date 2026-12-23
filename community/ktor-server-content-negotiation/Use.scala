// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. The plugin's configuration and its data classes are used without a server:
// installing the plugin needs an application engine, which is no part of this module.
import io.ktor.http.ContentType
import io.ktor.server.plugins.contentnegotiation.*

@main def use(): Unit =
  val config = new ContentNegotiationConfig()
  assert(!config.checkAcceptHeaderCompliance)
  config.checkAcceptHeaderCompliance = true
  assert(config.checkAcceptHeaderCompliance)

  val json = ContentType.parse("application/json")
  assert(json.contentType == "application")
  assert(json.contentSubtype == "json")

  val preferred = ContentTypeWithQuality(json)
  assert(preferred.quality == 1.0)
  val weaker = preferred.copy(quality = 0.5)
  assert(weaker.quality == 0.5 && weaker.contentType == json)
  println("ktor-server-content-negotiation: ok")
