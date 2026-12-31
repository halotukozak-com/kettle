package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Ok
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpStatement
import io.ktor.server.application.install
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private val STATEMENT = JvmInternalName("io/ktor/client/statement/HttpStatement")
private const val PLAIN_BODY = "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
private const val BLOCK_BODY = "(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
private const val BLOCK_VARIANT =
    "(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;Lkotlin/reflect/KType;)Ljava/lang/Object;"
private const val PLAIN_VARIANT = "(Lkotlin/coroutines/Continuation;Lkotlin/reflect/KType;)Ljava/lang/Object;"

/**
 * Runs the variants of the published ktor-client-core `HttpStatement.body`, whose compiled copy passes `aconst_null`
 * where a suspend call takes its continuation, against a real request served in process.
 */
class RealHttpStatementBodyTest {
    private val loader: ClassLoader = javaClass.classLoader

    private fun bytes(name: JvmInternalName): ByteArray? =
        loader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private class Loaded(val facade: Any, val extraClasses: Set<String>)

    private fun variant(hostDescriptor: String, variantDescriptor: String): Loaded {
        val result = ReifiedClassVariantRewriter.rewrite(
            bytes(STATEMENT).shouldNotBeNull(),
            NES("body"),
            Descriptor(hostDescriptor),
            listOf(NES("T")),
            hostClassBytes = ::bytes,
            externalClassBytes = ::bytes,
            kTypeParameters = setOf(NES("T")),
            hostInstance = { visitor ->
                visitor.visitVarInsn(Opcode.ALOAD, 0)
                visitor.visitFieldInsn(
                    Opcode.GETFIELD,
                    JvmInternalName("kettle/sample/Facade"),
                    NES("receiver"),
                    Descriptor("L$STATEMENT;"),
                )
            },
            suspendVariant = ReifiedClassVariantRewriter.SuspendVariant(
                JvmInternalName("kettle/sample/Facade"),
                NES("body"),
                Descriptor(variantDescriptor),
                storesReceiver = true,
            ),
        )
        result.shouldBeInstanceOf<Ok>()
        val facade = loadVariantFacade(
            "body",
            variantDescriptor,
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
            null,
            loader,
            receiver = STATEMENT,
        )
        return Loaded(facade, result.extraClasses.keys.mapTo(mutableSetOf()) { it.toString() })
    }

    private suspend fun Any.invokeBody(statement: HttpStatement, kType: KType): Any? {
        javaClass.getField("receiver").set(this, statement)
        val method = javaClass.methods.single { it.name == "body" }
        return suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
            method.invoke(this, continuation, kType)
        }
    }

    private suspend fun Any.invokeBodyWith(
        statement: HttpStatement,
        block: suspend (String) -> String,
        kType: KType,
    ): Any? {
        javaClass.getField("receiver").set(this, statement)
        val method = javaClass.methods.single { it.name == "body" }
        return suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
            method.invoke(this, block, continuation, kType)
        }
    }

    private fun serve(read: suspend (HttpStatement) -> Any?): Any? {
        var result: Any? = null
        runBlocking {
            testApplication {
                application { routing { get("/") { call.respondText("hello") } } }
                result = read(client.prepareGet("/"))
            }
        }
        return result
    }

    @Test
    fun `the variant of body reads the response body as the reified type`() {
        val facade = variant(PLAIN_BODY, PLAIN_VARIANT).facade

        serve { facade.invokeBody(it, typeOf<String>()) } shouldEqual "hello"
    }

    @Test
    fun `the variant of body with a block hands the body to it and returns its result`() {
        val facade = variant(BLOCK_BODY, BLOCK_VARIANT).facade

        serve {
            facade.invokeBodyWith(it, { text ->
                delay(20)
                "$text!"
            }, typeOf<String>())
        } shouldEqual "hello!"
    }

    @Test
    fun `a failure of the block after it suspended reaches the caller`() {
        val facade = variant(BLOCK_BODY, BLOCK_VARIANT).facade

        val failure = shouldThrow<IllegalStateException> {
            serve {
                facade.invokeBodyWith(it, {
                    delay(20)
                    error("boom")
                }, typeOf<String>())
            }
        }

        failure.message shouldEqual "boom"
    }

    @Test
    fun `the clone of the engine dispatcher lambda is generated and verifies`() {
        val loaded = variant(BLOCK_BODY, BLOCK_VARIANT)

        val lambda = loaded.extraClasses.filter { it.contains("\$body\$4\$1") }
        lambda.size shouldEqual 1
        Class.forName(lambda.single().replace('/', '.'), true, loaded.facade.javaClass.classLoader)
    }
}
