@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.support.instructionsOf
import halotukozak.kettle.emitter.testing.shouldBeConsumedByPass
import halotukozak.kettle.emitter.testing.shouldHaveForwarderNamed
import halotukozak.kettle.emitter.testing.shouldNotHaveForwarderNamed
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Type
import java.nio.file.Files
import java.nio.file.Path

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
    private val pkg = NES("kettle.sample")
    private val resultOfInt =
        Scala3TypeRef(NES("kotlin"), NES("Result"), typeArguments = [Scala3TypeRef.INT])
    private val hostInternalName = JvmInternalName("kettle/sample/BridgeKt")
    private val function1Ref = Scala3TypeRef(
        NES("kotlin.jvm.functions"),
        NES("Function1"),
        typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT],
    )
    private val resultRaiseRef = Scala3TypeRef(NES("arrow.core.raise"), NES("ResultRaise"))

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
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.SUPER,
            JvmInternalName(internalName),
            superName = JvmInternalName("java/lang/Object"),
        )

        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        val access = AccessFlag.PUBLIC or (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
        with(visitMethod(access, NES(methodName), Descriptor(methodDescriptor)).shouldNotBeNull()) {
            visitCode()
            when (Type.getReturnType(methodDescriptor).sort) {
                Type.OBJECT, Type.ARRAY -> {
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ARETURN)
                }

                Type.BOOLEAN -> {
                    visitInsn(Opcode.ICONST_0)
                    visitInsn(Opcode.IRETURN)
                }

                else -> {
                    fail("stubHostBytes: unsupported return type in $methodDescriptor")
                }
            }
            visitMaxs(0, 0)
            visitEnd()
        }

        visitEnd()
        toByteArray()
    }

    private fun facadeUnit(vararg methods: Scala3DefDef): Scala3SourceUnit = Scala3ObjectUnit(
        pkg,
        NES($$"Bridge$package"),
        objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Bridge$package"),
            isSynthetic = true,
            methods = methods.toList(),
            jvmFacadeInternalName = hostInternalName,
        ),
    )

    // ---- allFor: the facade-route DirectBoxBridge entries themselves ----

    @Test
    fun `allFor builds a return-bridged DirectBoxBridge for a top-level function returning Result directly`() {
        val f = Scala3DefDef(
            name = NES("f"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("f") }
        bridge.descriptor shouldEqual Descriptor("(I)Lkotlin/Result;")
        bridge.hostDescriptor shouldEqual Descriptor("(I)Ljava/lang/Object;")
        bridge.returnBridged.shouldBeTrue()
        bridge.paramBridgedIndices.shouldBeEmpty()
        bridge.receiverSource shouldEqual DefaultReceiverSource.NONE
    }

    @Test
    fun `allFor builds a param-bridged DirectBoxBridge for a direct-position Result parameter`() {
        val g = Scala3DefDef(
            name = NES("g"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(NES("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("g") }
        bridge.descriptor shouldEqual Descriptor("(Lkotlin/Result;)Z")
        bridge.hostDescriptor shouldEqual Descriptor("(Ljava/lang/Object;)Z")
        bridge.returnBridged.shouldBeFalse()
        bridge.paramBridgedIndices shouldEqual setOf(0)
        bridge.receiverSource shouldEqual DefaultReceiverSource.NONE
    }

    @Test
    fun `an ordinary function untouched by Result gets no DirectBoxBridge at all`() {
        val plain = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        spec.facade.directBoxBridges.shouldBeEmpty()
    }

    // ---- ModuleFacadeRuntimeBacking: the facade-route bridge method's own exact instruction sequence ----

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact box-impl instruction sequence for the return-only case`() {
        val f = Scala3DefDef(
            name = NES("f"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("f") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val insns = instructionsOf(result.value.moduleBytes, "f", bridge.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ILOAD} 1",
                "INVOKESTATIC ${bridge.hostInternalName}.f${bridge.hostDescriptor}",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact unbox-impl instruction sequence for the parameter-only case`() {
        val g = Scala3DefDef(
            name = NES("g"),
            returnType = Scala3TypeRef.BOOLEAN,
            params = [Scala3Param(NES("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("g") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val insns = instructionsOf(result.value.moduleBytes, "g", bridge.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "INVOKESTATIC ${bridge.hostInternalName}.g${bridge.hostDescriptor}",
                "INSN_${Opcode.IRETURN}",
            )
    }

    // ---- DirectBoxBridgeRuntimeBacking: the root-direct route (a class member method) ----

    @Test
    fun `DirectBoxBridgeRuntimeBacking patches a real root class directly, ALOAD_THIS receiver`() {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = NES("f"),
            descriptor = Descriptor("(I)Lkotlin/Result;"),
            hostInternalName = JvmInternalName("kettle/sample/Container"),
            hostDescriptor = Descriptor("(I)Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = JvmInternalName("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = NES("Container"),
            directBoxBridges = [bridge],
        )
        val hostBytes = stubHostBytes("kettle/sample/Container", "f", "(I)Ljava/lang/Object;", isStatic = false)

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()

        val insns = instructionsOf(result.value.rootBytes, "f", bridge.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.ILOAD} 1",
                "INVOKEVIRTUAL kettle/sample/Container.f(I)Ljava/lang/Object;",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcode.ARETURN}",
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
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.SUPER or AccessFlag.ABSTRACT,
            JvmInternalName(internalName),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitMethod(
            AccessFlag.PUBLIC or AccessFlag.ABSTRACT,
            NES(methodName),
            Descriptor(methodDescriptor),
        ).shouldNotBeNull().visitEnd()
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
            name = NES("f"),
            descriptor = Descriptor("(JLkotlin/Result;)V"),
            hostInternalName = JvmInternalName("kettle/sample/Container"),
            hostDescriptor = Descriptor("(JLjava/lang/Object;)V"),
            returnBridged = false,
            paramBridgedIndices = [1],
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = JvmInternalName("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = NES("Container"),
            directBoxBridges = [bridge],
        )
        val hostBytes = abstractHostBytes("kettle/sample/Container", "f", bridge.hostDescriptor.toString())

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()

        val insns = instructionsOf(result.value.rootBytes, bridge.hostName.toString(), bridge.hostDescriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.LLOAD} 1",
                "VAR_${Opcode.ALOAD} 3",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INVOKEVIRTUAL kettle/sample/Container.f${bridge.descriptor}",
                "INSN_${Opcode.RETURN}",
            )
    }

    @Test
    fun `DirectBoxBridgeRuntimeBacking is skipped, never crashes, when the real host method genuinely does not exist`() {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = NES("f"),
            descriptor = Descriptor("(I)Lkotlin/Result;"),
            hostInternalName = JvmInternalName("kettle/sample/Container"),
            hostDescriptor = Descriptor("(I)Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = JvmInternalName("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = NES("Container"),
            directBoxBridges = [bridge],
        )
        // A host that declares no "f" method at all -- must SKIP, never throw.
        val hostBytes = stubHostBytes("kettle/sample/Container", "somethingElse", "()Z", isStatic = false)

        val result = DirectBoxBridgeRuntimeBacking.apply(spec, hostBytes)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "f"
    }

    // ---- buildDirectBoxBridge: the full leading+own+trailing parameter list, receiver included ----

    @Test
    fun `a Result receiver is part of the bridge descriptor and is unboxed`() {
        val flatMapR = Scala3DefDef(
            name = NES("flatMapR"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(NES("receiver"), resultOfInt),
            params = [Scala3Param(NES("transform"), function1Ref)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(flatMapR),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("flatMapR") }
        bridge.descriptor shouldEqual
            Descriptor("(Lkotlin/Result;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;")
        bridge.hostDescriptor shouldEqual
            Descriptor("(Ljava/lang/Object;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;")
        bridge.paramBridgedIndices shouldEqual setOf(0)
    }

    @Test
    fun `a non-Result receiver of a Result-returning function stays in both descriptors`() {
        // The toResult shape: EagerEffect.toResult() -- a non-Result receiver, a Result return, no own
        // params. Dropping the receiver entirely (the pre-fix bug) produces "()Lkotlin/Result;", which
        // happens to be the real host of a DIFFERENT, zero-arg overload -- a silent miswire, not just a
        // missing bridge.
        val toResultFn = Scala3DefDef(
            name = NES("toResult"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(NES("receiver"), function1Ref),
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(facadeUnit(toResultFn))
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("toResult") }
        bridge.descriptor shouldEqual Descriptor("(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;")
        bridge.hostDescriptor shouldEqual Descriptor("(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;")
        bridge.paramBridgedIndices.shouldBeEmpty()
    }

    @Test
    fun `a context parameter shifts the bridged receiver index`() {
        // The bind shape: context(_: ResultRaise) fun Result.bind(): A -- kotlinc places the context
        // parameter BEFORE the receiver, so the receiver's own bridged index is 1, never 0.
        val bind = Scala3DefDef(
            name = NES("bind"),
            returnType = Scala3TypeRef.INT,
            contextParams = [Scala3Param(NES("raise"), resultRaiseRef)],
            receiverParam = Scala3Param(NES("receiver"), resultOfInt),
            jvmOwnerInternalName = hostInternalName,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(bind),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("bind") }
        bridge.descriptor shouldEqual Descriptor("(Larrow/core/raise/ResultRaise;Lkotlin/Result;)I")
        bridge.hostDescriptor shouldEqual Descriptor("(Larrow/core/raise/ResultRaise;Ljava/lang/Object;)I")
        bridge.paramBridgedIndices shouldEqual setOf(1)
    }

    @Test
    fun `a context parameter shifts a bridged value-parameter index`() {
        val def = Scala3DefDef(
            name = NES("r"),
            returnType = Scala3TypeRef.BOOLEAN,
            contextParams = [Scala3Param(NES("raise"), resultRaiseRef)],
            params = [Scala3Param(NES("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(def),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("r") }
        bridge.descriptor shouldEqual Descriptor("(Larrow/core/raise/ResultRaise;Lkotlin/Result;)Z")
        bridge.hostDescriptor shouldEqual Descriptor("(Larrow/core/raise/ResultRaise;Ljava/lang/Object;)Z")
        bridge.paramBridgedIndices shouldEqual setOf(1)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking unboxes the receiver slot before the static host call`() {
        val flatMapR = Scala3DefDef(
            name = NES("flatMapR"),
            returnType = resultOfInt,
            receiverParam = Scala3Param(NES("receiver"), resultOfInt),
            params = [Scala3Param(NES("transform"), function1Ref)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
            directBridgeReceiver = true,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(flatMapR),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val bridge = spec.facade.directBoxBridges.single { it.name == NES("flatMapR") }
        val hostBytes = stubHostBytes(
            bridge.hostInternalName.toString(),
            bridge.hostName.toString(),
            bridge.hostDescriptor.toString(),
            isStatic = true,
        )

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == bridge.hostInternalName) { hostBytes }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()

        val insns = instructionsOf(result.value.moduleBytes, "flatMapR", bridge.descriptor.toString())
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "VAR_${Opcode.ALOAD} 2",
                "INVOKESTATIC ${bridge.hostInternalName}.flatMapR${bridge.hostDescriptor}",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    // ---- shadowed-forwarder suppression: a bridge that builds suppresses the always-skipping duplicate ----

    @Test
    fun `a successfully bridged def gets no duplicate ordinary forwarder`() {
        val f = Scala3DefDef(
            name = NES("f"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        withClue(
            "f's own Lkotlin/Result;-typed host shape never exists on a kotlinc host -- the bridge already backs it",
        ) {
            spec.facade.forwarders shouldNotHaveForwarderNamed NES("f")
        }
        spec.facade.directBoxBridges.count { it.name == NES("f") } shouldEqual 1
    }

    @Test
    fun `an unbridged ordinary function still gets its forwarder`() {
        val plain = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        spec.facade.forwarders shouldHaveForwarderNamed NES("plain")
    }

    // ---- hardening: suppression must be keyed off a bridge that actually built for THIS def, never off a
    // flag/name shared with an unrelated sibling. ----

    @Test
    fun `suppression is keyed per def -- a sibling with no bridge marker keeps its own forwarder in the same facade`() {
        val f = Scala3DefDef(
            name = NES("f"),
            returnType = resultOfInt,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeReturn = true,
        )
        val plain = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(
                facadeUnit(f, plain),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        withClue(
            "f's bridge built successfully -- its own forwarder stays suppressed",
        ) {
            spec.facade.forwarders shouldNotHaveForwarderNamed NES("f")
        }
        withClue(
            "plain carries no bridge marker at all -- suppression must never reach past f's own def",
        ) {
            spec.facade.forwarders shouldHaveForwarderNamed NES("plain")
        }
        spec.facade.directBoxBridges.count { it.name == NES("f") } shouldEqual 1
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
            NES("scala"),
            NES("Array"),
            typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.INT],
        )
        val broken = Scala3DefDef(
            name = NES("broken"),
            returnType = malformedArray,
            params = [Scala3Param(NES("r"), resultOfInt)],
            jvmOwnerInternalName = hostInternalName,
            directBridgeParamIndices = [0],
        )
        val sibling = Scala3DefDef(
            name = NES("sibling"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = hostInternalName,
        )
        val spec = RuntimeBackingSpec
            .allFor(facadeUnit(broken, sibling))
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        spec.facade.directBoxBridges
            .filter { it.name == NES("broken") }
            .shouldBeEmpty()
        withClue(
            "an unrepresentable def gets no forwarder either -- never a silently wrong one",
        ) {
            spec.facade.forwarders shouldNotHaveForwarderNamed NES("broken")
        }
        spec.facade.forwarders shouldHaveForwarderNamed NES("sibling")
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a DIRECT_BOX_BRIDGE sidecar to DirectBoxBridgeRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = NES("f"),
            descriptor = Descriptor("(I)Lkotlin/Result;"),
            hostInternalName = JvmInternalName("kettle/sample/Container"),
            hostDescriptor = Descriptor("(I)Ljava/lang/Object;"),
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec.DirectBoxBridgeRoot(
            rootInternalName = JvmInternalName("kettle/sample/Container"),
            moduleInternalName = null,
            simpleName = NES("Container"),
            directBoxBridges = [bridge],
        )
        val rootBytes = stubHostBytes("kettle/sample/Container", "f", "(I)Ljava/lang/Object;", isStatic = false)
        val classFile = tempDir.resolve("kettle/sample/Container.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, rootBytes)

        val expected = DirectBoxBridgeRuntimeBacking.apply(spec, rootBytes)
        expected.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val sidecar = tempDir.resolve(
            "kettle/sample/Container.direct_box_bridge.${RuntimeBackingSpec.SIDECAR_EXTENSION}",
        )
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldBeConsumedByPass()
        report.verified.shouldBeEmpty()
        report.backed shouldEqual listOf(classFile)
        report.skipped shouldEqual expected.value.skipped
        Files.readAllBytes(classFile).toList() shouldEqual expected.value.rootBytes.toList()
    }

    @Test
    fun `the sidecar keeps the reified parameters of a bridge`() {
        val bridge = RuntimeBackingSpec.DirectBoxBridge(
            name = NES("both"),
            descriptor = Descriptor("(ILscala/reflect/ClassTag;Lscala/reflect/ClassTag;)I"),
            hostInternalName = hostInternalName,
            hostName = NES("both-abc"),
            hostDescriptor = Descriptor("(I)I"),
            returnBridged = true,
            paramBridgedIndices = [0],
            receiverSource = DefaultReceiverSource.NONE,
            reifiedClassParams = [NES("A"), NES("B")],
            reifiedKTypeParams = [NES("B")],
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = hostInternalName,
            moduleInternalName = JvmInternalName("kettle/sample/BridgeKt$"),
            simpleName = NES("BridgeKt"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                directBoxBridges = [bridge],
            ),
        )

        RuntimeBackingSpec
            .parse(RuntimeBackingSpec.render(spec))
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
            .facade
            .directBoxBridges shouldEqual [bridge]
    }
}
