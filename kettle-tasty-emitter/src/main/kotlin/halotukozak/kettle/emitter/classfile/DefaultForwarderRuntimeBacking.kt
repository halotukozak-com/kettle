package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.SuspendRuntimeBacking.emitBoxedValueClassReturn
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.DefaultForwarder]: a
 * trailing-default-suffix overload's runtime backing is the IDENTICAL bytecode shape whether it lands on a
 * Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s
 * own [RuntimeBackingSpec.FacadeForwarders.defaultForwarders]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingSpec.DefaultForward], this file's own [apply]) — only the TARGET class differs, never
 * the body shape. `DefaultArgumentGroundTruthTest`
 * measures the `$default` ABI this body relies on: kotlinc always compiles a synthetic STATIC
 * `<name>$default(<receiver?>, <all original value-parameter types>, int mask, java.lang.Object marker)`
 * alongside the real method, and the dummy value passed for a dropped (mask-bit-set) parameter is ignored.
 */
internal object DefaultForwarderRuntimeBacking {
    private val REIFIED_RECEIVER_SOURCES = setOf(
        DefaultReceiverSource.NONE,
        DefaultReceiverSource.ALOAD_THIS,
        DefaultReceiverSource.LOAD_LEADING_PARAM,
        DefaultReceiverSource.GETSTATIC_INSTANCE,
        DefaultReceiverSource.GETSTATIC_COMPANION_FIELD,
    )

    /**
     * Returns [forwarder] with [RuntimeBackingSpec.DefaultForwarder.hostName] replaced by the real
     * `<name>-<hash>` of kotlinc's value-class-mangled `$default`, found in [hostClassBytes] by the shared
     * [ClassMemberTable.mangledCandidates] scan (the hash is never computed). [inheritedHostBytes] are scanned too,
     * for a multi-file facade that only inherits its statics. An exact forwarder, a missing host
     * and an ambiguous or absent candidate are returned unchanged, so [verify] reports them.
     */
    fun resolve(
        forwarder: RuntimeBackingSpec.DefaultForwarder,
        hostClassBytes: ByteArray?,
        inheritedHostBytes: List<ByteArray> = [],
    ): RuntimeBackingSpec.DefaultForwarder {
        if (forwarder.hostNameResolution != RuntimeBackingSpec.HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED ||
            hostClassBytes == null
        ) {
            return forwarder
        }
        val candidates = (listOf(hostClassBytes) + inheritedHostBytes)
            .flatMap {
                ClassMemberTable
                    .read(it)
                    .mangledCandidates(forwarder.hostName, forwarder.defaultMethodDescriptor, static = true)
            }.distinct()
            .filter { it.endsWith($$"$default") }
        val resolved = candidates.singleOrNull() ?: return forwarder
        return forwarder.copy(
            hostName = NES(resolved.toString().removeSuffix($$"$default")),
            hostNameResolution = RuntimeBackingSpec.HostNameResolution.EXACT,
        )
    }

    /**
     * Verifies [forwarder]'s real `<name>$default` genuinely exists on [hostClassBytes] as a STATIC method
     * with the expected descriptor — the DESCRIPTOR SAFETY RULE every other runtime-backing file in this
     * package follows: never trust a computed descriptor over the real class file. Returns a human-readable
     * skip reason, or null when it is safe to emit. A missing `$default` on the given host is a defensive
     * backstop, never a crash — [apply] retries against `$DefaultImpls` before finally skipping.
     *
     * [inheritedHostBytes] are the host's superclasses: a multi-file facade such as `CollectionsKt` declares no
     * method itself and inherits every static from its parts, and `invokestatic` resolves them through it.
     */
    fun verify(
        forwarder: RuntimeBackingSpec.DefaultForwarder,
        hostClassBytes: ByteArray?,
        inheritedHostBytes: List<ByteArray> = [],
    ): String? = reason {
        assume(hostClassBytes != null) {
            $$"kettle: $${forwarder.hostName}$default forwarder targets $${forwarder.hostInternalName}, " +
                "which has no compiled class file; skipped"
        }
        val key = NES($$"$${forwarder.hostName}$default$${forwarder.defaultMethodDescriptor}")
        val declared = ClassMemberTable.read(hostClassBytes).methods[key]
        val inherited = inheritedHostBytes.firstNotNullOfOrNull { ClassMemberTable.read(it).methods[key] }
        when (declared ?: inherited?.takeIf { it }) {
            null -> {
                abort {
                    "kettle: expected ${forwarder.hostInternalName}.$key, but that host declares no such " +
                        $$"member (the real $default method genuinely does not exist -- most likely an " +
                        "abstract member); skipped"
                }
            }

            false -> {
                abort {
                    "kettle: expected ${forwarder.hostInternalName}.$key to be static (kotlinc's own " +
                        $$"$default convention); skipped"
                }
            }

            true -> {}
        }
    }

