package halotukozak.kettle.emitter.reified

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class RealRespondWithTypeTest {
    private val loader: ClassLoader = javaClass.classLoader

    private fun bytes(name: JvmInternalName): ByteArray? =
        loader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private fun rewrite(name: String): ReifiedClassVariantRewriter.Result = ReifiedClassVariantRewriter.rewrite(
        bytes(JvmInternalName("io/ktor/server/response/ApplicationResponseFunctionsKt")).shouldNotBeNull(),
        NES(name),
        Descriptor(
            "(Lio/ktor/server/application/ApplicationCall;Lio/ktor/http/HttpStatusCode;Ljava/lang/Object;" +
                "Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ),
        listOf(NES("T")),
        hostClassBytes = ::bytes,
        externalClassBytes = ::bytes,
        kTypeParameters = setOf(NES("T")),
    )

    @Test
    fun `respondWithType of the real ktor jar returns the callee result after its dropped Unit chain`() {
        rewrite("respondWithType").shouldBeInstanceOf<ReifiedClassVariantRewriter.Result.Ok>()
    }

    @Test
    fun `respondNullable with a status of the real ktor jar returns the callee result after its dropped Unit chain`() {
        rewrite("respondNullable").shouldBeInstanceOf<ReifiedClassVariantRewriter.Result.Ok>()
    }
}
