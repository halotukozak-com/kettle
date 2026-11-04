package dev.kettle.emitter.classfile

import dev.kettle.emitter.ClassReader
import dev.kettle.emitter.ClassVisitor
import dev.kettle.emitter.FieldVisitor
import dev.kettle.emitter.MethodVisitor
import dev.kettle.emitter.Opcode
import dev.kettle.emitter.ParsingOptions
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_CODE
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_FRAMES
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_DEBUG
import dev.kettle.util.Name
import dev.kettle.util.removeSuffix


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
            ClassReader(classBytes).visit(
                onField = { access, name, descriptor ->
                    if (!access.isStatic) instanceFields[name] = descriptor
                },
                onMethod = { access, name, descriptor ->
                    methods[Name("$name$descriptor")] = access.isStatic
                    if (access.isFinal && !access.isStatic && !access.isPrivate) {
                        finalInstanceMethods += Name("$name$descriptor")
                    }
                },
            )
            return ClassMemberTable(methods, instanceFields, finalInstanceMethods)
        }
    }
}

/**
 * `GETSTATIC <companionOuterInternalName>.<companionFieldName> : <descriptor>` -- the receiver load every
 * `DefaultReceiverSource.GETSTATIC_COMPANION_FIELD` branch needs, shared by
 * [DefaultForwarderRuntimeBacking], [OperatorAliasRuntimeBacking] and [DirectBoxBridgeRuntimeBacking]. Both
 * fields are required at this receiver shape -- a `null` here is a real bug in spec construction, not a
 * legitimately missing value, hence the loud [requireNotNull] rather than a graceful skip.
 */
internal fun MethodVisitor.visitCompanionFieldGetStatic(
    name: Name,
    companionOuterInternalName: Name?,
    companionFieldName: Name?,
    descriptor: Name,
) = visitFieldInsn(
    Opcode.GETSTATIC,
    requireNotNull(companionOuterInternalName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
    },
    requireNotNull(companionFieldName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
    },
    descriptor,
)
