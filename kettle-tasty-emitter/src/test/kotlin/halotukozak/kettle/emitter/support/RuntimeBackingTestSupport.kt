@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.Scala3TastyEmitter
import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyString
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import java.nio.file.Path

fun platformClassLoaderOf(vararg classes: Pair<String, ByteArray>): ClassLoader =
    InMemoryClassLoader(*classes, parent = ClassLoader.getPlatformClassLoader())

fun scalaRuntimeClassLoaderOf(vararg classes: Pair<String, ByteArray>): ClassLoader =
    InMemoryClassLoader(*classes, parent = scalaRuntimeClasspath())

fun writeUnit(tmp: Path, unit: Scala3SourceUnit): Path {
    val outDir = tmp.resolve("dep")
    Scala3TastyEmitter().writeTo(unit, outDir, createRootClassFile = true)
    return outDir
}

fun instructionsOf(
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
            ): MethodVisitor? = ifOrNull(name.toString() == methodName && descriptor.toString() == methodDescriptor) {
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

fun isStaticMethod(
    classBytes: ByteArray,
    methodName: String,
    methodDescriptor: String,
): Boolean {
    var static = false
    var found = false
    ClassReader(classBytes).accept(
        object : ClassVisitor(APIVersion.ASM9) {
            override fun visitMethod(
                access: AccessFlag,
                name: NonEmptyString,
                descriptor: Descriptor,
                signature: String?,
                exceptions: List<NonEmptyString>,
            ): MethodVisitor? {
                if (name.toString() == methodName && descriptor.toString() == methodDescriptor) {
                    found = true
                    static = access.isStatic
                }
                return null
            }
        },
        SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
    )
    withClue("method $methodName$methodDescriptor not found in patched class") { found.shouldBeTrue() }
    return static
}
