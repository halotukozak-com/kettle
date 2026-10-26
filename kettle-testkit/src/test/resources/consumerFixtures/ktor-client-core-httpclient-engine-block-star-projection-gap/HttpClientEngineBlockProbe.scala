package kettle.consumer.ktor

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine

object HttpClientEngineBlockProbe:
  def make(engine: HttpClientEngine): HttpClient =
    io.ktor.client.HttpClient(engine, _ => ())

  def run: String = "compiled"
