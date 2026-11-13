package halotukozak.kettle.plugin.support

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * Reads a real class file's own declared methods as `"name+descriptor" -> isStatic`, code/debug/frames
 * skipped -- these tests only need shape (static vs. instance), never bytecode content.
 */
fun readMethodStaticness(bytes: ByteArray): Map<String, Boolean> {
    val methods = mutableMapOf<String, Boolean>()
    ClassReader(bytes).accept(
        object : ClassVisitor(Opcodes.ASM9) {
            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor? {
                methods["$name$descriptor"] = (access and Opcodes.ACC_STATIC) != 0
                return null
            }
        },
        ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
    )
    return methods
}
