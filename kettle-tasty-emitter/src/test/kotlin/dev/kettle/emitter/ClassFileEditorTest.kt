package dev.kettle.emitter

import org.objectweb.asm.ClassWriter
import dev.kettle.emitter.classfile.ClassFileEditor
import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [ClassFileEditor] — the only file in Kettle allowed to import `org.objectweb.asm` — proving it
 * produces bytecode that a real JVM loads, verifies, and executes, including a branching method (the
 * `COMPUTE_FRAMES` proof) and a module class with a working `MODULE$`.
 */
class ClassFileEditorTest {
    private fun load(
        tmp: Path,
        internalName: String,
        bytes: ByteArray,
    ): Class<*> {
        val classFile = tmp.resolve("$internalName.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, bytes)
        val loader = URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())
        return Class.forName(internalName.replace('/', '.'), true, loader)
    }

    private fun answerBody(value: Int): MethodVisitor.() -> Unit = {
        visitIntInsn(Opcodes.BIPUSH, value)
        visitInsn(Opcodes.IRETURN)
    }

    @Test
    fun `augmenting a class adds interfaces and methods and keeps the originals`() {
        val base = KettleClassFileWriter.emptyClass(Name("kettle/fixture/Widget"))

        val augmented = ClassFileEditor.augment(base, addInterfaces = [Name("java/io/Serializable")]) {
            method(Name("answer"), Name("()I"), body = answerBody(42))
        }

        val facts = ClassFileFacts.read(augmented)
        assertEquals("kettle/fixture/Widget", facts.internalName)
        assertEquals("java/lang/Object", facts.superName)
        assertTrue("java/io/Serializable" in facts.interfaces)
        assertTrue(facts.hasMethod("answer", "()I"))
    }

    @Test
    fun `augment is idempotent by declared-member set`() {
        val base = KettleClassFileWriter.emptyClass(Name("kettle/fixture/Widget"))
        var secondCallEmittedNew = true

        val once = ClassFileEditor.augment(base) {
            method(Name("answer"), Name("()I"), body = answerBody(42))
        }
        val twice = ClassFileEditor.augment(once) {
            secondCallEmittedNew = method(Name("answer"), Name("()I"), body = answerBody(42))
        }

        assertFalse(secondCallEmittedNew, "re-augmenting with the same member must not emit it again")
        assertEquals(ClassFileFacts.read(once).methodSignatures, ClassFileFacts.read(twice).methodSignatures)
    }

