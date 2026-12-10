package kettle.consumer.ktorhttp

import io.ktor.http.URLBuilder

object UrlProbe:
  def run: String =
    val builder = new URLBuilder()
    builder.host = "example.com"
    builder.build().toString