    private const val DEFAULT_TAIL = "ILjava/lang/Object;)"
    private const val CLASS_TAG_DESCRIPTOR = "Lscala/reflect/ClassTag;"

    /**
     * The descriptor of the rewritten `$default` method a reified [forwarder] calls: the host's, with one `ClassTag` per
     * reified parameter ahead of the mask, or a `KType` for a parameter of
     * [RuntimeBackingSpec.DefaultForwarder.reifiedKTypeParams].
     */
    fun reifiedBridgeDescriptor(forwarder: RuntimeBackingSpec.DefaultForwarder): Descriptor {
        val descriptor = forwarder.defaultMethodDescriptor.toString()
        val tailStart = descriptor.lastIndexOf(DEFAULT_TAIL)
        require(tailStart >= 0) {
            "${forwarder.name}: $descriptor does not end in the mask and marker of a \$default bridge"
        }
        return Descriptor(
            descriptor.substring(0, tailStart) +
                forwarder.reifiedClassParams.joinToString("") {
                    if (it in
                        forwarder.reifiedKTypeParams
                    ) {
                        JvmTypes.KTYPE_DESCRIPTOR.toString()
                    } else {
                        CLASS_TAG_DESCRIPTOR
                    }
                } +
                descriptor.substring(tailStart),
        )
    }

