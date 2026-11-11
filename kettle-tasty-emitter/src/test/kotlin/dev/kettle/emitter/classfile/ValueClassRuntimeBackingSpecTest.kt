@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.APIVersion
import dev.kettle.emitter.asm.AccessFlag
import dev.kettle.emitter.asm.ClassReader
import dev.kettle.emitter.asm.ClassVisitor
import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * A public-primary-constructor derived value class gets a real `RuntimeBackingSpec.ValueClass` spec whose
 * lone accessor is its underlying field, and [ValueClassRuntimeBacking.apply] patches a companion `apply`
 * whose body `INVOKESTATIC`s the real `box-impl` and returns directly. A non-public constructor gets
 * neither the spec nor the method.
 */
class ValueClassRuntimeBackingSpecTest {
    private fun mapMeters(visibility: KVisibility = KVisibility.PUBLIC): Scala3SourceUnit {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = visibility,
            primaryConstructorParams = [KValueParam(NES("v"), KTypeRef.DOUBLE)],
        )
        val file = KFileDecl(PKG, NES("Meters.kt"), classes = [meters])
        val mapped = KModule([file]).mapped()
        return mapped.units.single().unit
    }

    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<String> {
        val insns = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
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

                            override fun visitMethodInsn(
                                opcode: Opcode,
                                owner: NonEmptyString,
                                name: NonEmptyString,
                                descriptor: NonEmptyString,
                                isInterface: Boolean,
                            ) {
                                val op = if (opcode == Opcode.INVOKESTATIC) "INVOKESTATIC" else "OP_$opcode"
                                insns += "$op $owner.$name$descriptor"
                            }
                        }
                    }
            },
        )
        return insns
    }

    @Test
    fun `allFor builds a VALUE_CLASS spec with the underlying field as its lone accessor`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        assertEquals("kettle/sample/Meters", spec.rootInternalName.toString())
        assertEquals("kettle/sample/Meters\$", spec.moduleInternalName?.toString())
        assertEquals(listOf(RuntimeBackingSpec.Accessor(NES("v"), NES("D"))), spec.accessors)
    }

    @Test
    fun `the companion's own MODULE_FACADE spec carries no ordinary forwarder for the synthesized apply`() {
        val unit = mapMeters()
        val facade = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        withClue(
            "the synthesized value-class apply must not ALSO be treated as an ordinary companion forwarder",
        ) {
            facade.facade.forwarders.filter { it.name == NES("apply") }.shouldBeEmpty()
        }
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
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName!!, []) {}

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
        val inner = KTypeRef(PKG, NES("Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = [KValueParam(NES("i"), inner)],
        )
        return KModule([KFileDecl(PKG, NES("Outer.kt"), classes = [outer])])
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
        assertEquals(listOf(RuntimeBackingSpec.Accessor(NES("i"), NES("I"))), spec.accessors)
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName!!, []) {}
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
        val bogus = spec.copy(accessors = [])
        val baseModuleBytes = ClassFileEditor.moduleClass(spec.moduleInternalName!!, []) {}

        val result = ValueClassRuntimeBacking.apply(bogus, baseModuleBytes)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason.shouldNotBeBlank()
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a VALUE_CLASS sidecar to ValueClassRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        check(spec.rootInternalName != spec.moduleInternalName) {
            "this pin assumes a distinct root and module internal name; got ${spec.rootInternalName}"
        }
        val moduleInternalName = requireNotNull(spec.moduleInternalName)
        val moduleBytes = ClassFileEditor.moduleClass(moduleInternalName, []) {}
        val moduleClassFile = tempDir.resolve("$moduleInternalName.class")
        Files.createDirectories(moduleClassFile.parent)
        Files.write(moduleClassFile, moduleBytes)

        // run() requires the root class file to exist even though this kind never reads it.
        val rootBytes = ClassFileEditor.moduleClass(spec.rootInternalName, []) {}
        val rootClassFile = tempDir.resolve("${spec.rootInternalName}.class")
        Files.createDirectories(rootClassFile.parent)
        Files.write(rootClassFile, rootBytes)

        val expected = ValueClassRuntimeBacking.apply(spec, moduleBytes)
        check(expected is BackingResult.Backed) { "expected Backed, got $expected" }

        val sidecar = tempDir.resolve("${spec.rootInternalName}.value_class.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        withClue("the sidecar must be deleted after the pass runs") { sidecar.shouldNotExist() }
        report.verified.shouldBeEmpty()
        assertEquals(listOf(moduleClassFile), report.backed)
        assertEquals(emptyList<String>(), report.skipped)
        assertArrayEquals(expected.value.moduleBytes, Files.readAllBytes(moduleClassFile))
    }

    companion {
        private val PKG = NES("kettle.sample")
    }
}
