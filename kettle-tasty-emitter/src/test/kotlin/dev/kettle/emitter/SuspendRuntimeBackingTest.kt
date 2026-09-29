package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ClassFileFacts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * MEASUREMENT (51-03 Task 1): does the pre-existing, ordinary `Forwarder`/[ModuleFacadeRuntimeBacking]
 * mechanism -- unmodified, with `def.isSuspend` NOT yet excluded from `RuntimeBackingSpec`'s own
 * `methodForwarders` block -- already emit a CORRECT suspend forwarder body, now that
 * `VarargOverloadDisambiguation.descriptorsOf` (51-01) is suspend-aware? Answered by routing a real,
 * hand-built suspend [Scala3DefDef] through the REAL, currently-unmodified `RuntimeBackingSpec.allFor` ->
 * `ModuleFacadeRuntimeBacking.apply` pipeline -- no shortcuts, no directly-constructed `Forwarder`.
 *
 * MEASURED CONCLUSION: YES, unmodified. `VarargOverloadDisambiguation.descriptorsOf` already computes the
 * exact real suspend descriptor (`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`) for a suspend
 * `def` routed through the existing `methodForwarders` block (assertion 1, below), and
 * `ModuleFacadeRuntimeBacking.apply`'s existing verify-then-emit loop accepts it and emits a correct
 * `ILOAD 1; ALOAD 2; INVOKESTATIC; ARETURN` body with ZERO new code (assertion 2) -- a real, reflective
 * invocation through a freshly loaded facade class returns the host's own sentinel value, and
 * `CheckClassAdapter.verify` reports no bytecode error (assertion 3). This means suspend forwarding needs NO
 * new emission logic: Task 2's own job is a thin, distinctly-NAMED classification (`RuntimeBackingKind
 * .SUSPEND_FORWARD` + `RuntimeBackingSpec.suspendForwarders`) plus a suspend-specific, separately-prefixed
 * verify step (mirroring [dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.verify]'s shape), not
 * a new body-emission mechanism.
 */
class SuspendRuntimeBackingTest {
    // Parented on THIS test's own classloader (not the platform loader) so `kotlin.coroutines.Continuation`
    // -- a real kotlin-stdlib class this test's own descriptor references -- resolves.
    private fun classpathLoader(tmp: Path): URLClassLoader =
        URLClassLoader(arrayOf(tmp.toUri().toURL()), javaClass.classLoader)

    private fun write(tmp: Path, internalName: String, bytes: ByteArray) {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    /**
     * `kettle/sample/SuspKt`: a real, hand-built (ASM `ClassWriter`, no kotlinc involved) STATIC method
     * `public static Object answer(int, Continuation)` that ignores its `Continuation` argument entirely and
     * returns a fixed sentinel `String` -- the exact real ABI shape `49-VERDICT.md` measured for a
     * synchronous-fast-path suspend function (`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`).
     */
    private fun stubSuspKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        val answer = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "answer",
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            null,
            null,
        )
        answer.visitCode()
        answer.visitLdcInsn("sentinel")
        answer.visitInsn(Opcodes.ARETURN)
        answer.visitMaxs(0, 0)
        answer.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `measurement -- the ordinary Forwarder mechanism, unmodified, already emits a correct suspend forwarder body`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val def = Scala3DefDef(
            name = "answer",
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspKt",
            jvmOwnerIsStatic = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"Susp$package",
            isSynthetic = true,
            methods = listOf(def),
            jvmFacadeInternalName = "kettle/sample/SuspKt",
        )
        val unit = Scala3SourceUnit(
            packageName = "kettle.sample",
            rootName = $$"Susp$package",
            objectDef = objectDef,
        )

        val specs = RuntimeBackingSpec.allFor(unit)
        val spec = specs.single()

        // Assertion 1: VarargOverloadDisambiguation.descriptorsOf, routed through the (originally
        // unmodified) methodForwarders block, already computed the real suspend descriptor for BOTH the
        // facade and host side of the one forwarder this spec carries -- no vararg-style facade/host
        // divergence. Looked up across BOTH spec.forwarders/spec.suspendForwarders: Task 2's own
        // classification change (landed in this same file after this measurement was first taken) now routes
        // an isSuspend def into spec.suspendForwarders instead -- the SAME Forwarder value, only reclassified
        // -- so this assertion stays a valid regression proof of the descriptor fact either way.
        val forwarder = (spec.forwarders + spec.suspendForwarders).single { it.name == "answer" }
        assertEquals("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.descriptor)
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)

        // Assertion 2: ModuleFacadeRuntimeBacking.apply's existing verify-then-emit loop, unmodified, accepts
        // this forwarder against a real (hand-built) host class and emits it with ZERO skips.
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        // Assertion 3: the emitted facade bytecode is real, loadable, and genuinely calls through to the
        // host's own sentinel value -- proven by actual invocation, never byte inspection alone -- and passes
        // ASM's own bytecode verifier with no output.
        write(tmp, "kettle/sample/SuspKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        val returned = moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null)
        assertEquals("sentinel", returned)

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(ClassReader(result.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")
    }

    // ---- Task 2: RuntimeBackingKind.SUSPEND_FORWARD + suspendForwarders wiring (SC2) ----

    private fun suspendAnswerForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = "answer",
        descriptor = "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        hostInternalName = "kettle/sample/SuspKt",
        hostIsStatic = true,
    )

    @Test
    fun `a suspend forwarder is emitted via the SUSPEND_FORWARD classification, identical body shape to an ordinary forwarder`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/SuspKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        val returned = moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null)
        assertEquals("sentinel", returned)
    }

    @Test
    fun `a suspend forwarder whose real descriptor does not match the host is SKIPPED with a suspend-specific reason, never crashes, never emitted`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        // Deliberately-broken host: declares NO method matching the expected suspend descriptor at all --
        // the negative control proving a real, located suspend-specific skip, never silent wrong-bytecode
        // emission (this plan's own acceptance bar).
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        cw.visitEnd()
        val brokenHostBytes = cw.toByteArray()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") brokenHostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        val reason = result.value.skippedMembers.single()
        assertTrue(reason.contains("suspend forwarder"), "reason was: $reason")

        val facadeClass = ClassFileFacts.read(result.value.moduleBytes)
        assertTrue(facadeClass.methods.none { it.name == "answer" }, "must never be emitted: ${facadeClass.methods}")
    }

    @Test
    fun `an ordinary (non-suspend) forwarder on the same spec is unaffected by suspendForwarders processing`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val ordinaryForwarder = RuntimeBackingSpec.Forwarder(
            name = "greet",
            descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
            hostInternalName = "kettle/sample/SuspKt",
            hostIsStatic = true,
        )
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/SuspKt",
            null,
            "java/lang/Object",
            null,
        )
        val greet = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "greet",
            "(Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        )
        greet.visitCode()
        greet.visitVarInsn(Opcodes.ALOAD, 0)
        greet.visitInsn(Opcodes.ARETURN)
        greet.visitMaxs(0, 0)
        greet.visitEnd()
        val answer = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "answer",
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            null,
            null,
        )
        answer.visitCode()
        answer.visitLdcInsn("sentinel")
        answer.visitInsn(Opcodes.ARETURN)
        answer.visitMaxs(0, 0)
        answer.visitEnd()
        cw.visitEnd()
        val hostBytes = cw.toByteArray()

        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            forwarders = listOf(ordinaryForwarder),
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == "kettle/sample/SuspKt") hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        write(tmp, "kettle/sample/SuspKt", hostBytes)
        write(tmp, spec.moduleInternalName, result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        assertEquals("hi", moduleClass.getMethod("greet", String::class.java).invoke(module, "hi"))
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        assertEquals(
            "sentinel",
            moduleClass.getMethod("answer", Int::class.javaPrimitiveType, continuationClass).invoke(module, 1, null),
        )
    }

    @Test
    fun `RuntimeBackingKind SUSPEND_FORWARD round-trips through the sidecar format`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.SUSPEND_FORWARD,
            rootInternalName = "kettle/sample/Susp",
            moduleInternalName = $$"kettle/sample/Susp$",
            simpleName = "Susp",
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("kind suspend_forward"), "rendered was: $rendered")
        val parsed = RuntimeBackingSpec.parse(rendered)
        assertEquals(RuntimeBackingKind.SUSPEND_FORWARD, parsed.kind)
    }

    @Test
    fun `spec suspendForwarders round-trips through the sidecar format alongside ordinary forwarders`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            forwarders = listOf(
                RuntimeBackingSpec.Forwarder(
                    name = "greet",
                    descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                    hostInternalName = "kettle/sample/SuspKt",
                    hostIsStatic = true,
                ),
            ),
            suspendForwarders = listOf(suspendAnswerForwarder()),
        )
        val parsed = RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec))
        assertEquals(spec.forwarders, parsed.forwarders)
        assertEquals(spec.suspendForwarders, parsed.suspendForwarders)
    }

    // ---- Reuse the RESULT_DIRECT_BRIDGE box/unbox bridge inside a suspend forwarder's own synchronous
    // fast-path return branch ----

    private val resultOfInt = Scala3TypeRef("kotlin", "Result", typeArguments = listOf(Scala3TypeRef("scala", "Int")))

    /** Instructions of one method in [classBytes], as readable tokens -- extends
     *  `ResultDirectBridgeRuntimeBackingSpecTest`'s own `instructionsOf` convention with jump/label capture,
     *  needed to assert the suspend-specific `COROUTINE_SUSPENDED`-check-then-box-impl conditional exactly. */
    private fun instructionsOf(classBytes: ByteArray, methodName: String, methodDescriptor: String): List<String> {
        val insns = mutableListOf<String>()
        val labelNames = mutableMapOf<Label, String>()
        fun nameOf(label: Label): String = labelNames.getOrPut(label) { "L${labelNames.size}" }
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? = if (name == methodName && descriptor == methodDescriptor) {
                    object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitVarInsn(opcode: Int, varIndex: Int) {
                            insns += "VAR_$opcode $varIndex"
                        }

                        override fun visitInsn(opcode: Int) {
                            insns += "INSN_$opcode"
                        }

                        override fun visitJumpInsn(opcode: Int, label: Label) {
                            insns += "JUMP_$opcode ${nameOf(label)}"
                        }

                        override fun visitLabel(label: Label) {
                            insns += "LABEL ${nameOf(label)}"
                        }

                        override fun visitMethodInsn(
                            opcode: Int,
                            owner: String,
                            name: String,
                            descriptor: String,
                            isInterface: Boolean,
                        ) {
                            val op = when (opcode) {
                                Opcodes.INVOKESTATIC -> "INVOKESTATIC"
                                Opcodes.INVOKEVIRTUAL -> "INVOKEVIRTUAL"
                                else -> "OP_$opcode"
                            }
                            insns += "$op $owner.$name$descriptor"
                        }
                    }
                } else {
                    null
                }
            },
            0,
        )
        return insns
    }

    /** A real, hand-built STATIC host method matching a Result-returning suspend function's own real
     *  synchronous fast-path ABI shape (`(<params>Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`) --
     *  ignores its arguments and returns whatever [returned] pushes onto the stack. */
    private fun stubResultHostBytes(
        internalName: String,
        methodName: String,
        methodDescriptor: String,
        returned: MethodVisitor.() -> Unit,
    ): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
        val mv = cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, methodName, methodDescriptor, null, null)
        mv.visitCode()
        mv.returned()
        mv.visitInsn(Opcodes.ARETURN)
        mv.visitMaxs(0, 0)
        mv.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `allFor marks a suspend forwarder's own resultBridgeReturn for a direct, non-nullable Result return -- no descriptor divergence at the return position`() {
        val f = Scala3DefDef(
            name = "resultOkSync",
            returnType = resultOfInt,
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(resultOfInt)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspResultKt",
            jvmOwnerIsStatic = true,
            resultBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"SuspResult$package",
            isSynthetic = true,
            methods = listOf(f),
            jvmFacadeInternalName = "kettle/sample/SuspResultKt",
        )
        val unit = Scala3SourceUnit(packageName = "kettle.sample", rootName = $$"SuspResult$package", objectDef = objectDef)

        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val forwarder = spec.suspendForwarders.single { it.name == "resultOkSync" }
        assertEquals("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.descriptor)
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)
        assertTrue(forwarder.resultBridgeReturn)
        assertTrue(forwarder.resultBridgeParamIndices.isEmpty())
    }

    @Test
    fun `allFor marks a suspend forwarder's own resultBridgeParamIndices and diverges its hostDescriptor at exactly that position`() {
        val g = Scala3DefDef(
            name = "resultParam",
            returnType = Scala3TypeRef.BOOLEAN,
            params = listOf(Scala3Param("r", resultOfInt)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspResultKt",
            jvmOwnerIsStatic = true,
            resultBridgeParamIndices = setOf(0),
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"SuspResult$package",
            isSynthetic = true,
            methods = listOf(g),
            jvmFacadeInternalName = "kettle/sample/SuspResultKt",
        )
        val unit = Scala3SourceUnit(packageName = "kettle.sample", rootName = $$"SuspResult$package", objectDef = objectDef)

        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val forwarder = spec.suspendForwarders.single { it.name == "resultParam" }
        // A suspend function's own facade/host return position is always the hardcoded Object shape
        // (VarargOverloadDisambiguation.descriptorsOf), regardless of the declared return type -- Boolean
        // never leaks through here even though the bridge only touches the PARAMETER position.
        assertEquals("(Lkotlin/Result;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.descriptor)
        assertEquals("(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", forwarder.hostDescriptor)
        assertFalse(forwarder.resultBridgeReturn)
        assertEquals(setOf(0), forwarder.resultBridgeParamIndices)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact COROUTINE_SUSPENDED-check-then-box-impl sequence for a suspend forwarder's own resultBridgeReturn`() {
        val f = Scala3DefDef(
            name = "resultOkSync",
            returnType = resultOfInt,
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(resultOfInt)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspResultKt",
            jvmOwnerIsStatic = true,
            resultBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"SuspResult$package",
            isSynthetic = true,
            methods = listOf(f),
            jvmFacadeInternalName = "kettle/sample/SuspResultKt",
        )
        val unit = Scala3SourceUnit(packageName = "kettle.sample", rootName = $$"SuspResult$package", objectDef = objectDef)
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val forwarder = spec.suspendForwarders.single { it.name == "resultOkSync" }

        val hostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitLdcInsn(42)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false)
        }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host -> if (host == forwarder.hostInternalName) hostBytes else null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val insns = instructionsOf(result.value.moduleBytes, "resultOkSync", forwarder.descriptor)
        assertEquals(
            listOf(
                "VAR_${Opcodes.ILOAD} 1",
                "VAR_${Opcodes.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.resultOkSync${forwarder.hostDescriptor}",
                "INSN_${Opcodes.DUP}",
                "INVOKESTATIC kotlin/coroutines/intrinsics/IntrinsicsKt.getCOROUTINE_SUSPENDED()Ljava/lang/Object;",
                "JUMP_${Opcodes.IF_ACMPNE} L0",
                "INSN_${Opcodes.ARETURN}",
                "LABEL L0",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact unbox-impl sequence for a suspend forwarder's own resultBridgeParamIndices`() {
        val g = Scala3DefDef(
            name = "resultParam",
            returnType = Scala3TypeRef.BOOLEAN,
            params = listOf(Scala3Param("r", resultOfInt)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspResultKt",
            jvmOwnerIsStatic = true,
            resultBridgeParamIndices = setOf(0),
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"SuspResult$package",
            isSynthetic = true,
            methods = listOf(g),
            jvmFacadeInternalName = "kettle/sample/SuspResultKt",
        )
        val unit = Scala3SourceUnit(packageName = "kettle.sample", rootName = $$"SuspResult$package", objectDef = objectDef)
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val forwarder = spec.suspendForwarders.single { it.name == "resultParam" }

        // The host's own real return position is bare Object here (a suspend function's return is always
        // hardcoded to Object -- VarargOverloadDisambiguation.descriptorsOf), not the declared Boolean --
        // the bridge only touches the PARAMETER position in this test, so the forwarder's own emitted return
        // is a plain, unmodified ARETURN.
        val hostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitInsn(Opcodes.ACONST_NULL)
        }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host -> if (host == forwarder.hostInternalName) hostBytes else null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val insns = instructionsOf(result.value.moduleBytes, "resultParam", forwarder.descriptor)
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "VAR_${Opcodes.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.resultParam${forwarder.hostDescriptor}",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    @Test
    fun `a suspend forwarder with neither resultBridge marker keeps the plain, unmodified emitReturn shape -- no regression`() {
        val forwarder = suspendAnswerForwarder()
        val hostBytes = stubSuspKtBytes()
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = $$"kettle/sample/Susp$package",
            moduleInternalName = $$"kettle/sample/Susp$package$",
            simpleName = "Susp",
            suspendForwarders = listOf(forwarder),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host -> if (host == forwarder.hostInternalName) hostBytes else null }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "answer", forwarder.descriptor)
        assertEquals(
            listOf(
                "VAR_${Opcodes.ILOAD} 1",
                "VAR_${Opcodes.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.answer${forwarder.hostDescriptor}",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    @Test
    fun `a real reflective round trip -- the synchronous fast path genuinely boxes a raw success value into a real kotlin Result, and genuinely passes a real suspension sentinel through unchanged`(
        @org.junit.jupiter.api.io.TempDir tmp: Path,
    ) {
        val f = Scala3DefDef(
            name = "resultOkSync",
            returnType = resultOfInt,
            params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(resultOfInt)),
            isSuspend = true,
            jvmOwnerInternalName = "kettle/sample/SuspResultKt",
            jvmOwnerIsStatic = true,
            resultBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = "kettle.sample",
            simpleName = $$"SuspResult$package",
            isSynthetic = true,
            methods = listOf(f),
            jvmFacadeInternalName = "kettle/sample/SuspResultKt",
        )
        val unit = Scala3SourceUnit(packageName = "kettle.sample", rootName = $$"SuspResult$package", objectDef = objectDef)
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val forwarder = spec.suspendForwarders.single { it.name == "resultOkSync" }

        // Host branch 1: a genuine synchronous fast-path completion -- returns the raw, unboxed success
        // value (42) exactly like kotlinc's own real constructor-impl-encoded return for a Result success.
        val syncHostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitLdcInsn(42)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false)
        }
        val syncResult = ModuleFacadeRuntimeBacking.apply(spec) { host -> if (host == forwarder.hostInternalName) syncHostBytes else null }
        check(syncResult is BackingResult.Backed) { "expected Backed, got $syncResult" }

        write(tmp, forwarder.hostInternalName, syncHostBytes)
        write(tmp, spec.moduleInternalName, syncResult.value.moduleBytes)
        val syncLoader = classpathLoader(tmp)
        val syncModuleClass = syncLoader.loadClass("kettle.sample.SuspResult\$package\$")
        val syncModule = syncModuleClass.getField("MODULE\$").get(null)
        val continuationClass = syncLoader.loadClass("kotlin.coroutines.Continuation")
        val boxed = syncModuleClass
            .getMethod("resultOkSync", Int::class.javaPrimitiveType, continuationClass)
            .invoke(syncModule, 1, null)
        assertEquals("kotlin.Result", boxed.javaClass.name)
        assertEquals("Success(42)", boxed.toString())

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(ClassReader(syncResult.value.moduleBytes), false, PrintWriter(verifyOutput))
        assertTrue(verifyOutput.toString().isBlank(), "CheckClassAdapter output was: $verifyOutput")

        // Host branch 2: a genuine suspension -- returns the REAL COROUTINE_SUSPENDED sentinel, which must
        // pass through completely UNCHANGED (never box-impl'd) -- proven by reference identity, not just a
        // value comparison, matching evidence/62.2-01's own measured invokeSuspend shape.
        val suspendedHostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "kotlin/coroutines/intrinsics/IntrinsicsKt",
                "getCOROUTINE_SUSPENDED",
                "()Ljava/lang/Object;",
                false,
            )
        }
        val suspendedResult = ModuleFacadeRuntimeBacking.apply(spec) { host -> if (host == forwarder.hostInternalName) suspendedHostBytes else null }
        check(suspendedResult is BackingResult.Backed) { "expected Backed, got $suspendedResult" }

        write(tmp, forwarder.hostInternalName, suspendedHostBytes)
        write(tmp, spec.moduleInternalName, suspendedResult.value.moduleBytes)
        val suspendedLoader = classpathLoader(tmp)
        val suspendedModuleClass = suspendedLoader.loadClass("kettle.sample.SuspResult\$package\$")
        val suspendedModule = suspendedModuleClass.getField("MODULE\$").get(null)
        val suspendedContinuationClass = suspendedLoader.loadClass("kotlin.coroutines.Continuation")
        val returnedSentinel = suspendedModuleClass
            .getMethod("resultOkSync", Int::class.javaPrimitiveType, suspendedContinuationClass)
            .invoke(suspendedModule, 1, null)
        val realSentinel = kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
        assertSame(realSentinel, returnedSentinel)
    }
}