    /**
     * Emits [forwarder]'s whole method body into [this@emitBody]: obtain the `$default` receiver argument (if any, per
     * [RuntimeBackingSpec.DefaultForwarder.receiverSource]), then reconstruct the real `$default` argument
     * list by walking the ORIGINAL value-parameter positions — at each dropped (mask-bit-set) position push
     * a correctly-shaped dummy, at each kept position load the next supplied local slot (advancing the slot
     * counter by the real JVM argument size) — then push the mask, push a `null` marker, `INVOKESTATIC` the
     * real `$default`, and return its result directly (same return type, no conversion). Slot 0 is always
     * this NEW method's own `this` (every default-forwarder method is an INSTANCE method, whether it lands
     * on a facade/module/companion class or directly on a real root class); the supplied params start at
     * slot 1, UNLESS [DefaultReceiverSource.LOAD_LEADING_PARAM] itself occupies slot 1 as this NEW method's
     * own leading declared parameter — every other [DefaultReceiverSource] pushes its
     * receiver argument onto the operand stack instead, never consuming a local slot.
     *
     * Dummies MUST be interleaved at each dropped parameter's ORIGINAL declaration position, not appended
     * at the end. For a strict TRAILING drop the "walk original positions" order and an "all supplied, then
     * all dropped-at-the-end" order coincide, so the emitted bytecode is identical either way (see
     * `DefaultForwarderRuntimeBackingTest`'s `TRAILING_DROP_INSTRUCTIONS`). For a NON-trailing drop the two
     * orders differ, and appending dummies at the end would call `$default` with permuted arguments — a
     * silently wrong result whenever the permuted parameters share a JVM type, a `VerifyError` otherwise.
     */
    fun MethodVisitor.emitBody(
        forwarder: RuntimeBackingSpec.DefaultForwarder,
        hostIsInterface: Boolean = false,
        reifiedBridgeOwner: JvmInternalName? = null,
        invokeOwner: JvmInternalName = forwarder.hostInternalName,
    ) {
        val defaultArgTypes = Type.getArgumentTypes(forwarder.defaultMethodDescriptor)
        val reified = forwarder.reifiedClassParams.isNotEmpty()
        require(!reified || (reifiedBridgeOwner != null && forwarder.receiverSource in REIFIED_RECEIVER_SOURCES)) {
            "${forwarder.name}: a reified default forwarder needs the facade that holds the rewritten \$default and a receiver the facade can load"
        }
        if (reified) visitVarInsn(Opcode.ALOAD, 0)

        val ownArgTypes = Type.getArgumentTypes(forwarder.descriptor)
        val contextCount = forwarder.contextCount
        val leadingReceiver = forwarder.receiverSource == DefaultReceiverSource.LOAD_LEADING_PARAM
        val contextEnd = 1 + ownArgTypes.take(contextCount).sumOf { it.size }

        // An extension receiver follows the context parameters in the host, an instance receiver precedes them.
        fun loadContext() {
            var contextSlot = 1
            for (type in ownArgTypes.take(contextCount)) {
                visitVarInsn(type.getOpcode(Opcode.ILOAD), contextSlot)
                contextSlot += type.size
            }
        }

        when (forwarder.receiverSource) {
            DefaultReceiverSource.NONE -> {}

            DefaultReceiverSource.ALOAD_THIS -> {
                visitVarInsn(Opcode.ALOAD, 0)
                if (forwarder.underlyingFieldName != null) {
                    visitFieldInsn(
                        Opcode.GETFIELD,
                        forwarder.hostInternalName,
                        forwarder.underlyingFieldName,
                        defaultArgTypes[0].descriptor,
                    )
                }
            }

            DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                visitFieldInsn(
                    Opcode.GETSTATIC,
                    forwarder.hostInternalName,
                    JvmNames.INSTANCE,
                    forwarder.hostInternalName.asDescriptor(),
                )
            }

            DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                visitCompanionFieldGetStatic(
                    forwarder.name,
                    forwarder.companionOuterInternalName,
                    forwarder.companionFieldName,
                    forwarder.hostInternalName.asDescriptor(),
                )
            }

