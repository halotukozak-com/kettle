@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.emitSeqToArray
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking.isSeqOverArray
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Runtime backing for a class or interface member whose signature Scala sees with a different erasure than kotlinc
 * gave it: a type parameter with several interface bounds (the two compilers erase it to different bounds), or a
 * `Nothing` (kotlinc compiles it to `Void`, scalac calls it as `scala.runtime.Nothing$`). [apply] adds, next to
 * each such host member, an overload with the Scala-side descriptor that casts to the host's types and delegates.
 * A repeated-parameter twin of a class member is one more such overload: it takes the `Seq` and copies it into the
 * array the host member takes. On an interface the overload is a `default` method, so an implementing class needs no method of its own.
 *
 * DESCRIPTOR SAFETY RULE (the standing discipline of this file set): the host method is read from the real class
 * file before anything is emitted; a member that does not verify is skipped with a reason, never emitted as a call
 * that cannot link.
 */
internal object ErasureOverloadRuntimeBacking {
    /** True when [facade] and [host] are different reference types, a position where Scala and kotlinc erased a multi-bound type parameter to different bounds. */
    private fun isErasureDifference(facade: Type, host: Type): Boolean =
        facade != host && isReferenceAlike(facade, host)

    /** Both classes, or both arrays of the same depth over classes. */
    private fun isReferenceAlike(facade: Type, host: Type): Boolean = when (facade.sort) {
        Type.Sort.OBJECT -> host.sort == Type.Sort.OBJECT

        Type.Sort.ARRAY ->
            host.sort == Type.Sort.ARRAY && facade.dimensions == host.dimensions &&
                isReferenceAlike(facade.elementType, host.elementType)

        else -> false
    }

    /** True where [facade] is the `Seq` a repeated parameter erases to and [host] the array it is copied into. */
    private fun isRepeatedParameter(facade: Type, host: Type): Boolean = isSeqOverArray(facade, host)

    /**
     * A skip reason when [overload] cannot be emitted onto the class [table] describes, else null: the host member
     * must exist with the host descriptor, the new descriptor must not be declared yet, and the two descriptors
     * may differ only at reference types.
     */
    private fun verify(
        overload: RuntimeBackingSpec.ErasureOverload,
        root: JvmInternalName,
        table: ClassMemberTable,
    ): String? = reason {
        val hostKey = NES("${overload.hostName}${overload.hostDescriptor}")
        val key = NES("${overload.name}${overload.descriptor}")
        assume(table.methods.containsKey(hostKey)) {
            "kettle: expected $root.$hostKey for the erasure overload ${overload.name}, but that class declares no such member; skipped"
        }
        assume(table.methods[hostKey] == false) {
            "kettle: expected $root.$hostKey to be an instance method; skipped"
        }
        assume(!table.methods.containsKey(key)) {
            "kettle: $root already declares $key; the erasure overload is skipped"
        }
        val facade = Type.getMethodType(overload.descriptor)
        val host = Type.getMethodType(overload.hostDescriptor)
        val sameShape = facade.argumentCount == host.argumentCount &&
            (facade.argumentTypes.zip(host.argumentTypes) + (facade.returnType to host.returnType))
                .all { [f, h] -> f == h || isErasureDifference(f, h) || isRepeatedParameter(f, h) }
        assume(sameShape) {
            "kettle: $root.${overload.name}${overload.descriptor} differs from $root.$hostKey outside an erased reference type; skipped"
        }
    }

    /**
     * True for an overload that only gives a member renamed with `@JvmName` the name Scala calls it by, where the class
     * declares a member of that name and signature itself: the call links to that member, so nothing is added.
     */
    private fun RuntimeBackingSpec.ErasureOverload.isDeclaredRename(table: ClassMemberTable): Boolean =
        name != hostName && descriptor == hostDescriptor && table.methods.containsKey(NES("$name$descriptor"))

    private fun MethodVisitor.emitBody(
        overload: RuntimeBackingSpec.ErasureOverload,
        root: JvmInternalName,
        hostIsInterface: Boolean,
    ) {
        val facade = Type.getMethodType(overload.descriptor)
        val host = Type.getMethodType(overload.hostDescriptor)
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for ([index, type] in facade.argumentTypes.withIndex()) {
            if (isRepeatedParameter(type, host.argumentTypes[index])) {
                emitSeqToArray(slot, host.argumentTypes[index])
            } else {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), slot)
            }
            if (isErasureDifference(type, host.argumentTypes[index])) {
                visitTypeInsn(Opcode.CHECKCAST, host.argumentTypes[index].internalName)
            }
            slot += type.size
        }
        visitMethodInsn(
            when {
                overload.hostName == CONSTRUCTOR_NAME -> Opcode.INVOKESPECIAL
                hostIsInterface -> Opcode.INVOKEINTERFACE
                else -> Opcode.INVOKEVIRTUAL
            },
            root,
            overload.hostName,
            overload.hostDescriptor,
            hostIsInterface,
        )
        if (isErasureDifference(facade.returnType, host.returnType)) {
            visitTypeInsn(Opcode.CHECKCAST, facade.returnType.internalName)
        }
        visitInsn(facade.returnType.getOpcode(Opcode.IRETURN))
    }

    /**
     * Augments [rootClassBytes] with one overload per entry of [spec] that verifies, each skipped entry giving a
     * reason. Returns [BackingResult.Skipped] when no entry verified, leaving the class untouched.
     */
    fun apply(
        spec: RuntimeBackingSpec.ErasureOverloadRoot,
        rootClassBytes: ByteArray,
    ): BackingResult<RootBytesWithSkips> {
        val table = ClassMemberTable.read(rootClassBytes)
        val skipped = mutableListOf<String>()
        val pending = spec.erasureOverloads.filterNot { it.isDeclaredRename(table) }
        if (pending.isEmpty()) return BackingResult.Backed(RootBytesWithSkips(rootClassBytes, []))
        val ok = pending.filterVerified(skipped) {
            verify(it, spec.rootInternalName, table)
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no erasure overloads; skipped",
            )
        }
        val hostIsInterface = ClassReader(rootClassBytes).access.isInterface
        val augmented = ClassFileEditor.augment(rootClassBytes) {
            for (overload in ok) {
                method(overload.name, overload.descriptor) {
                    emitBody(overload, spec.rootInternalName, hostIsInterface)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmented, skipped))
    }
}
