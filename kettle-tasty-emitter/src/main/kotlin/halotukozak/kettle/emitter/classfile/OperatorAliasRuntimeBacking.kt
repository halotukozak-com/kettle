package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.asDescriptor
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.reason

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.OperatorAlias]: an
 * operator-alias forwarder's runtime backing is the IDENTICAL bytecode shape whether it lands on a
 * Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s own
 * [RuntimeBackingSpec.FacadeForwarders.operatorAliases]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingSpec.OperatorAliasRoot], this file's own [apply]) — only the TARGET class differs, never the
 * body shape. [DefaultForwarderRuntimeBacking] is this file's own template ([RuntimeBackingSpec.DefaultForward],
 * default-value half) — this is structurally the SAME shared-body/direct-root-patch pattern,
 * simpler because every parameter is always supplied: no dummy values, no mask, no marker, and
 * `INVOKEVIRTUAL` (a real instance method call) rather than `INVOKESTATIC` (a `$default` bounce).
 *
 * DESCRIPTOR SAFETY RULE (this whole file set's own standing discipline, restated here verbatim from
 * [DefaultForwarderRuntimeBacking]'s own KDoc): NEVER trust a computed descriptor over the real class file —
 * always read the real host class bytes and verify the target method genuinely exists with the exact
 * expected descriptor before emitting a call to it; skip with a human-readable reason otherwise, never
 * crash, never emit a call to a method that doesn't exist.
 */
internal object OperatorAliasRuntimeBacking {
    /* [apply]'s payload, for [RuntimeBackingSpec.OperatorAliasRoot] (patches a real root class directly).
     *  `rootBytes` is the augmented root class. */

    /**
     * Verifies [alias]'s real [RuntimeBackingSpec.OperatorAlias.realMethodName] genuinely exists on
     * [hostClassBytes] as an INSTANCE method with [alias]'s exact descriptor — the DESCRIPTOR SAFETY RULE
     * (see the object KDoc). A Kotlin operator convention function always needs a receiver (Kotlin rejects
     * `operator` on a non-member, non-extension declaration), so the real method is NEVER static in the
     * primary case this backs; a static hit is therefore reported skipped too, never silently accepted.
     * Returns a human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(alias: RuntimeBackingSpec.OperatorAlias, hostClassBytes: ByteArray?): String? = reason {
        assume(hostClassBytes != null) {
            "kettle: ${alias.name} operator alias for Kotlin '${alias.realMethodName}' targets " +
                "${alias.hostInternalName}, which has no compiled class file; skipped"
        }
        val key = NES("${alias.realMethodName}${alias.descriptor}")
        when (ClassMemberTable.read(hostClassBytes).methods[key]) {
            null -> {
                abort {
                    "kettle: expected ${alias.hostInternalName}.$key, but that host declares no such member " +
                        "(the real operator method genuinely does not exist); skipped"
                }
            }

            true -> {
                abort {
                    "kettle: expected ${alias.hostInternalName}.$key to be an instance method (a Kotlin " +
                        "operator convention function always needs a receiver); skipped"
                }
            }

            false -> {}
        }
    }

    /** A skip reason when the real root class already declares a method under [alias]'s own name and descriptor, else null. */
    private fun alreadyDeclared(alias: RuntimeBackingSpec.OperatorAlias, rootClassBytes: ByteArray): String? = reason {
        val key = NES("${alias.name}${alias.descriptor}")
        assume(ClassMemberTable.read(rootClassBytes).methods[key] == null) {
            "kettle: ${alias.hostInternalName} already declares $key; the forwarder for Kotlin " +
                "'${alias.realMethodName}' is skipped"
        }
    }

    /**
     * Emits [alias]'s whole method body into [mv]: obtain the real receiver (per
     * [RuntimeBackingSpec.OperatorAlias.receiverSource]), load EVERY parameter from local slots (slot 0 is
     * always this NEW method's own `this` — every operator-alias method is an INSTANCE method, whether it
     * lands on a facade/module/companion class or directly on a real root class), `INVOKEVIRTUAL`
     * [RuntimeBackingSpec.OperatorAlias.realMethodName] with [alias]'s own descriptor (IDENTICAL to the real
     * method's — no dummy values, no mask, no marker, unlike [DefaultForwarderRuntimeBacking.emitBody]), and
     * return its result directly (same return type, no conversion).
     */
    fun emitBody(
        mv: MethodVisitor,
        alias: RuntimeBackingSpec.OperatorAlias,
        hostIsInterface: Boolean = false
    ) = with(mv) {
        when (alias.receiverSource) {
            DefaultReceiverSource.NONE -> {}

            DefaultReceiverSource.ALOAD_THIS -> {
                visitVarInsn(Opcode.ALOAD, 0)
            }

            DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                visitFieldInsn(
                    Opcode.GETSTATIC,
                    alias.hostInternalName,
                    JvmNames.INSTANCE,
                    alias.hostInternalName.asDescriptor(),
                )
            }

            DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                visitCompanionFieldGetStatic(
                    alias.name,
                    alias.companionOuterInternalName,
                    alias.companionFieldName,
                    alias.hostInternalName.asDescriptor(),
                )
            }

            // An OperatorAlias never actually carries LOAD_LEADING_PARAM in
            // practice -- an EXTENSION operator's alias is routed through the ordinary Forwarder shape
            // instead (`extensionOperatorAliasForwarders`, RuntimeBackingSpec.kt), never OperatorAlias.
            // This branch exists only so the shared DefaultReceiverSource `when` stays exhaustive.
            DefaultReceiverSource.LOAD_LEADING_PARAM -> {
                error(
                    "${alias.name}: OperatorAlias never carries LOAD_LEADING_PARAM -- see extensionOperatorAliasForwarders",
                )
            }
        }

        var slot = 1
        for (argType in Type.getArgumentTypes(alias.descriptor)) {
            visitVarInsn(argType.getOpcode(Opcode.ILOAD), slot)
            slot += argType.size
        }
        val targetIsInterfaceMethod = hostIsInterface && alias.receiverSource == DefaultReceiverSource.ALOAD_THIS
        visitMethodInsn(
            if (targetIsInterfaceMethod) Opcode.INVOKEINTERFACE else Opcode.INVOKEVIRTUAL,
            alias.hostInternalName,
            alias.realMethodName,
            alias.descriptor,
            targetIsInterfaceMethod,
        )
        visitInsn(Type.getReturnType(alias.descriptor).getOpcode(Opcode.IRETURN))
    }

    /**
     * [RuntimeBackingSpec.OperatorAliasRoot] only: augments [rootClassBytes] (kotlinc's real, already-compiled
     * root class) directly with one new INSTANCE method per [RuntimeBackingSpec.OperatorAliasRoot.operatorAliases] entry — for
     * an ordinary Kotlin class member operator function, which is called straight through TASTY onto its own
     * real root class with no facade indirection at all. Each entry is independently [verify]d against
     * [rootClassBytes] itself (the real method it targets lives on the very class being patched) before
     * being emitted; a failing one is SKIPPED with a reason, never emitted as bytecode that lies, and never
     * aborts the others.
     */
    fun apply(
        spec: RuntimeBackingSpec.OperatorAliasRoot,
        rootClassBytes: ByteArray,
    ): BackingResult<RootBytesWithSkips> {
        val skipped = mutableListOf<String>()
        val ok = spec.operatorAliases.filterVerified(skipped) {
            verify(it, rootClassBytes)
                ?: alreadyDeclared(it, rootClassBytes)
        }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable operator aliases; skipped",
            )
        }

        val hostIsInterface = ClassReader(rootClassBytes).access.isInterface
        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
            for (alias in ok) {
                method(alias.name, alias.descriptor) {
                    emitBody(this, alias, hostIsInterface)
                }
            }
        }
        return BackingResult.Backed(RootBytesWithSkips(augmentedRoot, skipped))
    }
}
