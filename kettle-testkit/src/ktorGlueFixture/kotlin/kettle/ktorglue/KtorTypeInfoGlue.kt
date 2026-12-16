package kettle.ktorglue

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.server.application.Application
import io.ktor.server.response.ApplicationSendPipeline
import io.ktor.server.response.responseType
import io.ktor.server.routing.Route
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import java.util.function.Consumer
import kotlin.reflect.KType
import kotlin.reflect.typeOf

data class User(val name: String)

fun userListType(): KType = typeOf<List<User>>()

/**
 * Requests [path] against the routes [configure] installs and returns the status, the response body and
 * whether the type info the handler responded with carries [expected].
 */
fun runRecordingResponseType(
    configure: Consumer<Route>,
    path: String,
    expected: KType,
    setup: Consumer<Application>,
): String {
    var result = ""
    runBlocking {
        testApplication {
            application {
                setup.accept(this)
                sendPipeline.intercept(ApplicationSendPipeline.Before) { message ->
                    val typeInfo = context.response.responseType ?: return@intercept
                    val text = "$message kotlinType=${typeInfo.kotlinType == expected}"
                    proceedWith(TextContent(text, ContentType.Text.Plain, context.response.status()))
                }
                routing { configure.accept(this) }
            }
            val response = client.get(path)
            result = "${response.status.value} ${response.bodyAsText()}"
        }
    }
    return result
}
