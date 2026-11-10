package dev.kettle.plugin

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.compilePlainFixtureJar
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import dev.kettle.util.ZipFile

/**
 * Real-bytecode proof of which dispatch instruction the derived module class emits for a plain Kotlin
 * `object`'s `@JvmStatic val`: `INVOKESTATIC`, never a `GETSTATIC INSTANCE` read. The end-to-end forwarding
 * behaviour of the same fixture through both derivation routes lives in the `jvmstatic-ir-plugin` and
 * `jvmstatic-derived-jar` plugin-derive fixture folders.
 */
class JvmStaticObjectMemberAcceptanceTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE = """
            package kettle.jvmstatic

            object Registry {
                @JvmStatic val answer: Int = 42
                @JvmStatic val greeting: String get() = "hello"
                val plain: Int = 7
            }

            class Holder {
                companion object {
                    @JvmStatic val shared: String = "companion"
                }
            }
            """

    }

    private fun deriveRegistryJar(tmp: Path): DerivedJarAssembler.DerivedJar {
        val plainJar = compilePlainFixtureJar(tmp, "Registry.kt", FIXTURE, jarName = "jvmstatic-fixture.jar")
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [kotlinStdlibJar],
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("jvmstatic-derived.jar"),
        )
        println("[JvmStaticObjectMemberAcceptanceTest] derived.skipped = ${derived.skipped}")
        println(
            "[JvmStaticObjectMemberAcceptanceTest] derived.report.runtimeBacking.skipped = ${derived.report.runtimeBacking.skipped}",
        )
        return derived
    }

    private fun readMethodStaticness(bytes: ByteArray): Map<String, Boolean> {
        val methods = mutableMapOf<String, Boolean>()
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    methods["$name$descriptor"] = (access and Opcodes.ACC_STATIC) != 0
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return methods
    }

    private data class Insn(
        val opcode: Int,
        val owner: String,
        val name: String,
        val descriptor: String,
    )

    /** Every `visitMethodInsn`/`visitFieldInsn` a real compiled method named [methodName] contains, in
     *  order -- enough to distinguish an `INVOKESTATIC ... getAnswer` dispatch from a `GETSTATIC ...
     *  INSTANCE; INVOKEVIRTUAL` one, without needing full bytecode disassembly. */
    private fun readMethodInstructions(bytes: ByteArray, methodName: String): List<Insn> {
        val insns = mutableListOf<Insn>()
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name != methodName) return null
                    return object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            owner: String,
                            name: String,
                            descriptor: String,
                            isInterface: Boolean,
                        ) {
                            insns += Insn(opcode, owner, name, descriptor)
                        }

                        override fun visitFieldInsn(
                            opcode: Int,
                            owner: String,
                            name: String,
                            descriptor: String,
                        ) {
                            insns += Insn(opcode, owner, name, descriptor)
                        }
                    }
                }
            },
            ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return insns
    }

    private fun readJarEntryBytes(jar: Path, entryName: String): ByteArray =
        ZipFile(jar.toFile()).getBytes(entryName) ?: error("$entryName not found in $jar")

    @Test
    fun `the derived module class's answer forwarder is INVOKESTATIC, never GETSTATIC INSTANCE`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveRegistryJar(tmp)
        val moduleBytes = readJarEntryBytes(derived.jar, "kettle/jvmstatic/Registry$.class")
        val moduleMethods = readMethodStaticness(moduleBytes)
        assertTrue(
            moduleMethods.keys.any { it.startsWith("answer(") },
            $$"expected Registry$.class to declare an 'answer' forwarder; got: $${moduleMethods.keys.sorted()}",
        )

        val insns = readMethodInstructions(moduleBytes, "answer")
        assertTrue(
            insns.any {
                it.opcode == Opcodes.INVOKESTATIC && it.owner == "kettle/jvmstatic/Registry" &&
                    it.name == "getAnswer"
            },
            "expected an INVOKESTATIC kettle/jvmstatic/Registry.getAnswer dispatch; got: $insns",
        )
        assertFalse(
            insns.any { it.opcode == Opcodes.GETSTATIC && it.name == "INSTANCE" },
            "must NOT read a non-existent GETSTATIC kettle/jvmstatic/Registry.INSTANCE field; got: $insns",
        )
    }
}
