package halotukozak.kettle.emitter.reified

import arrow.core.raise.Raise
import arrow.raise.ktor.server.response.Response
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Ok
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.response.responseType
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.util.reflect.TypeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val HOST = "arrow/raise/ktor/server/response/RespondOrRaiseKt"
private const val CALL = "Lio/ktor/server/application/ApplicationCall;"
private const val STATUS = "Lio/ktor/http/HttpStatusCode;"
private const val BODY = "Lkotlin/jvm/functions/Function2;"
private const val CONTINUATION = "Lkotlin/coroutines/Continuation;"
private const val TYPE_INFO = "Lio/ktor/util/reflect/TypeInfo;"
private const val K_TYPE = "Lkotlin/reflect/KType;"

/**
 * Runs the variants of the published `respondOrRaise` that the delegation rewriter builds: the host does nothing but
 * call the overload that takes a `TypeInfo`, which `typeInfo<R>()` builds from the class, whether `R` admits null and
 * its `KType`. The variants build it from a `KType` and must give ktor the same `TypeInfo` as kotlinc's own inlining.
 */
class RealRespondOrRaiseDelegationTest {
    private val loader: ClassLoader = javaClass.classLoader
    private val recorded = AtomicReference<TypeInfo?>()

    private val failed = AtomicReference<Throwable?>()

    private val recorder = createApplicationPlugin("recorder") {
        onCallRespond { call ->
            transformBody { _ ->
                recorded.set(call.response.responseType)
                TextContent("recorded", ContentType.Text.Plain)
            }
        }
    }

    private val body: suspend (Raise<Response>) -> List<CloneUser> = {
        delay(30)
        listOf(CloneUser())
    }

    private fun bytes(name: JvmInternalName): ByteArray? =
        loader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private fun variant(
        name: String,
        hostDescriptor: String,
        evidenceAt: String
    ): Any {
        val host = JvmInternalName(HOST)
        val overload = "($CALL$STATUS$TYPE_INFO$BODY$CONTINUATION)Ljava/lang/Object;"
        val result = ReifiedDelegationRewriter.rewrite(
            bytes(host).shouldNotBeNull(),
            host,
            NES(name),
            Descriptor(hostDescriptor),
            Descriptor(overload),
            listOf(NES("TResponse")),
            hostClassBytes = ::bytes,
            externalClassBytes = ::bytes,
            kTypeParameters = setOf(NES("TResponse")),
        )
        result.shouldBeInstanceOf<Ok>()
        val at = hostDescriptor.lastIndexOf(evidenceAt)
        val descriptor = hostDescriptor.substring(0, at) + K_TYPE + hostDescriptor.substring(at)
        return loadVariantFacade(name, descriptor, result.ops, Opcode.ARETURN, result.extraClasses, loader, loader)
    }

    private fun serve(respond: suspend ApplicationCall.() -> Unit): Pair<HttpStatusCode, TypeInfo?> {
        recorded.set(null)
        failed.set(null)
        var status: HttpStatusCode? = null
        runBlocking {
            testApplication {
                application {
                    install(recorder)
                    routing {
                        get("/") {
                            try {
                                call.respond()
                            } catch (e: Throwable) {
                                failed.set(e)
                                throw e
                            }
                        }
                    }
                }
                status = client.get("/").status
            }
        }
        failed.get()?.let { throw it }
        return status.shouldNotBeNull() to recorded.get()
    }

    private suspend fun Any.invokeSuspending(name: String, vararg args: Any?) {
        val method = javaClass.methods.single { it.name == name }
        val result = suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
            val withContinuation = args.toMutableList()
            withContinuation.add(args.indexOfFirst { it is KType }, continuation)
            method.invoke(this, *withContinuation.toTypedArray())
        }
        result shouldEqual Unit
    }

    @Test
    fun `the variant of respondOrRaise gives ktor the TypeInfo of the response type`() {
        val facade = variant("respondOrRaise", "($CALL$STATUS$BODY$CONTINUATION)Ljava/lang/Object;", ")")
        val kType = typeOf<List<CloneUser>>()

        val (_, info) = serve { facade.invokeSuspending("respondOrRaise", this, HttpStatusCode.Created, body, kType) }

        info.shouldNotBeNull().kotlinType shouldEqual kType
        info.type shouldEqual List::class
        info.isNullable shouldEqual false
    }

    @Test
    fun `a nullable response type gives a TypeInfo that admits null`() {
        val facade = variant("respondOrRaise", "($CALL$STATUS$BODY$CONTINUATION)Ljava/lang/Object;", ")")
        val kType = typeOf<List<CloneUser>?>()

        val (_, info) = serve { facade.invokeSuspending("respondOrRaise", this, null, body, kType) }

        info.shouldNotBeNull().kotlinType shouldEqual kType
        info.isNullable shouldEqual true
    }

    @Test
    fun `the default bridge variant fills the omitted status and the supplied one is kept`() {
        val facade = variant(
            "respondOrRaise\$default",
            "($CALL$STATUS$BODY${CONTINUATION}ILjava/lang/Object;)Ljava/lang/Object;",
            "ILjava/lang/Object;",
        )
        val kType = typeOf<List<CloneUser>>()

        val (omittedStatus, omitted) = serve {
            facade.invokeSuspending("respondOrRaise\$default", this, null, body, kType, 1, null)
        }
        val (suppliedStatus, supplied) = serve {
            facade.invokeSuspending("respondOrRaise\$default", this, HttpStatusCode.Accepted, body, kType, 0, null)
        }

        omittedStatus shouldEqual HttpStatusCode.OK
        suppliedStatus shouldEqual HttpStatusCode.Accepted
        omitted.shouldNotBeNull().kotlinType shouldEqual kType
        supplied.shouldNotBeNull().kotlinType shouldEqual kType
    }
}
