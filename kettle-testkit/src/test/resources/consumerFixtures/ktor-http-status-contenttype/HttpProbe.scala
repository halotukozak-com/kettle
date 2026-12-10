package kettle.consumer.ktorhttp

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode

object HttpProbe:
  def run: String =
    val status = HttpStatusCode.NotFound
    val contentType = ContentType.parse("text/plain; charset=utf-8")
    s"${status.value}|${status.description}|${contentType.contentType}/${contentType.contentSubtype}"
