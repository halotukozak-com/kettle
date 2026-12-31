package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.asDescriptor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode

/**
 * A class the host instantiates that kotlinc left marker-bearing, and its clone: a copy whose constructor takes, after
 * its own parameters, the raw class and then the boxed class of every reified type parameter, then the `KType` of each
 * parameter whose evidence is one when [carriesKTypes] says the clone reads them.
 */
internal class ClassClone(
    val original: String,
    val clone: String,
    val carriesKTypes: Boolean
)

/** Points the host at the clones of the classes it instantiates and hands each constructor the evidence it asks for. */
internal class ClassClones(
    private val evidence: List<ReifiedEvidence>,
    private val layout: HostLayout,
    clones: List<ClassClone>
) {
    private val byOriginal = clones.associateBy { it.original }

    fun rewrite(method: MethodNode) {
        if (byOriginal.isEmpty()) return
        for (instruction in method.instructions.toArray()) {
            when (instruction) {
                is TypeInsnNode -> instruction.desc = renamed(instruction.desc)

                is FieldInsnNode -> {
                    instruction.owner = renamed(instruction.owner)
                    instruction.desc = renamedDescriptor(instruction.desc)
                }

                is MethodInsnNode -> callOf(method, instruction)

                is LdcInsnNode -> (instruction.cst as? Type)?.let {
                    instruction.cst = Type.getType(renamedDescriptor(it.descriptor))
                }
            }
        }
    }

    private fun callOf(method: MethodNode, call: MethodInsnNode) {
        val clone = byOriginal[call.owner]
        val isConstructor = call.opcode == Opcodes.INVOKESPECIAL && call.name == JvmNames.CONSTRUCTOR.toString()
        if (clone != null && isConstructor) {
            method.instructions.insertBefore(call, extrasFor(clone))
            call.desc = renamedDescriptor(call.desc).substringBeforeLast(')') + extraDescriptor(clone) + ")V"
        } else {
            call.desc = renamedDescriptor(call.desc)
        }
        call.owner = renamed(call.owner)
    }

    private fun extrasFor(clone: ClassClone): InsnList = InsnList().also { list ->
        val codes = evidence.mapIndexed { index, each -> EvidenceCode(each, layout.evidenceSlot(index)) }
        codes.forEach { list.add(it.rawClassValue()) }
        codes.forEach { list.add(it.boxedClassValue()) }
        if (clone.carriesKTypes) {
            for ((index, each) in evidence.withIndex()) if (each.isKType) list.add(codes[index].evidenceValue())
        }
    }

    private fun extraDescriptor(clone: ClassClone): String =
        JvmTypes.CLASS_DESCRIPTOR.toString().repeat(2 * evidence.size) +
            if (clone.carriesKTypes) JvmTypes.KTYPE_DESCRIPTOR.toString().repeat(evidence.count { it.isKType }) else ""

    private fun renamed(name: String): String =
        if (Type.getObjectType(name).sort == Type.ARRAY) renamedDescriptor(name) else byOriginal[name]?.clone ?: name

    private fun renamedDescriptor(descriptor: String): String = byOriginal.values.fold(descriptor) { acc, each ->
        acc
            .replace(
                JvmInternalName(each.original).asDescriptor().toString(),
                JvmInternalName(each.clone).asDescriptor().toString(),
            )
    }
}
