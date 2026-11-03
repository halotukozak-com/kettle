@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter

import org.objectweb.asm.ClassWriter
import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.allFor
import dev.kettle.emitter.classfile.parse
import dev.kettle.emitter.classfile.render
import dev.kettle.emitter.support.InMemoryClassLoader
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.util.CheckClassAdapter
import java.io.PrintWriter
import java.io.StringWriter

/**
 * MEASUREMENT (51-03 Task 1): does the pre-existing, ordinary `Forwarder`/[ModuleFacadeRuntimeBacking]
 * mechanism -- unmodified, with `def.suspendClause != null` NOT yet excluded from `RuntimeBackingSpec`'s own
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
 * new emission logic: suspend forwarding's own job is a thin, distinctly-NAMED classification
 * (`RuntimeBackingSpec.SuspendForward` + `RuntimeBackingSpec.SuspendForward.suspendForwarders`) plus a
 * suspend-specific, separately-prefixed
 * verify step (mirroring [dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.verify]'s shape), not
 * a new body-emission mechanism.
 */
class SuspendRuntimeBackingTest {
    // Parented on THIS test's own classloader (not the platform loader) so `kotlin.coroutines.Continuation`
    // -- a real kotlin-stdlib class this test's own descriptor references -- resolves.
    private fun classLoader(vararg classes: Pair<String, ByteArray>): ClassLoader =
        InMemoryClassLoader(*classes, parent = javaClass.classLoader)

