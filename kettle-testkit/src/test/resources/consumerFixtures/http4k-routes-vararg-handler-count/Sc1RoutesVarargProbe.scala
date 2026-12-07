package kettle.consumer.http4k

import org.http4k.routing.{bind, routes}
import org.http4k.core.{Method, Request, Response, Status}

object Sc1RoutesVarargProbe {
  def go(): Unit = {
    val h1 = "/r1".bind(Method.GET).to(req => Response(Status.OK, "HTTP/1.1"))
    val h2 = "/r2".bind(Method.GET).to(req => Response(Status.CREATED, "HTTP/1.1"))
    println(routes(h1, h2).routes.size())
  }
}
