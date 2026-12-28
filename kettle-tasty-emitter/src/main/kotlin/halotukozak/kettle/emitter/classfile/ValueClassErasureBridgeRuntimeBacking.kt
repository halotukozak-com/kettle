package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.SuspendRuntimeBacking.emitBoxedValueClassReturn
import halotukozak.kettle.emitter.classfile.SuspendRuntimeBacking.emitUnboxedValueClassReturn
import halotukozak.kettle.emitter.classfile.ValueClassErasureBridgeRuntimeBacking.resolve
import halotukozak.kettle.emitter.classfile.ValueClassErasureBridgeRuntimeBacking.widenErasedCtor
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.plus

/**
 * Patches one real INSTANCE method per [RuntimeBackingSpec.ValueClassErasureBridge.valueClassErasureForwarders] entry directly
 * onto an ORDINARY class's own root -- [ValueClassMemberBridgeRuntimeBacking]'s sibling for any OTHER
 * class's own member calling into a value-class-erased parameter, never a value class's own member. A
 * single non-static scan for the forwarder's own (already-erased) descriptor resolves the real,
 * kotlinc-compiled `<hostName>-<hash>` target; the new method `INVOKEVIRTUAL`s it directly. Verify-before-
 * emit: a target is confirmed against the real class file before any bytecode referencing it is written,
 * never guessed.
 */
internal object ValueClassErasureBridgeRuntimeBacking {
    // [apply]'s payload. `rootBytes` is the augmented root class.

    /**
     * Resolves [forwarder] against [table]: a non-static scan for its own descriptor, prefixed by
     * [RuntimeBackingSpec.ValueClassErasureForwarder.hostName]. Zero or more than one candidate is a
     * located skip -- never a crash, never emitted bytecode.
     */
    private fun resolve(
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        table: ClassMemberTable,
    ): BackingResult<NonEmptyString> {
        val candidates = table.mangledCandidates(forwarder.hostName, forwarder.hostDescriptor, static = false)
        return when (candidates.size) {
            1 -> BackingResult.Backed(candidates.single())

            else -> {
                val loc = "${forwarder.hostInternalName}.${forwarder.name}${forwarder.descriptor}"
                val real = forwarder.hostDescriptor

                BackingResult.Skipped(
                    "kettle: value-class erasure forwarder $loc: expected exactly one non-static method matching " +
                        "'${forwarder.hostName}-*$real', found ${candidates.size}: " +
                        "${candidates.map { "$it$real" }}; skipped",
                )
            }
        }
    }

    /** Emits [forwarder]'s whole body into [mv]: `ALOAD 0`; load every declared parameter from local
     *  slots; call [target] on the owner; return [forwarder]'s own return type (identical to [target]'s --
     *  only the name diverges, by construction), boxing the bare result first when [forwarder] has a
     *  [RuntimeBackingSpec.BoxedReturn]. [ownerIsInterface] selects `INVOKEINTERFACE` over `INVOKEVIRTUAL`. */
    private fun emitBody(
        mv: MethodVisitor,
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        target: NonEmptyString,
        ownerIsInterface: Boolean = false,
    ) = with(mv) {
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        val hostArgs = Type.getArgumentTypes(forwarder.hostDescriptor)
        for ([index, argType] in Type.getArgumentTypes(forwarder.descriptor).withIndex()) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
            if (argType.descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
                hostArgs[index].descriptor != JvmTypes.OBJECT_DESCRIPTOR
            ) {
                visitTypeInsn(Opcode.CHECKCAST, hostArgs[index])
            }
        }
        visitMethodInsn(
            if (ownerIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
            forwarder.hostInternalName,
            target,
            forwarder.hostDescriptor,
            ownerIsInterface,
        )
        val boxedReturn = forwarder.boxedReturn
        if (boxedReturn != null) {
            emitBoxedValueClassReturn(boxedReturn)
        } else {
            visitInsn(Type.getReturnType(forwarder.descriptor).getOpcode(Opcode.IRETURN))
        }
    }

