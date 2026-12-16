package kettle.consumer.ktyperouting

import arrow.core.raise.Raise
import arrow.raise.ktor.server.response.Response
import arrow.raise.ktor.server.routing.getOrRaise
import halotukozak.kettle.runtime.suspend2
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.{Route, RoutingContext}
import java.util.{List as JList}
import kettle.ktorglue.{KtorTypeInfoGlueKt, User}

object RoutingProbe:
  private def install(root: Route): Unit =
    val handler = suspend2[Raise[Response], RoutingContext, JList[User]]((_, _) => JList.of(new User("ann")))
    root.getOrRaise[JList[User]]("/users", new HttpStatusCode(202, "Accepted"), handler)
    ()

  def run: String =
    KtorTypeInfoGlueKt.runRecordingResponseType(install, "/users", KtorTypeInfoGlueKt.userListType(), _ => ())
