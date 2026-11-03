@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import org.objectweb.asm.ClassWriter
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * `RuntimeBackingSpec.allFor` builds a real [RuntimeBackingSpec.DirectBoxBridge] for a top-level function
 * carrying `directBridgeReturn`/`directBridgeParamIndices` (facade route -- lands on the SAME `MODULE_FACADE`
 * spec `facadeForwarders`'s ordinary forwarders already builds), and [ModuleFacadeRuntimeBacking]/
 * [DirectBoxBridgeRuntimeBacking] patch a real bridge method whose exact instruction sequence
 * `unbox-impl`s each marked parameter before the real, bare-`Object`-descriptor host call and `box-impl`s
 * its raw return. Mirrors `RuntimeBackingSpecTest.kt`'s own convention of building the `Scala3ObjectDef`
 * directly (with `jvmOwnerInternalName`/`jvmFacadeInternalName` populated), the same shape
 * `KotlinToScala3Mapper.mapFile` produces.
 */
class DirectBoxBridgeRuntimeBackingSpecTest {
    private val pkg = Name("kettle.sample")
    private val resultOfInt = Scala3TypeRef(Name("kotlin"), Name("Result"), typeArguments = [Scala3TypeRef.INT])
    private val hostInternalName = Name("kettle/sample/BridgeKt")
    private val function1Ref = Scala3TypeRef(
        Name("kotlin.jvm.functions"),
        Name("Function1"),
        typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT],
    )
    private val resultRaiseRef = Scala3TypeRef(Name("arrow.core.raise"), Name("ResultRaise"))

    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<String> {
        val insns = mutableListOf<String>()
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

    /** A minimal, loadable class declaring one method under [methodName]/[methodDescriptor] (returning a
     *  fixed sentinel value matching its own return type) -- just enough for [verify] to accept it as the
     *  real, bare-Object-descriptor host [DirectBoxBridgeRuntimeBacking]/[ModuleFacadeRuntimeBacking]
     *  bridge through to. */
    private fun stubHostBytes(
        internalName: String,
        methodName: String,
        methodDescriptor: String,
        isStatic: Boolean,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        val access = Opcodes.ACC_PUBLIC or (if (isStatic) Opcodes.ACC_STATIC else 0)
        with(visitMethod(access, methodName, methodDescriptor, null, null)) {
            visitCode()
            when (Type.getReturnType(methodDescriptor).sort) {
                Type.OBJECT, Type.ARRAY -> {
                    visitInsn(Opcodes.ACONST_NULL)
                    visitInsn(Opcodes.ARETURN)
                }

                Type.BOOLEAN -> {
                    visitInsn(Opcodes.ICONST_0)
                    visitInsn(Opcodes.IRETURN)
                }

                else -> {
                    error("stubHostBytes: unsupported return type in $methodDescriptor")
                }
            }
            visitMaxs(0, 0)
            visitEnd()
        }

        visitEnd()
        toByteArray()
    }

    private fun facadeUnit(vararg methods: Scala3DefDef): Scala3SourceUnit = Scala3SourceUnit(
        pkg,
        Name($$"Bridge$package"),
        objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = Name($$"Bridge$package"),
            isSynthetic = true,
            methods = methods.toList(),
            jvmFacadeInternalName = hostInternalName,
        ),
    )

    // ---- allFor: the facade-route DirectBoxBridge entries themselves ----

    @Test
    fun `allFor builds a return-bridged DirectBoxBridge for a top-level function returning Result directly`() {
        val f = Scala3DefDef(
            name = Name("f"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("f") }
        assertEquals(Name("(I)Lkotlin/Result;"), bridge.descriptor)
        assertEquals(Name("(I)Ljava/lang/Object;"), bridge.hostDescriptor)
        assertTrue(bridge.returnBridged)
        assertTrue(bridge.paramBridgedIndices.isEmpty())
        assertEquals(DefaultReceiverSource.NONE, bridge.receiverSource)
    }

    @Test
    fun `allFor builds a param-bridged DirectBoxBridge for a direct-position Result parameter`() {
        val g = Scala3DefDef(
            name = Name("g"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(Name("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("g") }
        assertEquals(Name("(Lkotlin/Result;)Z"), bridge.descriptor)
        assertEquals(Name("(Ljava/lang/Object;)Z"), bridge.hostDescriptor)
        assertFalse(bridge.returnBridged)
        assertEquals(setOf(0), bridge.paramBridgedIndices)
        assertEquals(DefaultReceiverSource.NONE, bridge.receiverSource)
    }

    @Test
    fun `an ordinary function untouched by Result gets no DirectBoxBridge at all`() {
        val plain = Scala3DefDef(
            name = Name("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(spec.facade.directBoxBridges.isEmpty())
    }

    // ---- ModuleFacadeRuntimeBacking: the facade-route bridge method's own exact instruction sequence ----

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact box-impl instruction sequence for the return-only case`() {
        val f = Scala3DefDef(
            name = Name("f"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("f") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName.toString()) { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "f", bridge.descriptor.toString())
        assertEquals(
            listOf(
                "VAR_${Opcodes.ILOAD} 1",
                "INVOKESTATIC ${bridge.hostInternalName}.f${bridge.hostDescriptor}",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact unbox-impl instruction sequence for the parameter-only case`() {
        val g = Scala3DefDef(
            name = Name("g"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(Name("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("g") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName.toString()) { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "g", bridge.descriptor.toString())
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "INVOKESTATIC ${bridge.hostInternalName}.g${bridge.hostDescriptor}",
                "INSN_${Opcodes.IRETURN}",
            ),
            insns,
        )
    }

    // ---- DirectBoxBridgeRuntimeBacking: the root-direct route (a class member method) ----

    @Test
    fun `DirectBoxBridgeRuntimeBacking patches a real root class directly, ALOAD_THIS receiver`() {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = Name("f"),
            descriptor = Name("(I)Lkotlin/Result;"),
            hostInternalName = Name("kettle/sample/Container"),
            hostDescriptor = Name("(I)Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = Name("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = Name("Container"),
            directBoxBridges = [bridge],
        )
        val hostBytes = stubHostBytes("kettle/sample/Container", "f", "(I)Ljava/lang/Object;", isStatic = false)

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")

        val insns = instructionsOf(result.value.rootBytes, "f", bridge.descriptor.toString())
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "VAR_${Opcodes.ILOAD} 1",
                "INVOKEVIRTUAL kettle/sample/Container.f(I)Ljava/lang/Object;",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    /** An abstract class declaring [methodName]/[methodDescriptor] as `ACC_ABSTRACT` -- enough for
     *  [DirectBoxBridgeRuntimeBacking.apply] to route the bridge through [emitReverseBody] rather than
     *  [emitBody], since [DirectBoxBridgeRuntimeBacking.apply] takes the reverse route only when the real
     *  host member is abstract. */
    private fun abstractHostBytes(
        internalName: String,
        methodName: String,
        methodDescriptor: String,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER or Opcodes.ACC_ABSTRACT,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            methodName,
            methodDescriptor,
            null,
            null,
        ).visitEnd()
        visitEnd()
        toByteArray()
    }

    @Test
    fun `DirectBoxBridgeRuntimeBacking reverse route loads each argument from its real cumulative JVM slot, not its 0-based position`() {
        // A long first parameter (2 JVM slots: 1 and 2) makes the real cumulative slot for the SECOND
        // parameter (3) diverge from its 0-based index (1) -- the exact divergence a slot/index lambda-
        // parameter swap inside emitReverseBody's foldIndexed would corrupt. The second parameter is the
        // one marked bridged, so both the loaded slot AND the box-impl placement are checked at once.
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = Name("f"),
            descriptor = Name("(JLkotlin/Result;)V"),
            hostInternalName = Name("kettle/sample/Container"),
            hostDescriptor = Name("(JLjava/lang/Object;)V"),
            returnBridged = false,
            paramBridgedIndices = [1],
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = Name("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = Name("Container"),
            directBoxBridges = [bridge],
        )
        val hostBytes = abstractHostBytes("kettle/sample/Container", "f", bridge.hostDescriptor.toString())

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")

        val insns = instructionsOf(result.value.rootBytes, bridge.hostName.toString(), bridge.hostDescriptor.toString())
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "VAR_${Opcodes.LLOAD} 1",
                "VAR_${Opcodes.ALOAD} 3",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INVOKEVIRTUAL kettle/sample/Container.f${bridge.descriptor}",
                "INSN_${Opcodes.RETURN}",
            ),
            insns,
        )
    }

    @Test
    fun `DirectBoxBridgeRuntimeBacking is skipped, never crashes, when the real host method genuinely does not exist`() {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = Name("f"),
            descriptor = Name("(I)Lkotlin/Result;"),
            hostInternalName = Name("kettle/sample/Container"),
            hostDescriptor = Name("(I)Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = Name("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = Name("Container"),
            directBoxBridges = [bridge],
        )
        // A host that declares no "f" method at all -- must SKIP, never throw.
        val hostBytes = stubHostBytes("kettle/sample/Container", "somethingElse", "()Z", isStatic = false)

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("f"), "reason was: ${result.reason}")
    }

    // ---- buildDirectBoxBridge: the full leading+own+trailing parameter list, receiver included ----

    @Test
    fun `a Result receiver is part of the bridge descriptor and is unboxed`() {
        val flatMapR = Scala3DefDef(
            name = Name("flatMapR"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(Name("receiver"), resultOfInt),
            params = [Scala3Param(Name("transform"), function1Ref)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(flatMapR),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("flatMapR") }
        assertEquals(Name("(Lkotlin/Result;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;"), bridge.descriptor)
        assertEquals(Name("(Ljava/lang/Object;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"), bridge.hostDescriptor)
        assertEquals(setOf(0), bridge.paramBridgedIndices)
    }

    @Test
    fun `a non-Result receiver of a Result-returning function stays in both descriptors`() {
        // The toResult shape: EagerEffect.toResult() -- a non-Result receiver, a Result return, no own
        // params. Dropping the receiver entirely (the pre-fix bug) produces "()Lkotlin/Result;", which
        // happens to be the real host of a DIFFERENT, zero-arg overload -- a silent miswire, not just a
        // missing bridge.
        val toResultFn = Scala3DefDef(
            name = Name("toResult"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(Name("receiver"), function1Ref),
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(facadeUnit(toResultFn))
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("toResult") }
        assertEquals(Name("(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;"), bridge.descriptor)
        assertEquals(Name("(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"), bridge.hostDescriptor)
        assertTrue(bridge.paramBridgedIndices.isEmpty())
    }

    @Test
    fun `a context parameter shifts the bridged receiver index`() {
        // The bind shape: context(_: ResultRaise) fun Result.bind(): A -- kotlinc places the context
        // parameter BEFORE the receiver, so the receiver's own bridged index is 1, never 0.
        val bind = Scala3DefDef(
            name = Name("bind"),
            returnType = Scala3TypeRef.INT,
            contextParams = [Scala3Param(Name("raise"), resultRaiseRef)],
            receiverParam = Scala3Param(Name("receiver"), resultOfInt),
            jvmOwnerInternalName = hostInternalName,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(bind),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("bind") }
        assertEquals(Name("(Larrow/core/raise/ResultRaise;Lkotlin/Result;)I"), bridge.descriptor)
        assertEquals(Name("(Larrow/core/raise/ResultRaise;Ljava/lang/Object;)I"), bridge.hostDescriptor)
        assertEquals(setOf(1), bridge.paramBridgedIndices)
    }

    @Test
    fun `a context parameter shifts a bridged value-parameter index`() {
        val def = Scala3DefDef(
            name = Name("r"),
            returnType = Scala3TypeRef.BOOLEAN,
            contextParams = [Scala3Param(Name("raise"), resultRaiseRef)],
            params = [Scala3Param(Name("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(def),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("r") }
        assertEquals(Name("(Larrow/core/raise/ResultRaise;Lkotlin/Result;)Z"), bridge.descriptor)
        assertEquals(Name("(Larrow/core/raise/ResultRaise;Ljava/lang/Object;)Z"), bridge.hostDescriptor)
        assertEquals(setOf(1), bridge.paramBridgedIndices)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking unboxes the receiver slot before the static host call`() {
        val flatMapR = Scala3DefDef(
            name = Name("flatMapR"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(Name("receiver"), resultOfInt),
            params = [Scala3Param(Name("transform"), function1Ref)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(flatMapR),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == Name("flatMapR") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName.toString()) { hostBytes }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "flatMapR", bridge.descriptor.toString())
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "VAR_${Opcodes.ALOAD} 2",
                "INVOKESTATIC ${bridge.hostInternalName}.flatMapR${bridge.hostDescriptor}",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    // ---- shadowed-forwarder suppression: a bridge that builds suppresses the always-skipping duplicate ----

    @Test
    fun `a successfully bridged def gets no duplicate ordinary forwarder`() {
        val f = Scala3DefDef(
            name = Name("f"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        assertTrue(
            spec.facade.forwarders.none { it.name == Name("f") },
            "f's own Lkotlin/Result;-typed host shape never exists on a kotlinc host -- the bridge already backs it",
        )
        assertEquals(1, spec.facade.directBoxBridges.count { it.name == Name("f") })
    }

    @Test
    fun `an unbridged ordinary function still gets its forwarder`() {
        val plain = Scala3DefDef(
            name = Name("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(spec.facade.forwarders.any { it.name == Name("plain") })
    }

    // ---- hardening: suppression must be keyed off a bridge that actually built for THIS def, never off a
    // flag/name shared with an unrelated sibling. ----

    @Test
    fun `suppression is keyed per def -- a sibling with no bridge marker keeps its own forwarder in the same facade`() {
        val f = Scala3DefDef(
            name = Name("f"),
            returnType = resultOfInt,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val plain = Scala3DefDef(
            name = Name("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(f, plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(
            spec.facade.forwarders.none { it.name == Name("f") },
            "f's bridge built successfully -- its own forwarder stays suppressed",
        )
        assertTrue(
            spec.facade.forwarders.any { it.name == Name("plain") },
            "plain carries no bridge marker at all -- suppression must never reach past f's own def",
        )
        assertEquals(1, spec.facade.directBoxBridges.count { it.name == Name("f") })
    }

    @Test
    fun `a flagged def whose own descriptor is fundamentally unrepresentable gets neither a bridge nor a forwarder, and never corrupts a sibling`() {
        // scala.Array demands exactly one type argument (JvmDescriptors.descriptorOf's own invariant) -- a
        // hand-built, deliberately malformed return type is the cleanest way to make buildDirectBoxBridge's
        // own computation genuinely throw. It throws identically inside the ordinary forwarder's own
        // descriptor computation too (both need the same real declared type at this position), so this def
        // ends up with neither -- never a forwarder wrongly suppressed by a bridge that silently lied about
        // succeeding, and never a crash that takes a sibling down with it.
        val malformedArray = Scala3TypeRef(
            Name("scala"),
            Name("Array"),
            typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT],
        )
        val broken = Scala3DefDef(
            name = Name("broken"),
            returnType = malformedArray,
            params = [Scala3Param(Name("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val sibling = Scala3DefDef(
            name = Name("sibling"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(facadeUnit(broken, sibling))
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(spec.facade.directBoxBridges.none { it.name == Name("broken") })
        assertTrue(
            spec.facade.forwarders.none { it.name == Name("broken") },
            "an unrepresentable def gets no forwarder either -- never a silently wrong one",
        )
        assertTrue(
            spec.facade.forwarders.any { it.name == Name("sibling") },
            "a sibling def in the same facade must stay unaffected",
        )
    }
}
