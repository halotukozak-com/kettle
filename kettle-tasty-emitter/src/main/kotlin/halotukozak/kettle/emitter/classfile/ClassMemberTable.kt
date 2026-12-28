package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.removeSuffix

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
    val methods: Map<NonEmptyString, Boolean>,
    /** Non-static field name -> descriptor. */
    val instanceFields: Map<NonEmptyString, Descriptor>,
    /** `name + descriptor` of every method declared ACC_FINAL, neither ACC_STATIC nor ACC_PRIVATE -- the
     *  ones a subclass is forbidden to re-declare. */
    val finalInstanceMethods: Set<NonEmptyString> = [],
) {
    /** Real names of methods declared as `<hostName>-<suffix><descriptor>` with the given staticness --
     *  a kotlinc name-mangle keyed off an erased value-class parameter, receiver, or property type. */
    fun mangledCandidates(
        hostName: NonEmptyString,
        descriptor: Descriptor,
        static: Boolean,
    ): List<NonEmptyString> = methods.entries
        .asSequence()
        .filter { [key, isStatic] -> isStatic == static && key.startsWith("$hostName-") && key.endsWith(descriptor) }
        .map { it.key.removeSuffix(descriptor) }
        .toList()

    /** Real names and return descriptors of instance methods `<hostName>-<suffix>()<return>`, a mangled getter. */
    fun mangledNoArgGetters(hostName: NonEmptyString): List<Pair<NonEmptyString, Descriptor>> = methods.entries
        .asSequence()
        .filter { [key, isStatic] -> !isStatic && key.startsWith("$hostName-") && key.contains("()") }
        .map { it.key.toString() }
        .map { NES(it.substringBefore('(')) to Descriptor(it.substringAfter("()")) }
        .toList()

    /** Real names and parameter descriptors of instance methods `<hostName>-<suffix>(<param>)V`, a mangled setter. */
    fun mangledSingleParamSetters(hostName: NonEmptyString): List<Pair<NonEmptyString, Descriptor>> = methods.entries
        .asSequence()
        .filter { [key, isStatic] -> !isStatic && key.startsWith("$hostName-") && key.endsWith(")V") }
        .map { it.key.toString() }
        .filter { Type.getArgumentTypes(Descriptor("(${it.substringAfter('(')}")).size == 1 }
        .map { NES(it.substringBefore('(')) to Descriptor(it.substringAfter('(').removeSuffix(")V")) }
        .toList()

    companion {
        fun read(classBytes: ByteArray): ClassMemberTable {
            val methods = mutableMapOf<NonEmptyString, Boolean>()
            val instanceFields = mutableMapOf<NonEmptyString, Descriptor>()
            val finalInstanceMethods = mutableSetOf<NonEmptyString>()
            ClassReader(classBytes).visit(
                onField = { access, name, descriptor ->
                    if (!access.isStatic) instanceFields[name] = descriptor
                },
                onMethod = { access, name, descriptor ->
                    methods[NES("$name$descriptor")] = access.isStatic
                    if (access.isFinal && !access.isStatic && !access.isPrivate) {
                        finalInstanceMethods += NES("$name$descriptor")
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
    name: NonEmptyString,
    companionOuterInternalName: JvmInternalName?,
    companionFieldName: NonEmptyString?,
    descriptor: Descriptor,
) = visitFieldInsn(
    Opcode.GETSTATIC,
    // the value is set by the preceding pass; a missing one is a bug that must fail loudly
    @Suppress("ForbiddenMethodCall") requireNotNull(companionOuterInternalName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
    },
    // the value is set by the preceding pass; a missing one is a bug that must fail loudly
    @Suppress("ForbiddenMethodCall") requireNotNull(companionFieldName) {
        "$name: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
    },
    descriptor,
)
