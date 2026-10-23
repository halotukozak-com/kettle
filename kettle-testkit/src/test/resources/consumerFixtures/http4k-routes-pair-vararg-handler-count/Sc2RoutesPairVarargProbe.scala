package kettle.consumer.http4k

import org.http4k.routing.routes
import org.http4k.core.{Method, Request, Response, Status}

object Sc2RoutesPairVarargProbe {
  def go(): Int = {
    val getHandler: kotlin.jvm.functions.Function1[Request, Response] =
      (req: Request) => Response(Status.CREATED, "HTTP/1.1")
    val postHandler: kotlin.jvm.functions.Function1[Request, Response] =
      (req: Request) => Response(Status.OK, "HTTP/1.1")
    val putHandler: kotlin.jvm.functions.Function1[Request, Response] =
      (req: Request) => Response(Status.OK, "HTTP/1.1")
    val p1 = new kotlin.Pair(Method.GET, getHandler)
    val p2 = new kotlin.Pair(Method.POST, postHandler)
    val p3 = new kotlin.Pair(Method.PUT, putHandler)
    routes(p1, p2, p3).getRoutes().size()
  }
}
