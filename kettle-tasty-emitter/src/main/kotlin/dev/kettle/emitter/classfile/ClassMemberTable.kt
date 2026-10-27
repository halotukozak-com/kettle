package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * A one-pass ASM read of a class's own declared methods (name+descriptor -> static), instance fields
 * (name -> descriptor), and final instance methods, shared by [ValueClassMemberBridgeRuntimeBacking]'s two scans (non-static then
 * static), [ValueClassErasureBridgeRuntimeBacking]'s own single scan, and [PlainAccessorRuntimeBacking]'s
 * mangled-getter/setter fallback -- all against the SAME real class file, without re-reading it twice. Not
 * a dedup of the four pre-existing private `readStaticMembers` copies elsewhere in this file set
 * (`DefaultForwarderRuntimeBacking`/`OperatorAliasRuntimeBacking`/`DirectBoxBridgeRuntimeBacking`/suspend
 * backing) -- those are left unmigrated, a same-shape duplication recorded as a future dedup candidate.
 */
internal class ClassMemberTable(
    /** `name + descriptor` -> declared ACC_STATIC. */
    val methods: Map<String, Boolean>,
    /** Non-static field name -> descriptor. */
    val instanceFields: Map<String, String>,
    /** `name + descriptor` of every method declared ACC_FINAL, neither ACC_STATIC nor ACC_PRIVATE -- the
     *  ones a subclass is forbidden to re-declare. */
    val finalInstanceMethods: Set<String> = emptySet(),
) {
    /** Real names of methods declared as `<hostName>-<suffix><descriptor>` with the given staticness --
     *  a kotlinc name-mangle keyed off an erased value-class parameter, receiver, or property type. */
    fun mangledCandidates(
        hostName: String,
        descriptor: String,
        static: Boolean,
    ): List<String> = methods.entries
        .asSequence()
        .filter { (key, isStatic) -> isStatic == static && key.startsWith("$hostName-") && key.endsWith(descriptor) }
        .map { it.key.removeSuffix(descriptor) }
        .toList()

    companion object {
        fun read(classBytes: ByteArray): ClassMemberTable {
            val methods = mutableMapOf<String, Boolean>()
            val instanceFields = mutableMapOf<String, String>()
            val finalInstanceMethods = mutableSetOf<String>()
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
                        if (
                            access and Opcodes.ACC_FINAL != 0 &&
                            access and Opcodes.ACC_STATIC == 0 &&
                            access and Opcodes.ACC_PRIVATE == 0
                        ) {
                            finalInstanceMethods += "$name$descriptor"
                        }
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
            return ClassMemberTable(methods, instanceFields, finalInstanceMethods)
        }
    }
}
