package kettle.consumer.suspendroute

import kettle.sample.routing.*
import kotlin.coroutines.Continuation

object Consumer {
  def run: String = {
    val route = new Route()
    post[String](route)("/s", (ctx: RoutingContext, value: String, _: Continuation[Unit]) => { ctx.log.add("String:" + value); null })
    post[java.lang.Integer](route)("/i", (ctx: RoutingContext, value: java.lang.Integer, _: Continuation[Unit]) => { ctx.log.add("Int:" + (value + 1)); null })
    val seen = route.dispatch("/s", "abc").toString + route.dispatch("/i", "abc").toString
    seen + "|" + kotlinDirect()
  }
}
