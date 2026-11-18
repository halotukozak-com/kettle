package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FrameType
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.reason
import org.objectweb.asm.Handle
import org.objectweb.asm.Label

/**
 * A real, measured gap: a Kotlin `public inline fun` (e.g. `kotlin.Result.Companion.success`/`.failure`)
 * compiles its OWN body to a `private` JVM method -- real source never calls it via `invokevirtual` since
 * every call site inlines the body instead. [ModuleFacadeRuntimeBacking]'s ordinary forwarder blindly
 * assumed every forwarding target is externally callable, producing a measured
 * `IllegalAccessError: ... tried to access private method ...` once whole-`kotlin-stdlib` derivation put a
 * real companion-facade forwarder on the classpath.
 *
 * The fix: when a forwarder's target is NOT public, TRANSPLANT the private target's own compiled
 * instructions directly into the forwarder (exactly what `inline` intends), instead of emitting a call
 * (`IllegalAccessError`) or dropping the member (breaking shipped API surface). Accepted only when
 * PROVABLY safe to replay verbatim: the private target never reads/writes local slot 0 (measured via
 * `javap -c` against the real `.class`); every referenced member (`invokestatic`/`getstatic`/`putstatic`)
 * is re-verified PUBLIC against its own real compiled bytes; the instruction set stays inside a
 * conservative whitelist (no `new`/`invokespecial`/`invokedynamic`/`getfield`/`putfield`/switches/exception
 * handlers). Any rejection SKIPS the forwarder with a human-readable reason -- never emits lying bytecode.
 */
