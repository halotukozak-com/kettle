@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.reified

import arrow.core.raise.Raise
import arrow.raise.ktor.server.response.Response
import arrow.raise.ktor.server.routing.ReceivingRespondingRaiseRoutingHandler
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Ok
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.resources.Resource
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.resources.Resources
import io.ktor.server.response.responseType
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.util.reflect.TypeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.util.concurrent.atomic.AtomicReference
import kotlin.jvm.internal.Reflection
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import org.objectweb.asm.Type as AsmType

private const val KTYPE = "Lkotlin/reflect/KType;"

/** A resource whose serializer is written by hand, as kotlinx-serialization's compiler plugin is not applied here. */
@Resource("/todos/{id}")
class Todos(val id: String, val q: String) {
    companion object {
        fun serializer(): KSerializer<Todos> = TodosSerializer
    }
}

@OptIn(ExperimentalSerializationApi::class)
object TodosSerializer : KSerializer<Todos> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(
        "halotukozak.kettle.emitter.reified.Todos",
    ) {
        annotations = listOf(Resource("/todos/{id}"))
        element<String>("id")
        element<String>("q")
    }

    override fun serialize(encoder: Encoder, value: Todos) {
        val structure = encoder.beginStructure(descriptor)
        structure.encodeStringElement(descriptor, 0, value.id)
        structure.encodeStringElement(descriptor, 1, value.q)
        structure.endStructure(descriptor)
    }

    override fun deserialize(decoder: Decoder): Todos {
        val structure = decoder.beginStructure(descriptor)
        var id = ""
        var q = ""
        while (true) {
            when (val index = structure.decodeElementIndex(descriptor)) {
                0 -> id = structure.decodeStringElement(descriptor, 0)
                1 -> q = structure.decodeStringElement(descriptor, 1)
                CompositeDecoder.DECODE_DONE -> break
                else -> error("unexpected index $index")
            }
        }
        structure.endStructure(descriptor)
        return Todos(id, q)
    }
}

/**
 * Serves real requests through the rewritten routing functions of the published arrow-raise-ktor-server and
 * arrow-raise-ktor-server-resources jars. Every handler is a suspend lambda that really suspends, and the
 * `TypeInfo` that ktor records for the response must equal kotlinc's own `typeOf<List<CloneUser>>()`.
 */
class RealKtorCloneTest {
    private val testLoader: ClassLoader = javaClass.classLoader
    private val listOfUser: KType = typeOf<List<CloneUser>>()
    private val recorded = AtomicReference<TypeInfo?>()

    private val recorder = createApplicationPlugin("recorder") {
        onCallRespond { call ->
            transformBody { _ ->
                recorded.set(call.response.responseType)
                TextContent("recorded", ContentType.Text.Plain)
            }
        }
    }

    private fun jarOf(className: String): URLClassLoader = URLClassLoader(
        arrayOf(
            Class
                .forName(className)
                .protectionDomain.codeSource.location,
        ),
        null,
    )

    private fun bytes(loader: ClassLoader, name: JvmInternalName): ByteArray? =
        loader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private class Loaded(val facade: Any, val result: Ok)

    private fun variant(
        jar: ClassLoader,
        hostClass: String,
        name: String,
        reified: List<String>,
    ): Loaded {
        val host = JvmInternalName(hostClass.replace('.', '/'))
        val method = Class.forName(hostClass).declaredMethods.single { it.name == name }
        val hostDescriptor = AsmType.getMethodDescriptor(method)
        val result = ReifiedClassVariantRewriter.rewrite(
            bytes(jar, host).shouldNotBeNull(),
            NES(name),
            Descriptor(hostDescriptor),
            reified.map { NES(it) },
            hostClassBytes = { bytes(jar, it) },
            externalClassBytes = { bytes(testLoader, it) },
            kTypeParameters = reified.mapTo(mutableSetOf()) { NES(it) },
        )
        result.shouldBeInstanceOf<Ok>()
        val at = hostDescriptor.lastIndexOf(')')
        val descriptor = hostDescriptor.substring(0, at) + KTYPE.repeat(reified.size) + hostDescriptor.substring(at)
        val facade = loadVariantFacade(
            name,
            descriptor,
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
            testLoader,
            testLoader,
        )
        return Loaded(facade, result)
    }

    /** Calls the variant [name], which registers a route on the receiver and returns it. */
    private fun Any.mount(name: String, vararg args: Any?) {
        javaClass.methods
            .single { it.name == name }
            .invoke(this, *args)
            .shouldNotBeNull()
    }

    /** Mounts routes through [mount], sends [request], and returns the status and the recorded response type. */
    private fun serve(
        resources: Boolean = false,
        mount: Route.() -> Unit,
        request: suspend HttpClient.() -> HttpResponse,
    ): Pair<HttpStatusCode, TypeInfo?> {
        recorded.set(null)
        var status: HttpStatusCode? = null
        runBlocking {
            testApplication {
                application {
                    install(recorder)
                    if (resources) install(Resources)
                    routing { mount() }
                }
                status = client.request().status
            }
        }
        return status.shouldNotBeNull() to recorded.get()
    }

    private fun rootCause(error: Throwable): Throwable = generateSequence(error) { it.cause }.last()

    private val getHandler: suspend Raise<Response>.(RoutingContext) -> List<CloneUser> = {
        delay(30)
        listOf(CloneUser())
    }

    private val resourceHandler: suspend Raise<Response>.(RoutingContext, Todos) -> List<CloneUser> = { _, todos ->
        delay(30)
        listOf(CloneUser()).also { check(todos.id == "7" && todos.q == "hello") }
    }

    private fun TypeInfo?.kotlinType(): KType? = this?.kotlinType

