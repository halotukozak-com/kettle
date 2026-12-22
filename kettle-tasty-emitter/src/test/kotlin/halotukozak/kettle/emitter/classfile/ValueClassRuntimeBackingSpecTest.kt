@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.support.shouldHaveRootAndModule
import halotukozak.kettle.emitter.testing.shouldBeConsumedByPass
import halotukozak.kettle.emitter.testing.shouldNotHaveForwarderNamed
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * A public-primary-constructor derived value class gets a real `RuntimeBackingSpec.ValueClass` spec whose
 * lone accessor is its underlying field, and [ValueClassRuntimeBacking.apply] patches a companion `apply`
 * whose body `INVOKESTATIC`s the real `constructor-impl` and then `box-impl`. A non-public constructor gets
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

                            override fun visitMethodInsn(
                                opcode: Opcode,
                                owner: JvmInternalName,
                                name: NonEmptyString,
                                descriptor: Descriptor,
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
        spec.shouldHaveRootAndModule("kettle/sample/Meters", "kettle/sample/Meters\$")
        spec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("v"), Descriptor("D")))
    }

    @Test
    fun `the companion's own MODULE_FACADE spec carries no ordinary forwarder for the synthesized apply`() {
        val unit = mapMeters()
        val facade = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        withClue(
            "the synthesized value-class apply must not ALSO be treated as an ordinary companion forwarder",
        ) {
            facade.facade.forwarders shouldNotHaveForwarderNamed NES("apply")
        }
    }

    @Test
    fun `a non-public-constructor value class gets no VALUE_CLASS spec at all`() {
        val unit = mapMeters(KVisibility.PRIVATE)
        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClass>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `ValueClassRuntimeBacking patches a real apply that runs constructor-impl before box-impl`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()

        // The base companion module -- MODULE_FACADE would already have written this before this kind's
        // own sidecar runs; built fresh here with zero members to isolate what THIS augmentation adds.
        val baseModuleBytes = ClassFileEditor
            .moduleClass(spec.moduleInternalName.shouldNotBeNull(), []) {}

        val result = ValueClassRuntimeBacking.apply(spec, baseModuleBytes)
        result.shouldBeInstanceOf<BackingResult.Backed<ValueClassRuntimeBacking.Applied>>()

        val insns = instructionsOf(result.value.moduleBytes, "apply", "(D)Lkettle/sample/Meters;")
        insns shouldEqual
            listOf(
                "VAR_${Opcodes.DLOAD} 1",
                "INVOKESTATIC kettle/sample/Meters.constructor-impl(D)D",
                "INVOKESTATIC kettle/sample/Meters.box-impl(D)Lkettle/sample/Meters;",
                "INSN_${Opcodes.ARETURN}",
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
        spec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("i"), Descriptor("I")))
        val baseModuleBytes = ClassFileEditor
            .moduleClass(spec.moduleInternalName.shouldNotBeNull(), []) {}
        val result = ValueClassRuntimeBacking.apply(spec, baseModuleBytes)
        result.shouldBeInstanceOf<BackingResult.Backed<ValueClassRuntimeBacking.Applied>>()
        instructionsOf(result.value.moduleBytes, "apply", "(I)Lkettle/sample/Outer;") shouldEqual
            listOf(
                "VAR_${Opcodes.ILOAD} 1",
                "INVOKESTATIC kettle/sample/Outer.constructor-impl(I)I",
                "INVOKESTATIC kettle/sample/Outer.box-impl(I)Lkettle/sample/Outer;",
                "INSN_${Opcodes.ARETURN}",
            )
    }

    @Test
    fun `ValueClassRuntimeBacking is skipped, never crashes, when the spec carries the wrong accessor count`() {
        val unit = mapMeters()
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        val bogus = spec.copy(accessors = [])
        val baseModuleBytes = ClassFileEditor
            .moduleClass(spec.moduleInternalName.shouldNotBeNull(), []) {}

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
        withClue("this pin assumes a distinct root and module internal name") {
            spec.rootInternalName shouldNotEqual spec.moduleInternalName
        }
        val moduleInternalName = spec.moduleInternalName.shouldNotBeNull()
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
        expected.shouldBeInstanceOf<BackingResult.Backed<ValueClassRuntimeBacking.Applied>>()

        val sidecar = tempDir.resolve("${spec.rootInternalName}.value_class.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldBeConsumedByPass()
        report.verified.shouldBeEmpty()
        report.backed shouldEqual listOf(moduleClassFile)
        report.skipped.shouldBeEmpty()
        Files.readAllBytes(moduleClassFile).toList() shouldEqual expected.value.moduleBytes.toList()
    }

    companion {
        private val PKG = NES("kettle.sample")
    }
}
