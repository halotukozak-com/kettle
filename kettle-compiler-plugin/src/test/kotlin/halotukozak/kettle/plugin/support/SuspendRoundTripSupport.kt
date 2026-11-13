package halotukozak.kettle.plugin.support

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

private val OPCODE_NAMES = mapOf(
    Opcodes.INVOKEVIRTUAL to "INVOKEVIRTUAL",
    Opcodes.INVOKEINTERFACE to "INVOKEINTERFACE",
    Opcodes.INVOKESPECIAL to "INVOKESPECIAL",
    Opcodes.INVOKESTATIC to "INVOKESTATIC",
)

/** Every call site under [consumerOutDir] targeting a `kettle/sample/` owner, as "OPCODE owner.name descriptor". */
fun callSites(consumerOutDir: Path): List<String> {
    val sites = mutableListOf<String>()
    Files.walk(consumerOutDir).use { paths ->
        paths
            .filter { it.toString().endsWith(".class") }
            .toList()
            .forEach { classFile ->
                ClassReader(Files.readAllBytes(classFile)).accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                            override fun visitMethodInsn(
                                opcode: Int,
                                owner: String,
                                insnName: String,
                                insnDescriptor: String,
                                isInterface: Boolean,
                            ) {
                                if (owner.startsWith("kettle/sample/")) {
                                    val opcodeName = OPCODE_NAMES[opcode] ?: opcode.toString()
                                    sites += "$opcodeName $owner.$insnName $insnDescriptor"
                                }
                            }
                        }
                    },
                    0,
                )
            }
    }
    return sites
}
