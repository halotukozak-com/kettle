package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmInternalName
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.ClassNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/**
 * Entry point of the isolated class loader that holds kotlinc. Only JDK types cross its boundary: class files go in
 * and out as byte arrays and every refusal is an [IllegalStateException] carrying its reason.
 */
object CoroutineBridge {
    /**
     * Turns the compiled body of the suspend host [hostName] of [hostClass] into a state machine that takes the
     * evidence of each name in [evidence] after its continuation, of the type [evidenceTypes] gives at the same index. Returns two class files: a holder of the single
     * method [helperName] to add to [helperOwner], and the continuation class [shellName] that method resumes through.
     */
    @JvmStatic
    fun transform(
        hostClass: ByteArray,
        hostName: String,
        hostDescriptor: String,
        helperOwner: String,
        helperName: String,
        shellName: String,
        evidence: List<String>,
        evidenceTypes: List<String>,
    ): List<ByteArray> {
        val owner = ClassNode().also { ClassReader(hostClass).accept(it, ClassReader.SKIP_FRAMES) }
        val host = owner.methods.singleOrNull { it.name == hostName && it.desc == hostDescriptor }
            ?: refuse("the host class declares no method $hostName$hostDescriptor")
        val reified = evidence.zip(evidenceTypes) { name, type -> ReifiedEvidence(name, JvmInternalName(type)) }
        val layout = HostLayout(host, reified)
        val prepared = ReifiedMarkers(layout, reified).rewrite(layout.shifted(host))
        val continuation = ContinuationClass(shellName, helperOwner, helperName, layout)
        val transformed = StateMachine(helperOwner, continuation).apply(prepared, layout).also { it.name = helperName }
        return listOf(holderOf(transformed), continuation.generate())
    }

    private fun holderOf(method: MethodNode): ByteArray {
        val holder = ClassNode().apply {
            version = Opcodes.V1_8
            access = Opcodes.ACC_PUBLIC
            name = HOLDER_NAME
            superName = OBJECT_NAME
            methods.add(method)
        }
        return ClassWriter(ClassWriter.COMPUTE_MAXS).also { holder.accept(it) }.toByteArray()
    }

    private val HOLDER_NAME: String = Type.getInternalName(Holder::class.java)
    private val OBJECT_NAME: String = Type.getInternalName(Any::class.java)
}

private class Holder

internal fun refuse(reason: String): Nothing = throw IllegalStateException(reason)
