package kettle.consumer.http4k

import org.http4k.core.{Method, Request}

object RequestDefaultVersionProbe {
  def go(): String = {
    val request = Request(Method.GET, "/greet")
    s"${request.method}|${request.uri}|${request.version}"
  }
}
