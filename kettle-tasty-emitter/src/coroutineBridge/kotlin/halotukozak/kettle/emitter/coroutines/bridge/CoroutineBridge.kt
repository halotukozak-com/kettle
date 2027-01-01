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
     * evidence of each name in [evidence] after its continuation, of the type [evidenceTypes] gives at the same index.
     * Returns two class files: a holder of the single method [helperName] to add to [helperOwner], and the continuation
     * class [shellName] that method resumes through, empty when [needsStateMachine] is false and every suspension is a
     * tail call. A [receiver] is the class of an instance host that moves to [helperOwner], where the made method takes
     * it as its first argument. [clones] are the classes the host instantiates, each a list of the original, its clone
     * and whether the clone takes `KType` evidence. [captured] lists each class that captures a type in its generic
     * superclass with the index of that type's evidence and that superclass. The last [trailingCount] parameters of the host come after its
     * continuation, as those of a `$default` bridge do.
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
        receiver: String?,
        needsStateMachine: Boolean,
        clones: List<List<String>>,
        trailingCount: Int,
        captured: List<List<String>>,
    ): List<ByteArray> {
        val owner = ClassNode().also { ClassReader(hostClass).accept(it, ClassReader.SKIP_FRAMES) }
        val host = owner.methods.singleOrNull { it.name == hostName && it.desc == hostDescriptor }
            ?: refuse("the host class declares no method $hostName$hostDescriptor")
        val reified = evidence.zip(evidenceTypes) { name, type -> ReifiedEvidence(name, JvmInternalName(type)) }
        val layout = HostLayout(host, reified, receiver, trailingCount)
        val shifted = layout.shifted(host)
        ContinuationPlaceholders.fill(shifted, layout.transformerContinuationSlot)
        val prepared = ReifiedMarkers(layout, reified).rewrite(shifted)
        CapturedObjects(reified, layout, captured.map { CapturedClass(it[0], it[1].toInt(), it[2]) }).rewrite(prepared)
        ClassClones(reified, layout, clones.map { ClassClone(it[0], it[1], it[2].toBoolean()) }).rewrite(prepared)
        if (!needsStateMachine) {
            return listOf(
                holderOf(layout.withoutStateMachine(prepared).also { it.name = helperName }),
                ByteArray(0),
            )
        }
        val continuation = ContinuationClass(shellName, helperOwner, helperName, layout)
        val transformed = CoroutineTransform(helperOwner, continuation).apply(prepared, layout).also {
            it.name = helperName
        }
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
