package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.asDescriptor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * A class whose generic superclass captures the reified type [evidenceIndex], which a library reads back from it.
 * The host takes the object of that superclass from its caller, so `new Class; dup; invokespecial <init>()V` becomes
 * a load of that evidence.
 */
internal class CapturedClass(
    val name: String,
    val evidenceIndex: Int,
    val superclass: String
)

internal class CapturedObjects(
    private val evidence: List<ReifiedEvidence>,
    private val layout: HostLayout,
    captured: List<CapturedClass>,
) {
    private val byName = captured.associateBy { it.name }

    fun rewrite(method: MethodNode) {
        if (byName.isEmpty()) return
        for (instruction in method.instructions.toArray()) {
            val creation = instruction as? TypeInsnNode ?: continue
            if (instruction.opcode != Opcodes.NEW) continue
            val captured = byName[creation.desc] ?: continue
            replace(method.instructions, creation, captured)
        }
        retarget(method)
    }

    /** The object is now of its superclass, so every later use that names the class it was created from names the superclass. */
    private fun retarget(method: MethodNode) {
        val superclasses = byName.mapValues { it.value.superclass }
        for (instruction in method.instructions) {
            when (instruction) {
                is MethodInsnNode -> {
                    refuseForeignDescriptor(instruction.owner, instruction.desc, superclasses)
                    instruction.owner = superclasses[instruction.owner] ?: instruction.owner
                    instruction.desc = replacedIn(instruction.desc, superclasses)
                }

                is FieldInsnNode -> {
                    refuseForeignDescriptor(instruction.owner, instruction.desc, superclasses)
                    instruction.owner = superclasses[instruction.owner] ?: instruction.owner
                    instruction.desc = replacedIn(instruction.desc, superclasses)
                }

                is TypeInsnNode -> instruction.desc = superclasses[instruction.desc] ?: instruction.desc
            }
        }
    }

    private fun refuseForeignDescriptor(
        owner: String,
        descriptor: String,
        superclasses: Map<String, String>
    ) {
        if (owner in superclasses || replacedIn(descriptor, superclasses) == descriptor) return
        refuse(
            "a member of $owner names a captured class in its descriptor $descriptor, which that declaration keeps",
        )
    }

    private fun replacedIn(descriptor: String, superclasses: Map<String, String>): String =
        superclasses.entries.fold(descriptor) { acc, (name, superclass) ->
            acc
                .replace(
                    JvmInternalName(name).asDescriptor().toString(),
                    JvmInternalName(superclass).asDescriptor().toString(),
                )
        }

    private fun replace(
        instructions: InsnList,
        creation: TypeInsnNode,
        captured: CapturedClass
    ) {
        val dup = creation.next
        val init = dup?.next as? MethodInsnNode
        val isShape = dup?.opcode == Opcodes.DUP && init != null && init.opcode == Opcodes.INVOKESPECIAL &&
            init.owner == captured.name && init.name == JvmNames.CONSTRUCTOR.toString()
        if (!isShape) {
            refuse(
                "the new of the captured class ${captured.name} is not followed by dup and its constructor",
            )
        }
        val type = evidence[captured.evidenceIndex].type.toString()
        instructions.insertBefore(creation, VarInsnNode(Opcodes.ALOAD, layout.evidenceSlot(captured.evidenceIndex)))
        instructions.insertBefore(creation, TypeInsnNode(Opcodes.CHECKCAST, type))
        for (each: AbstractInsnNode in listOf(creation, dup, init)) instructions.remove(each)
    }
}
