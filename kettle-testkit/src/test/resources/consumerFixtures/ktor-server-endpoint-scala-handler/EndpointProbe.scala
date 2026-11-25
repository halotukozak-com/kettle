package kettle.consumer.ktor

import io.ktor.server.application.Application
import io.ktor.server.response.respondText
import io.ktor.server.routing.{Route, RoutingContext, get, routing}
import kettle.ktorglue.KtorGlueKt
import kotlin.coroutines.Continuation

object EndpointProbe:
  def install(app: Application): Unit =
    routing(app)((root: Route) =>
      val handler: (RoutingContext, Continuation[Unit]) => Object =
        (ctx, c) => ctx.call.respondText("hello from scala")(using c).asInstanceOf[Object]
      get(root)("/hello", handler(_, _))
      ())
    ()

  def run: String = KtorGlueKt.runApplication(install, "/hello")
