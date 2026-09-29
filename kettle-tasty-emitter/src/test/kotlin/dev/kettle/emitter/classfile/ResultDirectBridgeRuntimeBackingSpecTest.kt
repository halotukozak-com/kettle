package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * `RuntimeBackingSpec.allFor` builds a real [RuntimeBackingSpec.ResultDirectBridge] for a top-level function
 * carrying `resultBridgeReturn`/`resultBridgeParamIndices` (facade route -- lands on the SAME `MODULE_FACADE`
 * spec `facadeForwarders`'s ordinary forwarders already builds), and [ModuleFacadeRuntimeBacking]/
 * [ResultDirectBridgeRuntimeBacking] patch a real bridge method whose exact instruction sequence
 * `unbox-impl`s each marked parameter before the real, bare-`Object`-descriptor host call and `box-impl`s
 * its raw return. Mirrors `RuntimeBackingSpecTest.kt`'s own convention of building the `Scala3ObjectDef`
 * directly (with `jvmOwnerInternalName`/`jvmFacadeInternalName` populated), the same shape
 * `KotlinToScala3Mapper.mapFile` produces.
 */
class ResultDirectBridgeRuntimeBackingSpecTest {
    private val pkg = "kettle.sample"
    private val resultOfInt = Scala3TypeRef("kotlin", "Result", typeArguments = listOf(Scala3TypeRef("scala", "Int")))
    private val hostInternalName = "kettle/sample/BridgeKt"

    private fun instructionsOf(classBytes: ByteArray, methodName: String, methodDescriptor: String): List<String> {
        val insns = mutableListOf<String>()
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

    /** A minimal, loadable class declaring one method under [methodName]/[methodDescriptor] (returning a
     *  fixed sentinel value matching its own return type) -- just enough for [verify] to accept it as the
     *  real, bare-Object-descriptor host [ResultDirectBridgeRuntimeBacking]/[ModuleFacadeRuntimeBacking]
     *  bridge through to. */
    private fun stubHostBytes(
        internalName: String,
        methodName: String,
        methodDescriptor: String,
        isStatic: Boolean,
    ): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val access = Opcodes.ACC_PUBLIC or (if (isStatic) Opcodes.ACC_STATIC else 0)
        val mv = cw.visitMethod(access, methodName, methodDescriptor, null, null)
        mv.visitCode()
        when (Type.getReturnType(methodDescriptor).sort) {
            Type.OBJECT, Type.ARRAY -> {
                mv.visitInsn(Opcodes.ACONST_NULL)
                mv.visitInsn(Opcodes.ARETURN)
            }

            Type.BOOLEAN -> {
                mv.visitInsn(Opcodes.ICONST_0)
                mv.visitInsn(Opcodes.IRETURN)
            }

            else -> error("stubHostBytes: unsupported return type in $methodDescriptor")
        }
        mv.visitMaxs(0, 0)
        mv.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun facadeUnit(vararg methods: Scala3DefDef): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = "Bridge\$package",
            isSynthetic = true,
            methods = methods.toList(),
            jvmFacadeInternalName = hostInternalName,
        )
        return Scala3SourceUnit(pkg, "Bridge\$package", objectDef = objectDef)
    }

    // ---- allFor: the facade-route ResultDirectBridge entries themselves ----

    @Test
    fun `allFor builds a return-bridged ResultDirectBridge for a top-level function returning Result directly`() {
        val f = Scala3DefDef(
            name = "f",
            returnType = resultOfInt,
            params = listOf(Scala3Param("x", Scala3TypeRef("scala", "Int"))),
            jvmOwnerInternalName = hostInternalName,
            jvmOwnerIsStatic = true,
            resultBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val bridge = spec.resultDirectBridges.single { it.name == "f" }
        assertEquals("(I)Lkotlin/Result;", bridge.descriptor)
        assertEquals("(I)Ljava/lang/Object;", bridge.hostDescriptor)
        assertTrue(bridge.returnBridged)
        assertTrue(bridge.paramBridgedIndices.isEmpty())
        assertEquals(DefaultReceiverSource.NONE, bridge.receiverSource)
    }

    @Test
    fun `allFor builds a param-bridged ResultDirectBridge for a direct-position Result parameter`() {
        val g = Scala3DefDef(
            name = "g",
            returnType = Scala3TypeRef("scala", "Boolean"),
            params = listOf(Scala3Param("r", resultOfInt)),
            jvmOwnerInternalName = hostInternalName,
            jvmOwnerIsStatic = true,
            resultBridgeParamIndices = setOf(0),
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val bridge = spec.resultDirectBridges.single { it.name == "g" }
        assertEquals("(Lkotlin/Result;)Z", bridge.descriptor)
        assertEquals("(Ljava/lang/Object;)Z", bridge.hostDescriptor)
        assertFalse(bridge.returnBridged)
        assertEquals(setOf(0), bridge.paramBridgedIndices)
        assertEquals(DefaultReceiverSource.NONE, bridge.receiverSource)
    }

    @Test
    fun `an ordinary function untouched by Result gets no ResultDirectBridge at all`() {
        val plain = Scala3DefDef(
            name = "plain",
            returnType = Scala3TypeRef("scala", "Int"),
            params = listOf(Scala3Param("x", Scala3TypeRef("scala", "Int"))),
            jvmOwnerInternalName = hostInternalName,
            jvmOwnerIsStatic = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(plain)).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        assertTrue(spec.resultDirectBridges.isEmpty())
    }

    // ---- ModuleFacadeRuntimeBacking: the facade-route bridge method's own exact instruction sequence ----

    @Test
    fun `ModuleFacadeRuntimeBacking emits the exact box-impl instruction sequence for the return-only case`() {
        val f = Scala3DefDef(
            name = "f",
            returnType = resultOfInt,
            params = listOf(Scala3Param("x", Scala3TypeRef("scala", "Int"))),
            jvmOwnerInternalName = hostInternalName,
            jvmOwnerIsStatic = true,
            resultBridgeReturn = true,
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(f)).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val bridge = spec.resultDirectBridges.single { it.name == "f" }
        val hostBytes = stubHostBytes(bridge.hostInternalName, bridge.hostName, bridge.hostDescriptor, isStatic = true)

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == bridge.hostInternalName) hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "f", bridge.descriptor)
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
            name = "g",
            returnType = Scala3TypeRef("scala", "Boolean"),
            params = listOf(Scala3Param("r", resultOfInt)),
            jvmOwnerInternalName = hostInternalName,
            jvmOwnerIsStatic = true,
            resultBridgeParamIndices = setOf(0),
        )
        val spec = RuntimeBackingSpec.allFor(facadeUnit(g)).single { it.kind == RuntimeBackingKind.MODULE_FACADE }
        val bridge = spec.resultDirectBridges.single { it.name == "g" }
        val hostBytes = stubHostBytes(bridge.hostInternalName, bridge.hostName, bridge.hostDescriptor, isStatic = true)

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            if (host == bridge.hostInternalName) hostBytes else null
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "g", bridge.descriptor)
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

    // ---- ResultDirectBridgeRuntimeBacking: the root-direct route (a class member method) ----

    @Test
    fun `ResultDirectBridgeRuntimeBacking patches a real root class directly, ALOAD_THIS receiver`() {
        val bridge = RuntimeBackingSpec.ResultDirectBridge(
            name = "f",
            descriptor = "(I)Lkotlin/Result;",
            hostInternalName = "kettle/sample/Container",
            hostDescriptor = "(I)Ljava/lang/Object;",
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.RESULT_DIRECT_BRIDGE,
            rootInternalName = "kettle/sample/Container",
            moduleInternalName = "",
            simpleName = "Container",
            resultDirectBridges = listOf(bridge),
        )
        val hostBytes = stubHostBytes("kettle/sample/Container", "f", "(I)Ljava/lang/Object;", isStatic = false)

        val result = ResultDirectBridgeRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")

        val insns = instructionsOf(result.value.rootBytes, "f", bridge.descriptor)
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

    @Test
    fun `ResultDirectBridgeRuntimeBacking is skipped, never crashes, when the real host method genuinely does not exist`() {
        val bridge = RuntimeBackingSpec.ResultDirectBridge(
            name = "f",
            descriptor = "(I)Lkotlin/Result;",
            hostInternalName = "kettle/sample/Container",
            hostDescriptor = "(I)Ljava/lang/Object;",
            returnBridged = true,
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
        )
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.RESULT_DIRECT_BRIDGE,
            rootInternalName = "kettle/sample/Container",
            moduleInternalName = "",
            simpleName = "Container",
            resultDirectBridges = listOf(bridge),
        )
        // A host that declares no "f" method at all -- must SKIP, never throw.
        val hostBytes = stubHostBytes("kettle/sample/Container", "somethingElse", "()Z", isStatic = false)

        val result = ResultDirectBridgeRuntimeBacking.apply(spec, hostBytes)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("f"), "reason was: ${result.reason}")
    }
}