            // This new method's OWN first declared parameter (local slot 1, exactly where a receiver
            // parameter lands on an instance method whose slot 0 is `this`) IS the receiver -- never
            // `this`/`GETSTATIC`, the only shapes every other case above reads from.
            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                loadContext()
                val ownReceiver = ownArgTypes[contextCount]
                val hostReceiver = defaultArgTypes[contextCount]
                visitVarInsn(ownReceiver.getOpcode(Opcode.ILOAD), contextEnd)
                if (contextCount in forwarder.valueClassArgIndices) {
                    emitUnboxValueClass(ownReceiver, hostReceiver)
                } else if (ownReceiver.isBoxedResultOver(hostReceiver)) {
                    with(DirectBoxBridgeRuntimeBacking) { emitUnboxImpl() }
                }
            }
        }

        if (!leadingReceiver) loadContext()

        val receiverCount = if (forwarder.receiverSource == DefaultReceiverSource.NONE) 0 else 1
        // `$default`'s trailing two arguments are always (int mask, java.lang.Object marker); a suspend
        // function's Continuation sits between the real parameters and that pair.
        val continuationCount = if (forwarder.isSuspend) 1 else 0
        val originalParamCount = defaultArgTypes.size - receiverCount - contextCount - continuationCount - 2
        require(
            originalParamCount >= 0 &&
                Integer.bitCount(forwarder.mask) == forwarder.droppedParamDescriptors.size,
        ) {
            "${forwarder.name}: mask ${forwarder.mask} sets ${Integer.bitCount(forwarder.mask)} bits but " +
                "droppedParamDescriptors has ${forwarder.droppedParamDescriptors.size} entries"
        }
        val ownOffset = contextCount + if (leadingReceiver) 1 else 0
        var slot = 1 + ownArgTypes.take(ownOffset).sumOf { it.size }
        var droppedIndex = 0
        var suppliedIndex = 0
        repeat(originalParamCount) { i ->
            if (forwarder.mask and (1 shl i) != 0) {
                // A vararg left out has no default, so the host reads the empty array passed here.
                val dropped = forwarder.droppedParamDescriptors[droppedIndex]
                if (dropped.toString().startsWith("[")) {
                    with(ModuleFacadeRuntimeBacking) { emitEmptyArray(dropped) }
                } else {
                    pushDummy(dropped)
                }
                droppedIndex++
            } else {
                val hostType = defaultArgTypes[receiverCount + contextCount + i]
                val ownIndex = ownOffset + suppliedIndex
                val ownType = ownArgTypes[ownIndex]
                emitSuppliedArg(slot, ownType, hostType, unboxValueClass = ownIndex in forwarder.valueClassArgIndices)
                suppliedIndex++
                slot += ownType.size
            }
        }
        // An omission marker, the empty repeated parameter that ranks a colliding form below its sibling, sits
        // between the supplied parameters and the continuation and is never forwarded.
        val ownTail = continuationCount + forwarder.reifiedClassParams.size
        if (ownArgTypes.size > ownOffset + suppliedIndex + ownTail) slot += ownArgTypes[ownOffset + suppliedIndex].size
        if (forwarder.isSuspend) {
            visitVarInsn(Opcode.ALOAD, slot)
            slot += 1
        }
        repeat(forwarder.reifiedClassParams.size) {
            visitVarInsn(Opcode.ALOAD, slot)
            slot += 1
        }
        visitLdcInsn(forwarder.mask shl contextCount)
        visitInsn(Opcode.ACONST_NULL)
        if (reifiedBridgeOwner != null) {
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                reifiedBridgeOwner,
                NES($$"$${forwarder.hostName}$default"),
                reifiedBridgeDescriptor(forwarder),
                false,
            )
        } else {
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                invokeOwner,
                NES($$"$${forwarder.hostName}$default"),
                forwarder.defaultMethodDescriptor,
                hostIsInterface,
            )
        }
        val boxedReturn = forwarder.boxedReturn
        val hostReturn = Type.getReturnType(forwarder.defaultMethodDescriptor)
        if (boxedReturn != null) {
            emitBoxedValueClassReturn(boxedReturn)
        } else if (forwarder.valueClassReturn) {
            val box = Type.getReturnType(forwarder.descriptor).internalName
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                box,
                JvmNames.BOX_IMPL,
                Descriptor("(${hostReturn.descriptor})L$box;"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        } else {
            if (Type.getReturnType(forwarder.descriptor).isBoxedResultOver(hostReturn)) {
                with(DirectBoxBridgeRuntimeBacking) { emitBoxImpl() }
                visitInsn(Opcode.ARETURN)
            } else {
                val facadeReturn = Type.getReturnType(forwarder.descriptor)
                // kotlinc returns `Void` for a `Nothing` function where the Scala-visible method declares `Nothing$`.
                if (hostReturn.descriptor == JvmTypes.VOID_DESCRIPTOR && facadeReturn != hostReturn) {
                    visitTypeInsn(Opcode.CHECKCAST, facadeReturn.internalName)
                }
                visitInsn(hostReturn.getOpcode(Opcode.IRETURN))
            }
        }
    }

    /** Loads the supplied argument at [slot] in the shape the `$default` host declares. */
    private fun MethodVisitor.emitSuppliedArg(
        slot: Int,
        own: Type,
        host: Type,
        unboxValueClass: Boolean
    ) {
        with(ModuleFacadeRuntimeBacking) {
            if (isSeqOverArray(own, host)) {
                emitSeqToArray(slot, host)
                return
            }
        }
        visitVarInsn(own.getOpcode(Opcode.ILOAD), slot)
        if (unboxValueClass) {
            emitUnboxValueClass(own, host)
        } else if (own.isBoxedResultOver(host)) {
            with(DirectBoxBridgeRuntimeBacking) { emitUnboxImpl() }
        } else if (own.descriptor == JvmTypes.OBJECT_DESCRIPTOR && host.descriptor != JvmTypes.OBJECT_DESCRIPTOR &&
            host.descriptor.isReferenceDescriptor
        ) {
            visitTypeInsn(Opcode.CHECKCAST, host)
        }
    }

    /** `INVOKEVIRTUAL <own>.unbox-impl` on the loaded value-class box, leaving the [host] underlying value. */
    private fun MethodVisitor.emitUnboxValueClass(own: Type, host: Type) {
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            own.internalName,
            JvmNames.UNBOX_IMPL,
            Descriptor("()${host.descriptor}"),
            false,
        )
    }

    /** True when this new method's own type is `kotlin.Result` while the real host takes or returns bare `Object` there. */
    private fun Type.isBoxedResultOver(host: Type): Boolean =
        descriptor == JvmTypes.KOTLIN_RESULT.asDescriptor() && host.descriptor == JvmTypes.OBJECT_DESCRIPTOR

    /**
     * [RuntimeBackingSpec.DefaultForward] only: augments [rootClassBytes] (kotlinc's real, already-compiled
     * root class) directly with one new INSTANCE method per [RuntimeBackingSpec.DefaultForward.defaultForwarders] entry —
     * for an ordinary Kotlin class/interface member's trailing-default-suffix overload, which is called
     * straight through TASTY onto its own real root class with no facade indirection at all. Each entry is
     * first [verify]d against [rootClassBytes] itself (the `$default` it targets normally lives on the very
     * class/interface being patched); when that fails, it is retried against
     * `<rootInternalName>$DefaultImpls` via [hostClassBytes] — kotlinc's own `-Xjvm-default=disable` legacy
     * shape moves an interface's static `$default` bridge there instead (measured: `AbstractMemberDefault
     * GroundTruthTest`). A forwarder failing BOTH still emitted as bytecode that lies, and never aborts the
     * others.
     *
     * The augmented method's `INVOKESTATIC` is interface-flagged exactly when its FINAL host (after any
     * `$DefaultImpls` retry) is an interface — always `false` for the `$DefaultImpls` fallback itself,
     * which is an ordinary final class, never an interface.
     */
    fun apply(
        spec: RuntimeBackingSpec.DefaultForward,
        rootClassBytes: ByteArray,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
    ): BackingResult<RootBytesWithSkips> {
        val rootIsInterface = ClassReader(rootClassBytes).access.isInterface
        val skipped = mutableListOf<String>()
        val ok = spec.defaultForwarders.mapNotNull { forwarder ->
            val onRoot = resolve(forwarder, rootClassBytes)
            val rootReason = verify(onRoot, rootClassBytes)
            if (rootReason == null) {
                onRoot to (rootIsInterface && forwarder.hostInternalName == spec.rootInternalName)
            } else {
                val defaultImplsHost = spec.rootInternalName.child("DefaultImpls")
                val defaultImplsBytes = hostClassBytes(defaultImplsHost)
                val fallback = resolve(forwarder.copy(hostInternalName = defaultImplsHost), defaultImplsBytes)
                val fallbackReason = verify(fallback, defaultImplsBytes)
                if (fallbackReason == null) {
                    fallback to false
                } else {
                    skipped += rootReason
                    null
                }
            }
        }
        return if (ok.isEmpty()) {
            BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable default forwarders; skipped",
            )
        } else {
            val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
                for ([forwarder, hostIsInterface] in ok) {
                    method(forwarder.name, forwarder.descriptor) {
                        emitBody(forwarder, hostIsInterface = hostIsInterface)
                    }
                }
            }
            BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
        }
    }
}
