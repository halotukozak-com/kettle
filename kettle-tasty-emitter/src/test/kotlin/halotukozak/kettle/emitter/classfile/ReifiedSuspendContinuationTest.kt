package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.Frame
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.Layout
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.Spill
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.emitReturnIfSuspended
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldBeBlank
import org.junit.jupiter.api.Test
import org.objectweb.asm.Label
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object SettleCallee {
    @JvmField
    var parked: Continuation<Int>? = null

    @JvmField
    var suspends = true

    @JvmStatic
    suspend fun settle(n: Int): Int = if (suspends) suspendCoroutine { parked = it } else n + 99
}

class ReifiedSuspendContinuationTest {
    private val facade = JvmInternalName("kettle/sample/Facade")
    private val generated = JvmInternalName("kettle/sample/Facade\$probe\$1")
    private val callee = JvmInternalName("halotukozak/kettle/emitter/classfile/SettleCallee")
    private val stringDescriptor = JvmTypes.STRING_DESCRIPTOR
    private val spillN = Spill(SpillKind.INT, 0)

    private val layout = Layout(
        name = generated,
        host = facade,
        variantName = NES("probe"),
        hostIsStatic = true,
        evidence = [stringDescriptor],
        arguments = [Descriptor("I")],
        spills = setOf(spillN),
    )

    private val frame = Frame(continuationParameter = 2, continuationSlot = 3, resultSlot = 4, evidenceSlots = [0])

    private fun verify(bytes: ByteArray, loader: ClassLoader) {
        val output = StringWriter()
        CheckClassAdapter.verify(org.objectweb.asm.ClassReader(bytes), loader, false, PrintWriter(output))
        output.toString().shouldBeBlank()
    }

    private fun variantFacade(): ByteArray {
        val writer = ClassWriter(
            ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS,
            commonSuperClass = { _, _ -> JvmTypes.OBJECT },
        )
        with(writer) {
            visit(ClassFileVersion.V1_8, AccessFlag.PUBLIC or AccessFlag.SUPER, facade, superName = JvmTypes.OBJECT)
            visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, layout.variantName, layout.variantDescriptor)?.run {
                emitVariantBody()
            }
            visitEnd()
        }
        return writer.toByteArray()
    }

    private fun MethodVisitor.emitVariantBody() {
        val start = Label()
        val resume = Label()
        val after = Label()
        visitCode()
        with(layout) { emitPrologue(frame, listOf(start, resume)) }
        visitLabel(start)
        with(layout) {
            emitSpill(frame, spillN, 1)
            emitSetLabel(frame, 1)
        }
        visitVarInsn(Opcode.ILOAD, 1)
        with(layout) { emitLoadContinuation(frame) }
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            callee,
            NES("settle"),
            Descriptor("(I${JvmTypes.CONTINUATION_DESCRIPTOR})${JvmTypes.OBJECT_DESCRIPTOR}"),
            false,
        )
        with(ReifiedSuspendContinuation) { emitReturnIfSuspended() }
        visitJumpInsn(Opcode.GOTO, after)
        visitLabel(resume)
        with(layout) {
            emitReload(frame, spillN, 1)
            emitThrowOnFailure(frame)
        }
        visitVarInsn(Opcode.ALOAD, frame.resultSlot)
        visitLabel(after)
        visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Integer"))
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/Integer"),
            NES("intValue"),
            Descriptor("()I"),
            false,
        )
        visitVarInsn(Opcode.ILOAD, 1)
        visitInsn(Opcode.IADD)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            JvmInternalName("java/lang/Integer"),
            NES("valueOf"),
            Descriptor("(I)Ljava/lang/Integer;"),
            false,
        )
        visitInsn(Opcode.ARETURN)
        visitMaxs(0, 0)
        visitEnd()
    }

    private fun loader(): ClassLoader = InMemoryClassLoader(
        facade.toString() to variantFacade(),
        generated.toString() to layout.generate(),
        parent = javaClass.classLoader,
    )

    private class Completion : Continuation<Any?> {
        var outcome: Result<Any?>? = null
        override val context: CoroutineContext = EmptyCoroutineContext

        override fun resumeWith(result: Result<Any?>) {
            outcome = result
        }
    }

    private fun probe(completion: Continuation<Any?>): Any? {
        val host = Class.forName("kettle.sample.Facade", true, loader())
        val method = host.getMethod("probe", String::class.java, Int::class.javaPrimitiveType, Continuation::class.java)
        return method.invoke(null, "evidence", 1, completion)
    }

    @Test
    fun `the generated class is a verifiable continuation with the declared fields`() {
        val bytes = layout.generate()
        verify(bytes, loader())
        val clazz = loader().loadClass("kettle.sample.Facade\$probe\$1")
        clazz.superclass.name shouldBe "kotlin.coroutines.jvm.internal.ContinuationImpl"
        clazz.fields.map { it.name } shouldContainAll listOf("result", "label", "evidence0", "I\$0")
    }

    @Test
    fun `the rewritten variant verifies`() {
        verify(variantFacade(), loader())
    }

    @Test
    fun `a callee that completes at once returns its value without a suspension`() {
        SettleCallee.suspends = false
        val completion = Completion()
        probe(completion) shouldBe 101
        completion.outcome shouldBe null
    }

    @Test
    fun `a callee that suspends resumes the variant with the spilled argument through the generated class`() {
        SettleCallee.suspends = true
        val completion = Completion()
        probe(completion) shouldBe COROUTINE_SUSPENDED
        val parked = requireNotNull(SettleCallee.parked) { "the callee parked the continuation it was handed" }
        parked.resume(41)
        completion.outcome shouldBe Result.success(42)
    }
}
