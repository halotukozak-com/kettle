package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Shared body-emission + real-host verification for [RuntimeBackingSpec.OperatorAlias] (FIDELITY-02): an
 * operator-alias forwarder's runtime backing is the IDENTICAL bytecode shape whether it lands on a
 * Kettle-authored module/companion facade class ([ModuleFacadeRuntimeBacking]'s own
 * [RuntimeBackingSpec.operatorAliases]) or directly on a real, kotlinc-compiled root class
 * ([RuntimeBackingKind.OPERATOR_ALIAS], this file's own [apply]) — only the TARGET class differs, never the
 * body shape. [DefaultForwarderRuntimeBacking] is this file's own template ([RuntimeBackingKind.DEFAULT_FORWARD],
 * FIDELITY-01's default-value half) — this is structurally the SAME shared-body/direct-root-patch pattern,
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
    /** What [apply] produced, for [RuntimeBackingKind.OPERATOR_ALIAS] (patches a real root class directly). */
    sealed interface BackingResult {
        /** [rootBytes] is the augmented root class. */
        class Backed(val rootBytes: ByteArray, val skipped: List<String>) : BackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        class Skipped(val reason: String) : BackingResult
    }

    /** name+descriptor -> true when declared `ACC_STATIC`, read without visiting any code — the same
     *  deliberate duplicate idiom [DefaultForwarderRuntimeBacking]/[ModuleFacadeRuntimeBacking] already use. */
    private fun readStaticMembers(classBytes: ByteArray): Map<String, Boolean> {
        val members = mutableMapOf<String, Boolean>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    members["$name$descriptor"] = access and Opcodes.ACC_STATIC != 0
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? = null
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return members
    }

    /**
     * Verifies [alias]'s real [RuntimeBackingSpec.OperatorAlias.realMethodName] genuinely exists on
     * [hostClassBytes] as an INSTANCE method with [alias]'s exact descriptor — the DESCRIPTOR SAFETY RULE
     * (see the object KDoc). A Kotlin operator convention function always needs a receiver (Kotlin rejects
     * `operator` on a non-member, non-extension declaration), so the real method is NEVER static in the
     * primary case this backs; a static hit is therefore reported skipped too, never silently accepted.
     * Returns a human-readable skip reason, or null when it is safe to emit.
     */
    fun verify(alias: RuntimeBackingSpec.OperatorAlias, hostClassBytes: ByteArray?): String? {
        if (hostClassBytes == null) {
            return "kettle: ${alias.name} operator alias for Kotlin '${alias.realMethodName}' targets " +
                "${alias.hostInternalName}, which has no compiled class file; skipped"
        }
        val key = "${alias.realMethodName}${alias.descriptor}"
        return when (readStaticMembers(hostClassBytes)[key]) {
            null -> {
                "kettle: expected ${alias.hostInternalName}.$key, but that host declares no such member " +
                    "(the real operator method genuinely does not exist); skipped"
            }

            true -> {
                "kettle: expected ${alias.hostInternalName}.$key to be an instance method (a Kotlin operator " +
                    "convention function always needs a receiver); skipped"
            }

            false -> {
                null
            }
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
    fun emitBody(mv: MethodVisitor, alias: RuntimeBackingSpec.OperatorAlias) {
        with(mv) {
            when (alias.receiverSource) {
                DefaultReceiverSource.NONE -> {}

                DefaultReceiverSource.ALOAD_THIS -> {
                    visitVarInsn(Opcodes.ALOAD, 0)
                }

                DefaultReceiverSource.GETSTATIC_INSTANCE -> {
                    visitFieldInsn(Opcodes.GETSTATIC, alias.hostInternalName, "INSTANCE", "L${alias.hostInternalName};")
                }

                DefaultReceiverSource.GETSTATIC_COMPANION_FIELD -> {
                    visitFieldInsn(
                        Opcodes.GETSTATIC,
                        requireNotNull(alias.companionOuterInternalName) {
                            "${alias.name}: GETSTATIC_COMPANION_FIELD needs a companionOuterInternalName"
                        },
                        requireNotNull(alias.companionFieldName) {
                            "${alias.name}: GETSTATIC_COMPANION_FIELD needs a companionFieldName"
                        },
                        "L${alias.hostInternalName};",
                    )
                }

                // DEFAULTBRIDGE-01/22-02: an OperatorAlias never actually carries LOAD_LEADING_PARAM in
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
                visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
                slot += argType.size
            }
            visitMethodInsn(
                Opcodes.INVOKEVIRTUAL,
                alias.hostInternalName,
                alias.realMethodName,
                alias.descriptor,
                false,
            )
            visitInsn(Type.getReturnType(alias.descriptor).getOpcode(Opcodes.IRETURN))
        }
    }

    /**
     * [RuntimeBackingKind.OPERATOR_ALIAS] only: augments [rootClassBytes] (kotlinc's real, already-compiled
     * root class) directly with one new INSTANCE method per [RuntimeBackingSpec.operatorAliases] entry — for
     * an ordinary Kotlin class member operator function, which is called straight through TASTY onto its own
     * real root class with no facade indirection at all. Each entry is independently [verify]d against
     * [rootClassBytes] itself (the real method it targets lives on the very class being patched) before
     * being emitted; a failing one is SKIPPED with a reason, never emitted as bytecode that lies, and never
     * aborts the others.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult {
        require(spec.kind == RuntimeBackingKind.OPERATOR_ALIAS) {
            "OperatorAliasRuntimeBacking.apply called with kind=${spec.kind} -- not an OPERATOR_ALIAS spec"
        }
        val skipped = mutableListOf<String>()
        val ok =
            spec.operatorAliases.filter { alias ->
                val reason = verify(alias, rootClassBytes)
                if (reason != null) skipped += reason
                reason == null
            }
        if (ok.isEmpty()) {
            return BackingResult.Skipped(
                skipped.firstOrNull()
                    ?: "kettle: ${spec.rootInternalName} has no representable operator aliases; skipped",
            )
        }

        val augmentedRoot =
            ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
                for (alias in ok) {
                    method(alias.name, alias.descriptor) {
                        emitBody(this, alias)
                    }
                }
            }
        return BackingResult.Backed(augmentedRoot, skipped)
    }
}
