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

val recorded = AtomicReference<TypeInfo?>()
val Rec = createApplicationPlugin("Rec") {
    onCallRespond { call ->
        transformBody { _ ->
            recorded.set(call.response.responseType)
            TextContent("recorded", ContentType.Text.Plain)
        }
    }
}

fun serve(hostClass: String, method: String, extra: List<Any?>, handler: Any, patch: Boolean = false): Pair<String, TypeInfo?> {
    val m = Class.forName(hostClass).methods.first { it.name == method }
    recorded.set(null)
    var status = ""
    runBlocking {
        testApplication {
            install(Rec)
            routing {
                m.invoke(null, this, HttpStatusCode.OK, handler, *extra.toTypedArray())
            }
            val r = if (patch) client.patch("/") { setBody("hello") } else client.get("/")
            status = "${r.status} body=${r.bodyAsText()}"
        }
    }
    return status to recorded.get()
}

fun main() {
    val expected = typeOf<List<User>>()
    val handler: suspend Raise<Response>.(RoutingContext) -> List<User> = { delay(30); listOf(User()) }
    // control: the ORIGINAL (unrewritten) host with the real library throws the reified-call error at request time
    try {
        val ctl = serve("arrow.raise.ktor.server.routing.RoutingKt", "getOrRaise", emptyList(), handler)
        println("Q5 CONTROL original getOrRaise: ${ctl.first.take(60)} recorded=${ctl.second}")
    } catch (e: Throwable) {
        var c: Throwable = e; while (c.cause != null) c = c.cause!!
        println("Q5 CONTROL original getOrRaise (the unrewritten host, as a Scala caller would call it): ${c.javaClass.name}: ${c.message?.take(90)}")
    }
    val (st, ti) = serve("arrow.raise.ktor.server.routing.RoutingKt", "getOrRaise\$kt", listOf(java.util.List::class.java, expected), handler)
    println("Q5 GET getOrRaise clone: status=${st.take(40)}")
    println("Q5 TypeInfo.kotlinType = ${ti?.kotlinType}; type=${ti?.type}; isNullable=${ti?.isNullable}")
    println("Q5 kotlinType == typeOf<List<User>>(): ${ti?.kotlinType == expected}; hash equal: ${ti?.kotlinType.hashCode() == expected.hashCode()}")
    // two reified parameters (TRequest, TResponse)
    val h2 = object : ReceivingRespondingRaiseRoutingHandler<String, List<User>> {
        context(_: Raise<Response>) override suspend fun RoutingContext.handle(request: String): List<User> { delay(30); println("Q5 PATCH handler got request=$request"); return listOf(User()) }
    }
    val (st2, ti2) = serve("arrow.raise.ktor.server.routing.RoutingReceivingKt", "patchOrRaiseTyped\$kt", listOf(String::class.java, typeOf<String>(), java.util.List::class.java, expected), h2, patch = true)
    println("Q5 PATCH patchOrRaiseTyped clone (2 reified): status=${st2.take(40)}")
    println("Q5 PATCH TypeInfo.kotlinType == typeOf<List<User>>(): ${ti2?.kotlinType == expected} (${ti2?.kotlinType})")
}
