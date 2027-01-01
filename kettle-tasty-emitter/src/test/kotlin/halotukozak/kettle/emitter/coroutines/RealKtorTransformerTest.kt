package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.ClassFileEditor
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpStatement
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.objectweb.asm.ClassReader
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * The published ktor-client-core `HttpStatement.body` and the ktor-server `respondWithType` and `respondNullable`, whose
 * compiled copies pass `aconst_null` where a suspend call takes its continuation, made into variants by kotlinc's
 * coroutine transformer and run against a real request served in process.
 */
@Timeout(120)
class RealKtorTransformerTest {
    private val facade = JvmInternalName("kettle/sample/KtorFacade")
    private val statement = JvmInternalName("io/ktor/client/statement/HttpStatement")
    private val responseFunctions = JvmInternalName("io/ktor/server/response/ApplicationResponseFunctionsKt")
    private val source = CoroutineCompilers.source("2.1.21")

    private fun classBytes(name: JvmInternalName): ByteArray? =
        javaClass.classLoader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private fun variantOf(
        owner: JvmInternalName,
        name: String,
        hostDescriptor: String,
        variantDescriptor: String,
        receiver: ((MethodVisitor) -> Unit)?,
    ): ReifiedSuspendVariant {
        val request = ReifiedSuspendVariant.Request(
            hostBytes = classBytes(owner) ?: error("no bytes for $owner"),
            hostOwner = owner,
            hostName = NES(name),
            hostDescriptor = Descriptor(hostDescriptor),
            variantOwner = facade,
            variantName = NES(name),
            variantDescriptor = Descriptor(variantDescriptor),
            reifiedParameters = [NES("T")],
            access = ClassAccess(::classBytes),
            receiver = receiver,
            inputClassBytes = ::classBytes,
        )
        return when (val outcome = ReifiedSuspendVariant.build(request, source)) {
            is ReifiedSuspendVariant.Outcome.Built -> outcome.variant
            is ReifiedSuspendVariant.Outcome.Declined -> error("declined: ${outcome.reason}")
        }
    }

    private fun load(
        suspendVariant: ReifiedSuspendVariant,
        name: String,
        variantDescriptor: String
    ): Class<*> {
        val bytes = ClassFileEditor.moduleClass(facade, []) {
            field(NES("receiver"), Descriptor("L$statement;"), AccessFlag.PUBLIC)
            method(suspendVariant.helper.name, suspendVariant.helper.descriptor, suspendVariant.helper.access) {
                suspendVariant.helper.body(this)
            }
            method(NES(name), Descriptor(variantDescriptor), AccessFlag.PUBLIC) { suspendVariant.variantBody(this) }
        }
        val classes = suspendVariant.extraClasses.mapKeys { it.key.toString() } + (facade.toString() to bytes)
        val loader = InMemoryClassLoader(*classes.toList().toTypedArray(), parent = javaClass.classLoader)
        classes.forEach { (className, classBytes) -> verify(className, classBytes, loader) }
        return loader.loadClass(facade.toString().replace('/', '.'))
    }

    private fun verify(
        name: String,
        bytes: ByteArray,
        loader: ClassLoader
    ) {
        val output = StringWriter()
        CheckClassAdapter.verify(ClassReader(bytes), loader, false, PrintWriter(output))
        withClue(name) { output.toString().shouldBeBlank() }
    }

    private fun bodyOf(hostDescriptor: String, variantDescriptor: String): Class<*> {
        val receiver = { visitor: MethodVisitor ->
            visitor.visitVarInsn(Opcode.ALOAD, 0)
            visitor.visitFieldInsn(Opcode.GETFIELD, facade, NES("receiver"), Descriptor("L$statement;"))
        }
        return load(
            variantOf(statement, "body", hostDescriptor, variantDescriptor, receiver),
            "body",
            variantDescriptor,
        )
    }

    private suspend fun Class<*>.invokeBody(http: HttpStatement, vararg leading: Any?): Any? {
        val instance = getField("MODULE\$").get(null)
        getField("receiver").set(instance, http)
        val method = methods.single { it.name == "body" }
        return suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
            method.invoke(instance, *leading, continuation, typeOf<String>())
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
        val variant = bodyOf(PLAIN_BODY, PLAIN_VARIANT)

        serve { variant.invokeBody(it) } shouldEqual "hello"
    }

    @Test
    fun `the variant of body with a block hands the body to it and returns its result`() {
        val variant = bodyOf(BLOCK_BODY, BLOCK_VARIANT)
        val block: suspend (String) -> String = { text ->
            delay(20)
            "$text!"
        }

        serve { variant.invokeBody(it, block) } shouldEqual "hello!"
    }

    @Test
    fun `a failure of the block after it suspended reaches the caller`() {
        val variant = bodyOf(BLOCK_BODY, BLOCK_VARIANT)
        val block: suspend (String) -> String = {
            delay(20)
            error("boom")
        }

        shouldThrow<IllegalStateException> { serve { variant.invokeBody(it, block) } }.message shouldEqual "boom"
    }

    @Test
    fun `respondWithType and respondNullable of the real ktor jar are made by the transformer`() {
        val hostDescriptor =
            "(Lio/ktor/server/application/ApplicationCall;Lio/ktor/http/HttpStatusCode;Ljava/lang/Object;" +
                "Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        val variantDescriptor = hostDescriptor
            .replace(")Ljava/lang/Object;", "Lkotlin/reflect/KType;)Ljava/lang/Object;")

        assertSoftly {
            for (name in listOf("respondWithType", "respondNullable")) {
                withClue(name) {
                    load(
                        variantOf(responseFunctions, name, hostDescriptor, variantDescriptor, null),
                        name,
                        variantDescriptor,
                    ).shouldBeInstanceOf<Class<*>>()
                }
            }
        }
    }

    private companion object {
        const val PLAIN_BODY = "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        const val BLOCK_BODY = "(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        const val BLOCK_VARIANT =
            "(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;Lkotlin/reflect/KType;)Ljava/lang/Object;"
        const val PLAIN_VARIANT = "(Lkotlin/coroutines/Continuation;Lkotlin/reflect/KType;)Ljava/lang/Object;"
    }
}