    @Test
    fun `the clone of the arrow routing lambda serves a request with the generic response type`() {
        val jar = jarOf("arrow.raise.ktor.server.routing.RoutingKt")
        val cloned = variant(jar, "arrow.raise.ktor.server.routing.RoutingKt", "getOrRaise", listOf("TResponse"))

        val (status, type) = serve(
            mount = { cloned.facade.mount("getOrRaise", this, HttpStatusCode.OK, getHandler, listOfUser) },
            request = { get("/") },
        )

        status shouldEqual HttpStatusCode.OK
        type.kotlinType() shouldEqual typeOf<List<CloneUser>>()
        type.kotlinType().hashCode() shouldEqual typeOf<List<CloneUser>>().hashCode()
    }

    @Test
    fun `the unrewritten arrow routing function throws the reified call error at request time`() {
        val original = Class
            .forName("arrow.raise.ktor.server.routing.RoutingKt")
            .getMethod("getOrRaise", Route::class.java, HttpStatusCode::class.java, Function3::class.java)

        val error = shouldThrow<Throwable> {
            serve(
                mount = { original.invoke(null, this, HttpStatusCode.OK, getHandler) },
                request = { get("/") },
            )
        }

        rootCause(error)
            .shouldBeInstanceOf<UnsupportedOperationException>()
            .message
            .shouldNotBeNull() shouldContain "reified type parameter"
    }

    @Test
    fun `a routing lambda with two reified parameters receives the request and records the response type`() {
        val jar = jarOf("arrow.raise.ktor.server.routing.RoutingReceivingKt")
        val cloned = variant(
            jar,
            "arrow.raise.ktor.server.routing.RoutingReceivingKt",
            "patchOrRaiseTyped",
            listOf("TRequest", "TResponse"),
        )
        val received = AtomicReference<String?>()
        val handler = object : ReceivingRespondingRaiseRoutingHandler<String, List<CloneUser>> {
            context(_: Raise<Response>)
            override suspend fun RoutingContext.handle(request: String): List<CloneUser> {
                delay(30)
                received.set(request)
                return listOf(CloneUser())
            }
        }

        val (status, type) = serve(
            mount = {
                cloned.facade.mount(
                    "patchOrRaiseTyped",
                    this,
                    HttpStatusCode.OK,
                    handler,
                    Reflection.typeOf(String::class.java),
                    listOfUser,
                )
            },
            request = { patch("/") { setBody("hello") } },
        )

        status shouldEqual HttpStatusCode.OK
        received.get() shouldEqual "hello"
        type.kotlinType() shouldEqual typeOf<List<CloneUser>>()
    }

    private fun resourcesVariant(name: String): Loaded = variant(
        jarOf("arrow.raise.ktor.server.resources.RoutingResourcesKt"),
        "arrow.raise.ktor.server.resources.RoutingResourcesKt",
        name,
        listOf("TRoute", "TResponse"),
    )

    @Test
    fun `the resources chain with a holder object and nested lambdas serves a request`() {
        val cloned = resourcesVariant("getOrRaise")

        val (status, type) = serve(
            resources = true,
            mount = {
                cloned.facade.mount(
                    "getOrRaise",
                    this,
                    HttpStatusCode.OK,
                    resourceHandler,
                    Reflection.typeOf(Todos::class.java),
                    listOfUser,
                )
            },
            request = { get("/todos/7?q=hello") },
        )

        status shouldEqual HttpStatusCode.OK
        type.kotlinType() shouldEqual typeOf<List<CloneUser>>()
    }

    @Test
    fun `the deepest resources chain, four classes down, serves a request`() {
        val cloned = resourcesVariant("queryOrRaise")

        val (status, type) = serve(
            resources = true,
            mount = {
                cloned.facade.mount(
                    "queryOrRaise",
                    this,
                    HttpStatusCode.OK,
                    resourceHandler,
                    Reflection.typeOf(Todos::class.java),
                    listOfUser,
                )
            },
            request = { request("/todos/7?q=hello") { method = HttpMethod.Query } },
        )

        status shouldEqual HttpStatusCode.OK
        type.kotlinType() shouldEqual typeOf<List<CloneUser>>()
        cloned.result.extraClasses.keys
            .count { it.toString().contains("queryOrRaise") } shouldEqual 3
    }

    @Test
    fun `the unrewritten resources function throws the reified call error at request time`() {
        val original = Class
            .forName("arrow.raise.ktor.server.resources.RoutingResourcesKt")
            .getMethod("getOrRaise", Route::class.java, HttpStatusCode::class.java, Function4::class.java)

        val error = shouldThrow<Throwable> {
            serve(
                resources = true,
                mount = { original.invoke(null, this, HttpStatusCode.OK, resourceHandler) },
                request = { get("/todos/7?q=hello") },
            )
        }

        rootCause(error)
            .shouldBeInstanceOf<UnsupportedOperationException>()
            .message
            .shouldNotBeNull() shouldContain "reified type parameter"
    }

    @Test
    fun `every cloned class of the real chains passes the bytecode checker`() {
        val loaded = listOf(
            variant(
                jarOf("arrow.raise.ktor.server.routing.RoutingKt"),
                "arrow.raise.ktor.server.routing.RoutingKt",
                "getOrRaise",
                listOf("TResponse"),
            ),
            resourcesVariant("getOrRaise"),
            resourcesVariant("queryOrRaise"),
        )

        for (cloned in loaded) {
            for ((name, classBytes) in cloned.result.extraClasses) {
                val output = StringWriter()
                CheckClassAdapter.verify(ClassReader(classBytes), testLoader, false, PrintWriter(output))
                "$name: $output".trim() shouldEqual "$name:"
            }
        }
    }
}
