package dev.kettle.emitter.classfile

import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.util.Name
import dev.kettle.util.ifOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * A public-primary-constructor derived value class gets a real `RuntimeBackingSpec.ValueClass` spec whose
 * lone accessor is its underlying field, and [ValueClassRuntimeBacking.apply] patches a companion `apply`
 * whose body `INVOKESTATIC`s the real `box-impl` and returns directly. A non-public constructor gets
 * neither the spec nor the method.
 */
class ValueClassRuntimeBackingSpecTest {
    private val PKG = "kettle.sample"

    private fun mapMeters(visibility: KVisibility = KVisibility.PUBLIC): Scala3SourceUnit {
        val meters =
            KClassDecl(
                packageName = PKG,
                simpleName = "Meters",
                shape = KPlainClass(isValueClass = true),
                primaryConstructorVisibility = visibility,
                primaryConstructorParams = listOf(KValueParam("v", KTypeRef("kotlin", "Double"))),
            )
        val file = KFileDecl(PKG, Name("Meters.kt"), classes = listOf(meters))
        val mapped = KModule(listOf(file)).mapped()
        return mapped.units.single().unit
    }

    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String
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
                            val op = if (opcode == Opcodes.INVOKESTATIC) "INVOKESTATIC" else "OP_$opcode"
                            insns += "$op $owner.$name$descriptor"
                        }
                    }
                }
            },
            0,
        )
        return insns
    }

    @Test
    fun `allFor builds a VALUE_CLASS spec with the underlying field as its lone accessor`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        assertEquals("kettle/sample/Meters", spec.rootInternalName)
        assertEquals("kettle/sample/Meters\$", spec.moduleInternalName)
        assertEquals(listOf(RuntimeBackingSpec.Accessor("v", "D")), spec.accessors)
    }

    @Test
    fun `the companion's own MODULE_FACADE spec carries no ordinary forwarder for the synthesized apply`() {
        val unit = mapMeters()
        val facade = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        assertTrue(
            facade.facade.forwarders.none { it.name == "apply" },
            "the synthesized value-class apply must not ALSO be treated as an ordinary companion forwarder: " +
                facade.facade.forwarders,
        )
    }

    @Test
    fun `a non-public-constructor value class gets no VALUE_CLASS spec at all`() {
        val unit = mapMeters(KVisibility.INTERNAL)
        assertNull(RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().firstOrNull())
    }

    @Test
    fun `ValueClassRuntimeBacking patches a real apply that INVOKESTATICs box-impl and returns directly`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()

        // The base companion module -- MODULE_FACADE would already have written this before this kind's
        // own sidecar runs; built fresh here with zero members to isolate what THIS augmentation adds.
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName, emptyList()) {}

        val result = ValueClassRuntimeBacking.apply(spec, baseModuleBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }

        val insns = instructionsOf(result.value.moduleBytes, "apply", "(D)Lkettle/sample/Meters;")
        assertEquals(
            listOf(
                "VAR_${Opcodes.DLOAD} 1",
                "INVOKESTATIC kettle/sample/Meters.box-impl(D)Lkettle/sample/Meters;",
                "INSN_${Opcodes.ARETURN}",
            ),
            insns,
        )
    }

    private fun mapNestedOuter(): Scala3SourceUnit {
        val inner = KTypeRef(PKG, "Inner", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "Int"))
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(isValueClass = true),
                primaryConstructorParams = listOf(KValueParam("i", inner)),
            )
        return KModule(listOf(KFileDecl(PKG, Name("Outer.kt"), classes = listOf(outer))))
            .mapped()
            .units
            .single()
            .unit
    }

    @Test
    fun `a nested value class's VALUE_CLASS spec and patched apply use the chain's flattened root type`() {
        val spec = RuntimeBackingSpec
            .allFor(
                mapNestedOuter(),
            ).filterIsInstance<RuntimeBackingSpec.ValueClass>()
            .single()
        assertEquals(listOf(RuntimeBackingSpec.Accessor("i", "I")), spec.accessors)
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName, emptyList()) {}
        val result = ValueClassRuntimeBacking.apply(spec, baseModuleBytes)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcodes.ILOAD} 1",
                "INVOKESTATIC kettle/sample/Outer.box-impl(I)Lkettle/sample/Outer;",
                "INSN_${Opcodes.ARETURN}",
            ),
            instructionsOf(result.value.moduleBytes, "apply", "(I)Lkettle/sample/Outer;"),
        )
    }

    @Test
    fun `ValueClassRuntimeBacking is skipped, never crashes, when the spec carries the wrong accessor count`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        val bogus = spec.copy(accessors = emptyList())
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName, emptyList()) {}

        val result = ValueClassRuntimeBacking.apply(bogus, baseModuleBytes)
        assertTrue(result is BackingResult.Skipped, "expected Skipped, got $result")
        assertFalse((result as BackingResult.Skipped).reason.isBlank())
    }
}
