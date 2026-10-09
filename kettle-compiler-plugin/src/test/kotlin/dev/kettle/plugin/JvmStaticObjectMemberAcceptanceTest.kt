package dev.kettle.plugin

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.applyStdlibClasspathOverride
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Real-JVM acceptance evidence that a plain Kotlin `object`'s `@JvmStatic val` (a bare static getter with
 * no instance twin) forwards correctly through both front-end paths -- the IR plugin path (Task 1) and the
 * metadata/derived-jar path (Task 2) -- plus a real-bytecode proof of which dispatch instruction the
 * derived module class actually emits (Task 3). A companion's own `@JvmStatic val` (`Holder.shared`) is
 * carried along as a regression control: its instance-dispatch forwarder must stay unchanged.
 */
class JvmStaticObjectMemberAcceptanceTest {
    private companion object {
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

        //language=Scala
        const val CONSUMER = """
            package kettle.consumer.jvmstatic
            import kettle.jvmstatic.{Registry, Holder}

            object Consumer:
              def run: String = s"${'$'}{Registry.answer}|${'$'}{Registry.greeting}|${'$'}{Registry.plain}|${'$'}{Holder.shared}"
            """
    }

    /** Compiles [FIXTURE] with a plain kctfork `KotlinCompilation` -- no `KettlePluginRegistrar` attached --
     *  and re-jars the output deterministically (sorted entries, `ZipEntry.time = 0L`), mirroring
     *  `PerUnitEmissionRobustnessTest.compileFixtureJar`'s idiom. This is the input the metadata/derived-jar
     *  path derives from, exactly as a real published Kotlin jar would be. */
    private fun compilePlainFixtureJar(tmp: Path): Path {
        val compilation = KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Registry.kt", FIXTURE.trimIndent()))
            compilerPluginRegistrars = emptyList()
            applyStdlibClasspathOverride()
            messageOutputStream = ByteArrayOutputStream()
            workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
            jvmTarget = "21"
        }
        val result = compilation.compile()
        check(result.exitCode == KotlinCompilation.ExitCode.OK) {
            "JvmStatic object-member fixture did not compile: ${result.messages}"
        }
        val classesDir = result.outputDirectory.toPath()
        val out = tmp.resolve("jvmstatic-fixture.jar")
        val names = Files.walk(classesDir).use { s ->
            s
                .filter { Files.isRegularFile(it) }
                .map { classesDir.relativize(it).toString().replace('\\', '/') }
                .sorted()
                .toList()
        }
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in names) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(Files.readAllBytes(classesDir.resolve(name)))
                zos.closeEntry()
            }
        }
        return out
    }

    private fun deriveRegistryJar(tmp: Path): DerivedJarAssembler.DerivedJar {
        val plainJar = compilePlainFixtureJar(tmp)
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("jvmstatic-derived.jar"),
        )
        println("[JvmStaticObjectMemberAcceptanceTest] derived.skipped = ${derived.skipped}")
        println("[JvmStaticObjectMemberAcceptanceTest] derived.report.runtimeBacking.skipped = ${derived.report.runtimeBacking.skipped}")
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

    private data class Insn(val opcode: Int, val owner: String, val name: String, val descriptor: String)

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

                        override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) {
                            insns += Insn(opcode, owner, name, descriptor)
                        }
                    }
                }
            },
            ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return insns
    }

    private fun readJarEntryBytes(jar: Path, entryName: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(entryName) ?: error("$entryName not found in $jar")
        zip.getInputStream(entry).use { it.readBytes() }
    }

    // ------------------------------------------------------------------------------------------------------
    // IR plugin path (Task 1)
    // ------------------------------------------------------------------------------------------------------

    @Test
    fun `the IR plugin path forwards a plain object's JvmStatic val with zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Registry.kt" to FIXTURE.trimIndent())
        val registrySkips = out.attribution.runtimeBacking.skipped.filter { "kettle/jvmstatic/Registry" in it }
        assertTrue(registrySkips.isEmpty(), "expected zero Registry runtime-backing skips; got:\n$registrySkips")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("Consumer.scala" to CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "Registry/Holder consumer must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.jvmstatic.Consumer",
            "run",
        )
        assertEquals("42|hello|7|companion", result)
    }

    // ------------------------------------------------------------------------------------------------------
    // Metadata / derived-jar path (Task 2)
    // ------------------------------------------------------------------------------------------------------

    @Test
    fun `the metadata path forwards a plain object's JvmStatic val with zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveRegistryJar(tmp)
        val registrySkips = derived.report.runtimeBacking.skipped.filter { "kettle/jvmstatic/Registry" in it }
        assertTrue(registrySkips.isEmpty(), "expected zero Registry runtime-backing skips; got:\n$registrySkips")

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("Consumer.scala" to CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = listOf(derived.jar, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "Registry/Holder consumer must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, derived.jar, kotlinStdlibJar),
            "kettle.consumer.jvmstatic.Consumer",
            "run",
        )
        assertEquals("42|hello|7|companion", result)
    }

    // ------------------------------------------------------------------------------------------------------
    // Real-bytecode proof (Task 3): the derived module class dispatches through INVOKESTATIC, never
    // GETSTATIC INSTANCE.
    // ------------------------------------------------------------------------------------------------------

    @Test
    fun `the derived module class's answer forwarder is INVOKESTATIC, never GETSTATIC INSTANCE`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveRegistryJar(tmp)
        val moduleBytes = readJarEntryBytes(derived.jar, "kettle/jvmstatic/Registry\$.class")
        val moduleMethods = readMethodStaticness(moduleBytes)
        assertTrue(
            moduleMethods.keys.any { it.startsWith("answer(") },
            "expected Registry\$.class to declare an 'answer' forwarder; got: ${moduleMethods.keys.sorted()}",
        )

        val insns = readMethodInstructions(moduleBytes, "answer")
        assertTrue(
            insns.any { it.opcode == Opcodes.INVOKESTATIC && it.owner == "kettle/jvmstatic/Registry" && it.name == "getAnswer" },
            "expected an INVOKESTATIC kettle/jvmstatic/Registry.getAnswer dispatch; got: $insns",
        )
        assertFalse(
            insns.any { it.opcode == Opcodes.GETSTATIC && it.name == "INSTANCE" },
            "must NOT read a non-existent GETSTATIC kettle/jvmstatic/Registry.INSTANCE field; got: $insns",
        )
    }
}
