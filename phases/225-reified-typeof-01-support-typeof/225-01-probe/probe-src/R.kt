import arrow.core.raise.Raise
import arrow.raise.ktor.server.response.Response
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.response.responseType
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.util.reflect.TypeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicReference
import arrow.raise.ktor.server.routing.ReceivingRespondingRaiseRoutingHandler
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import fx.User
import io.ktor.resources.Resource
import kotlinx.serialization.Serializable
import io.ktor.server.resources.Resources

val recorded = AtomicReference<TypeInfo?>()
val Rec = createApplicationPlugin("Rec") {
    onCallRespond { call ->
        transformBody { _ ->
            recorded.set(call.response.responseType)
            TextContent("recorded", ContentType.Text.Plain)
        }
    }
}

@Serializable @Resource("/items") class Items

fun serve(hostClass: String, method: String, extra: List<Any?>, handler: Any, patch: Boolean = false): Pair<String, TypeInfo?> {
    val m = Class.forName(hostClass).methods.first { it.name == method }
    recorded.set(null)
    var status = ""
    runBlocking {
        testApplication {
            install(Rec)
            application { install(Resources) }
            routing {
                m.invoke(null, this, HttpStatusCode.OK, handler, *extra.toTypedArray())
            }
            val r = if (patch) client.patch("/") { setBody("hello") } else client.get("/items")
            status = "${r.status} body=${r.bodyAsText()}"
        }
    }
    return status to recorded.get()
}


fun main() {
    val expected = typeOf<List<User>>()
    val handler: suspend Raise<Response>.(RoutingContext, Items) -> List<User> = { _, _ -> delay(30); listOf(User()) }
    try {
        val ctl = serve("arrow.raise.ktor.server.resources.RoutingResourcesKt", "getOrRaise", emptyList(), handler)
        println("Q5R CONTROL original: ${ctl.first.take(60)} recorded=${ctl.second}")
    } catch (e: Throwable) { var c: Throwable = e; while (c.cause != null) c = c.cause!!; println("Q5R CONTROL original resources getOrRaise: ${c.javaClass.name}: ${c.message?.take(80)}") }
    val (st, ti) = serve("arrow.raise.ktor.server.resources.RoutingResourcesKt", "getOrRaise\$kt", listOf(Items::class.java, typeOf<Items>(), java.util.List::class.java, expected), handler)
    println("Q5R resources getOrRaise clone chain (depth 3, Ref\$ObjectRef): status=${st.take(40)}")
    println("Q5R TypeInfo.kotlinType == typeOf<List<User>>(): ${ti?.kotlinType == expected} (${ti?.kotlinType})")
}
