package kettle.consumer.ktor

import io.ktor.client.HttpClient
import io.ktor.client.engine.{HttpClientEngineConfig, HttpClientEngineFactory}

// Compile-time reachability only: ktor-client-core ships no engine to run the client with.
object HttpClientFactoryProbe:
  def make(factory: HttpClientEngineFactory[HttpClientEngineConfig]): HttpClient =
    io.ktor.client.HttpClient(factory, _ => ())

  def run: String =
    val maker: HttpClientEngineFactory[HttpClientEngineConfig] => HttpClient = make
    "compiled"
