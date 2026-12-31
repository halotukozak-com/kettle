package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.classfile.ClassFileEditor
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.objectweb.asm.ClassReader
import org.objectweb.asm.util.CheckClassAdapter
import scala.reflect.ClassTag
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

class ReifiedSuspendStateMachineTest {
    private val host = JvmInternalName("halotukozak/kettle/emitter/coroutines/ReifiedSuspendHostsKt")
    private val hostBytes: ByteArray = Parking::class.java
        .getResourceAsStream("ReifiedSuspendHostsKt.class")
        ?.use { it.readBytes() } ?: error("the test host class is missing")
    private val access = ClassAccess { if (it == host) hostBytes else null }

    private fun request(name: String, variant: String = name): ReifiedSuspendStateMachine.Request =
        ReifiedSuspendStateMachine.Request(
            hostBytes = hostBytes,
            hostOwner = host,
            hostName = NES(name),
            hostDescriptor = Descriptor("(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            variantOwner = host,
            variantName = NES(variant),
            variantDescriptor = Descriptor(
                "(Ljava/lang/Object;Lkotlin/coroutines/Continuation;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            ),
            reifiedParameters = [NES("T")],
            hasKTypeEvidence = false,
            access = access,
        )

    private fun declinedReason(name: String): String? =
        when (val outcome = ReifiedSuspendStateMachine.build(request(name), source)) {
            is ReifiedSuspendStateMachine.Outcome.Declined -> outcome.reason
            is ReifiedSuspendStateMachine.Outcome.Built -> error("$name was turned into a state machine")
        }

    @Test
    fun `a host whose suspension points are all tail calls needs no state machine`() {
        declinedReason("tailOnly") shouldEqual null
    }

    @Test
    fun `a reified operation other than an is-check is declined with its operation`() {
        declinedReason("classLiteral") shouldContain "reified operation"
    }

    @Test
    fun `an is-check of a nullable type is declined`() {
        declinedReason("nullableCheck") shouldContain "reified operation"
    }

    @Test
    fun `a variant whose parameters differ from the host is declined`() {
        val request = ReifiedSuspendStateMachine.Request(
            hostBytes = hostBytes,
            hostOwner = host,
            hostName = NES("twoPoints"),
            hostDescriptor = Descriptor("(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            variantOwner = host,
            variantName = NES("twoPointsVariant"),
            variantDescriptor = Descriptor(
                "(Ljava/lang/Object;Lscala/runtime/BoxedUnit;Lkotlin/coroutines/Continuation;" +
                    "Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            ),
            reifiedParameters = [NES("T")],
            hasKTypeEvidence = false,
            access = access,
        )
        when (val outcome = ReifiedSuspendStateMachine.build(request, source)) {
            is ReifiedSuspendStateMachine.Outcome.Declined ->
                outcome.reason shouldContain "not the host with a ClassTag"

            is ReifiedSuspendStateMachine.Outcome.Built -> error("a variant of other parameters was transformed")
        }
    }

    @Test
    fun `a variant that takes something else than a class tag for its type is declined`() {
        val request = ReifiedSuspendStateMachine.Request(
            hostBytes = hostBytes,
            hostOwner = host,
            hostName = NES("twoPoints"),
            hostDescriptor = Descriptor("(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            variantOwner = host,
            variantName = NES("twoPointsVariant"),
            variantDescriptor = Descriptor(
                "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;Ljava/lang/Object;)Ljava/lang/Object;",
            ),
            reifiedParameters = [NES("T")],
            hasKTypeEvidence = false,
            access = access,
        )

        val outcome = ReifiedSuspendStateMachine.build(request, source)

        (outcome as ReifiedSuspendStateMachine.Outcome.Declined).reason shouldContain "ClassTag"
    }

    @ParameterizedTest
    @MethodSource("versions")
    fun `a host that holds a state machine suspends and resumes through the generated continuation`(version: String) {
        val machine =
            built("twoPoints", "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;", version)
        val classes = facadeOf(machine)
        val loader = InMemoryClassLoader(*classes.toList().toTypedArray(), parent = javaClass.classLoader)
        classes.forEach { (name, bytes) -> verify(name, bytes, loader) }
        val facade = loader.loadClass(FACADE.toString().replace('/', '.'))
        val variant = facade.getMethod(
            VARIANT,
            Any::class.java,
            Long::class.javaPrimitiveType,
            Continuation::class.java,
            ClassTag::class.java,
        )
        val results = mutableListOf<Result<Any?>>()
        val outer = object : Continuation<Any?> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<Any?>) {
                results += result
            }
        }

        val started = variant
            .invoke(facade.getField("MODULE\$").get(null), "a", 7L, outer, ClassTag.apply<Any?>(String::class.java))
        resumeParked(10)
        val betweenPoints = results.size
        resumeParked(20)

        started shouldEqual COROUTINE_SUSPENDED
        betweenPoints shouldEqual 0
        results.map { it.getOrNull() } shouldContain "true:7:11:31"
    }

    @ParameterizedTest
    @MethodSource("versions")
    fun `a primitive class tag matches the boxed value in the same state machine`(version: String) {
        val machine =
            built("twoPoints", "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;", version)
        val classes = facadeOf(machine)
        val loader = InMemoryClassLoader(*classes.toList().toTypedArray(), parent = javaClass.classLoader)
        val facade = loader.loadClass(FACADE.toString().replace('/', '.'))
        val variant = facade.getMethod(
            VARIANT,
            Any::class.java,
            Long::class.javaPrimitiveType,
            Continuation::class.java,
            ClassTag::class.java,
        )
        val results = mutableListOf<Result<Any?>>()
        val outer = object : Continuation<Any?> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<Any?>) {
                results += result
            }
        }

        variant
            .invoke(
                facade.getField("MODULE\$").get(null),
                5,
                1L,
                outer,
                ClassTag.apply<Any?>(Int::class.javaPrimitiveType),
            )
        resumeParked(1)
        resumeParked(2)

        results.map { it.getOrNull() } shouldContain "true:1:2:4"
    }

    private fun built(
        name: String,
        hostDescriptor: String,
        version: String
    ): ReifiedSuspendStateMachine {
        val request = ReifiedSuspendStateMachine.Request(
            hostBytes = hostBytes,
            hostOwner = host,
            hostName = NES(name),
            hostDescriptor = Descriptor(hostDescriptor),
            variantOwner = FACADE,
            variantName = NES(VARIANT),
            variantDescriptor = Descriptor(
                "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            ),
            reifiedParameters = [NES("T")],
            hasKTypeEvidence = false,
            access = access,
        )
        return when (val outcome = ReifiedSuspendStateMachine.build(request, sources.getValue(version))) {
            is ReifiedSuspendStateMachine.Outcome.Built -> outcome.machine
            is ReifiedSuspendStateMachine.Outcome.Declined -> error("declined: ${outcome.reason}")
        }
    }

    private fun facadeOf(machine: ReifiedSuspendStateMachine): Map<String, ByteArray> {
        val facade = ClassFileEditor.moduleClass(FACADE, []) {
            method(machine.helper.name, machine.helper.descriptor, machine.helper.access) { machine.helper.body(this) }
            method(NES(VARIANT), Descriptor(VARIANT_DESCRIPTOR), AccessFlag.PUBLIC) { machine.variantBody(this) }
        }
        return mapOf(FACADE.toString() to facade) + machine.extraClasses.mapKeys { it.key.toString() }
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

    companion {
        val FACADE = JvmInternalName("halotukozak/kettle/emitter/coroutines/GeneratedFacade")
        const val VARIANT = "twoPointsVariant"
        const val VARIANT_DESCRIPTOR =
            "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;Lscala/reflect/ClassTag;)Ljava/lang/Object;"
        private const val DECLINE_LINE = "2.1.21"
        private val source = CoroutineCompilers.source(DECLINE_LINE)
        private val sources = CoroutineCompilers.versions().associateWith(CoroutineCompilers::source)

        fun versions(): List<String> = CoroutineCompilers.versions()
    }
}