    /**
     * The REVERSE of [emitBody], emitted under the real mangled name of an abstract member: it calls the new
     * method named [RuntimeBackingSpec.ValueClassErasureForwarder.name], so a Scala implementor that overrides only
     * that one still satisfies the member Kotlin callers invoke.
     */
    private fun emitReverseBody(
        mv: MethodVisitor,
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        ownerIsInterface: Boolean,
        target: NonEmptyString,
        viaDefaultImpls: Boolean,
    ) = with(mv) {
        visitVarInsn(Opcode.ALOAD, 0)
        var slot = 1
        for (argType in Type.getArgumentTypes(forwarder.hostDescriptor)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        if (viaDefaultImpls) {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                forwarder.hostInternalName.child("DefaultImpls"),
                target,
                defaultImplsDescriptor(forwarder),
                false,
            )
            visitInsn(Type.getReturnType(forwarder.hostDescriptor).getOpcode(Opcode.IRETURN))
            return@with
        }
        visitMethodInsn(
            if (ownerIsInterface) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
            forwarder.hostInternalName,
            forwarder.name,
            forwarder.descriptor,
            ownerIsInterface,
        )
        val boxedReturn = forwarder.boxedReturn
        if (boxedReturn != null) {
            emitUnboxedValueClassReturn(boxedReturn)
            return@with
        }
        val hostReturn = Type.getReturnType(forwarder.hostDescriptor)
        if (Type.getReturnType(forwarder.descriptor).descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
            hostReturn.descriptor != JvmTypes.OBJECT_DESCRIPTOR
        ) {
            visitTypeInsn(Opcode.CHECKCAST, hostReturn)
        }
        visitInsn(hostReturn.getOpcode(Opcode.IRETURN))
    }

    /** The descriptor of the `<Interface>$DefaultImpls` static holding the body of the host method of [forwarder]. */
    private fun defaultImplsDescriptor(forwarder: RuntimeBackingSpec.ValueClassErasureForwarder): Descriptor =
        Descriptor("(L${forwarder.hostInternalName};" + forwarder.hostDescriptor.toString().removePrefix("("))

    /** True when [defaultImplsBytes] declares the static of [target] that holds the Kotlin body of an interface default. */
    private fun hasDefaultImplsBody(
        forwarder: RuntimeBackingSpec.ValueClassErasureForwarder,
        target: NonEmptyString,
        defaultImplsBytes: ByteArray?,
    ): Boolean {
        var found = false
        defaultImplsBytes?.let {
            ClassReader(it).visit(
                onMethod = { access, name, descriptor ->
                    if (access.isStatic && name == target && descriptor == defaultImplsDescriptor(forwarder)) {
                        found = true
                    }
                },
            )
        }
        return found
    }

    /**
     * [keys]' own real ASM access flags, read directly off [bytes] in one pass -- a small, local scan
     * (never [ClassMemberTable], which tracks only staticness) since only the constructor-widening check
     * below needs the full access int, and only for exactly two method keys.
     */
    private fun methodAccessFlags(bytes: ByteArray, keys: Set<String>): Map<String, AccessFlag> = buildMap {
        ClassReader(bytes).visit(
            onMethod = { access, name, descriptor ->
                val key = "$name$descriptor"
                if (key in keys) this[key] = access
            },
        )
    }

