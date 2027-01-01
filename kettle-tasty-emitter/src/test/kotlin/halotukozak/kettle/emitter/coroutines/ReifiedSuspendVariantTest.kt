package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.ClassFileEditor
import halotukozak.kettle.emitter.reified.ClassAccess
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.asDescriptor
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.util.CheckClassAdapter
import scala.reflect.ClassTag
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class ReifiedSuspendVariantTest {
    private val host = JvmInternalName("halotukozak/kettle/emitter/coroutines/ReifiedSuspendHostsKt")
    private val hostBytes: ByteArray = Parking::class.java
        .getResourceAsStream("ReifiedSuspendHostsKt.class")
        ?.use { it.readBytes() } ?: error("the test host class is missing")
    private val access = ClassAccess(::classBytes)
    private val greeter = JvmInternalName("halotukozak/kettle/emitter/coroutines/Greeter")

    private fun classBytes(name: JvmInternalName): ByteArray? =
        javaClass.classLoader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    @Test
    fun `a variant whose parameters differ from the host is declined`() {
        val request = ReifiedSuspendVariant.Request(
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
            access = access,
        )
        when (val outcome = ReifiedSuspendVariant.build(request, source)) {
            is ReifiedSuspendVariant.Outcome.Declined ->
                outcome.reason shouldContain "not the host with a ClassTag"

            is ReifiedSuspendVariant.Outcome.Built -> error("a variant of other parameters was transformed")
        }
    }

    @Test
    fun `a variant that takes something else than a class tag for its type is declined`() {
        val request = ReifiedSuspendVariant.Request(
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
            access = access,
        )

        val outcome = ReifiedSuspendVariant.build(request, source)

        (outcome as ReifiedSuspendVariant.Outcome.Declined).reason shouldContain "ClassTag"
    }

    @Test
    fun `a host that holds a state machine suspends and resumes through the generated continuation`() {
        val outcome = run(
            "twoPoints",
            "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            [tag<String>()],
            ["a", 7L],
            resumptions = [10, 20],
        )

        outcome.started shouldEqual COROUTINE_SUSPENDED
        outcome.afterFirst shouldEqual 0
        outcome.results.map { it.getOrNull() } shouldContain "true:7:11:31"
    }

    @Test
    fun `a primitive class tag matches the boxed value in the same state machine`() {
        val outcome = run(
            "twoPoints",
            "(Ljava/lang/Object;JLkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            [ClassTag.apply<Any?>(Int::class.javaPrimitiveType)],
            listOf<Any?>(5, 1L),
            resumptions = [1, 2],
        )

        outcome.results.map { it.getOrNull() } shouldContain "true:1:2:4"
    }

    @Test
    fun `a class literal of the type is the class of the tag, boxed for a primitive`() {
        resultOf("classLiteral", OBJECT_ARGUMENT, [tag<String>()], ["x"]) shouldEqual "String:11:x"
        val primitive = ClassTag.apply<Any?>(Int::class.javaPrimitiveType)
        resultOf("classLiteral", OBJECT_ARGUMENT, [primitive], ["x"]) shouldEqual "Integer:11:x"
    }

    @Test
    fun `a class literal of the type is the class of the classifier of a KType evidence`() {
        resultOf("classLiteral", OBJECT_ARGUMENT, [typeOf<List<String>>()], ["x"]) shouldEqual "List:11:x"
    }

    @Test
    fun `a class literal of an array of the type is the class of an array of its box`() {
        resultOf("arrayLiteral", NO_ARGUMENTS, [tag<String>()], []) shouldEqual "String[]:11"
        resultOf("arrayLiteral", NO_ARGUMENTS, [ClassTag.apply<Any?>(Int::class.javaPrimitiveType)], []) shouldEqual
            "Integer[]:11"
    }

    @Test
    fun `an is-check of a nullable type accepts null and tests every other value`() {
        resultOf("nullableCheck", OBJECT_ARGUMENT, [tag<String>()], [null]) shouldEqual "true:11"
        resultOf("nullableCheck", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "true:11"
        resultOf("nullableCheck", OBJECT_ARGUMENT, [tag<String>()], [3]) shouldEqual "false:11"
    }

    @Test
    fun `null is T asks a KType evidence whether it admits null`() {
        resultOf("nullIsT", NO_ARGUMENTS, [typeOf<String>()], []) shouldEqual "false:11"
        resultOf("nullIsT", NO_ARGUMENTS, [typeOf<String?>()], []) shouldEqual "true:11"
    }

    @Test
    fun `a cast to the type passes a value of the class and refuses another after the resumption`() {
        resultOf("castTo", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "a:11"
        failureOf("castTo", OBJECT_ARGUMENT, [tag<String>()], [3]).shouldBeInstanceOf<ClassCastException>()
    }

    @Test
    fun `a cast to a bounded type keeps the bound for what follows`() {
        resultOf("castToBounded", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "0:11"
    }

    @Test
    fun `a safe cast gives the value of the class and null for another`() {
        resultOf("safeCastTo", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "a:11"
        resultOf("safeCastTo", OBJECT_ARGUMENT, [tag<String>()], [3]) shouldEqual "null:11"
    }

    @Test
    fun `an array of the type is an array of the class of the tag`() {
        resultOf("nulls", "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", [tag<String>()], [3]) shouldEqual
            "String[]:3:11"
    }

    @Test
    fun `typeOf of the type is the KType evidence, made nullable for T question mark`() {
        resultOf("typeName", NO_ARGUMENTS, [typeOf<List<String>>()], []) shouldEqual
            "kotlin.collections.List<kotlin.String>:11"
        resultOf("nullableTypeName", NO_ARGUMENTS, [typeOf<String>()], []) shouldEqual "kotlin.String?:11"
        resultOf("nullableTypeName", NO_ARGUMENTS, [typeOf<String?>()], []) shouldEqual "kotlin.String?:11"
    }

    @Test
    fun `markers of an inlined reified host reach the evidence under the name of the host`() {
        val outcome = run("callsInner", OBJECT_ARGUMENT, [tag<String>()], ["a"], resumptions = [10, 20])

        outcome.results.single().getOrNull() shouldEqual "true:11:22:a"
    }

    @Test
    fun `markers inside an inlined lambda are rewritten like any other`() {
        resultOf(
            "inLambda",
            "(Ljava/lang/Object;Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            [tag<String>()],
            ["a", 2],
        ) shouldEqual
            "[true, false]:11"
    }

    @Test
    fun `a host whose suspensions are all tail calls is replayed with no state machine`() {
        val descriptor = OBJECT_ARGUMENT
        val variant = descriptor.replace(")Ljava/lang/Object;", "$CLASS_TAG)Ljava/lang/Object;")
        val suspendVariant = built("tailOnly", descriptor, variant, DECLINE_LINE)

        suspendVariant.extraClasses.size shouldEqual 0
        resultOf("tailOnly", descriptor, [tag<String>()], ["a"]) shouldEqual 11
        resultOf("tailOnly", descriptor, [tag<String>()], [3]) shouldEqual 12
    }

    @Test
    fun `the constants of an enum type are those of its boxed class`() {
        resultOf("enumNames", NO_ARGUMENTS, [tag<java.time.DayOfWeek>()], []) shouldEqual "7:11"
    }

    @Test
    fun `enumValueOf looks the constant up in the class of the evidence`() {
        resultOf(
            "enumByName",
            "(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            [tag<java.time.DayOfWeek>()],
            ["FRIDAY"],
        ) shouldEqual "FRIDAY:11"
    }

    @Test
    fun `typeOf over a class tag is the type of its class`() {
        resultOf("typeName", NO_ARGUMENTS, [tag<String>()], []) shouldEqual "kotlin.String:11"
        resultOf("nullableTypeName", NO_ARGUMENTS, [tag<String>()], []) shouldEqual "kotlin.String?:11"
    }

    @Test
    fun `an object the host instantiates from its reified type is cloned and keeps the evidence across the suspension`() {
        resultOf("anonymous", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "true:11"
        resultOf("anonymous", OBJECT_ARGUMENT, [tag<String>()], [3]) shouldEqual "false:11"
    }

    @Test
    fun `a nested array of a cloned object is built from the clone`() {
        resultOf("nestedAnonymous", OBJECT_ARGUMENT, [tag<String>()], ["a"]) shouldEqual "11true:11"
    }

    @Test
    fun `an instance host of another class runs on its instance and keeps it across the suspension`() {
        resultOf("greet", OBJECT_ARGUMENT, [tag<String>()], ["a"], greeter) shouldEqual "hi:true:11"
        resultOf("greet", OBJECT_ARGUMENT, [tag<String>()], [3], greeter) shouldEqual "hi:false:11"
        resultOf("greetTail", OBJECT_ARGUMENT, [tag<String>()], ["a"], greeter) shouldEqual "hi10"
    }

    @Test
    fun `the continuation carries the debug metadata of kotlinc`() {
        val variant = OBJECT_ARGUMENT.replace(")Ljava/lang/Object;", "$CLASS_TAG)Ljava/lang/Object;")
        val suspendVariant = built("callsInner", OBJECT_ARGUMENT, variant, DECLINE_LINE)

        val annotations = suspendVariant.extraClasses.values.single().let { bytes ->
            ClassNode()
                .also { ClassReader(bytes).accept(it, 0) }
                .visibleAnnotations
                .orEmpty()
                .map { it.desc }
        }

        annotations shouldContain "Lkotlin/coroutines/jvm/internal/DebugMetadata;"
    }

    @Test
    fun `a suspending function value called twice suspends and resumes at each call`() {
        val block: suspend (Int) -> Int = { n -> park() + n }
        val outcome = run(
            "callsValue",
            VALUE_ARGUMENTS,
            [tag<String>()],
            ["a", 1, block],
            resumptions = [10, 20],
        )

        outcome.results.single().getOrNull() shouldEqual "true:11:31"
    }

    @Test
    fun `a function value called through let suspends before its result is used`() {
        val block: suspend (Int) -> Int = { n -> park() + n }
        val outcome = run("letsValue", VALUE_ARGUMENTS, [tag<String>()], ["a", 2, block])

        outcome.results.single().getOrNull() shouldEqual "true:12"
    }

    @Test
    fun `a default bridge keeps its mask and marker after the evidence`() {
        val machines = versions().map { version ->
            built(
                "withDefault\$default",
                "(Ljava/lang/Object;ILkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;",
                "(Ljava/lang/Object;ILkotlin/coroutines/Continuation;${CLASS_TAG}ILjava/lang/Object;)Ljava/lang/Object;",
                version,
            )
        }

        machines.size shouldEqual versions().size
    }

    @Test
    fun `the result a callee drops is not read before the callee resumes`() {
        val outcome =
            run(
                "dropsResult",
                "(Ljava/lang/Object;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                [tag<String>()],
                ["a", 2],
            )

        outcome.results.single().getOrNull() shouldEqual "true:2:12"
    }

    @Test
    fun `the Unit result of a function value is not read before the value resumes`() {
        val block: suspend (Int) -> Unit = { n -> record(n) }
        val outcome = run("dropsValueResult", VALUE_ARGUMENTS, [tag<String>()], ["a", 2, block])

        outcome.results.single().getOrNull() shouldEqual "true:2:12"
    }

    private class Outcome(
        val started: Any?,
        val afterFirst: Int,
        val results: List<Result<Any?>>
    )

    private inline fun <reified T> tag() = ClassTag.apply<Any?>(T::class.java)

    private fun resultOf(
        name: String,
        hostDescriptor: String,
        evidence: List<Any>,
        arguments: List<Any?>,
        owner: JvmInternalName = host,
    ): Any? = run(name, hostDescriptor, evidence, arguments, owner = owner).results.single().getOrThrow()

    private fun failureOf(
        name: String,
        hostDescriptor: String,
        evidence: List<Any>,
        arguments: List<Any?>
    ): Throwable? = run(name, hostDescriptor, evidence, arguments).results.single().exceptionOrNull()

    private fun run(
        name: String,
        hostDescriptor: String,
        evidence: List<Any>,
        arguments: List<Any?>,
        resumptions: List<Int> = [10],
        owner: JvmInternalName = host,
    ): Outcome {
        val outcomes = versions().associateWith {
            runOn(it, name, hostDescriptor, evidence, arguments, resumptions, owner)
        }
        val shapes = outcomes.mapValues { (_, outcome) ->
            outcome.results.map { it.getOrNull() ?: it.exceptionOrNull()?.javaClass }
        }
        withClue("the same results on every compiler line: $shapes") { shapes.values.toSet().size shouldEqual 1 }
        return outcomes.values.first()
    }

    private fun runOn(
        version: String,
        name: String,
        hostDescriptor: String,
        evidence: List<Any>,
        arguments: List<Any?>,
        resumptions: List<Int>,
        owner: JvmInternalName,
    ): Outcome {
        val tail = evidence.joinToString("") { if (it is KType) KTYPE else CLASS_TAG }
        val variantDescriptor = hostDescriptor.replace(")Ljava/lang/Object;", "$tail)Ljava/lang/Object;")
        val classes = facadeOf(built(name, hostDescriptor, variantDescriptor, version, owner), variantDescriptor)
        val loader = InMemoryClassLoader(*classes.toList().toTypedArray(), parent = javaClass.classLoader)
        classes.forEach { (className, bytes) -> verify(className, bytes, loader) }
        val facade = loader.loadClass(FACADE.toString().replace('/', '.'))
        val variant = facade.methods.single { it.name == VARIANT }
        val results = mutableListOf<Result<Any?>>()
        val outer = object : Continuation<Any?> {
            override val context = EmptyCoroutineContext

            override fun resumeWith(result: Result<Any?>) {
                results += result
            }
        }

        val started = variant
            .invoke(facade.getField("MODULE\$").get(null), *arguments.toTypedArray(), outer, *evidence.toTypedArray())
        var afterFirst = 0
        for ((index, value) in resumptions.withIndex()) {
            resumeParked(value)
            if (index == 0) afterFirst = results.size
        }
        return Outcome(started, afterFirst, results)
    }

    private fun built(
        name: String,
        hostDescriptor: String,
        variantDescriptor: String,
        version: String,
        owner: JvmInternalName = host,
    ): ReifiedSuspendVariant {
        val request = ReifiedSuspendVariant.Request(
            hostBytes = classBytes(owner) ?: error("no bytes for $owner"),
            hostOwner = owner,
            hostName = NES(name),
            hostDescriptor = Descriptor(hostDescriptor),
            variantOwner = FACADE,
            variantName = NES(VARIANT),
            variantDescriptor = Descriptor(variantDescriptor),
            reifiedParameters = [NES("T")],
            access = access,
            receiver = ifInstance(owner),
            inputClassBytes = ::classBytes,
        )
        return when (val outcome = ReifiedSuspendVariant.build(request, sources.getValue(version))) {
            is ReifiedSuspendVariant.Outcome.Built -> outcome.variant
            is ReifiedSuspendVariant.Outcome.Declined -> error("declined: ${outcome.reason}")
        }
    }

    private fun ifInstance(owner: JvmInternalName): ((MethodVisitor) -> Unit)? = if (owner == host) {
        null
    } else {
        { it.visitFieldInsn(Opcode.GETSTATIC, owner, JvmNames.INSTANCE, owner.asDescriptor()) }
    }

    private fun facadeOf(suspendVariant: ReifiedSuspendVariant, variantDescriptor: String): Map<String, ByteArray> {
        val facade = ClassFileEditor.moduleClass(FACADE, []) {
            method(suspendVariant.helper.name, suspendVariant.helper.descriptor, suspendVariant.helper.access) {
                suspendVariant.helper.body(this)
            }
            method(NES(VARIANT), Descriptor(variantDescriptor), AccessFlag.PUBLIC) { suspendVariant.variantBody(this) }
        }
        return mapOf(FACADE.toString() to facade) + suspendVariant.extraClasses.mapKeys { it.key.toString() }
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
        const val VARIANT = "variantOfHost"
        const val OBJECT_ARGUMENT = "(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        const val VALUE_ARGUMENTS =
            "(Ljava/lang/Object;ILkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        const val NO_ARGUMENTS = "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        val CLASS_TAG = JvmTypes.SCALA_CLASS_TAG_DESCRIPTOR.toString()
        val KTYPE = JvmTypes.KTYPE_DESCRIPTOR.toString()
        private const val DECLINE_LINE = "2.1.21"
        private val source = CoroutineCompilers.source(DECLINE_LINE)
        private val sources = CoroutineCompilers.versions().associateWith(CoroutineCompilers::source)

        fun versions(): List<String> = CoroutineCompilers.versions()
    }
}
