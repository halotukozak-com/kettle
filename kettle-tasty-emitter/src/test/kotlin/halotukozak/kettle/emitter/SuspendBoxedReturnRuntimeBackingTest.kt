@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test

@JvmInline
value class StubUserId(val raw: String)

class SuspendBoxedReturnRuntimeBackingTest {
    private val hostInternalName = JvmInternalName("kettle/sample/UsersKt")
    private val boxInternalName = JvmInternalName("halotukozak/kettle/emitter/StubUserId")
    private val descriptor = Descriptor("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")

    private fun boxed(nullableReturn: Boolean) = RuntimeBackingSpec.BoxedReturn(
        boxInternalName,
        Descriptor("Ljava/lang/String;"),
        nullableReturn,
    )

    private fun forwarder(name: String, boxed: RuntimeBackingSpec.BoxedReturn?,) = RuntimeBackingSpec.Forwarder(
        name = NES(name),
        descriptor = descriptor,
        hostInternalName = hostInternalName,
        hostIsStatic = true,
        boxedReturn = boxed,
    )

    private fun staticMethod(
        writer: ClassWriter,
        name: String,
        body: MethodVisitor.() -> Unit
    ) {
        with(
            writer
                .visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL, NES(name), descriptor)
                .shouldNotBeNull(),
        ) {
            visitCode()
            body()
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    /** A host whose methods return what kotlinc returns for a suspend function over a value class. */
    private fun hostBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            hostInternalName,
            superName = JvmInternalName("java/lang/Object"),
        )
        staticMethod(this, "bare") { visitLdcInsn("raw") }
        staticMethod(this, "bareNull") { visitInsn(Opcode.ACONST_NULL) }
        staticMethod(this, "alreadyBoxed") {
            visitLdcInsn("raw")
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                boxInternalName,
                NES("box-impl"),
                Descriptor("(Ljava/lang/String;)L$boxInternalName;"),
                false,
            )
        }
        staticMethod(this, "suspended") {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmInternalName("kotlin/coroutines/intrinsics/IntrinsicsKt"),
                NES("getCOROUTINE_SUSPENDED"),
                Descriptor("()Ljava/lang/Object;"),
                false,
            )
        }
        visitEnd()
        toByteArray()
    }

    private val forwarders = [
        forwarder("bare", boxed(nullableReturn = false)),
        forwarder("bareNull", boxed(nullableReturn = false)),
        forwarder("bareNullNullable", boxed(nullableReturn = true)).copy(hostName = NES("bareNull")),
        forwarder("alreadyBoxed", boxed(nullableReturn = false)),
        forwarder("suspended", boxed(nullableReturn = false)),
        forwarder("bareUnmarked", null).copy(hostName = NES("bare")),
    ]

    private fun facadeSpec() = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = JvmInternalName($$"kettle/sample/Users$package"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Users$package$"),
        simpleName = NES("Users"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [],
            defaultForwarders = [],
            suspendForwarders = forwarders,
        ),
    )

    private fun call(name: String): Any? {
        val spec = facadeSpec()
        val host = hostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { owner ->
            ifOrNull(owner.toString() == hostInternalName.toString()) { host }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        val loader = InMemoryClassLoader(
            hostInternalName.toString() to host,
            spec.moduleInternalName.shouldNotBeNull().toString() to result.value.moduleBytes,
            parent = javaClass.classLoader,
        )
        val moduleClass = loader.loadClass($$"kettle.sample.Users$package$")
        val module = moduleClass.getField($$"MODULE$").get(null)
        return moduleClass
            .getMethod(name, loader.loadClass("kotlin.coroutines.Continuation"))
            .invoke(module, null)
    }

    @Test
    fun `a bare underlying result of the immediate path is boxed with the value class box-impl`() {
        call("bare") shouldEqual StubUserId("raw")
    }

    @Test
    fun `an already boxed result is returned unchanged`() {
        call("alreadyBoxed") shouldEqual StubUserId("raw")
    }

    @Test
    fun `COROUTINE_SUSPENDED is returned unchanged by identity`() {
        call("suspended") shouldBeSameInstanceAs kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
    }

    @Test
    fun `a bare null of a non-nullable return is a boxed null underlying value`() {
        (call("bareNull") as StubUserId?).shouldNotBeNull()
    }

    @Test
    fun `a null of a nullable return stays the absent value`() {
        call("bareNullNullable").shouldBeNull()
    }

    @Test
    fun `a forwarder without a boxed return keeps the bare result`() {
        call("bareUnmarked") shouldEqual "raw"
    }

    @Test
    fun `a boxed return round-trips through the sidecar format on a suspend forwarder`() {
        val spec = facadeSpec()
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "boxreturn $boxInternalName Ljava/lang/String; 1"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.suspendForwarders shouldEqual spec.facade.suspendForwarders
    }

    @Test
    fun `a boxed return round-trips through the sidecar format on an erasure forwarder and a default forwarder`() {
        val erasure = RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = JvmInternalName("kettle/sample/Registry"),
            moduleInternalName = null,
            simpleName = NES("Registry"),
            valueClassErasureForwarders = [
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    name = NES("userOf"),
                    descriptor = Descriptor("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
                    hostInternalName = JvmInternalName("kettle/sample/Registry"),
                    hostName = NES("userOf"),
                    boxedReturn = boxed(nullableReturn = true),
                ),
            ],
        )
        RuntimeBackingSpec
            .parse(RuntimeBackingSpec.render(erasure))
            .shouldBeInstanceOf<RuntimeBackingSpec.ValueClassErasureBridge>()
            .valueClassErasureForwarders shouldEqual erasure.valueClassErasureForwarders

        val defaults = RuntimeBackingSpec.DefaultForward(
            rootInternalName = JvmInternalName("kettle/sample/Registry"),
            moduleInternalName = null,
            simpleName = NES("Registry"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = NES("userOf"),
                    descriptor = Descriptor("(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
                    hostInternalName = JvmInternalName("kettle/sample/Registry"),
                    defaultMethodDescriptor = Descriptor(
                        "(Lkettle/sample/Registry;Ljava/lang/String;Ljava/lang/String;" +
                            "Lkotlin/coroutines/Continuation;ILjava/lang/Object;)Ljava/lang/Object;",
                    ),
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    mask = 2,
                    droppedParamDescriptors = [Descriptor("Ljava/lang/String;")],
                    isSuspend = true,
                    boxedReturn = boxed(nullableReturn = false),
                ),
            ],
        )
        RuntimeBackingSpec
            .parse(RuntimeBackingSpec.render(defaults))
            .shouldBeInstanceOf<RuntimeBackingSpec.DefaultForward>()
            .defaultForwarders shouldEqual defaults.defaultForwarders
    }
}
