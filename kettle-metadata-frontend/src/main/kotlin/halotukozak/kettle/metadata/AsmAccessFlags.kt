package halotukozak.kettle.metadata

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.InnerClassNode
import org.objectweb.asm.tree.MethodNode

internal val MethodNode.isStatic: Boolean get() = (access and Opcodes.ACC_STATIC) != 0

internal val MethodNode.isSynthetic: Boolean get() = (access and Opcodes.ACC_SYNTHETIC) != 0

internal val MethodNode.isInstanceVisible: Boolean get() = !isStatic && (access and Opcodes.ACC_PRIVATE) == 0

internal val InnerClassNode.isStatic: Boolean get() = (access and Opcodes.ACC_STATIC) != 0

internal val ClassNode.isInterfaceFlag: Boolean get() = (access and Opcodes.ACC_INTERFACE) != 0

internal val ClassNode.isAnnotationClass: Boolean get() = (access and Opcodes.ACC_ANNOTATION) != 0