    @Test
    fun `a module class exposes a non-null MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassFileEditor.moduleClass(Name("kettle/fixture/Widget$"), []) {}

        val loaded = load(tmp, "kettle/fixture/Widget$", bytes)
        val moduleField = loaded.getField("MODULE$")
        assertNotNull(moduleField.get(null))
    }

    /** Writes every entry of [classes] under [tmp], then loads [targetInternalName] through a single
     *  shared [URLClassLoader] -- lets a multi-class fixture (a real parent plus a real singleton plus
     *  the emitted facade) resolve each other by ordinary lazy classloading. */
    private fun loadAll(
        tmp: Path,
        classes: Map<String, ByteArray>,
        targetInternalName: String
    ): Class<*> {
        for ((internalName, bytes) in classes) {
            val classFile = tmp.resolve("$internalName.class")
            Files.createDirectories(classFile.parent)
            Files.write(classFile, bytes)
        }
        val loader = URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())
        return Class.forName(targetInternalName.replace('/', '.'), true, loader)
    }

    /** `kettle/fixture/Base` -- real `java/lang/Object` parent with a real 2-arg-only `<init>`, mirroring
     *  `BiDiLensSpec`'s own real shape: a `describe()` reading both fields, and a public static
     *  `access$getN$p` bridge onto its own private `n` field, mirroring
     *  `BiDiLensSpec.access$getSet$p(BiDiLensSpec)` exactly (a parent-typed static bridge, callable with a
     *  subclass instance). `tag` is left package-visible rather than private, the simpler of the two
     *  options this plan allows, since `Host.getTag()` reads it directly. */
    private fun baseFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/fixture/Base", null, "java/lang/Object", null)
        writer.visitField(Opcodes.ACC_FINAL, "tag", "Ljava/lang/String;", null, null)
        writer.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "n", "I", null, null)

        val init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;I)V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ALOAD, 1)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/fixture/Base", "tag", "Ljava/lang/String;")
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ILOAD, 2)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/fixture/Base", "n", "I")
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val describe = writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "describe",
            "()Ljava/lang/String;",
            null,
            null,
        )
        describe.visitCode()
        describe.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
        describe.visitInsn(Opcodes.DUP)
        describe.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
        describe.visitVarInsn(Opcodes.ALOAD, 0)
        describe.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/Base", "tag", "Ljava/lang/String;")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitLdcInsn("/")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitVarInsn(Opcodes.ALOAD, 0)
        describe.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/Base", "n", "I")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(I)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "toString",
            "()Ljava/lang/String;",
            false,
        )
        describe.visitInsn(Opcodes.ARETURN)
        describe.visitMaxs(0, 0)
        describe.visitEnd()

        val accessor = writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            $$"access$getN$p",
            "(Lkettle/fixture/Base;)I",
            null,
            null,
        )
        accessor.visitCode()
        accessor.visitVarInsn(Opcodes.ALOAD, 0)
        accessor.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/Base", "n", "I")
        accessor.visitInsn(Opcodes.IRETURN)
        accessor.visitMaxs(0, 0)
        accessor.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    /** `kettle/fixture/Host` -- the real singleton fronting [baseFixtureBytes]'s parent, mirroring
     *  `Query.INSTANCE`: a private no-arg `<init>` that calls the real 2-arg `super(...)`, a `<clinit>`
     *  assigning `INSTANCE`, and a real, accessible `getTag()` reading the inherited field. */
    private fun hostFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "kettle/fixture/Host",
            null,
            "kettle/fixture/Base",
            null,
        )
        writer.visitField(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "INSTANCE",
            "Lkettle/fixture/Host;",
            null,
            null,
        )

        val init = writer.visitMethod(Opcodes.ACC_PRIVATE, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitLdcInsn("real-tag")
        init.visitIntInsn(Opcodes.BIPUSH, 7)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/fixture/Base", "<init>", "(Ljava/lang/String;I)V", false)
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val getTag = writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "getTag",
            "()Ljava/lang/String;",
            null,
            null,
        )
        getTag.visitCode()
        getTag.visitVarInsn(Opcodes.ALOAD, 0)
        getTag.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/Base", "tag", "Ljava/lang/String;")
        getTag.visitInsn(Opcodes.ARETURN)
        getTag.visitMaxs(0, 0)
        getTag.visitEnd()

        val clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        clinit.visitTypeInsn(Opcodes.NEW, "kettle/fixture/Host")
        clinit.visitInsn(Opcodes.DUP)
        clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/fixture/Host", "<init>", "()V", false)
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, "kettle/fixture/Host", "INSTANCE", "Lkettle/fixture/Host;")
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    /** A synthetic `kotlin/jvm/internal/DefaultConstructorMarker` (so this test needs no kotlin-stdlib on
     *  its classpath) plus a `kettle/fixture/MarkerBase` whose ONLY constructor takes one -- the exact
     *  shape [ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC] names. Returns marker bytes to base bytes. */
    private fun markerFixtureBytes(): Pair<ByteArray, ByteArray> {
        val markerWriter = ClassWriter(ClassWriter.COMPUTE_MAXS)
        markerWriter.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "kotlin/jvm/internal/DefaultConstructorMarker",
            null,
            "java/lang/Object",
            null,
        )
        val markerInit = markerWriter.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
        markerInit.visitCode()
        markerInit.visitVarInsn(Opcodes.ALOAD, 0)
        markerInit.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        markerInit.visitInsn(Opcodes.RETURN)
        markerInit.visitMaxs(0, 0)
        markerInit.visitEnd()
        markerWriter.visitEnd()

        val baseWriter = ClassWriter(ClassWriter.COMPUTE_MAXS)
        baseWriter.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/fixture/MarkerBase", null, "java/lang/Object", null)
        val baseInit = baseWriter.visitMethod(
            Opcodes.ACC_PUBLIC,
            "<init>",
            "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V",
            null,
            null,
        )
        baseInit.visitCode()
        baseInit.visitVarInsn(Opcodes.ALOAD, 0)
        baseInit.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        baseInit.visitInsn(Opcodes.RETURN)
        baseInit.visitMaxs(0, 0)
        baseInit.visitEnd()
        baseWriter.visitEnd()

        return markerWriter.toByteArray() to baseWriter.toByteArray()
    }

    @Test
    fun `a module class can extend a parent whose only constructor takes real arguments`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassFileEditor.moduleClass(
            Name("kettle/fixture/Host$"),
            interfaces = [],
            superInternalName = Name("kettle/fixture/Base"),
            superInitDescriptor = Name("(Ljava/lang/String;I)V"),
            superInitArgs = [
                ClassFileEditor.SuperCtorArg.HostGetter(Name("kettle/fixture/Host"), Name("getTag"), Name("Ljava/lang/String;")),
                ClassFileEditor.SuperCtorArg.HostStaticAccessor(
                    hostInternalName = Name("kettle/fixture/Host"),
                    ownerInternalName = Name("kettle/fixture/Base"),
                    accessorName = Name($$"access$getN$p"),
                    paramInternalName = Name("kettle/fixture/Base"),
                    descriptor = Name("I"),
                ),
            ],
        ) {}

        assertEquals("kettle/fixture/Base", ClassFileFacts.read(bytes).superName)

        val loaded = loadAll(
            tmp,
            mapOf(
                "kettle/fixture/Base" to baseFixtureBytes(),
                "kettle/fixture/Host" to hostFixtureBytes(),
                "kettle/fixture/Host$" to bytes,
            ),
            "kettle/fixture/Host$",
        )
        val module = loaded.getField("MODULE$").get(null)
        assertNotNull(module)

        val hostClass = Class.forName("kettle.fixture.Host", true, loaded.classLoader)
        val hostInstance = hostClass.getField("INSTANCE").get(null)

        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = loaded.getMethod("describe").invoke(module)
        assertEquals("real-tag/7", describeOnHost)
        assertEquals(
            describeOnHost,
            describeOnModule,
            "the facade's inherited state must be a real copy of the host's, not a fabricated value",
        )
    }

    @Test
    fun `a super-init argument plan that does not match the super constructor descriptor is refused, never emitted`() {
        assertThrows(IllegalArgumentException::class.java) {
            ClassFileEditor.moduleClass(
                Name("kettle/fixture/Host$"),
                interfaces = [],
                superInternalName = Name("kettle/fixture/Base"),
                superInitDescriptor = Name("(Ljava/lang/String;I)V"),
                superInitArgs = [
                    ClassFileEditor.SuperCtorArg.HostGetter(Name("kettle/fixture/Host"), Name("getTag"), Name("Ljava/lang/String;")),
                ],
            ) {}
        }

        assertThrows(IllegalArgumentException::class.java) {
            ClassFileEditor.moduleClass(
                Name("kettle/fixture/Host$"),
                interfaces = [],
                superInternalName = Name("kettle/fixture/Base"),
                superInitDescriptor = Name("(Ljava/lang/String;I)V"),
                superInitArgs = [
                    ClassFileEditor.SuperCtorArg.HostGetter(Name("kettle/fixture/Host"), Name("getTag"), Name("Ljava/lang/String;")),
                    ClassFileEditor.SuperCtorArg.HostGetter(Name("kettle/fixture/Host"), Name("getTag"), Name("Ljava/lang/String;")),
                ],
            ) {}
        }
    }

    @Test
    fun `the DefaultConstructorMarker super-init shape still emits and loads`(
        @TempDir tmp: Path,
    ) {
        val (markerBytes, markerBaseBytes) = markerFixtureBytes()

        val bytes = ClassFileEditor.moduleClass(
            Name("kettle/fixture/MarkerHost$"),
            interfaces = [],
            superInternalName = Name("kettle/fixture/MarkerBase"),
            superInitDescriptor = Name(ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC),
            superInitArgs = [
                ClassFileEditor.SuperCtorArg.ConstNull(
                    Name(ClassFileEditor.DEFAULT_CONSTRUCTOR_MARKER_DESC.removePrefix("(").removeSuffix(")V")),
                ),
            ],
        ) {}

        assertEquals("kettle/fixture/MarkerBase", ClassFileFacts.read(bytes).superName)

        val loaded = loadAll(
            tmp,
            mapOf(
                "kotlin/jvm/internal/DefaultConstructorMarker" to markerBytes,
                "kettle/fixture/MarkerBase" to markerBaseBytes,
                "kettle/fixture/MarkerHost$" to bytes,
            ),
            "kettle/fixture/MarkerHost$",
        )
        assertNotNull(loaded.getField("MODULE$").get(null))
    }

    /** `kettle/fixture/PrivBase` -- mirrors `BiDiPathLensSpec`'s real shape: a package-visible `tag` field
     *  plus a PRIVATE `sink` field with NO getter and NO `access$` bridge -- the exact zero-accessible-
     *  candidate shape [ClassFileEditor.SuperCtorArg.HostPrivateField] exists to read around. */
    private fun privBaseFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/fixture/PrivBase", null, "java/lang/Object", null)
        writer.visitField(Opcodes.ACC_FINAL, "tag", "Ljava/lang/String;", null, null)
        writer.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "sink", "Ljava/util/List;", null, null)

        val init = writer.visitMethod(
            Opcodes.ACC_PUBLIC,
            "<init>",
            "(Ljava/lang/String;Ljava/util/List;)V",
            null,
            null,
        )
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ALOAD, 1)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/fixture/PrivBase", "tag", "Ljava/lang/String;")
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitVarInsn(Opcodes.ALOAD, 2)
        init.visitFieldInsn(Opcodes.PUTFIELD, "kettle/fixture/PrivBase", "sink", "Ljava/util/List;")
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val describe = writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "describe",
            "()Ljava/lang/String;",
            null,
            null,
        )
        describe.visitCode()
        describe.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
        describe.visitInsn(Opcodes.DUP)
        describe.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
        describe.visitVarInsn(Opcodes.ALOAD, 0)
        describe.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/PrivBase", "tag", "Ljava/lang/String;")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitLdcInsn("/")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitVarInsn(Opcodes.ALOAD, 0)
        describe.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/PrivBase", "sink", "Ljava/util/List;")
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "append",
            "(Ljava/lang/Object;)Ljava/lang/StringBuilder;",
            false,
        )
        describe.visitMethodInsn(
            Opcodes.INVOKEVIRTUAL,
            "java/lang/StringBuilder",
            "toString",
            "()Ljava/lang/String;",
            false,
        )
        describe.visitInsn(Opcodes.ARETURN)
        describe.visitMaxs(0, 0)
        describe.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    /** `kettle/fixture/PrivHost` -- the real singleton fronting [privBaseFixtureBytes]'s parent, mirroring
     *  `Path.INSTANCE`: a private no-arg `<init>` that calls the real 2-arg `super(...)` with a real tag
     *  and a real, non-empty `List`, a `<clinit>` assigning `INSTANCE`, and a real, accessible `getTag()`
     *  reading the inherited `tag` field. `sink` is reachable ONLY via reflection, exactly like
     *  `BiDiPathLensSpec`'s own `set` field. */
    private fun privHostFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "kettle/fixture/PrivHost",
            null,
            "kettle/fixture/PrivBase",
            null,
        )
        writer.visitField(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
            "INSTANCE",
            "Lkettle/fixture/PrivHost;",
            null,
            null,
        )

        val init = writer.visitMethod(Opcodes.ACC_PRIVATE, "<init>", "()V", null, null)
        init.visitCode()
        init.visitVarInsn(Opcodes.ALOAD, 0)
        init.visitLdcInsn("real-tag")
        init.visitLdcInsn("real-sink")
        init.visitMethodInsn(
            Opcodes.INVOKESTATIC,
            "java/util/Collections",
            "singletonList",
            "(Ljava/lang/Object;)Ljava/util/List;",
            false,
        )
        init.visitMethodInsn(
            Opcodes.INVOKESPECIAL,
            "kettle/fixture/PrivBase",
            "<init>",
            "(Ljava/lang/String;Ljava/util/List;)V",
            false,
        )
        init.visitInsn(Opcodes.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val getTag = writer.visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL,
            "getTag",
            "()Ljava/lang/String;",
            null,
            null,
        )
        getTag.visitCode()
        getTag.visitVarInsn(Opcodes.ALOAD, 0)
        getTag.visitFieldInsn(Opcodes.GETFIELD, "kettle/fixture/PrivBase", "tag", "Ljava/lang/String;")
        getTag.visitInsn(Opcodes.ARETURN)
        getTag.visitMaxs(0, 0)
        getTag.visitEnd()

        val clinit = writer.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)
        clinit.visitCode()
        clinit.visitTypeInsn(Opcodes.NEW, "kettle/fixture/PrivHost")
        clinit.visitInsn(Opcodes.DUP)
        clinit.visitMethodInsn(Opcodes.INVOKESPECIAL, "kettle/fixture/PrivHost", "<init>", "()V", false)
        clinit.visitFieldInsn(Opcodes.PUTSTATIC, "kettle/fixture/PrivHost", "INSTANCE", "Lkettle/fixture/PrivHost;")
        clinit.visitInsn(Opcodes.RETURN)
        clinit.visitMaxs(0, 0)
        clinit.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    @Test
    fun `a module class can source a super-constructor argument from a real private field with no getter`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassFileEditor.moduleClass(
            Name("kettle/fixture/PrivHost$"),
            interfaces = [],
            superInternalName = Name("kettle/fixture/PrivBase"),
            superInitDescriptor = Name("(Ljava/lang/String;Ljava/util/List;)V"),
            superInitArgs = [
                ClassFileEditor.SuperCtorArg.HostGetter(Name("kettle/fixture/PrivHost"), Name("getTag"), Name("Ljava/lang/String;")),
                ClassFileEditor.SuperCtorArg.HostPrivateField(
                    hostInternalName = Name("kettle/fixture/PrivHost"),
                    ownerInternalName = Name("kettle/fixture/PrivBase"),
                    fieldName = Name("sink"),
                    descriptor = Name("Ljava/util/List;"),
                ),
            ],
        ) {}

        assertEquals("kettle/fixture/PrivBase", ClassFileFacts.read(bytes).superName)

        val loaded = loadAll(
            tmp,
            mapOf(
                "kettle/fixture/PrivBase" to privBaseFixtureBytes(),
                "kettle/fixture/PrivHost" to privHostFixtureBytes(),
                "kettle/fixture/PrivHost$" to bytes,
            ),
            "kettle/fixture/PrivHost$",
        )
        val module = loaded.getField("MODULE$").get(null)
        assertNotNull(module)

        val hostClass = Class.forName("kettle.fixture.PrivHost", true, loaded.classLoader)
        val hostInstance = hostClass.getField("INSTANCE").get(null)

        val describeOnHost = hostClass.getMethod("describe").invoke(hostInstance)
        val describeOnModule = loaded.getMethod("describe").invoke(module)
        assertEquals("real-tag/[real-sink]", describeOnHost)
        assertEquals(
            describeOnHost,
            describeOnModule,
            "the facade's inherited state must be a real copy of the host's, not a fabricated value",
        )

        val sinkField = Class
            .forName("kettle.fixture.PrivBase", true, loaded.classLoader)
            .getDeclaredField("sink")
            .apply { isAccessible = true }
        assertSame(
            sinkField.get(hostInstance),
            sinkField.get(module),
            "the module's own sink field value must be reference-identical to the host's, never a copy",
        )
    }

    @Test
    fun `a HostPrivateField with a primitive descriptor is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            ClassFileEditor.SuperCtorArg.HostPrivateField(
                Name("kettle/fixture/PrivHost"),
                Name("kettle/fixture/PrivBase"),
                Name("n"),
                Name("I"),
            )
        }
    }

    @Test
    fun `a branching method body verifies and executes`(
        @TempDir tmp: Path,
    ) {
        val base = KettleClassFileWriter.emptyClass(Name("kettle/fixture/Picker"))
        val augmented = ClassFileEditor.augment(base) {
            method(
                Name("pick"),
                Name("(I)Ljava/lang/String;"),
                access = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            ) {
                visitVarInsn(Opcodes.ILOAD, 0)
                val labelA = Label()
                val labelB = Label()
                val labelDefault = Label()
                visitTableSwitchInsn(0, 1, labelDefault, labelA, labelB)
                visitLabel(labelA)
                visitLdcInsn("a")
                visitInsn(Opcodes.ARETURN)
                visitLabel(labelB)
                visitLdcInsn("b")
                visitInsn(Opcodes.ARETURN)
                visitLabel(labelDefault)
                visitTypeInsn(Opcodes.NEW, "java/lang/IndexOutOfBoundsException")
                visitInsn(Opcodes.DUP)
                visitMethodInsn(
                    Opcodes.INVOKESPECIAL,
                    "java/lang/IndexOutOfBoundsException",
                    "<init>",
                    "()V",
                    false,
                )
                visitInsn(Opcodes.ATHROW)
            }
        }

        val loaded = load(tmp, "kettle/fixture/Picker", augmented)
        val pick = loaded.getMethod("pick", Int::class.javaPrimitiveType)

        assertEquals("a", pick.invoke(null, 0))
        assertEquals("b", pick.invoke(null, 1))
        val ex = assertThrows(InvocationTargetException::class.java) { pick.invoke(null, 7) }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `an augmented class still accepts TASTY attributes`() {
        val base = KettleClassFileWriter.emptyClass(Name("kettle/fixture/Widget"))
        val augmented = ClassFileEditor.augment(base) {
            method(Name("answer"), Name("()I"), body = answerBody(42))
        }

        val attributed = CompanionClassWriter.addTastyAttributes(augmented, ByteArray(16))

        val facts = ClassFileFacts.read(attributed)
        assertTrue(facts.hasMethod("answer", "()I"))
    }

    /** A sealed parent's class bytes with [permitted] as its `PermittedSubclasses` (JEP 409). */
    private fun sealedParentBytes(internalName: String, permitted: List<String>): ByteArray {
        val writer = ClassWriter(0)
        writer.visit(
            Opcodes.V17,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        for (it in permitted) {
            writer.visitPermittedSubclass(it)
        }
        writer.visitEnd()
        return writer.toByteArray()
    }

    /** Reads back a class's own `PermittedSubclasses` entries, in declaration order. */
    private fun permittedSubclassesOf(classBytes: ByteArray): List<String> {
        val found = mutableListOf<String>()
        ClassReader(classBytes).accept(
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
    fun `addPermittedSubclass appends to an existing PermittedSubclasses attribute`() {
        val parent = sealedParentBytes("kettle/fixture/Toggle", ["kettle/fixture/On"])

        val patch = ClassFileEditor.addPermittedSubclass(parent, "kettle/fixture/Off$")

        assertTrue(patch is ClassFileEditor.PermittedSubclassPatch.Patched, "expected Patched, got $patch")
        val patched = (patch as ClassFileEditor.PermittedSubclassPatch.Patched).classBytes
        assertEquals(listOf("kettle/fixture/On", "kettle/fixture/Off$"), permittedSubclassesOf(patched))
    }

    @Test
    fun `addPermittedSubclass is a no-op when the name is already listed`() {
        val parent = sealedParentBytes("kettle/fixture/Toggle", ["kettle/fixture/On", "kettle/fixture/Off$"])

        val patch = ClassFileEditor.addPermittedSubclass(parent, "kettle/fixture/Off$")

        assertEquals(ClassFileEditor.PermittedSubclassPatch.AlreadyListed, patch)
    }

    @Test
    fun `addPermittedSubclass does nothing when the parent has no PermittedSubclasses attribute at all`() {
        val plain = KettleClassFileWriter.emptyClass(Name("kettle/fixture/Toggle"))

        val patch = ClassFileEditor.addPermittedSubclass(plain, "kettle/fixture/Off$")

        assertEquals(ClassFileEditor.PermittedSubclassPatch.NoAttribute, patch)
    }
}
