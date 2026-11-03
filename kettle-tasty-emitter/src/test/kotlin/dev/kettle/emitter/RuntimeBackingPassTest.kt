package dev.kettle.emitter

import org.objectweb.asm.ClassWriter
import dev.kettle.emitter.classfile.RuntimeBackingPass
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.emitter.classfile.render
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [RuntimeBackingPass] — the sidecar-driven post-compile step wired into [TastyAttributionPass] —
 * unit level, no kotlinc: a hand-written `.kettle-backing` sidecar plus a kotlinc-shaped stub `.class`.
 */
class RuntimeBackingPassTest {
    private val pkg = Name("kettle.sample")

    private val caseClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = Name("Point"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(
            caseAccessors = [Scala3ValDef(Name("x"), Scala3TypeRef.INT), Scala3ValDef(Name("y"), Scala3TypeRef.INT)],
        ),
        ctorParams = [Scala3Param(Name("x"), Scala3TypeRef.INT), Scala3Param(Name("y"), Scala3TypeRef.INT)],
    )
    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = Name("Point"))
    private val caseUnit = Scala3SourceUnit(pkg, Name("Point"), caseClassDef, caseObjectDef)

    /** kotlinc-shaped stub `Point`: private final int x, y; public <init>(II)V; public getX()I/getY()I. */
    private fun stubPointBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Point",
                null,
                "java/lang/Object",
                null,
            )
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "x", "I", null, null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "y", "I", null, null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(II)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "x", "I")
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ILOAD, 2)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "y", "I")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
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

    private val colorSpec = RuntimeBackingSpec.EnumClass(
        rootInternalName = Name("kettle/sample/Color"),
        moduleInternalName = Name("kettle/sample/Color\$"),
        simpleName = Name("Color"),
        entryNames = ["RED", "GREEN", "BLUE"],
    )

    /** A kotlinc-shaped stub `Color`: a real `java.lang.Enum<Color>` subclass with RED/GREEN/BLUE constants. */
    private fun stubColorBytes(): ByteArray {
        val internalName = "kettle/sample/Color"
        val descriptor = "L$internalName;"
        val arrayDescriptor = "[$descriptor"
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER or Opcodes.ACC_ENUM,
                internalName,
                "Ljava/lang/Enum<L$internalName;>;",
                "java/lang/Enum",
                null,
            )
            val entryNames = ["RED", "GREEN", "BLUE"]
            entryNames.forEach { name ->
                visitField(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_ENUM,
                    name,
                    descriptor,
                    null,
                    null,
                )
            }
            visitField(
                Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC,
                "\$VALUES",
                arrayDescriptor,
                null,
                null,
            )

            with(visitMethod(Opcodes.ACC_PRIVATE, "<init>", "(Ljava/lang/String;I)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitVarInsn(Opcodes.ILOAD, 2)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
                visitCode()
                entryNames.forEachIndexed { index, name ->
                    visitTypeInsn(Opcodes.NEW, internalName)
                    visitInsn(Opcodes.DUP)
                    visitLdcInsn(name)
                    visitLdcInsn(index)
                    visitMethodInsn(Opcodes.INVOKESPECIAL, internalName, "<init>", "(Ljava/lang/String;I)V", false)
                    visitFieldInsn(Opcodes.PUTSTATIC, internalName, name, descriptor)
                }
                visitLdcInsn(entryNames.size)
                visitTypeInsn(Opcodes.ANEWARRAY, internalName)
                entryNames.forEachIndexed { index, name ->
                    visitInsn(Opcodes.DUP)
                    visitLdcInsn(index)
                    visitFieldInsn(Opcodes.GETSTATIC, internalName, name, descriptor)
                    visitInsn(Opcodes.AASTORE)
                }
                visitFieldInsn(Opcodes.PUTSTATIC, internalName, "\$VALUES", arrayDescriptor)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "values",
                    "()$arrayDescriptor",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitFieldInsn(Opcodes.GETSTATIC, internalName, "\$VALUES", arrayDescriptor)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, arrayDescriptor, "clone", "()Ljava/lang/Object;", false)
                visitTypeInsn(Opcodes.CHECKCAST, arrayDescriptor)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    "valueOf",
                    "(Ljava/lang/String;)$descriptor",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitLdcInsn(
                    org.objectweb.asm.Type
                        .getObjectType(internalName),
                )
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    "java/lang/Enum",
                    "valueOf",
                    "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;",
                    false,
                )
                visitTypeInsn(Opcodes.CHECKCAST, internalName)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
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

    private val facadeSpec = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = Name($$"kettle/sample/Tops$package"),
        moduleInternalName = Name($$"kettle/sample/Tops$package$"),
        simpleName = Name("Tops"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = Name("greet"),
                    descriptor = Name("(Ljava/lang/String;)Ljava/lang/String;"),
                    hostInternalName = Name("kettle/sample/TopsKt"),
                    hostIsStatic = true,
                ),
            ],
            defaultForwarders = [],
        ),
    )

    /** kotlinc-shaped stub `TopsKt`: `public static String greet(String)`. */
    private fun stubTopsKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
                "kettle/sample/TopsKt",
                null,
                "java/lang/Object",
                null,
            )
            with(
                visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                    "greet",
                    "(Ljava/lang/String;)Ljava/lang/String;",
                    null,
                    null,
                ),
            ) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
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

    private val nestedLeftSpec = RuntimeBackingSpec.CaseClass(
        rootInternalName = Name($$"kettle/sample/Either$Left"),
        moduleInternalName = Name($$"kettle/sample/Either$Left$"),
        simpleName = Name("Left"),
        accessors = [RuntimeBackingSpec.Accessor(Name("value"), Name("I"))],
    )
    private val nestedRightSpec = nestedLeftSpec.copy(
        rootInternalName = Name($$"kettle/sample/Either$Right"),
        moduleInternalName = Name($$"kettle/sample/Either$Right$"),
        simpleName = Name("Right"),
    )

    /** kotlinc-shaped stub for a nested case class: one private final int field, one `(I)V` constructor. */
    private fun stubNestedCaseBytes(internalName: String): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "value", "I", null, null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitFieldInsn(Opcodes.PUTFIELD, internalName, "value", "I")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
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
    private fun sealedInterfaceBytes(internalName: String, permitted: List<String>): ByteArray = with(ClassWriter(0)) {
        visit(
            Opcodes.V17,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        permitted.forEach { visitPermittedSubclass(it) }
        visitEnd()
        toByteArray()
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
        val dotSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = Name("kettle/sample/Dot"),
            moduleInternalName = Name($$"kettle/sample/Dot$"),
            simpleName = Name("Dot"),
            interfaceInternalNames = [Name("kettle/sample/Shape")],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        Files.writeString(tmp.resolve("kettle/sample/Dot.kettle-backing"), RuntimeBackingSpec.render(dotSpec))
        val shapeClassFile = tmp.resolve("kettle/sample/Shape.class")
        Files.write(
            shapeClassFile,
            sealedInterfaceBytes("kettle/sample/Shape", ["kettle/sample/Dot", "kettle/sample/Line"]),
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

    // ---- inherited-final accessor collisions: a subclass may not re-declare a method its own
    // ---- superclass chain already declares ACC_FINAL, or the JVM refuses to link it at all. ----

    /** One field declaration for [buildClass]. */
    private data class FieldSpec(
        val access: Int,
        val name: String,
        val descriptor: String
    )

    /** One method declaration for [buildClass]: a null [body] declares the method ABSTRACT (no Code
     *  attribute at all); otherwise [body] emits instructions onto the bound [org.objectweb.asm.MethodVisitor]
     *  receiver between a `visitCode()`/`visitMaxs(0, 0)` pair. */
    private data class MethodSpec(
        val access: Int,
        val name: String,
        val descriptor: String,
        val body: (org.objectweb.asm.MethodVisitor.() -> Unit)? = null,
    )

    /** Builds a minimal class from [internalName]/[superName]/[access] plus [fields] and [methods], in the
     *  same `COMPUTE_FRAMES`/`COMPUTE_MAXS`/`Opcodes.V1_8` style as [stubPointBytes]. */
    private fun buildClass(
        internalName: String,
        superName: String,
        access: Int = Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
        fields: List<FieldSpec> = [],
        methods: List<MethodSpec> = [],
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(Opcodes.V1_8, access, internalName, null, superName, null)
        for (field in fields) visitField(field.access, field.name, field.descriptor, null, null)
        for (methodSpec in methods) {
            with(visitMethod(methodSpec.access, methodSpec.name, methodSpec.descriptor, null, null)) {
                if (methodSpec.body == null) {
                    visitEnd()
                } else {
                    visitCode()
                    methodSpec.body.invoke(this)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
        }
        visitEnd()
        toByteArray()
    }

    /** `<init>()V` calling [superInternalName]'s own no-arg `<init>()V`. */
    private fun noArgCtorCalling(superInternalName: String): MethodSpec =
        MethodSpec(Opcodes.ACC_PUBLIC, "<init>", "()V") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
        }

    /** `<init>(I)V` calling [superInternalName]'s own no-arg `<init>()V`, then storing the single `int`
     *  argument into [internalName]'s own `size:I` field — the shape kotlinc compiles for a constructor
     *  `val size: Int` property. */
    private fun intFieldCtorCalling(internalName: String, superInternalName: String): MethodSpec =
        MethodSpec(Opcodes.ACC_PUBLIC, "<init>", "(I)V") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, "<init>", "()V", false)
            visitVarInsn(Opcodes.ALOAD, 0)
            visitVarInsn(Opcodes.ILOAD, 1)
            visitFieldInsn(Opcodes.PUTFIELD, internalName, "size", "I")
            visitInsn(Opcodes.RETURN)
        }

    /** `public getSize()I` returning [internalName]'s own `size:I` field — the real JVM accessor a
     *  kotlinc-compiled `val size: Int` property gets, which [PlainAccessorRuntimeBacking] then wraps with
     *  a bare `size()I` Scala-callable accessor, UNLESS an ancestor already bridges that exact name and
     *  descriptor as `final` -- the collision this whole test group pins. */
    private fun getSizeReturningField(internalName: String): MethodSpec =
        MethodSpec(Opcodes.ACC_PUBLIC, "getSize", "()I") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitFieldInsn(Opcodes.GETFIELD, internalName, "size", "I")
            visitInsn(Opcodes.IRETURN)
        }

    /** A Java-interop bridge method `size()I` that dispatches virtually to `getSize()I` -- kotlinc's own
     *  real compiled shape for a class exposing a `getSize`-backed property as the plain JavaBean `size()`
     *  name too (the measured real-world case: `kotlin.collections.AbstractMutableList.size()I` calling its
     *  own abstract `getSize()I`). [final] controls whether the JVM forbids a subclass from re-declaring
     *  this exact name+descriptor; [private] controls whether a subclass re-declaring it is even a
     *  collision in the first place (a private method is never inherited, so never blocks a subclass). */
    private fun sizeBridge(
        declaringInternalName: String,
        final: Boolean,
        private: Boolean = false
    ): MethodSpec {
        var access = Opcodes.ACC_PUBLIC
        if (final) access = access or Opcodes.ACC_FINAL
        if (private) access = (access and Opcodes.ACC_PUBLIC.inv()) or Opcodes.ACC_PRIVATE
        return MethodSpec(access, "size", "()I") {
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, declaringInternalName, "getSize", "()I", false)
            visitInsn(Opcodes.IRETURN)
        }
    }

    private fun declaresMethod(
        classFile: Path,
        name: String,
        descriptor: String
    ): Boolean = ClassFileFacts.read(classFile).hasMethod(name, descriptor)

    private fun writeClass(
        tmp: Path,
        internalName: String,
        bytes: ByteArray
    ) {
        val path = tmp.resolve("$internalName.class")
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
    }

    private fun writeSidecar(tmp: Path, spec: RuntimeBackingSpec) {
        val path = tmp.resolve("${spec.rootInternalName}.kettle-backing")
        Files.createDirectories(path.parent)
        Files.writeString(path, RuntimeBackingSpec.render(spec))
    }

    /** Constructs `kettle.sample.Leaf` with [arg] via reflection in an isolated classloader over [tmp], and
     *  invokes its `size()` method reflectively — proving the inherited `final` bridge really dispatches, at
     *  real JVM link and call time, to the subclass's own `getSize()` override. */
    private fun loadLeafAndInvokeSize(tmp: Path, arg: Int): Int {
        java.net.URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader()).use { loader ->
            val leafClass = Class.forName("kettle.sample.Leaf", true, loader)
            val instance = leafClass.getConstructor(Int::class.javaPrimitiveType).newInstance(arg)
            return leafClass.getMethod("size").invoke(instance) as Int
        }
    }

    private fun leafAccessorSpec(isMutable: Boolean = false) = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = Name("kettle/sample/Leaf"),
        moduleInternalName = null,
        simpleName = Name("Leaf"),
        accessors = [RuntimeBackingSpec.Accessor(Name("size"), Name("I"), isMutable = isMutable)],
    )

    @Test
    fun `an accessor already bridged final by the direct superclass is not re-declared and the class still loads`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(
            declaresMethod(tmp.resolve("kettle/sample/Leaf.class"), "size", "()I"),
            "Leaf must not re-declare the ancestor's final size()I bridge",
        )
        assertEquals(7, loadLeafAndInvokeSize(tmp, 7))
    }

    @Test
    fun `a final bridge two superclasses up is also honoured`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Root",
            buildClass(
                "kettle/sample/Root",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Root", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Mid",
            buildClass(
                "kettle/sample/Mid",
                "kettle/sample/Root",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [noArgCtorCalling("kettle/sample/Root")],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Mid",
                fields = [FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Mid"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(
            declaresMethod(tmp.resolve("kettle/sample/Leaf.class"), "size", "()I"),
            "Leaf must not re-declare a final size()I bridge two superclasses up",
        )
        assertEquals(7, loadLeafAndInvokeSize(tmp, 7))
    }

    @Test
    fun `a non-final inherited method of the same name still gets the accessor`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = false),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertTrue(
            declaresMethod(tmp.resolve("kettle/sample/Leaf.class"), "size", "()I"),
            "a non-final same-name ancestor method is not a real collision; Leaf keeps its own accessor",
        )
    }

    @Test
    fun `a private final inherited method does not block the accessor`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "()I") {
                        visitLdcInsn(0)
                        visitInsn(Opcodes.IRETURN)
                    },
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I")],
                methods = [intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base")],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertTrue(
            declaresMethod(tmp.resolve("kettle/sample/Leaf.class"), "size", "()I"),
            "a private ancestor method is never inherited, so it never blocks the accessor",
        )
    }

    @Test
    fun `only the bridged accessor is dropped when a class has several`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [
                    FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I"),
                    FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "label", "Ljava/lang/String;"),
                ],
                methods = [
                    MethodSpec(Opcodes.ACC_PUBLIC, "<init>", "(ILjava/lang/String;)V") {
                        visitVarInsn(Opcodes.ALOAD, 0)
                        visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/sample/Base", "<init>", "()V", false)
                        visitVarInsn(Opcodes.ALOAD, 0)
                        visitVarInsn(Opcodes.ILOAD, 1)
                        visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Leaf", "size", "I")
                        visitVarInsn(Opcodes.ALOAD, 0)
                        visitVarInsn(Opcodes.ALOAD, 2)
                        visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Leaf", "label", "Ljava/lang/String;")
                        visitInsn(Opcodes.RETURN)
                    },
                    getSizeReturningField("kettle/sample/Leaf"),
                    MethodSpec(Opcodes.ACC_PUBLIC, "getLabel", "()Ljava/lang/String;") {
                        visitVarInsn(Opcodes.ALOAD, 0)
                        visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/Leaf", "label", "Ljava/lang/String;")
                        visitInsn(Opcodes.ARETURN)
                    },
                ],
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.PlainAccessors(
                rootInternalName = Name("kettle/sample/Leaf"),
                moduleInternalName = null,
                simpleName = Name("Leaf"),
                accessors = [
                    RuntimeBackingSpec.Accessor(Name("size"), Name("I")),
                    RuntimeBackingSpec.Accessor(Name("label"), Name("Ljava/lang/String;")),
                ],
            ),
        )

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        val leafClassFile = tmp.resolve("kettle/sample/Leaf.class")
        assertTrue(
            declaresMethod(leafClassFile, "label", "()Ljava/lang/String;"),
            "label()Ljava/lang/String; must still be backed",
        )
        assertFalse(
            declaresMethod(leafClassFile, "size", "()I"),
            "size()I must be dropped, the other accessor must not be",
        )
    }

    @Test
    fun `a mutable bridged property keeps its Scala setter`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(Opcodes.ACC_PRIVATE, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec(isMutable = true))

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        val leafClassFile = tmp.resolve("kettle/sample/Leaf.class")
        assertTrue(
            declaresMethod(leafClassFile, "size_\$eq", "(I)V"),
            $$"the mutable setter size_$eq(I)V must still be backed",
        )
        assertFalse(declaresMethod(leafClassFile, "size", "()I"), "size()I must still be dropped")

        java.net.URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader()).use { loader ->
            Class.forName("kettle.sample.Leaf", true, loader)
        }
    }

    @Test
    fun `an unreadable superclass leaves today's behaviour unchanged`(
        @TempDir tmp: Path,
    ) {
        // deliberately do not write kettle/sample/Missing.class
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Missing",
                fields = listOf(FieldSpec(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "size", "I")),
                methods = listOf(
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Missing"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ),
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertTrue(
            declaresMethod(tmp.resolve("kettle/sample/Leaf.class"), "size", "()I"),
            "an unreadable ancestor cannot be proven to collide, so today's behaviour (write the accessor) stays",
        )
    }
}