internal object InlineBodyTransplantRuntimeBacking {
    /** Looks up [name]+[descriptor] on [classBytes] and returns its real, compiled instructions via
     *  [CapturingMethodVisitor], or null when no such private instance method exists. */
    private fun findPrivateInstanceMethod(
        classBytes: ByteArray,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): CapturingMethodVisitor? {
        var captured: CapturingMethodVisitor? = null
        val wantedName = name
        val wantedDescriptor = descriptor
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = nullable {
                    assume(name == wantedName && descriptor == wantedDescriptor)
                    assume(!access.isPublic)
                    assume(!access.isStatic)
                    val capture = CapturingMethodVisitor(hostClassBytes)
                    captured = capture
                    return capture
                }
            },
        )
        return captured
    }

    /** True when [owner]'s real compiled class declares a PUBLIC member (method or field) named [name]
     *  with [descriptor]. Reads fresh every call -- transplant targets are rare, a dedicated cache would be
     *  premature. */
    internal fun isPublicMember(
        hostClassBytes: (JvmInternalName) -> ByteArray?,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        isField: Boolean,
    ): Boolean {
        val bytes = hostClassBytes(owner) ?: return false
        var found = false
        ClassReader(bytes).visit(
            onField = { access, n, d ->
                if (isField && name == n && descriptor == d && access.isPublic) {
                    found = true
                    abort()
                }
            },
            onMethod = { access, n, d ->
                if (!isField && name == n && descriptor == d && access.isPublic) {
                    found = true
                    abort()
                }
            },
        )

        return found
    }

    /**
     * Captures one method's instructions via the ASM visitor callbacks (no `asm-tree` dependency -- see
     * [ModuleFacadeRuntimeBacking]'s own file KDoc for why this package stays on bare `asm`), buffering each
     * accepted instruction as a replay closure in [ops], or setting [rejected] the first time an instruction
     * falls outside the safety whitelist the object KDoc describes.
     */
    private class CapturingMethodVisitor(private val hostClassBytes: (JvmInternalName) -> ByteArray?) :
        MethodVisitor(APIVersion.ASM9) {
        val ops = mutableListOf<(MethodVisitor) -> Unit>()
        var rejected: String? = null
            private set

        /** How many return-family instructions (`IRETURN`/`LRETURN`/`FRETURN`/`DRETURN`/`ARETURN`/`RETURN`)
         *  were captured, and whether the LAST captured instruction was one -- [capture] requires exactly
         *  one, at the very end, so it can be stripped and replaced by the CALLER's own return (a
         *  transplanted body's own return always carries the PRIVATE target's real, erased return type,
         *  e.g. bare `Object` for `kotlin.Result.Companion.success`, never the public forwarder's own
         *  `kotlin.Result` -- replaying it verbatim produced a real, measured `VerifyError: Bad return
         *  type`. A body with more than one return, or a non-trailing one, is rejected outright: this
         *  narrow mechanism only proves a SINGLE exit point is safe to relocate, never a branching one). */
        var returnInsnCount = 0
            private set
        var lastInsnWasReturn = false
            private set

        /** Index into [ops] of the most recent return instruction, or -1 -- [ops] itself may still have
         *  trailing, harmless entries AFTER this index (a method's own end-of-scope label, always visited
         *  unless debug info is suppressed); [capture] slices up to this index, dropping the return AND any
         *  such trailing markers together, rather than assuming the return is literally [ops]' last entry. */
        var lastReturnIndex = -1
            private set

        private fun reject(reason: String) {
            if (rejected == null) rejected = reason
        }

        private fun isReturnOpcode(opcode: Opcode) = opcode in Opcode.IRETURN..Opcode.RETURN

        /** Appends a non-return instruction and resets [lastInsnWasReturn] -- every capturing branch below
         *  except [visitInsn]'s own return-opcode case goes through this. */
        private fun track(op: (MethodVisitor) -> Unit) {
            ops += op
            lastInsnWasReturn = false
        }

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) = if (varIndex == 0) {
            reject("reads/writes local slot 0 (this) -- not safe to transplant onto a different receiver")
        } else {
            track { it.visitVarInsn(opcode, varIndex) }
        }

        override fun visitIincInsn(varIndex: Int, increment: Int) = if (varIndex == 0) {
            reject("increments local slot 0 (this)")
        } else {
            track { it.visitIincInsn(varIndex, increment) }
        }

        override fun visitInsn(opcode: Opcode) = if (isReturnOpcode(opcode)) {
            ops += { it.visitInsn(opcode) }
            lastReturnIndex = ops.size - 1
            returnInsnCount++
            lastInsnWasReturn = true
        } else {
            track { it.visitInsn(opcode) }
        }

        override fun visitIntInsn(opcode: Opcode, operand: Int) = track { it.visitIntInsn(opcode, operand) }

        override fun visitLdcInsn(value: Any?) = track { it.visitLdcInsn(value) }

        override fun visitTypeInsn(opcode: Opcode, typeName: NonEmptyString) = if (opcode == Opcode.NEW) {
            reject("allocates a new $typeName -- object-construction transplant is out of this mechanism's scope")
        } else {
            track { it.visitTypeInsn(opcode, typeName) }
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
        ) = when {
            opcode != Opcode.GETSTATIC && opcode != Opcode.PUTSTATIC -> reject(
                "accesses instance field $owner.$name -- no safe receiver to read/write it on",
            )

            !isPublicMember(
                hostClassBytes,
                JvmInternalName(owner.toString()),
                name,
                descriptor,
                isField = true,
            ) -> reject("reads/writes non-public field $owner.$name:$descriptor")

            else -> track { it.visitFieldInsn(opcode, owner, name, descriptor) }
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
            isInterface: Boolean,
        ) = when {
            opcode == Opcode.INVOKESPECIAL -> reject(
                "invokespecial $owner.$name$descriptor -- constructor/private/super calls are out of scope",
            )

            !isPublicMember(
                hostClassBytes,
                JvmInternalName(owner.toString()),
                name,
                descriptor,
                isField = false,
            ) -> reject("calls non-public target $owner.$name$descriptor")

            else -> track { it.visitMethodInsn(opcode, owner, name, descriptor, isInterface) }
        }

        override fun visitJumpInsn(opcode: Opcode, label: Label) = track { it.visitJumpInsn(opcode, label) }

        // Deliberately NOT routed through track(): a label is a position marker, not executable code --
        // real, measured bug this fixed: a method's own trailing END-of-scope label (always visited when
        // ClassReader isn't given SKIP_DEBUG, needed for its local-variable-table entries) was resetting
        // lastInsnWasReturn to false immediately after a genuinely-last ARETURN, so capture() rejected
        // every single-return transplant target as "not exactly one at the very end". A label that
        // introduces MORE real code after a return is still caught correctly: that code's own instructions
        // go through track() and reset the flag themselves.
        override fun visitLabel(label: Label) {
            ops += { it.visitLabel(label) }
        }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: Type,
        ) = reject("has a try/catch block -- not supported by this transplant mechanism")

        override fun visitInvokeDynamicInsn(
            name: NonEmptyString,
            descriptor: NonEmptyString,
            bootstrapMethodHandle: Handle?,
            vararg bootstrapMethodArguments: Any?,
        ) = reject("invokedynamic $name$descriptor -- not supported by this transplant mechanism")

        override fun visitMultiANewArrayInsn(descriptor: NonEmptyString, numDimensions: Int) =
            reject("multianewarray $descriptor -- not supported by this transplant mechanism")

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label,
        ) = reject("tableswitch -- not supported by this transplant mechanism")

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray?,
            labels: Array<Label>?,
        ) = reject("lookupswitch -- not supported by this transplant mechanism")

        // Debug/frame/max info is irrelevant to a transplant (the enclosing method() DSL recomputes
        // frames via COMPUTE_FRAMES and ignores visitMaxs' own arguments) -- silently dropped, never
        // rejected.
        override fun visitLineNumber(line: Int, start: Label) {}

        override fun visitFrame(
            type: FrameType,
            numLocal: Int,
            local: Array<Any?>?,
            numStack: Int,
            stack: Array<Any?>?,
        ) {
        }

        override fun visitLocalVariable(
            name: NonEmptyString,
            descriptor: NonEmptyString,
            signature: String?,
            start: Label,
            end: Label,
            index: Int,
        ) {
        }

        override fun visitMaxs(maxStack: Int, maxLocals: Int) {}

        override fun visitCode() {}

        override fun visitEnd() {}
    }

    /** [capture]'s own result: either a replayable instruction list (`ops` non-null, ready to run against
     *  any target [MethodVisitor] once the surrounding method has been declared), or a human-readable
     *  `skipReason` when transplant was not safe -- never both. */
    sealed interface CaptureResult {
        data class Ok(val ops: List<(MethodVisitor) -> Unit>) : CaptureResult

        data class Skip(val reason: String) : CaptureResult
    }

    /**
     * Reads [hostName]/[hostDescriptor]'s real, compiled body fresh from [hostClassBytes]'s own real bytes
     * for [hostInternalName], validates it against the object KDoc's safety whitelist, and returns either
     * the captured, replayable instructions or a skip reason -- decided BEFORE any method is declared on
     * the facade class, so a rejection never leaves behind a half-emitted method.
     */
    fun capture(
        hostInternalName: JvmInternalName,
        hostName: NonEmptyString,
        hostDescriptor: NonEmptyString,
        hostClassBytes: (JvmInternalName) -> ByteArray?,
    ): CaptureResult = CaptureResult.Skip(
        reason {
            val bytes = hostClassBytes(hostInternalName) ?: abort {
                "kettle: $hostInternalName has no compiled class file to transplant $hostName$hostDescriptor from"
            }
            val capture = findPrivateInstanceMethod(bytes, hostName, hostDescriptor, hostClassBytes) ?: abort {
                "kettle: $hostInternalName declares no private instance method $hostName$hostDescriptor to transplant"
            }
            assume(capture.rejected == null) {
                "kettle: cannot transplant $hostInternalName.$hostName$hostDescriptor -- ${capture.rejected}; skipped"
            }
            // Exactly one return instruction, at the very end -- anything else (zero returns, which `capture`'s
            // own whitelist can't actually produce; more than one; or one that isn't last, which would require
            // an unsupported branch to reach) is rejected rather than guessed at. The sole trailing return is
            // STRIPPED here: it always carries the PRIVATE target's own real, erased return type (e.g. bare
            // `Object` for `kotlin.Result.Companion.success`), never the public forwarder's -- the caller emits
            // its OWN correctly-typed return (after its own box-impl step, when one applies) instead of
            // replaying this one verbatim (real, measured `VerifyError: Bad return type` without this).
            assume(capture.returnInsnCount == 1 && capture.lastInsnWasReturn) {
                "kettle: cannot transplant $hostInternalName.$hostName$hostDescriptor -- " +
                    "${capture.returnInsnCount} return instruction(s), not exactly one at the very end; skipped"
            }
            return CaptureResult.Ok(capture.ops.subList(0, capture.lastReturnIndex))
        }!!,
    )
}
