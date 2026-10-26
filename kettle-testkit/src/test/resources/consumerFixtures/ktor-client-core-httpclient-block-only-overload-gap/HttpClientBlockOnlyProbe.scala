package kettle.consumer.ktor

import io.ktor.client.HttpClient

object HttpClientBlockOnlyProbe:
  def make(): HttpClient =
    io.ktor.client.HttpClient(_ => ())

  def run: String = "compiled"
