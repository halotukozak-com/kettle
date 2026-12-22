package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

class PrivateStaticCopyRuntimeBackingTest {
    private val host = JvmInternalName("kettle/sample/Host")
    private val facade = JvmInternalName("kettle/sample/HostKt")
    private val descriptor = Descriptor("(Ljava/lang/Object;)Ljava/lang/Object;")

    /** `kettle/sample/Host` with `private static Object body(Object)` that calls [owner].[callee]`(Object, String)`. */
    private fun hostCalling(owner: String, callee: String, calleeDescriptor: String): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, host.toString(), null, "java/lang/Object", null)
            with(visitMethod(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC, "body", descriptor.toString(), null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitLdcInsn("value")
                visitMethodInsn(Opcodes.INVOKESTATIC, owner, callee, calleeDescriptor, false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    private fun copyOf(bytes: ByteArray): PrivateStaticCopyRuntimeBacking.Result =
        PrivateStaticCopyRuntimeBacking.copy(facade, host, NES("body"), descriptor) { if (it == host) bytes else null }

    @Test
    fun `a body that calls a Kotlin runtime intrinsic is copied`() {
        copyOf(hostCalling("kotlin/jvm/internal/Intrinsics", "checkNotNull", "(Ljava/lang/Object;Ljava/lang/String;)V"))
            .shouldBeInstanceOf<PrivateStaticCopyRuntimeBacking.Result.Ok>()
    }

    @Test
    fun `a body that calls a class outside the platform and the Kotlin runtime is still skipped`() {
        val skipped = copyOf(hostCalling("kettle/sample/Hidden", "touch", "(Ljava/lang/Object;Ljava/lang/String;)V"))
            .shouldBeInstanceOf<PrivateStaticCopyRuntimeBacking.Result.Skip>()
        skipped.reason shouldContain "is not public"
    }
}
