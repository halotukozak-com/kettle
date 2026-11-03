package dev.kettle.emitter.classfile

import dev.kettle.util.Name
import dev.kettle.util.removeSuffix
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
    val methods: Map<Name, Boolean>,
    /** Non-static field name -> descriptor. */
    val instanceFields: Map<Name, Name>,
    /** `name + descriptor` of every method declared ACC_FINAL, neither ACC_STATIC nor ACC_PRIVATE -- the
     *  ones a subclass is forbidden to re-declare. */
    val finalInstanceMethods: Set<Name> = [],
) {
    /** Real names of methods declared as `<hostName>-<suffix><descriptor>` with the given staticness --
     *  a kotlinc name-mangle keyed off an erased value-class parameter, receiver, or property type. */
    fun mangledCandidates(
        hostName: Name,
        descriptor: Name,
        static: Boolean,
    ): List<Name> = methods.entries
        .asSequence()
        .filter { [key, isStatic] -> isStatic == static && key.startsWith("$hostName-") && key.endsWith(descriptor) }
        .map { it.key.removeSuffix(descriptor) }
        .toList()

    companion {
        fun read(classBytes: ByteArray): ClassMemberTable {
            val methods = mutableMapOf<Name, Boolean>()
            val instanceFields = mutableMapOf<Name, Name>()
            val finalInstanceMethods = mutableSetOf<Name>()
            readDeclaredMembers(
                ClassReader(classBytes),
                onField = { access, name, descriptor ->
                    if (access and Opcodes.ACC_STATIC == 0) instanceFields[name] = descriptor
                },
                onMethod = { access, name, descriptor ->
                    methods[Name("$name$descriptor")] = access and Opcodes.ACC_STATIC != 0
                    if (
                        access and Opcodes.ACC_FINAL != 0 &&
                        access and Opcodes.ACC_STATIC == 0 &&
                        access and Opcodes.ACC_PRIVATE == 0
                    ) {
                        finalInstanceMethods += Name("$name$descriptor")
                    }
                },
            )
            return ClassMemberTable(methods, instanceFields, finalInstanceMethods)
        }
    }
}

/**
 * One ASM pass over [reader]'s declared fields, methods and (optionally) `PermittedSubclasses` entries,
 * visiting neither code nor debug info nor frames -- the single read-back mechanism shared by every "what
 * does this class already declare" scan in this package: [ClassMemberTable.read] above,
 * [CaseClassRuntimeBacking]'s `readHostShape` and `readRootShape`, [ModuleFacadeRuntimeBacking]'s own
 * `readHostShape`/`declaresInstanceField`/`resolveSuperInit`/`getterSourcedSuperInit`, [ClassFileEditor]'s
 * `declaredMembersOf`/`addPermittedSubclass`, and each `*RuntimeBacking` file's own member/field scan. Each
 * caller passes only the callback(s) its own shape needs; every callback defaults to a no-op.
 */
internal fun readDeclaredMembers(
    reader: ClassReader,
    onField: (access: Int, name: Name, descriptor: Name) -> Unit = { _, _, _ -> },
    onMethod: (access: Int, name: Name, descriptor: Name) -> Unit = { _, _, _ -> },
    onPermittedSubclass: (permittedSubclassName: Name) -> Unit = {},
) {
    reader.accept(
        object : ClassVisitor(Opcodes.ASM9) {
            override fun visitField(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                value: Any?,
            ): FieldVisitor? {
                onField(access, Name(name), Name(descriptor))
                return null
            }

            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor? {
                onMethod(access, Name(name), Name(descriptor))
                return null
            }

            override fun visitPermittedSubclass(permittedSubclassName: String) {
                onPermittedSubclass(Name(permittedSubclassName))
            }
        },
        ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
    )
}

/**
 * `GETSTATIC <companionOuterInternalName>.<companionFieldName> : <descriptor>` -- the receiver load every
 * `DefaultReceiverSource.GETSTATIC_COMPANION_FIELD` branch needs, shared by
 * [DefaultForwarderRuntimeBacking], [OperatorAliasRuntimeBacking] and [DirectBoxBridgeRuntimeBacking]. Both
 * fields are required at this receiver shape -- a `null` here is a real bug in spec construction, not a
 * legitimately missing value, hence the loud [requireNotNull] rather than a graceful skip.
 */
internal fun MethodVisitor.visitCompanionFieldGetStatic(
    name: String,
    companionOuterInternalName: String?,
    companionFieldName: String?,
    descriptor: String,
) = visitFieldInsn(
    Opcodes.GETSTATIC,
    requireNotNull(companionOuterInternalName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
    },
    requireNotNull(companionFieldName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
    },
    descriptor,
)
