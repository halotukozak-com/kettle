package dev.kettle.emitter

import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingPass
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ClassFileFacts
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [RuntimeBackingPass] — the sidecar-driven post-compile step wired into [TastyAttributionPass] —
 * unit level, no kotlinc: a hand-written `.kettle-backing` sidecar plus a kotlinc-shaped stub `.class`.
 */
class RuntimeBackingPassTest {
    private val pkg = "kettle.sample"

    private val caseClassDef =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = "Point",
            classParent = Scala3TypeRef.OBJECT,
            isCase = true,
            ctorParams = listOf(Scala3Param("x", Scala3TypeRef.INT), Scala3Param("y", Scala3TypeRef.INT)),
            caseAccessors = listOf(Scala3ValDef("x", Scala3TypeRef.INT), Scala3ValDef("y", Scala3TypeRef.INT)),
        )
    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = "Point")
    private val caseUnit = Scala3SourceUnit(pkg, "Point", caseClassDef, caseObjectDef)

    /** kotlinc-shaped stub `Point`: private final int x, y; public <init>(II)V; public getX()I/getY()I. */
    private fun stubPointBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, "kettle/sample/Point", null, "java/lang/Object", null)
        cw.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "x", "I", null, null)
        cw.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "y", "I", null, null)
        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(II)V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ILOAD, 1)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "x", "I")
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ILOAD, 2)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "y", "I")
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun writeFixture(tmp: Path) {
        Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)
        Files.write(tmp.resolve("kettle/sample/Point.class"), stubPointBytes())
    }

    @Test
    fun `run backs the root and module class files and deletes the sidecar`(
        @TempDir tmp: Path,
    ) {
        writeFixture(tmp)

        val report = TastyAttributionPass.run(tmp)

        assertEquals(2, report.runtimeBacking.backed.size, "report was: $report")
        assertTrue(report.runtimeBacking.skipped.isEmpty(), "unexpected skips: ${report.runtimeBacking.skipped}")

        val sidecars =
            Files.walk(tmp).use { stream ->
                stream.filter { it.toString().endsWith(".kettle-backing") }.toList()
            }
        assertTrue(sidecars.isEmpty(), "sidecar(s) remained: $sidecars")

        val moduleFacts = ClassFileFacts.read(tmp.resolve("kettle/sample/Point\$.class"))
        assertTrue(moduleFacts.methods.isNotEmpty(), "Point\$ has no methods")

        val classBytes = Files.readAllBytes(tmp.resolve("kettle/sample/Point.class"))
        assertTrue(String(classBytes, Charsets.ISO_8859_1).contains("TASTY"), "attribution did not survive backing")
    }

    @Test
    fun `running twice leaves both class files byte-identical`(
        @TempDir tmp: Path,
    ) {
        writeFixture(tmp)

        TastyAttributionPass.run(tmp)
        val rootAfterFirst = Files.readAllBytes(tmp.resolve("kettle/sample/Point.class"))
        val moduleAfterFirst = Files.readAllBytes(tmp.resolve("kettle/sample/Point\$.class"))

        val second = TastyAttributionPass.run(tmp)

        assertEquals(0, second.runtimeBacking.backed.size, "second run should back nothing new: $second")
        assertArrayEquals(rootAfterFirst, Files.readAllBytes(tmp.resolve("kettle/sample/Point.class")))
        assertArrayEquals(moduleAfterFirst, Files.readAllBytes(tmp.resolve("kettle/sample/Point\$.class")))
    }

    @Test
    fun `an ENUM-kind sidecar yields exactly one skipped entry mentioning 04-12`(
        @TempDir tmp: Path,
    ) {
        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.ENUM,
                rootInternalName = "kettle/sample/Color",
                moduleInternalName = "kettle/sample/Color\$",
                simpleName = "Color",
                entryNames = listOf("RED", "GREEN", "BLUE"),
            )
        Files.createDirectories(tmp.resolve("kettle/sample"))
        Files.writeString(tmp.resolve("kettle/sample/Color.kettle-backing"), RuntimeBackingSpec.render(spec))
        Files.write(
            tmp.resolve("kettle/sample/Color.class"),
            KettleClassFileWriter.emptyClass("kettle/sample/Color"),
        )

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(0, report.backed.size)
        assertEquals(1, report.skipped.size, "report was: $report")
        assertTrue(report.skipped.single().contains("04-12"), "reason was: ${report.skipped.single()}")
        assertFalse(Files.exists(tmp.resolve("kettle/sample/Color.kettle-backing")))
    }

    @Test
    fun `a missing root class file is reported skipped and the sidecar is still deleted`(
        @TempDir tmp: Path,
    ) {
        Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)
        // deliberately do not write kettle/sample/Point.class

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(0, report.backed.size)
        assertEquals(1, report.skipped.size)
        assertTrue(report.skipped.single().contains("Point.class not found"), "reason was: ${report.skipped.single()}")
        assertFalse(Files.exists(tmp.resolve("kettle/sample/Point.kettle-backing")))
    }

    @Test
    fun `run on a nonexistent directory returns an empty report rather than throwing`(
        @TempDir tmp: Path,
    ) {
        val report = RuntimeBackingPass.run(tmp.resolve("does/not/exist"))
        assertEquals(0, report.backed.size)
        assertTrue(report.skipped.isEmpty())
    }
}
