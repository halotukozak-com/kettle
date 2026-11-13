@file:Suppress("ktlint:standard:no-wildcard-imports")

package kettle.ktorglue

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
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
