package dev.kettle.emitter.classfile

import dev.kettle.util.assume
import dev.kettle.util.nullable
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * A real, measured gap: a Kotlin `public inline fun` (e.g. `kotlin.Result.Companion.success`/`.failure`)
 * compiles its OWN body to a `private` JVM method -- real Kotlin source never calls it via `invokevirtual`
 * from outside (every real call site INLINES the body instead); the compiled `private` method is an
 * unreachable-from-outside artifact. [ModuleFacadeRuntimeBacking]'s ordinary forwarder
 * (`GETSTATIC companion; INVOKEVIRTUAL companion.success`) blindly assumed every forwarding target is
 * externally callable, producing a real, measured
 * `IllegalAccessError: class kotlin.Result$ tried to access private method kotlin.Result$Companion.success`
 * the moment whole-`kotlin-stdlib` derivation put a real companion-facade forwarder on the runtime
 * classpath for the first time.
 *
 * This object is the fix: when a forwarder's resolved target is NOT public, instead of emitting a call to
 * it (always `IllegalAccessError`) or silently dropping the member (breaking real, already-shipped Kettle
 * API surface -- `kettle-runtime`'s own `FutureContinuation.scala` calls `Result.success`/`Result.failure`
 * by name), TRANSPLANT the private target's own compiled instructions directly into the forwarder, exactly
 * as `kotlinc`'s `inline` keyword intends: the forwarder effectively becomes the body INLINED at this one
 * call site, with no illegal cross-class private invocation ever emitted.
 *
 * Transplant is accepted only when it is PROVABLY safe to replay the captured instructions verbatim:
 *  - the private target never reads/writes local slot 0 (`this`) -- `Result$Companion.success`/`.failure`
 *    are measured (`javap -c` on the real, unmodified `kotlin-stdlib-2.4.0.jar`) to do exactly this (their
 *    first instruction is `aload_1`, never `aload_0`), so copying their instructions into our own instance
 *    forwarder (whose slot 0 is a DIFFERENT receiver, the facade's own `MODULE$`) is behaviorally identical
 *    -- the transplanted code never looks at slot 0 at all.
 *  - every instruction that references another class member (`invokestatic`/`getstatic`/`putstatic`) names
 *    a PUBLIC target, re-verified against that member's own real, compiled `.class` bytes -- never trusted
 *    on the private target's own say-so.
 *  - the instruction set stays inside a conservative whitelist (no `new`, `invokespecial`,
 *    `invokedynamic`, `getfield`/`putfield`, `multianewarray`, switches, or exception handlers) -- each of
 *    those either implies instance state this transplant has no safe way to supply, or adds control-flow
 *    complexity this narrow mechanism was not built to verify.
 * Any rejection SKIPS the forwarder with a human-readable reason -- never emits bytecode that lies, the
 * same standing discipline every other `*RuntimeBacking` file in this package follows.
 */
internal object InlineBodyTransplantRuntimeBacking {
    /** Looks up [name]+[descriptor] on [classBytes] and returns its real, compiled instructions via
     *  [CapturingMethodVisitor], or null when no such private instance method exists. */
    private fun findPrivateInstanceMethod(
        classBytes: ByteArray,
        name: String,
        descriptor: String,
        hostClassBytes: (String) -> ByteArray?,
    ): CapturingMethodVisitor? {
        var captured: CapturingMethodVisitor? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    n: String,
                    d: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? = nullable {
                    assume(n == name && d == descriptor)
                    assume(access and Opcodes.ACC_PUBLIC == 0)
                    assume(access and Opcodes.ACC_STATIC == 0)
                    val capture = CapturingMethodVisitor(hostClassBytes)
                    captured = capture
                    return capture
                }
            },
            0,
        )
        return captured
    }

    /** True when [owner]'s real compiled class declares a PUBLIC member (method or field) named [name]
     *  with [descriptor]. Reads fresh every call -- transplant targets are rare, a dedicated cache would be
     *  premature. */
    private fun isPublicMember(
        hostClassBytes: (String) -> ByteArray?,
        owner: String,
        name: String,
        descriptor: String,
        isField: Boolean,
    ): Boolean {
        val bytes = hostClassBytes(owner) ?: return false
        var found = false
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    n: String,
                    d: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (!isField && n == name && d == descriptor && access and Opcodes.ACC_PUBLIC != 0) found = true
                    return null
                }

                override fun visitField(
                    access: Int,
                    n: String,
                    d: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    if (isField && n == name && d == descriptor && access and Opcodes.ACC_PUBLIC != 0) found = true
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    /**
     * Captures one method's instructions via the ASM visitor callbacks (no `asm-tree` dependency -- see
     * [ModuleFacadeRuntimeBacking]'s own file KDoc for why this package stays on bare `asm`), buffering each
     * accepted instruction as a replay closure in [ops], or setting [rejected] the first time an instruction
     * falls outside the safety whitelist the object KDoc describes.
     */
    private class CapturingMethodVisitor(private val hostClassBytes: (String) -> ByteArray?) :
        MethodVisitor(Opcodes.ASM9) {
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

        private fun isReturnOpcode(opcode: Int) = opcode in Opcodes.IRETURN..Opcodes.RETURN

        /** Appends a non-return instruction and resets [lastInsnWasReturn] -- every capturing branch below
         *  except [visitInsn]'s own return-opcode case goes through this. */
        private fun track(op: (MethodVisitor) -> Unit) {
            ops += op
            lastInsnWasReturn = false
        }

        override fun visitVarInsn(opcode: Int, varIndex: Int) {
            if (varIndex == 0) {
                reject("reads/writes local slot 0 (this) -- not safe to transplant onto a different receiver")
                return
            }
            track { it.visitVarInsn(opcode, varIndex) }
        }

        override fun visitIincInsn(varIndex: Int, increment: Int) {
            if (varIndex == 0) {
                reject("increments local slot 0 (this)")
            } else {
                track { it.visitIincInsn(varIndex, increment) }
            }
        }

        override fun visitInsn(opcode: Int) {
            if (isReturnOpcode(opcode)) {
                ops += { it.visitInsn(opcode) }
                lastReturnIndex = ops.size - 1
                returnInsnCount++
                lastInsnWasReturn = true
            } else {
                track { it.visitInsn(opcode) }
            }
        }

        override fun visitIntInsn(opcode: Int, operand: Int) {
            track { it.visitIntInsn(opcode, operand) }
        }

        override fun visitLdcInsn(value: Any?) {
            track { it.visitLdcInsn(value) }
        }

        override fun visitTypeInsn(opcode: Int, type: String) {
            if (opcode == Opcodes.NEW) {
                reject("allocates a new $type -- object-construction transplant is out of this mechanism's scope")
            } else {
                track { it.visitTypeInsn(opcode, type) }
            }
        }

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
        ) {
            when {
                opcode != Opcodes.GETSTATIC && opcode != Opcodes.PUTSTATIC -> {
                    reject("accesses instance field $owner.$name -- no safe receiver to read/write it on")
                }

                !isPublicMember(hostClassBytes, owner, name, descriptor, isField = true) -> {
                    reject("reads/writes non-public field $owner.$name:$descriptor")
                }

                else -> {
                    track { it.visitFieldInsn(opcode, owner, name, descriptor) }
                }
            }
        }

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
            isInterface: Boolean,
        ) {
            when {
                opcode == Opcodes.INVOKESPECIAL -> {
                    reject("invokespecial $owner.$name$descriptor -- constructor/private/super calls are out of scope")
                }

                !isPublicMember(hostClassBytes, owner, name, descriptor, isField = false) -> {
                    reject("calls non-public target $owner.$name$descriptor")
                }

                else -> {
                    track { it.visitMethodInsn(opcode, owner, name, descriptor, isInterface) }
                }
            }
        }

        override fun visitJumpInsn(opcode: Int, label: Label) {
            track { it.visitJumpInsn(opcode, label) }
        }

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
            type: String?,
        ) {
            reject("has a try/catch block -- not supported by this transplant mechanism")
        }

        override fun visitInvokeDynamicInsn(
            name: String,
            descriptor: String,
            bootstrapMethodHandle: org.objectweb.asm.Handle,
            vararg bootstrapMethodArguments: Any?,
        ) {
            reject("invokedynamic $name$descriptor -- not supported by this transplant mechanism")
        }

        override fun visitMultiANewArrayInsn(descriptor: String, numDimensions: Int) {
            reject("multianewarray $descriptor -- not supported by this transplant mechanism")
        }

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label,
        ) {
            reject("tableswitch -- not supported by this transplant mechanism")
        }

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray,
            labels: Array<out Label>,
        ) {
            reject("lookupswitch -- not supported by this transplant mechanism")
        }

        // Debug/frame/max info is irrelevant to a transplant (the enclosing method() DSL recomputes
        // frames via COMPUTE_FRAMES and ignores visitMaxs' own arguments) -- silently dropped, never
        // rejected.
        override fun visitLineNumber(line: Int, start: Label) {}

        override fun visitFrame(
            type: Int,
            numLocal: Int,
            local: Array<out Any>?,
            numStack: Int,
            stack: Array<out Any>?,
        ) {
        }

        override fun visitLocalVariable(
            name: String,
            descriptor: String,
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

    /** [capture]'s own result: either a replayable instruction list ([ops] non-null, ready to run against
     *  any target [MethodVisitor] once the surrounding method has been declared), or a human-readable
     *  [skipReason] when transplant was not safe -- never both. */
    class CaptureResult private constructor(val ops: List<(MethodVisitor) -> Unit>?, val skipReason: String?) {
        companion object {
            fun ok(ops: List<(MethodVisitor) -> Unit>) = CaptureResult(ops, null)

            fun skip(reason: String) = CaptureResult(null, reason)
        }
    }

    /**
     * Reads [hostName]/[hostDescriptor]'s real, compiled body fresh from [hostClassBytes]'s own real bytes
     * for [hostInternalName], validates it against the object KDoc's safety whitelist, and returns either
     * the captured, replayable instructions or a skip reason -- decided BEFORE any method is declared on
     * the facade class, so a rejection never leaves behind a half-emitted method.
     */
    fun capture(
        hostInternalName: String,
        hostName: String,
        hostDescriptor: String,
        hostClassBytes: (String) -> ByteArray?,
    ): CaptureResult {
        val bytes = hostClassBytes(hostInternalName)
            ?: return CaptureResult.skip(
                "kettle: $hostInternalName has no compiled class file to transplant $hostName$hostDescriptor from",
            )
        val capture = findPrivateInstanceMethod(bytes, hostName, hostDescriptor, hostClassBytes)
            ?: return CaptureResult.skip(
                "kettle: $hostInternalName declares no private instance method $hostName$hostDescriptor to transplant",
            )
        capture.rejected?.let { reason ->
            return CaptureResult.skip(
                "kettle: cannot transplant $hostInternalName.$hostName$hostDescriptor -- $reason; skipped",
            )
        }
        // Exactly one return instruction, at the very end -- anything else (zero returns, which `capture`'s
        // own whitelist can't actually produce; more than one; or one that isn't last, which would require
        // an unsupported branch to reach) is rejected rather than guessed at. The sole trailing return is
        // STRIPPED here: it always carries the PRIVATE target's own real, erased return type (e.g. bare
        // `Object` for `kotlin.Result.Companion.success`), never the public forwarder's -- the caller emits
        // its OWN correctly-typed return (after its own box-impl step, when one applies) instead of
        // replaying this one verbatim (real, measured `VerifyError: Bad return type` without this).
        if (capture.returnInsnCount != 1 || !capture.lastInsnWasReturn) {
            return CaptureResult.skip(
                "kettle: cannot transplant $hostInternalName.$hostName$hostDescriptor -- " +
                    "${capture.returnInsnCount} return instruction(s), not exactly one at the very end; skipped",
            )
        }
        return CaptureResult.ok(capture.ops.subList(0, capture.lastReturnIndex))
    }
}
