package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE] spec
 * for an ORDINARY class's member whose parameter erases through a value class
 * ([dev.kettle.model.scala3.Scala3DefDef.valueClassMangledHost], never [dev.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
 * -- that marker is a value class's own member instead). The sidecar round-trips it losslessly, and
 * [ValueClassErasureBridgeRuntimeBacking] patches a plain-named forwarder onto the real, kotlinc-mangled
 * instance method when exactly one candidate matches.
 */
class ValueClassErasureBridgeRuntimeBackingTest {
    private val PKG = "kettle.sample"
    private val D = Scala3TypeRef("scala", "Double")

    private fun rulerUnit(mangled: Boolean, isValueClass: Boolean = false): Scala3SourceUnit {
        val classDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = "Ruler",
            classParent = Scala3TypeRef.OBJECT,
            isValueClass = isValueClass,
            ctorParams = if (isValueClass) listOf(Scala3Param("v", D)) else emptyList(),
            methods = listOf(
                Scala3DefDef(
                    name = "lengthPlusOne",
                    returnType = D,
                    params = listOf(Scala3Param("x", D)),
                    valueClassMangledHost = mangled,
                ),
            ),
        )
        return Scala3SourceUnit(PKG, "Ruler", classDef)
    }

    @Test
    fun `allFor builds one VALUE_CLASS_ERASURE_BRIDGE spec for a valueClassMangledHost member`() {
        val unit = rulerUnit(mangled = true)
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE }
        assertEquals("kettle/sample/Ruler", spec.rootInternalName)
        assertEquals("", spec.moduleInternalName)
        assertEquals(
            listOf(
                RuntimeBackingSpec.ValueClassErasureForwarder("lengthPlusOne", "(D)D", "kettle/sample/Ruler", "lengthPlusOne"),
            ),
            spec.valueClassErasureForwarders,
        )
    }

    @Test
    fun `a member with no value-class erasure gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = false)
        assertNull(RuntimeBackingSpec.allFor(unit).firstOrNull { it.kind == RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE })
    }

    @Test
    fun `the same marked member on a value class root gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = true, isValueClass = true)
        assertNull(RuntimeBackingSpec.allFor(unit).firstOrNull { it.kind == RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE })
    }

    @Test
    fun `a VALUE_CLASS_ERASURE_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE,
            rootInternalName = "kettle/sample/Ruler",
            moduleInternalName = "",
            simpleName = "Ruler",
            valueClassErasureForwarders = listOf(
                RuntimeBackingSpec.ValueClassErasureForwarder("lengthPlusOne", "(D)D", "kettle/sample/Ruler", "lengthPlusOne"),
                RuntimeBackingSpec.ValueClassErasureForwarder("scaled", "(DI)D", "kettle/sample/Ruler", "scaled"),
            ),
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    // ---- ValueClassErasureBridgeRuntimeBacking: synthetic real class files, real ASM resolution ----

    private val ROOT = "kettle/sample/Ruler"

    private fun forwarder(name: String, descriptor: String, hostName: String = name) =
        RuntimeBackingSpec.ValueClassErasureForwarder(name, descriptor, ROOT, hostName)

    private fun specFor(vararg forwarders: RuntimeBackingSpec.ValueClassErasureForwarder) = RuntimeBackingSpec(
        kind = RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE,
        rootInternalName = ROOT,
        moduleInternalName = "",
        simpleName = "Ruler",
        valueClassErasureForwarders = forwarders.toList(),
    )

    private data class StubMethod(val name: String, val descriptor: String, val isStatic: Boolean = false)

    private fun stubReturn(mv: MethodVisitor, returnType: Type) {
        when (returnType.sort) {
            Type.VOID -> mv.visitInsn(Opcodes.RETURN)
            Type.OBJECT, Type.ARRAY -> {
                mv.visitInsn(Opcodes.ACONST_NULL)
                mv.visitInsn(Opcodes.ARETURN)
            }

            Type.LONG -> {
                mv.visitInsn(Opcodes.LCONST_0)
                mv.visitInsn(Opcodes.LRETURN)
            }

            Type.DOUBLE -> {
                mv.visitInsn(Opcodes.DCONST_0)
                mv.visitInsn(Opcodes.DRETURN)
            }

            Type.FLOAT -> {
                mv.visitInsn(Opcodes.FCONST_0)
                mv.visitInsn(Opcodes.FRETURN)
            }

            else -> {
                mv.visitInsn(Opcodes.ICONST_0)
                mv.visitInsn(Opcodes.IRETURN)
            }
        }
    }

    /** A minimal, real, loadable class named [internalName] declaring [fields] (all private instance
     *  fields, descriptor D) and [methods] (each a stub body just returning a zero/null sentinel of its
     *  own return type) -- just enough for [ClassMemberTable.read]/this file's own backing resolution to
     *  see the real declared shape a synthetic root would carry. */
    private fun buildRootBytes(
        internalName: String,
        fields: List<String> = emptyList(),
        methods: List<StubMethod> = emptyList(),
    ): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)

        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        for (field in fields) {
            cw.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, field, "D", null, null)
        }

        for (m in methods) {
            val access = Opcodes.ACC_PUBLIC or (if (m.isStatic) Opcodes.ACC_STATIC else 0)
            val mv = cw.visitMethod(access, m.name, m.descriptor, null, null)
            mv.visitCode()
            stubReturn(mv, Type.getReturnType(m.descriptor))
            mv.visitMaxs(0, 0)
            mv.visitEnd()
        }

        cw.visitEnd()
        return cw.toByteArray()
    }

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

    private fun isStaticMethod(classBytes: ByteArray, methodName: String, methodDescriptor: String): Boolean {
        var static = false
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name == methodName && descriptor == methodDescriptor) {
                        found = true
                        static = access and Opcodes.ACC_STATIC != 0
                    }
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        check(found) { "method $methodName$methodDescriptor not found in patched class" }
        return static
    }

    @Test
    fun `apply patches a plain-named forwarder that INVOKEVIRTUALs the real mangled instance method`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("lengthPlusOne-WBzxQrk", "(D)D")))
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "VAR_${Opcodes.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.lengthPlusOne-WBzxQrk(D)D",
                "INSN_${Opcodes.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D"),
        )
        assertFalse(isStaticMethod(result.value.rootBytes, "lengthPlusOne", "(D)D"))
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
    }

    @Test
    fun `apply patches a forwarder with a trailing non-value-class parameter`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("scaled-Qq1", "(DI)D")))
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("scaled", "(DI)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "VAR_${Opcodes.DLOAD} 1",
                "VAR_${Opcodes.ILOAD} 3",
                "INVOKEVIRTUAL $ROOT.scaled-Qq1(DI)D",
                "INSN_${Opcodes.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "scaled", "(DI)D"),
        )
    }

    @Test
    fun `two candidates is a located skip naming both`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("f-aaa", "(D)D"), StubMethod("f-bbb", "(D)D")),
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("f-aaa"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("f-bbb"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("found 2"), "reason was: ${result.reason}")
    }

    @Test
    fun `zero candidates is a located skip`() {
        val root = buildRootBytes(ROOT)
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("found 0"), "reason was: ${result.reason}")
    }

    @Test
    fun `a member with no value-class erasure in its signature is unaffected -- control`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("plain", "(I)I")))
        val originalPlain = instructionsOf(root, "plain", "(I)I")
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped (plain is not in the spec at all), got $result" }
        assertEquals(originalPlain, instructionsOf(root, "plain", "(I)I"), "plain's own body must stay untouched")
    }

    @Test
    fun `already declared -- a forwarder whose method the root already declares is dropped silently`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(
                // The root already has a REAL instance lengthPlusOne(D)D -- unrelated to the
                // mangled-forwarder shape, a distinguishable stub body so the test can confirm it stays
                // untouched.
                StubMethod("lengthPlusOne", "(D)D"),
                StubMethod("scaled-impl", "(DI)D"),
            ),
        )
        val originalLengthPlusOne = instructionsOf(root, "lengthPlusOne", "(D)D")
        val result = ValueClassErasureBridgeRuntimeBacking.apply(
            specFor(forwarder("lengthPlusOne", "(D)D"), forwarder("scaled", "(DI)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(
            result.value.skipped.isEmpty(),
            "the already-declared forwarder must be dropped silently, not skipped-with-reason: ${result.value.skipped}",
        )
        assertEquals(
            originalLengthPlusOne,
            instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D"),
            "lengthPlusOne's own body must stay untouched",
        )
    }

    // ---- PlainAccessorRuntimeBacking: kotlinc's mangled getter/setter fallback (Task 3) ----

    private fun accessorSpec(name: String, descriptor: String) = RuntimeBackingSpec(
        kind = RuntimeBackingKind.PLAIN_ACCESSORS,
        rootInternalName = ROOT,
        moduleInternalName = "",
        simpleName = "Lazy",
        accessors = listOf(RuntimeBackingSpec.Accessor(name, descriptor)),
    )

    @Test
    fun `PlainAccessor fallback resolves kotlinc's mangled getter when unambiguous`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("getLm-OiqZhf4", "()D")))
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm-OiqZhf4()D",
                "INSN_${Opcodes.DRETURN}",
            ),
            instructionsOf(result.value, "lm", "()D"),
        )
    }

    @Test
    fun `PlainAccessor fallback stays unresolved with two mangled getter candidates`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm-OiqZhf4", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
    }

    @Test
    fun `PlainAccessor fallback prefers an exact getter over a mangled one`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcodes.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm()D",
                "INSN_${Opcodes.DRETURN}",
            ),
            instructionsOf(result.value, "lm", "()D"),
        )
    }
}
