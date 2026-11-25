@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.objectweb.asm.Label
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
 * verify step (mirroring [halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.verify]'s shape), not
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
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/SuspKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                    NES("answer"),
                    Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn("sentinel")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `measurement -- the ordinary Forwarder mechanism, unmodified, already emits a correct suspend forwarder body`() {
        val def = Scala3DefDef(
            name = NES("answer"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(
                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspKt"),
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"Susp$package"),
            isSynthetic = true,
            methods = [def],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"Susp$package"),
            objectDef = objectDef,
        )

        val specs = RuntimeBackingSpec.allFor(unit)
        val spec = specs.single().shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()

        // Assertion 1: VarargOverloadDisambiguation.descriptorsOf, routed through the (originally
        // unmodified) methodForwarders block, already computed the real suspend descriptor for BOTH the
        // facade and host side of the one forwarder this spec carries -- no vararg-style facade/host
        // divergence. Looked up across BOTH spec.forwarders/spec.facade.suspendForwarders: Task 2's own
        // classification change (landed in this same file after this measurement was first taken) now routes
        // an isSuspend def into spec.facade.suspendForwarders instead -- the SAME Forwarder value, only reclassified
        // -- so this assertion stays a valid regression proof of the descriptor fact either way.
        val forwarder = (spec.facade.forwarders + spec.facade.suspendForwarders).single {
            it.name == NES("answer")
        }
        forwarder.descriptor shouldEqual Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.hostDescriptor shouldEqual forwarder.descriptor

        // Assertion 2: ModuleFacadeRuntimeBacking.apply's existing verify-then-emit loop, unmodified, accepts
        // this forwarder against a real (hand-built) host class and emits it with ZERO skips.
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/SuspKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        // Assertion 3: the emitted facade bytecode is real, loadable, and genuinely calls through to the
        // host's own sentinel value -- proven by actual invocation, never byte inspection alone -- and passes
        // ASM's own bytecode verifier with no output.
        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to result.value.moduleBytes,
        )
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        val returned = moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null)
        returned shouldEqual "sentinel"

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()
    }

    // ---- RuntimeBackingSpec.SuspendForward + suspendForwarders wiring ----

    private fun suspendAnswerForwarder(): RuntimeBackingSpec.Forwarder = RuntimeBackingSpec.Forwarder(
        name = NES("answer"),
        descriptor = Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
        hostInternalName = JvmInternalName("kettle/sample/SuspKt"),
        hostIsStatic = true,
    )

    @Test
    fun `a suspend forwarder is emitted via the SUSPEND_FORWARD classification, identical body shape to an ordinary forwarder`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Susp$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$package$"),
            simpleName = NES("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val hostBytes = stubSuspKtBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/SuspKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to result.value.moduleBytes,
        )
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        val returned = moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null)
        returned shouldEqual "sentinel"
    }

    @Test
    fun `a suspend forwarder whose real descriptor does not match the host is SKIPPED with a suspend-specific reason, never crashes, never emitted`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Susp$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$package$"),
            simpleName = NES("Susp"),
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
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/SuspKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            visitEnd()
        }
        val brokenHostBytes = cw.toByteArray()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/SuspKt")) { brokenHostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
        val reason = result.value.skippedMembers.single()
        reason shouldContain "suspend forwarder"

        val facadeClass = ClassFileFacts.read(result.value.moduleBytes)
        facadeClass.methods.filter { it.name == NES("answer") }.shouldBeEmpty()
    }

    @Test
    fun `an ordinary (non-suspend) forwarder on the same spec is unaffected by suspendForwarders processing`() {
        val ordinaryForwarder = RuntimeBackingSpec.Forwarder(
            name = NES("greet"),
            descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
            hostInternalName = JvmInternalName("kettle/sample/SuspKt"),
            hostIsStatic = true,
        )
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/SuspKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("greet"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("answer"),
                    Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn("sentinel")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }
        val hostBytes = cw.toByteArray()

        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Susp$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$package$"),
            simpleName = NES("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [ordinaryForwarder],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/sample/SuspKt")) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val loader = classLoader(
            "kettle/sample/SuspKt" to hostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to result.value.moduleBytes,
        )
        val moduleClass = loader.loadClass("kettle.sample.Susp\$package\$")
        val module = moduleClass.getField("MODULE\$").get(null)

        moduleClass.getMethod("greet", String::class.java).invoke(module, "hi") shouldEqual "hi"
        val continuationClass = loader.loadClass("kotlin.coroutines.Continuation")
        moduleClass
            .getMethod("answer", Int::class.javaPrimitiveType, continuationClass)
            .invoke(module, 1, null) shouldEqual "sentinel"
    }

    @Test
    fun `a SuspendForward spec round-trips through the sidecar format`() {
        val spec = RuntimeBackingSpec.SuspendForward(
            rootInternalName = JvmInternalName("kettle/sample/Susp"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$"),
            simpleName = NES("Susp"),
        )
        val rendered = RuntimeBackingSpec.render(spec)
        rendered shouldContain "kind suspend_forward"
        val parsed = RuntimeBackingSpec.parse(rendered)
        parsed.shouldBeInstanceOf<RuntimeBackingSpec.SuspendForward>()
    }

    @Test
    fun `spec suspendForwarders round-trips through the sidecar format alongside ordinary forwarders`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Susp$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$package$"),
            simpleName = NES("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [
                    RuntimeBackingSpec.Forwarder(
                        name = NES("greet"),
                        descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                        hostInternalName = JvmInternalName("kettle/sample/SuspKt"),
                        hostIsStatic = true,
                    ),
                ],
                defaultForwarders = [],
                suspendForwarders = [suspendAnswerForwarder()],
            ),
        )
        val parsed = RuntimeBackingSpec
            .parse(RuntimeBackingSpec.render(spec))
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.forwarders shouldEqual spec.facade.forwarders
        parsed.facade.suspendForwarders shouldEqual spec.facade.suspendForwarders
    }

    // ---- Reuse the DIRECT_BOX_BRIDGE box/unbox bridge inside a suspend forwarder's own synchronous
    // fast-path return branch ----

    private val resultOfInt =
        Scala3TypeRef(NES("kotlin"), NES("Result"), typeArguments = [Scala3TypeRef.INT])

    /** Instructions of one method in [classBytes], as readable tokens -- extends
     *  `DirectBoxBridgeRuntimeBackingSpecTest`'s own `instructionsOf` convention with jump/label capture,
     *  needed to assert the suspend-specific `COROUTINE_SUSPENDED`-check-then-box-impl conditional exactly. */
    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<String> {
        val insns = mutableListOf<String>()
        val labelNames = mutableMapOf<Label, String>()

        fun nameOf(label: Label): String = labelNames.getOrPut(label) { "L${labelNames.size}" }
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? =
                    ifOrNull(name.toString() == methodName && descriptor.toString() == methodDescriptor) {
                        object : MethodVisitor(APIVersion.ASM9) {
                            override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
                                insns += "VAR_$opcode $varIndex"
                            }

                            override fun visitInsn(opcode: Opcode) {
                                insns += "INSN_$opcode"
                            }

                            override fun visitJumpInsn(opcode: Opcode, label: Label) {
                                insns += "JUMP_$opcode ${nameOf(label)}"
                            }

                            override fun visitLabel(label: Label) {
                                insns += "LABEL ${nameOf(label)}"
                            }

                            override fun visitMethodInsn(
                                opcode: Opcode,
                                owner: JvmInternalName,
                                name: NonEmptyString,
                                descriptor: Descriptor,
                                isInterface: Boolean,
                            ) {
                                val op = when (opcode) {
                                    Opcode.INVOKESTATIC -> "INVOKESTATIC"
                                    Opcode.INVOKEVIRTUAL -> "INVOKEVIRTUAL"
                                    else -> "OP_$opcode"
                                }
                                insns += "$op $owner.$name$descriptor"
                            }
                        }
                    }
            },
        )
        return insns
    }

    /** A real, hand-built STATIC host method matching a Result-returning suspend function's own real
     *  synchronous fast-path ABI shape (`(<params>Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`) --
     *  ignores its arguments and returns whatever [returned] pushes onto the stack. */
    private fun stubResultHostBytes(
        internalName: JvmInternalName,
        methodName: NonEmptyString,
        methodDescriptor: Descriptor,
        returned: MethodVisitor.() -> Unit,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            superName = JvmInternalName("java/lang/Object"),
        )
        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                NES(methodName.toString()),
                Descriptor(methodDescriptor.toString()),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            returned()
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `allFor marks a suspend forwarder's own directBridgeReturn for a direct, non-nullable Result return -- no descriptor divergence at the return position`() {
        val f = Scala3DefDef(
            name = NES("resultOkSync"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(Scala3Param(NES("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"SuspResult$package"),
            isSynthetic = true,
            methods = [f],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"SuspResult$package"),
            objectDef = objectDef,
        )

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == NES("resultOkSync") }
        forwarder.descriptor shouldEqual Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.hostDescriptor shouldEqual forwarder.descriptor
        forwarder.directBridgeReturn.shouldBeTrue()
        forwarder.directBridgeParamIndices.shouldBeEmpty()
    }

    @Test
    fun `allFor marks a suspend forwarder's own directBridgeParamIndices and diverges its hostDescriptor at exactly that position`() {
        val g = Scala3DefDef(
            name = NES("resultParam"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(NES("r"), resultOfInt)],
            suspendClause = SuspendClause(
                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN)),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
            directBridgeParamIndices = [0],
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"SuspResult$package"),
            isSynthetic = true,
            methods = [g],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"SuspResult$package"),
            objectDef = objectDef,
        )

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == NES("resultParam") }
        // A suspend function's own facade/host return position is always the hardcoded Object shape
        // (VarargOverloadDisambiguation.descriptorsOf), regardless of the declared return type -- Boolean
        // never leaks through here even though the bridge only touches the PARAMETER position.
        forwarder.descriptor shouldEqual
            Descriptor("(Lkotlin/Result;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.hostDescriptor shouldEqual
            Descriptor("(Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        forwarder.directBridgeReturn.shouldBeFalse()
        forwarder.directBridgeParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact COROUTINE_SUSPENDED-check-then-box-impl sequence for a suspend forwarder's own directBridgeReturn`() {
        val f = Scala3DefDef(
            name = NES("resultOkSync"),
            returnType = resultOfInt,
            params = listOf(Scala3Param(NES("x"), Scala3TypeRef.INT)),
            suspendClause = SuspendClause(Scala3Param(NES("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"SuspResult$package"),
            isSynthetic = true,
            methods = listOf(f),
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"SuspResult$package"),
            objectDef = objectDef,
        )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == NES("resultOkSync") }

        val hostBytes =
            stubResultHostBytes(
                forwarder.hostInternalName,
                forwarder.hostName,
                forwarder.hostDescriptor,
            ) {
                visitLdcInsn(42)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("java/lang/Integer"),
                    NES("valueOf"),
                    Descriptor("(I)Ljava/lang/Integer;"),
                    false,
                )
            }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val insns = instructionsOf(result.value.moduleBytes, "resultOkSync", forwarder.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ILOAD} 1",
                "VAR_${Opcode.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.resultOkSync${forwarder.hostDescriptor}",
                "INSN_${Opcode.DUP}",
                "INVOKESTATIC kotlin/coroutines/intrinsics/IntrinsicsKt.getCOROUTINE_SUSPENDED()Ljava/lang/Object;",
                "JUMP_${Opcode.IF_ACMPNE} L0",
                "INSN_${Opcode.ARETURN}",
                "LABEL L0",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact unbox-impl sequence for a suspend forwarder's own directBridgeParamIndices`() {
        val g = Scala3DefDef(
            name = NES("resultParam"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(NES("r"), resultOfInt)],
            suspendClause = SuspendClause(
                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.BOOLEAN)),
            ),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
            directBridgeParamIndices = [0],
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"SuspResult$package"),
            isSynthetic = true,
            methods = [g],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"SuspResult$package"),
            objectDef = objectDef,
        )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == NES("resultParam") }

        // The host's own real return position is bare Object here (a suspend function's return is always
        // hardcoded to Object -- VarargOverloadDisambiguation.descriptorsOf), not the declared Boolean --
        // the bridge only touches the PARAMETER position in this test, so the forwarder's own emitted return
        // is a plain, unmodified ARETURN.
        val hostBytes =
            stubResultHostBytes(
                forwarder.hostInternalName,
                forwarder.hostName,
                forwarder.hostDescriptor,
            ) {
                visitInsn(Opcode.ACONST_NULL)
            }
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val insns = instructionsOf(result.value.moduleBytes, "resultParam", forwarder.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "VAR_${Opcode.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.resultParam${forwarder.hostDescriptor}",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a suspend forwarder with neither directBridge marker keeps the plain, unmodified emitReturn shape -- no regression`() {
        val forwarder = suspendAnswerForwarder()
        val hostBytes = stubSuspKtBytes()
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName($$"kettle/sample/Susp$package"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Susp$package$"),
            simpleName = NES("Susp"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                suspendForwarders = [forwarder],
            ),
        )
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val insns = instructionsOf(result.value.moduleBytes, "answer", forwarder.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ILOAD} 1",
                "VAR_${Opcode.ALOAD} 2",
                "INVOKESTATIC ${forwarder.hostInternalName}.answer${forwarder.hostDescriptor}",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a real reflective round trip -- the synchronous fast path genuinely boxes a raw success value into a real kotlin Result, and genuinely passes a real suspension sentinel through unchanged`() {
        val f = Scala3DefDef(
            name = NES("resultOkSync"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            suspendClause = SuspendClause(Scala3Param(NES("c"), Scala3TypeRef.continuation(resultOfInt))),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
            directBridgeReturn = true,
        )
        val objectDef = Scala3ObjectDef(
            packageName = NES("kettle.sample"),
            simpleName = NES($$"SuspResult$package"),
            isSynthetic = true,
            methods = [f],
            jvmFacadeInternalName = JvmInternalName("kettle/sample/SuspResultKt"),
        )
        val unit = Scala3ObjectUnit(
            packageName = NES("kettle.sample"),
            rootName = NES($$"SuspResult$package"),
            objectDef = objectDef,
        )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarder = spec.facade.suspendForwarders.single { it.name == NES("resultOkSync") }

        // Host branch 1: a genuine synchronous fast-path completion -- returns the raw, unboxed success
        // value (42) exactly like kotlinc's own real constructor-impl-encoded return for a Result success.
        val syncHostBytes =
            stubResultHostBytes(
                forwarder.hostInternalName,
                forwarder.hostName,
                forwarder.hostDescriptor,
            ) {
                visitLdcInsn(42)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("java/lang/Integer"),
                    NES("valueOf"),
                    Descriptor("(I)Ljava/lang/Integer;"),
                    false,
                )
            }
        val syncResult = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName) {
                syncHostBytes
            }
        }
        syncResult.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val syncLoader = classLoader(
            forwarder.hostInternalName.toString() to syncHostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to syncResult.value.moduleBytes,
        )
        val syncModuleClass = syncLoader.loadClass("kettle.sample.SuspResult\$package\$")
        val syncModule = syncModuleClass.getField("MODULE\$").get(null)
        val continuationClass = syncLoader.loadClass("kotlin.coroutines.Continuation")
        val boxed = syncModuleClass
            .getMethod("resultOkSync", Int::class.javaPrimitiveType, continuationClass)
            .invoke(syncModule, 1, null)
        boxed.javaClass.name shouldEqual "kotlin.Result"
        boxed.toString() shouldEqual "Success(42)"

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(syncResult.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()

        // Host branch 2: a genuine suspension -- returns the REAL COROUTINE_SUSPENDED sentinel, which must
        // pass through completely UNCHANGED (never box-impl'd) -- proven by reference identity, not just a
        // value comparison, matching evidence/62.2-01's own measured invokeSuspend shape.
        val suspendedHostBytes =
            stubResultHostBytes(
                forwarder.hostInternalName,
                forwarder.hostName,
                forwarder.hostDescriptor,
            ) {
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("kotlin/coroutines/intrinsics/IntrinsicsKt"),
                    NES("getCOROUTINE_SUSPENDED"),
                    Descriptor("()Ljava/lang/Object;"),
                    false,
                )
            }
        val suspendedResult = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == forwarder.hostInternalName) {
                suspendedHostBytes
            }
        }
        suspendedResult.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val suspendedLoader = classLoader(
            forwarder.hostInternalName.toString() to suspendedHostBytes,
            spec.moduleInternalName.shouldNotBeNull().toString() to suspendedResult.value.moduleBytes,
        )
        val suspendedModuleClass = suspendedLoader.loadClass("kettle.sample.SuspResult\$package\$")
        val suspendedModule = suspendedModuleClass.getField("MODULE\$").get(null)
        val suspendedContinuationClass = suspendedLoader.loadClass("kotlin.coroutines.Continuation")
        val returnedSentinel = suspendedModuleClass
            .getMethod("resultOkSync", Int::class.javaPrimitiveType, suspendedContinuationClass)
            .invoke(suspendedModule, 1, null)
        val realSentinel = kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
        returnedSentinel shouldBeSameInstanceAs realSentinel
    }
}