    /**
     * `kettle/sample/SuspKt`: a real, hand-built (ASM `ClassWriter`, no kotlinc involved) STATIC method
     * `public static Object answer(int, Continuation)` that ignores its `Continuation` argument entirely and
     * returns a fixed sentinel `String` -- the exact real ABI shape measured for a
     * synchronous-fast-path suspend function (`(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`).
     */
    private fun stubSuspKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/SuspKt",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                    "answer",
                    "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("sentinel")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `measurement -- the ordinary Forwarder mechanism, unmodified, already emits a correct suspend forwarder body`() {
        val def = Scala3DefDef(
            name = Name("answer"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT))),
            jvmOwnerInternalName = Name("kettle/sample/SuspKt"),
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"Susp$package"),
            isSynthetic = true,
            methods = [def],
            jvmFacadeInternalName = Name("kettle/sample/SuspKt"),
        )
        val unit = Scala3SourceUnit(
            packageName = Name("kettle.sample"),
            rootName = Name($$"Susp$package"),
            objectDef = objectDef,
        )

        val specs = RuntimeBackingSpec.allFor(unit)
        val spec = assertInstanceOf(RuntimeBackingSpec.ModuleFacade::class.java, specs.single())

        // Assertion 1: VarargOverloadDisambiguation.descriptorsOf, routed through the (originally
        // unmodified) methodForwarders block, already computed the real suspend descriptor for BOTH the
        // facade and host side of the one forwarder this spec carries -- no vararg-style facade/host
        // divergence. Looked up across BOTH spec.forwarders/spec.facade.suspendForwarders: Task 2's own
        // classification change (landed in this same file after this measurement was first taken) now routes
        // an isSuspend def into spec.facade.suspendForwarders instead -- the SAME Forwarder value, only reclassified
        // -- so this assertion stays a valid regression proof of the descriptor fact either way.
        val forwarder = (spec.facade.forwarders + spec.facade.suspendForwarders).single { it.name == Name("answer") }
        assertEquals(Name("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"), forwarder.descriptor)
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)

        // Assertion 2: ModuleFacadeRuntimeBacking.apply's existing verify-then-emit loop, unmodified, accepts
        // this forwarder against a real (hand-built) host class and emits it with ZERO skips.
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/SuspKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        // Assertion 3: the emitted facade bytecode is real, loadable, and genuinely calls through to the
        // host's own sentinel value -- proven by actual invocation, never byte inspection alone -- and passes
        // ASM's own bytecode verifier with no output.
        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName!!.toString() to result.value.moduleBytes,
        )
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

    // ---- RuntimeBackingSpec.SuspendForward + suspendForwarders wiring ----

    private fun suspendAnswerForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = Name("answer"),
        descriptor = Name("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
        hostInternalName = Name("kettle/sample/SuspKt"),
        hostIsStatic = true,
    )

    @Test
    fun `a suspend forwarder is emitted via the SUSPEND_FORWARD classification, identical body shape to an ordinary forwarder`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Susp$package"),
            moduleInternalName = Name($$"kettle/sample/Susp$package$"),
            simpleName = Name("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/SuspKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName!!.toString() to result.value.moduleBytes,
        )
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
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Susp$package"),
            moduleInternalName = Name($$"kettle/sample/Susp$package$"),
            simpleName = Name("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        // Deliberately-broken host: declares NO method matching the expected suspend descriptor at all --
        // the negative control proving a real, located suspend-specific skip, never silent wrong-bytecode
        // emission (this plan's own acceptance bar).
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/SuspKt",
                null,
                "java/lang/Object",
                null,
            )
            visitEnd()
        }
        val brokenHostBytes = cw.toByteArray()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/SuspKt") { brokenHostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skippedMembers.size, "skips were: ${result.value.skippedMembers}")
        val reason = result.value.skippedMembers.single()
        assertTrue(reason.contains("suspend forwarder"), "reason was: $reason")

        val facadeClass = ClassFileFacts.read(result.value.moduleBytes)
        assertTrue(facadeClass.methods.none { it.name == "answer" }, "must never be emitted: ${facadeClass.methods}")
    }

    @Test
    fun `an ordinary (non-suspend) forwarder on the same spec is unaffected by suspendForwarders processing`() {
        val ordinaryForwarder = RuntimeBackingSpec.Forwarder(
            name = Name("greet"),
            descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
            hostInternalName = Name("kettle/sample/SuspKt"),
            hostIsStatic = true,
        )
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/SuspKt",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "greet",
                    "(Ljava/lang/String;)Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "answer",
                    "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn("sentinel")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()

        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Susp$package"),
            moduleInternalName = Name($$"kettle/sample/Susp$package$"),
            simpleName = Name("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [ordinaryForwarder],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/sample/SuspKt") { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName!!.toString() to result.value.moduleBytes,
        )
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
    fun `a SuspendForward spec round-trips through the sidecar format`() {
        val spec = RuntimeBackingSpec.SuspendForward(
            rootInternalName = Name("kettle/sample/Susp"),
            moduleInternalName = Name($$"kettle/sample/Susp$"),
            simpleName = Name("Susp"),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        assertTrue(rendered.contains("kind suspend_forward"), "rendered was: $rendered")
        val parsed = RuntimeBackingSpec.parse(rendered)
        assertInstanceOf(RuntimeBackingSpec.SuspendForward::class.java, parsed)
    }

    @Test
    fun `spec suspendForwarders round-trips through the sidecar format alongside ordinary forwarders`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Susp$package"),
            moduleInternalName = Name($$"kettle/sample/Susp$package$"),
            simpleName = Name("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = Name("greet"),
                        descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = Name("kettle/sample/SuspKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val parsed = assertInstanceOf(
            RuntimeBackingSpec.ModuleFacade::class.java,
            RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)),
        )
        assertEquals(spec.facade.forwarders, parsed.facade.forwarders)
        assertEquals(spec.facade.suspendForwarders, parsed.facade.suspendForwarders)
    }

    // ---- Reuse the DIRECT_BOX_BRIDGE box/unbox bridge inside a suspend forwarder's own synchronous
    // fast-path return branch ----

    private val resultOfInt = Scala3TypeRef(Name("kotlin"), Name("Result"), typeArguments = [Scala3TypeRef.INT])

    /** Instructions of one method in [classBytes], as readable tokens -- extends
     *  `DirectBoxBridgeRuntimeBackingSpecTest`'s own `instructionsOf` convention with jump/label capture,
     *  needed to assert the suspend-specific `COROUTINE_SUSPENDED`-check-then-box-impl conditional exactly. */
    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String
    ): List<String> {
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
                ): MethodVisitor? = ifOrNull(name == methodName && descriptor == methodDescriptor) {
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
        internalName: Name,
        methodName: Name,
        methodDescriptor: Name,
        returned: MethodVisitor.() -> Unit,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            internalName.toString(),
            null,
            "java/lang/Object",
            null,
        )
        with(
            visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                methodName.toString(),
                methodDescriptor.toString(),
                null,
                null,
            ),
        ) {
            visitCode()
            returned()
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `allFor marks a suspend forwarder's own directBridgeReturn for a direct, non-nullable Result return -- no descriptor divergence at the return position`() {
        val f = Scala3DefDef(
            name = Name("resultOkSync"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = Name("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"SuspResult$package"),
            isSynthetic = true,
            methods = [f],
            jvmFacadeInternalName = Name("kettle/sample/SuspResultKt"),
        )
        val unit =
            Scala3SourceUnit(
                packageName = Name("kettle.sample"),
                rootName = Name($$"SuspResult$package"),
                objectDef = objectDef,
            )

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == Name("resultOkSync") }
        assertEquals(Name("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"), forwarder.descriptor)
        assertEquals(forwarder.descriptor, forwarder.hostDescriptor)
        assertTrue(forwarder.directBridgeReturn)
        assertTrue(forwarder.directBridgeParamIndices.isEmpty())
    }

    @Test
    fun `allFor marks a suspend forwarder's own directBridgeParamIndices and diverges its hostDescriptor at exactly that position`() {
        val g = Scala3DefDef(
            name = Name("resultParam"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(Name("r"), resultOfInt)],
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN))),
            jvmOwnerInternalName = Name("kettle/sample/SuspResultKt"),
            directBridgeParamIndices = [0],
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"SuspResult$package"),
            isSynthetic = true,
            methods = [g],
            jvmFacadeInternalName = Name("kettle/sample/SuspResultKt"),
        )
        val unit =
            Scala3SourceUnit(
                packageName = Name("kettle.sample"),
                rootName = Name($$"SuspResult$package"),
                objectDef = objectDef,
            )

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == Name("resultParam") }
        // A suspend function's own facade/host return position is always the hardcoded Object shape
        // (VarargOverloadDisambiguation.descriptorsOf), regardless of the declared return type -- Boolean
        // never leaks through here even though the bridge only touches the PARAMETER position.
        assertEquals(Name("(Lkotlin/Result;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"), forwarder.descriptor)
        assertEquals(Name("(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"), forwarder.hostDescriptor)
        assertFalse(forwarder.directBridgeReturn)
        assertEquals(setOf(0), forwarder.directBridgeParamIndices)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact COROUTINE_SUSPENDED-check-then-box-impl sequence for a suspend forwarder's own directBridgeReturn`() {
        val f = Scala3DefDef(
            name = Name("resultOkSync"),
            returnType = resultOfInt,
            params = listOf(Scala3Param(Name("x"), Scala3TypeRef.INT)),
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = Name("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"SuspResult$package"),
            isSynthetic = true,
            methods = listOf(f),
            jvmFacadeInternalName = Name("kettle/sample/SuspResultKt"),
        )
        val unit =
            Scala3SourceUnit(
                packageName = Name("kettle.sample"),
                rootName = Name($$"SuspResult$package"),
                objectDef = objectDef,
            )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == Name("resultOkSync") }

        val hostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitLdcInsn(42)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false)
        }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName.toString()) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val insns = instructionsOf(result.value.moduleBytes, "resultOkSync", forwarder.descriptor.toString())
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
    fun `ModuleFacadeRuntimeBacking emits the exact unbox-impl sequence for a suspend forwarder's own directBridgeParamIndices`() {
        val g = Scala3DefDef(
            name = Name("resultParam"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(Name("r"), resultOfInt)],
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN))),
            jvmOwnerInternalName = Name("kettle/sample/SuspResultKt"),
            directBridgeParamIndices = [0],
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"SuspResult$package"),
            isSynthetic = true,
            methods = [g],
            jvmFacadeInternalName = Name("kettle/sample/SuspResultKt"),
        )
        val unit =
            Scala3SourceUnit(
                packageName = Name("kettle.sample"),
                rootName = Name($$"SuspResult$package"),
                objectDef = objectDef,
            )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == Name("resultParam") }

        // The host's own real return position is bare Object here (a suspend function's return is always
        // hardcoded to Object -- VarargOverloadDisambiguation.descriptorsOf), not the declared Boolean --
        // the bridge only touches the PARAMETER position in this test, so the forwarder's own emitted return
        // is a plain, unmodified ARETURN.
        val hostBytes = stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
            visitInsn(Opcodes.ACONST_NULL)
        }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName.toString()) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")

        val insns = instructionsOf(result.value.moduleBytes, "resultParam", forwarder.descriptor.toString())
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
    fun `a suspend forwarder with neither directBridge marker keeps the plain, unmodified emitReturn shape -- no regression`() {
        val forwarder = suspendAnswerForwarder()
        val hostBytes = stubSuspKtBytes()
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name($$"kettle/sample/Susp$package"),
            moduleInternalName = Name($$"kettle/sample/Susp$package$"),
            simpleName = Name("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [forwarder],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName.toString()) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "answer", forwarder.descriptor.toString())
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
    fun `a real reflective round trip -- the synchronous fast path genuinely boxes a raw success value into a real kotlin Result, and genuinely passes a real suspension sentinel through unchanged`() {
        val f = Scala3DefDef(
            name = Name("resultOkSync"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = Name("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = Name("kettle.sample"),
            simpleName = Name($$"SuspResult$package"),
            isSynthetic = true,
            methods = [f],
            jvmFacadeInternalName = Name("kettle/sample/SuspResultKt"),
        )
        val unit =
            Scala3SourceUnit(
                packageName = Name("kettle.sample"),
                rootName = Name($$"SuspResult$package"),
                objectDef = objectDef,
            )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == Name("resultOkSync") }

        // Host branch 1: a genuine synchronous fast-path completion -- returns the raw, unboxed success
        // value (42) exactly like kotlinc's own real constructor-impl-encoded return for a Result success.
        val syncHostBytes =
            stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
                visitLdcInsn(42)
                visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false)
            }
        val syncResult = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName.toString()) {
                syncHostBytes
            }
        }
        check(syncResult is BackingResult.Backed) { "expected Backed, got $syncResult" }

        val syncLoader = classLoader(
            forwarder.hostInternalName.toString() to syncHostBytes,
            spec.moduleInternalName!!.toString() to syncResult.value.moduleBytes,
        )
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
        val suspendedHostBytes =
            stubResultHostBytes(forwarder.hostInternalName, forwarder.hostName, forwarder.hostDescriptor) {
                visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    "kotlin/coroutines/intrinsics/IntrinsicsKt",
                    "getCOROUTINE_SUSPENDED",
                    "()Ljava/lang/Object;",
                    false,
                )
            }
        val suspendedResult = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName.toString()) {
                suspendedHostBytes
            }
        }
        check(suspendedResult is BackingResult.Backed) { "expected Backed, got $suspendedResult" }

        val suspendedLoader = classLoader(
            forwarder.hostInternalName.toString() to suspendedHostBytes,
            spec.moduleInternalName!!.toString() to suspendedResult.value.moduleBytes,
        )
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
