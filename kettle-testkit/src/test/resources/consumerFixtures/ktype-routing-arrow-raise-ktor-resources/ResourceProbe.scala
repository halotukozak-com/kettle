package kettle.consumer.ktyperesources

import arrow.core.raise.Raise
import arrow.raise.ktor.server.resources.getOrRaise
import arrow.raise.ktor.server.response.Response
import halotukozak.kettle.runtime.suspend3
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.{Route, RoutingContext}
import java.util.{List as JList}
import kettle.ktorglue.{KtorResourceGlueKt, KtorTypeInfoGlueKt, User, UsersResource}

object ResourceProbe:
  private def install(root: Route): Unit =
    val handler = suspend3[Raise[Response], RoutingContext, UsersResource, JList[User]]((_, _, resource) =>
      JList.of(new User(resource.getTeam)))
    root.getOrRaise[UsersResource, JList[User]](new HttpStatusCode(200, "OK"), handler)
    ()

  def run: String = KtorTypeInfoGlueKt.runRecordingResponseType(
    install,
    "/teams/core/users",
    KtorTypeInfoGlueKt.userListType(),
    application => KtorResourceGlueKt.installResources(application))
