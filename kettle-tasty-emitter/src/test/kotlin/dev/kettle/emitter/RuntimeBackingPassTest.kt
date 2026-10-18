package dev.kettle.emitter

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
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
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

    private val caseClassDef = Scala3ClassDef(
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
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            "kettle/sample/Point",
            null,
            "java/lang/Object",
            null,
        )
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

        val sidecars = Files.walk(tmp).use { stream ->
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

    private val colorSpec = RuntimeBackingSpec(
        kind = RuntimeBackingKind.ENUM,
        rootInternalName = "kettle/sample/Color",
        moduleInternalName = "kettle/sample/Color\$",
        simpleName = "Color",
        entryNames = listOf("RED", "GREEN", "BLUE"),
    )

    /** A kotlinc-shaped stub `Color`: a real `java.lang.Enum<Color>` subclass with RED/GREEN/BLUE constants. */
    private fun stubColorBytes(): ByteArray {
        val internalName = "kettle/sample/Color"
        val descriptor = "L$internalName;"
        val arrayDescriptor = "[$descriptor"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER or Opcodes.ACC_ENUM,
            internalName,
            "Ljava/lang/Enum<L$internalName;>;",
            "java/lang/Enum",
            null,
        )
        val entryNames = listOf("RED", "GREEN", "BLUE")
        entryNames.forEach { name ->
            cw.visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_ENUM,
                name,
                descriptor,
                null,
                null,
            )
        }
        cw.visitField(
            Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC,
            "\$VALUES",
            arrayDescriptor,
            null,
            null,
        )

        val init = cw.visitMethod(Opcodes.ACC_PRIVATE, "<init>", "(Ljava/lang/String;I)V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ALOAD, 1)
        init.visitVarInsn(Opcodes.ILOAD, 2)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val clinit = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        entryNames.forEachIndexed { index, name ->
            clinit.visitTypeInsn(Opcodes.NEW, internalName)
            clinit.visitInsn(Opcodes.DUP)
            clinit.visitLdcInsn(name)
            clinit.visitLdcInsn(index)
            clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, internalName, "<init>", "(Ljava/lang/String;I)V", false)
            clinit.visitFieldInsn(Opcodes.PUTSTATIC, internalName, name, descriptor)
        }
        clinit.visitLdcInsn(entryNames.size)
        clinit.visitTypeInsn(Opcodes.ANEWARRAY, internalName)
        entryNames.forEachIndexed { index, name ->
            clinit.visitInsn(Opcodes.DUP)
            clinit.visitLdcInsn(index)
            clinit.visitFieldInsn(Opcodes.GETSTATIC, internalName, name, descriptor)
            clinit.visitInsn(Opcodes.AASTORE)
        }
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, internalName, "\$VALUES", arrayDescriptor)
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        val values = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "values",
            "()$arrayDescriptor",
            null,
            null,
        )
        values.visitCode()
        values.visitFieldInsn(Opcodes.GETSTATIC, internalName, "\$VALUES", arrayDescriptor)
        values.visitMethodInsn(Opcodes.INVOKEVIRTUAL, arrayDescriptor, "clone", "()Ljava/lang/Object;", false)
        values.visitTypeInsn(Opcodes.CHECKCAST, arrayDescriptor)
        values.visitInsn(Opcodes.ARETURN)
        values.visitMaxs(0, 0)
        values.visitEnd()

        val valueOf = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "valueOf",
            "(Ljava/lang/String;)$descriptor",
            null,
            null,
        )
        valueOf.visitCode()
        valueOf.visitLdcInsn(
            org.objectweb.asm.Type
                .getObjectType(internalName),
        )
        valueOf.visitVarInsn(Opcodes.ALOAD, 0)
        valueOf.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            "java/lang/Enum",
            "valueOf",
            "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;",
            false,
        )
        valueOf.visitTypeInsn(Opcodes.CHECKCAST, internalName)
        valueOf.visitInsn(Opcodes.ARETURN)
        valueOf.visitMaxs(0, 0)
        valueOf.visitEnd()

        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `an ENUM-kind sidecar backs both the root and module class files`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        Files.writeString(tmp.resolve("kettle/sample/Color.kettle-backing"), RuntimeBackingSpec.render(colorSpec))
        Files.write(tmp.resolve("kettle/sample/Color.class"), stubColorBytes())

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(2, report.backed.size, "report was: $report")
        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(Files.exists(tmp.resolve("kettle/sample/Color.kettle-backing")))

        val moduleFacts = ClassFileFacts.read(tmp.resolve("kettle/sample/Color\$.class"))
        assertTrue(moduleFacts.methods.isNotEmpty(), "Color\$ has no methods")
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

    // ---- 08-05: MODULE_FACADE sidecars ----

    private val facadeSpec = RuntimeBackingSpec(
        kind = RuntimeBackingKind.MODULE_FACADE,
        rootInternalName = $$"kettle/sample/Tops$package",
        moduleInternalName = $$"kettle/sample/Tops$package$",
        simpleName = "Tops",
        forwarders = listOf(
            RuntimeBackingSpec.Forwarder(
                name = "greet",
                descriptor = "(Ljava/lang/String;)Ljava/lang/String;",
                hostInternalName = "kettle/sample/TopsKt",
                hostIsStatic = true,
            ),
        ),
    )

    /** kotlinc-shaped stub `TopsKt`: `public static String greet(String)`. */
    private fun stubTopsKtBytes(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            "kettle/sample/TopsKt",
            null,
            "java/lang/Object",
            null,
        )
        val greet = cw.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "greet",
            "(Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        )
        greet.visitCode()
        greet.visitVarInsn(Opcodes.ALOAD, 0)
        greet.visitInsn(Opcodes.ARETURN)
        greet.visitMaxs(0, 0)
        greet.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `a MODULE_FACADE sidecar produces a real module class file and is deleted afterwards`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val sidecarPath = tmp.resolve($$"kettle/sample/Tops$package.kettle-backing")
        Files.writeString(sidecarPath, RuntimeBackingSpec.render(facadeSpec))
        Files.write(tmp.resolve("kettle/sample/TopsKt.class"), stubTopsKtBytes())

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(1, report.backed.size, "report was: $report")
        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(Files.exists(sidecarPath))

        val moduleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Tops$package$.class"))
        assertTrue(moduleFacts.fields.any { it.name == "MODULE\$" }, "no MODULE\$ field: $moduleFacts")
        assertTrue(
            moduleFacts.hasMethod("greet", "(Ljava/lang/String;)Ljava/lang/String;"),
            "no greet forwarder: $moduleFacts",
        )
    }

    @Test
    fun `a MODULE_FACADE sidecar whose host is missing is backed with an empty module and the miss reported`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val sidecarPath = tmp.resolve($$"kettle/sample/Tops$package.kettle-backing")
        Files.writeString(sidecarPath, RuntimeBackingSpec.render(facadeSpec))
        // deliberately do not write kettle/sample/TopsKt.class

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(1, report.backed.size, "the module class itself (with a bare MODULE\$) is still written: $report")
        assertEquals(1, report.skipped.size)
        assertTrue(report.skipped.single().contains("TopsKt"), "reason was: ${report.skipped.single()}")
        assertFalse(Files.exists(sidecarPath))
    }

    // ---- 08-07: two sidecars for one Scala3TastyEmitter.writeTo call (a unit plus its nested case class) ----

    private val nestedLeftSpec = RuntimeBackingSpec(
        kind = RuntimeBackingKind.CASE_CLASS,
        rootInternalName = $$"kettle/sample/Either$Left",
        moduleInternalName = $$"kettle/sample/Either$Left$",
        simpleName = "Left",
        accessors = listOf(RuntimeBackingSpec.Accessor("value", "I")),
    )
    private val nestedRightSpec = nestedLeftSpec.copy(
        rootInternalName = $$"kettle/sample/Either$Right",
        moduleInternalName = $$"kettle/sample/Either$Right$",
        simpleName = "Right",
    )

    /** kotlinc-shaped stub for a nested case class: one private final int field, one `(I)V` constructor. */
    private fun stubNestedCaseBytes(internalName: String): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
        cw.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "value", "I", null, null)
        val init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ILOAD, 1)
        init.visitFieldInsn(Opcodes.PUTFIELD, internalName, "value", "I")
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    @Test
    fun `two nested-case-class sidecars in the same directory are both backed independently`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        Files.writeString(
            tmp.resolve($$"kettle/sample/Either$Left.kettle-backing"),
            RuntimeBackingSpec.render(nestedLeftSpec),
        )
        Files.writeString(
            tmp.resolve($$"kettle/sample/Either$Right.kettle-backing"),
            RuntimeBackingSpec.render(nestedRightSpec),
        )
        Files.write(
            tmp.resolve($$"kettle/sample/Either$Left.class"),
            stubNestedCaseBytes($$"kettle/sample/Either$Left"),
        )
        Files.write(
            tmp.resolve($$"kettle/sample/Either$Right.class"),
            stubNestedCaseBytes($$"kettle/sample/Either$Right"),
        )

        val report = RuntimeBackingPass.run(tmp)

        assertEquals(4, report.backed.size, "report was: $report")
        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(Files.exists(tmp.resolve($$"kettle/sample/Either$Left.kettle-backing")))
        assertFalse(Files.exists(tmp.resolve($$"kettle/sample/Either$Right.kettle-backing")))

        val leftModuleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Either$Left$.class"))
        assertTrue(leftModuleFacts.methods.isNotEmpty(), $$"Either$Left$ has no methods")
        val rightModuleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Either$Right$.class"))
        assertTrue(rightModuleFacts.methods.isNotEmpty(), $$"Either$Right$ has no methods")
    }

    /** kotlinc-shaped JVM 17 `sealed interface`: an interface carrying [permitted] as its `PermittedSubclasses`. */
    private fun sealedInterfaceBytes(internalName: String, permitted: List<String>): ByteArray {
        val cw = ClassWriter(0)
        cw.visit(
            Opcodes.V17,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        permitted.forEach { cw.visitPermittedSubclass(it) }
        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun permittedSubclassesOf(classFile: Path): List<String> {
        val found = mutableListOf<String>()
        ClassReader(Files.readAllBytes(classFile)).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitPermittedSubclass(permittedSubclass: String) {
                    found += permittedSubclass
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `a MODULE_FACADE implementing a JVM-sealed interface is added to its PermittedSubclasses`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val dotSpec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.MODULE_FACADE,
            rootInternalName = "kettle/sample/Dot",
            moduleInternalName = $$"kettle/sample/Dot$",
            simpleName = "Dot",
            interfaceInternalNames = listOf("kettle/sample/Shape"),
        )
        Files.writeString(tmp.resolve("kettle/sample/Dot.kettle-backing"), RuntimeBackingSpec.render(dotSpec))
        val shapeClassFile = tmp.resolve("kettle/sample/Shape.class")
        Files.write(
            shapeClassFile,
            sealedInterfaceBytes("kettle/sample/Shape", listOf("kettle/sample/Dot", "kettle/sample/Line")),
        )

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertEquals(
            listOf("kettle/sample/Dot", "kettle/sample/Line", $$"kettle/sample/Dot$"),
            permittedSubclassesOf(shapeClassFile),
        )
        assertTrue(shapeClassFile in report.backed, "the patched interface must be reported backed: $report")

        // The JVM itself enforces PermittedSubclasses when it defines the implementing class.
        java.net.URLClassLoader(arrayOf(tmp.toUri().toURL()), null).use { loader ->
            Class.forName($$"kettle.sample.Dot$", false, loader)
        }
    }
}
