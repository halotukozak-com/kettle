package kettle.ktorglue

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.application.application
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking

/**
 * Builds a real in-process Ktor routing application and drives one real request through it.
 * testApplication itself returns Unit (not its own lambda's last expression), so the response body is
 * captured through a closure-assigned var, not an implicit return -- returning testApplication's own call
 * expression directly will not compile as a String.
 */
fun runRoutingSmokeTest(): String {
    var result = ""
    runBlocking {
        testApplication {
            application {
                routing {
                    get("/greet/{name}") {
                        call.respondText("hello, " + call.parameters["name"])
                    }
                }
            }
            result = client.get("/greet/kettle").bodyAsText()
        }
    }
    return result
}

/**
 * Installs routing written in Scala via [configure], then requests [path] against a real in-process Ktor
 * application and returns the response body. The only Kotlin is the `runBlocking`/`testApplication` suspend
 * scaffolding and the client request, which Scala cannot nest.
 */
fun runApplication(
    configure: java.util.function.Consumer<io.ktor.server.application.Application>,
    path: String
): String {
    var result = ""
    runBlocking {
        testApplication {
            application { configure.accept(this) }
            result = client.get(path).bodyAsText()
        }
    }
    return result
}
