package kettle.q8

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.resources.Resource
import io.ktor.server.application.install
import io.ktor.server.response.respondText
import io.ktor.server.resources.Resources
import io.ktor.server.resources.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.jvm.internal.Reflection

@Resource("/todos/{id}")
class Todos(val id: String, val q: String) {
    companion object {
        fun serializer(): KSerializer<Todos> = TodosSerializer
    }
}

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object TodosSerializer : KSerializer<Todos> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("kettle.q8.Todos") {
        annotations = listOf(Resource("/todos/{id}"))
        element<String>("id")
        element<String>("q")
    }

    override fun serialize(encoder: Encoder, value: Todos) {
        val s = encoder.beginStructure(descriptor)
        s.encodeStringElement(descriptor, 0, value.id)
        s.encodeStringElement(descriptor, 1, value.q)
        s.endStructure(descriptor)
    }

    override fun deserialize(decoder: Decoder): Todos {
        val s = decoder.beginStructure(descriptor)
        var id = ""
        var q = ""
        while (true) {
            when (val i = s.decodeElementIndex(descriptor)) {
                0 -> id = s.decodeStringElement(descriptor, 0)
                1 -> q = s.decodeStringElement(descriptor, 1)
                CompositeDecoder.DECODE_DONE -> break
                else -> error("unexpected index $i")
            }
        }
        s.endStructure(descriptor)
        return Todos(id, q)
    }
}

fun main() {
    val ser = serializer(Reflection.typeOf(Todos::class.java))
    println("Q8A serializer(KType) resolved: ${ser.descriptor.serialName} same=${ser === TodosSerializer}")
    val json = Json.encodeToString(TodosSerializer, Todos("7", "x"))
    println("Q8A json: $json")
    val back = Json.decodeFromString(TodosSerializer, json)
    println("Q8A roundtrip: ${back.id}/${back.q}")
    runBlocking {
        testApplication {
            application {
                install(Resources)
                routing {
                    get<Todos> { t -> call.respondText("id=${t.id} q=${t.q}") }
                }
            }
            val r = createClient { }.get("/todos/7?q=hello")
            println("Q8A request: ${r.status} ${r.bodyAsText()}")
        }
    }
}
