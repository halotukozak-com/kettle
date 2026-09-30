package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * A one-pass ASM read of a class's own declared methods (name+descriptor -> static) and instance fields
 * (name -> descriptor), shared by [ValueClassMemberBridgeRuntimeBacking]'s two scans (non-static then
 * static) against the SAME real class file, without re-reading it twice. Not a dedup of the four
 * pre-existing private `readStaticMembers` copies elsewhere in this file set (`DefaultForwarderRuntimeBacking`/
 * `OperatorAliasRuntimeBacking`/`DirectBoxBridgeRuntimeBacking`/suspend backing) -- those are left
 * unmigrated, a same-shape duplication recorded as a future dedup candidate.
 */
internal class ClassMemberTable(
    /** `name + descriptor` -> declared ACC_STATIC. */
    val methods: Map<String, Boolean>,
    /** Non-static field name -> descriptor. */
    val instanceFields: Map<String, String>,
) {
    companion object {
        fun read(classBytes: ByteArray): ClassMemberTable {
            val methods = mutableMapOf<String, Boolean>()
            val instanceFields = mutableMapOf<String, String>()
            ClassReader(classBytes).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        methods["$name$descriptor"] = access and Opcodes.ACC_STATIC != 0
                        return null
                    }

                    override fun visitField(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        value: Any?,
                    ): FieldVisitor? {
                        if (access and Opcodes.ACC_STATIC == 0) instanceFields[name] = descriptor
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            return ClassMemberTable(methods, instanceFields)
        }
    }
}
