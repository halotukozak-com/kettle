package kettle.consumer.raisektor

import arrow.core.raise.Raise
import arrow.raise.ktor.server.response.{Response, raise}
import io.ktor.http.HttpStatusCode

object ReifiedRaiseConsumer {
  final class Captured(val response: Response) extends RuntimeException

  def run(): String = {
    given Raise[Response] = new Raise[Response] {
      def raise(r: Response): Nothing = throw new Captured(r)
    }
    try {
      raise[String](new HttpStatusCode(404, "Not Found"), "missing")
      "returned"
    } catch {
      case c: Captured => c.response.toString
    }
  }
}