    /**
     * `spec.erasedCtorDescriptor`'s own check: kotlinc's hidden, value-class-erased primary constructor is
     * only ever widened PRIVATE-to-PUBLIC when the real bytes show EXACTLY the pattern measured against a
     * real kotlinc -- the erased-shape `<init>` is private, and it is paired with a public
     * `DefaultConstructorMarker`-suffixed twin of the same leading parameters. [BackingResult.Backed] holds
     * the widened bytes (null when nothing needed widening, i.e. already public); [BackingResult.Skipped]
     * fires only for the "private but no measured twin" case -- "already public" is silently a no-op, not
     * a skip reason (nothing went wrong, nothing to do).
     */
    private fun widenErasedCtors(
        spec: RuntimeBackingSpec.ValueClassErasureBridge,
        rootClassBytes: ByteArray,
        skipped: MutableList<String>,
    ): ByteArray {
        var bytes = rootClassBytes
        for (descriptor in listOf(spec.erasedCtorDescriptor) + spec.erasedSecondaryCtorDescriptors) {
            when (val result = widenErasedCtor(spec.rootInternalName, descriptor, bytes)) {
                is BackingResult.Backed -> result.value?.let { bytes = it }
                is BackingResult.Skipped -> skipped += result.reason
            }
        }
        return bytes
    }

    private fun widenErasedCtor(
        rootInternalName: JvmInternalName,
        ctorDescriptor: Descriptor?,
        bytes: ByteArray,
    ): BackingResult<ByteArray?> {
        val ctorDesc = ctorDescriptor ?: return BackingResult.Backed(null)
        val ctorKey = "<init>$ctorDesc"
        val twinDescriptor = "(" +
            Type.getArgumentTypes(ctorDesc).joinToString("") { it.descriptor } +
            "${JvmTypes.DEFAULT_CONSTRUCTOR_MARKER.asDescriptor()})V"
        val twinKey = "<init>$twinDescriptor"
        val flags = methodAccessFlags(bytes, [ctorKey, twinKey])
        val ctorAccess = flags[ctorKey]
        if (ctorAccess != null && ctorAccess.isPublic) {
            return BackingResult.Backed(null)
        }
        val twinAccess = flags[twinKey]
        val measuredShape = ctorAccess != null && ctorAccess.isPrivate &&
            twinAccess != null && twinAccess.isPublic
        return if (measuredShape) {
            BackingResult.Backed(ClassFileEditor.widenToPublic(bytes, ctorKey))
        } else {
            BackingResult.Skipped(
                "kettle: $rootInternalName.$ctorKey: expected kotlinc's private value-class-erased " +
                    "constructor with a public DefaultConstructorMarker twin; not widened",
            )
        }
    }

