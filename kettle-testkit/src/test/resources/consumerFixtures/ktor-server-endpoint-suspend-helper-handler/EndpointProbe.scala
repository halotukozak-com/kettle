package kettle.consumer.ktor

import halotukozak.kettle.runtime.suspend
import io.ktor.server.application.Application
import io.ktor.server.response.respondText
import io.ktor.server.routing.{Route, RoutingContext, get, routing}
import kettle.ktorglue.KtorGlueKt

object EndpointProbe:
  def install(app: Application): Unit =
    routing(app)((root: Route) =>
      val handler = suspend[RoutingContext, Unit]((ctx: RoutingContext) => ctx.call.respondText("hello from scala"))
      get(root)("/hello", handler)
      ())
    ()

  def run: String = KtorGlueKt.runApplication(install, "/hello")