    /**
     * Adds [bridge]'s public constructor to [bytes]: its body loads `this`, every argument (unboxing each one
     * whose type differs from the host's with the box class's own `unbox-impl`) and `INVOKESPECIAL`s kotlinc's
     * erased constructor, which only has to exist on the real class (private is fine from inside it).
     */
    private fun bridgeGenericCtor(
        root: JvmInternalName,
        bridge: RuntimeBackingSpec.GenericCtorBridge,
        bytes: ByteArray,
    ): BackingResult<ByteArray> {
        val hostKey = "<init>${bridge.hostDescriptor}"
        if (hostKey !in methodAccessFlags(bytes, [hostKey])) {
            return BackingResult.Skipped(
                "kettle: $root.$hostKey: expected kotlinc's erased constructor for a generic value class parameter; " +
                    "not found, no ${bridge.descriptor} constructor added",
            )
        }
        val boxed = Type.getArgumentTypes(bridge.descriptor)
        val host = Type.getArgumentTypes(bridge.hostDescriptor)
        return BackingResult.Backed(
            ClassFileEditor.augment(bytes) {
                method(CONSTRUCTOR_NAME, bridge.descriptor) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    var slot = 1
                    for ([index, argType] in boxed.withIndex()) {
                        visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
                        slot += argType.size
                        if (argType.descriptor == JvmTypes.OBJECT_DESCRIPTOR &&
                            host[index].descriptor.isReferenceDescriptor &&
                            host[index].descriptor != JvmTypes.OBJECT_DESCRIPTOR
                        ) {
                            visitTypeInsn(Opcode.CHECKCAST, host[index])
                        } else if (argType != host[index]) {
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                argType.internalName,
                                NES("unbox-impl"),
                                Descriptor("()${host[index].descriptor}"),
                                false,
                            )
                        }
                    }
                    visitMethodInsn(Opcode.INVOKESPECIAL, root, CONSTRUCTOR_NAME, bridge.hostDescriptor, false)
                    visitInsn(Opcode.RETURN)
                }
            },
        )
    }

    /**
     * [RuntimeBackingSpec.ValueClassErasureBridge] only: augments [rootClassBytes] directly with one
     * new instance method per resolvable [RuntimeBackingSpec.ValueClassErasureBridge.valueClassErasureForwarders] entry, and widens
     * [RuntimeBackingSpec.ValueClassErasureBridge.erasedCtorDescriptor]'s constructor to PUBLIC when the real bytes show the
     * measured kotlinc pattern (see [widenErasedCtor]). A forwarder whose name+descriptor the root already
     * declares is dropped SILENTLY (not a skip reason) -- kotlinc itself already gave it a real
     * dispatchable form, so patching one in would be redundant, not wrong. Every other entry is [resolve]d
     * against the SAME real class bytes; a failing one is skipped with a reason, never emitted as bytecode
     * that lies, and never aborts the others. Backed when either the widening or at least one forwarder
     * actually happened -- a spec carrying only a ctor descriptor must not fall into the "no forwarders"
     * skip below.
     */
    fun apply(
        spec: RuntimeBackingSpec.ValueClassErasureBridge,
        rootClassBytes: ByteArray,
        defaultImplsBytes: ByteArray? = null,
    ): BackingResult<RootBytesWithSkips> {
        val skipped = mutableListOf<String>()
        var bytes = widenErasedCtors(spec, rootClassBytes, skipped)
        val ctorWidened = bytes !== rootClassBytes
        var ctorBridged = false
        spec.genericCtorBridge?.let { bridge ->
            when (val result = bridgeGenericCtor(spec.rootInternalName, bridge, bytes)) {
                is BackingResult.Backed -> {
                    bytes = result.value
                    ctorBridged = true
                }

                is BackingResult.Skipped -> skipped += result.reason
            }
        }
        val table = ClassMemberTable.read(bytes)
        val ready = spec.valueClassErasureForwarders
            .asSequence()
            .filterNot { NES("${it.name}${it.descriptor}") in table.methods }
            .resolveBacked(skipped) { resolve(it, table) }
        if (ready.isEmpty() && !ctorWidened && !ctorBridged) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable value-class erasure forwarders; skipped",
            )
        }
        val ownerIsInterface = ClassReader(bytes).access.isInterface
        val abstractKeys = ready.map { [forwarder, target] -> "$target${forwarder.hostDescriptor}" }.toSet()
        val flags = methodAccessFlags(bytes, abstractKeys)
        val reverse = ready.filter { [forwarder, target] ->
            flags["$target${forwarder.hostDescriptor}"]?.isAbstract == true
        }
        val augmentedRoot = if (ready.isEmpty()) {
            bytes
        } else {
            ClassFileEditor.augment(
                ClassFileEditor
                    .stripMethods(
                        bytes,
                        reverse.map { [forwarder, target] -> "$target${forwarder.hostDescriptor}" }.toSet(),
                    ),
            ) {
                for ([forwarder, target] in ready) {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(this, forwarder, target, ownerIsInterface)
                    }
                }
                for ([forwarder, target] in reverse) {
                    method(target, forwarder.hostDescriptor) {
                        emitReverseBody(
                            this,
                            forwarder,
                            ownerIsInterface,
                            target,
                            hasDefaultImplsBody(forwarder, target, defaultImplsBytes),
                        )
                    }
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
    }
}

internal fun <T, R> Sequence<T>.resolveBacked(
    skipped: MutableList<String>,
    resolve: (T) -> BackingResult<R>,
): List<Pair<T, R>> = mapNotNull { item ->
    when (val result = resolve(item)) {
        is BackingResult.Backed -> item to result.value

        is BackingResult.Skipped -> {
            skipped += result.reason
            null
        }
    }
}.toList()
