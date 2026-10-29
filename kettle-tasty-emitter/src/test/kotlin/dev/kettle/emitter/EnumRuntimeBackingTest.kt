package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.EnumRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves [EnumRuntimeBacking] produces real, loadable, EXECUTABLE bytecode for the Scala 3 enum runtime
 * protocol — both the module class (`Color$`) and the augmentation of kotlinc's own root class (`Color`).
 * Every assertion goes through actual invocation on a loaded class, same rule as
 * `CaseClassRuntimeBackingTest` (04-11): byte inspection alone cannot detect a `VerifyError`.
 */
class EnumRuntimeBackingTest {
    private val colorSpec = RuntimeBackingSpec(
        kind = RuntimeBackingKind.ENUM,
        rootInternalName = "kettle/sample/Color",
        moduleInternalName = "kettle/sample/Color$",
        simpleName = "Color",
        entryNames = listOf("RED", "GREEN", "BLUE"),
    )

    private val colorRootDescriptor = "Lkettle/sample/Color;"

    /**
     * A stub `Color` mimicking kotlinc's real JVM-enum shape: `public final class Color extends
     * java.lang.Enum<Color>`, three `RED`/`GREEN`/`BLUE` constants built via the standard
     * `NEW; DUP; <name>; <ordinal>; INVOKESPECIAL <init>(Ljava/lang/String;I)V` JVM-enum construction
     * pattern in `<clinit>`, plus the compiler-generated `values()[LColor;`/`valueOf(String)LColor;`
     * statics and the inherited (final, from `java.lang.Enum`) `ordinal()I`.
     */
    private fun stubColorBytes(entryNames: List<String> = listOf("RED", "GREEN", "BLUE")): ByteArray {
        val internalName = "kettle/sample/Color"
        val descriptor = "L$internalName;"
        val arrayDescriptor = "[$descriptor"
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER or Opcodes.ACC_ENUM,
                internalName,
                "Ljava/lang/Enum<L$internalName;>;",
                "java/lang/Enum",
                null,
            )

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
                $$"$VALUES",
                arrayDescriptor,
                null,
                null,
            )

            // private <init>(String, int) — the mandatory java.lang.Enum constructor shape.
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
                visitFieldInsn(Opcodes.PUTSTATIC, internalName, $$"$VALUES", arrayDescriptor)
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
                visitFieldInsn(Opcodes.GETSTATIC, internalName, $$"$VALUES", arrayDescriptor)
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
        }
        return cw.toByteArray()
    }

    private fun classpathLoader(tmp: Path): URLClassLoader {
        val urls = (listOf(tmp) + listOf(ScalaOracle.scala3LibraryJar) + ScalaOracle.classpathEntries)
            .distinct()
            .map { it.toUri().toURL() }
            .toTypedArray()
        return URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
    }

    private fun write(
        tmp: Path,
        internalName: String,
        bytes: ByteArray,
    ) {
        val file = tmp.resolve("$internalName.class")
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    // ---- Task 1: the Color$ module class ----

    @Test
    fun `moduleClass declares MODULE dollar and the enum protocol methods`() {
        val bytes = EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor)
        val facts = ClassFileFacts.read(bytes)

        assertEquals("kettle/sample/Color$", facts.internalName)
        assertTrue(facts.interfaces.contains($$"scala/deriving/Mirror$Sum"))
        assertTrue(facts.interfaces.contains("java/io/Serializable"))
        assertTrue(facts.hasField("MODULE$", "Lkettle/sample/Color$;"))
        assertTrue(facts.hasField("RED", colorRootDescriptor))
        assertTrue(facts.hasField("GREEN", colorRootDescriptor))
        assertTrue(facts.hasField("BLUE", colorRootDescriptor))
        assertTrue(facts.hasMethod("values", "()[Lkettle/sample/Color;"))
        assertTrue(facts.hasMethod("valueOf", "(Ljava/lang/String;)Lkettle/sample/Color;"))
        assertTrue(facts.hasMethod("fromOrdinal", "(I)Lkettle/sample/Color;"))
        assertTrue(facts.hasMethod("ordinal", "(Lkettle/sample/Color;)I"))
        assertTrue(facts.hasMethod("ordinal", "(Ljava/lang/Object;)I"))
    }

    @Test
    fun `Color dollar case fields are reference-equal to kotlinc's own real enum constants`(
        @TempDir tmp: Path,
    ) {
        write(tmp, "kettle/sample/Color", stubColorBytes())
        write(tmp, "kettle/sample/Color$", EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor))
        val loader = classpathLoader(tmp)

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val nativeRed = colorClass.getField("RED").get(null)
        val moduleRed = moduleClass.getField("RED").get(module)
        assertSame(nativeRed, moduleRed)
    }

    @Test
    fun `values returns the three instances in ordinal order`(
        @TempDir tmp: Path,
    ) {
        write(tmp, "kettle/sample/Color", stubColorBytes())
        write(tmp, "kettle/sample/Color$", EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor))
        val loader = classpathLoader(tmp)

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val values = moduleClass.getMethod("values").invoke(module) as Array<*>
        assertEquals(3, values.size)
        assertSame(colorClass.getField("RED").get(null), values[0])
        assertSame(colorClass.getField("GREEN").get(null), values[1])
        assertSame(colorClass.getField("BLUE").get(null), values[2])
    }

    @Test
    fun `valueOf resolves a known name and throws for an unknown one`(
        @TempDir tmp: Path,
    ) {
        write(tmp, "kettle/sample/Color", stubColorBytes())
        write(tmp, "kettle/sample/Color$", EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor))
        val loader = classpathLoader(tmp)

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("valueOf", String::class.java).invoke(module, "GREEN")
        assertSame(moduleClass.getField("GREEN").get(module), green)

        val ex = assertThrows(InvocationTargetException::class.java) {
            moduleClass.getMethod("valueOf", String::class.java).invoke(module, "nope")
        }
        assertTrue(ex.cause is IllegalArgumentException, "cause was ${ex.cause}")
    }

    @Test
    fun `fromOrdinal resolves a known index and throws IndexOutOfBoundsException for an unknown one`(
        @TempDir tmp: Path,
    ) {
        write(tmp, "kettle/sample/Color", stubColorBytes())
        write(tmp, "kettle/sample/Color$", EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor))
        val loader = classpathLoader(tmp)

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 1)
        assertSame(moduleClass.getField("GREEN").get(module), green)

        val ex = assertThrows(InvocationTargetException::class.java) {
            moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 9)
        }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `ordinal returns the JVM-native ordinal and the bridge delegates to it`(
        @TempDir tmp: Path,
    ) {
        write(tmp, "kettle/sample/Color", stubColorBytes())
        write(tmp, "kettle/sample/Color$", EnumRuntimeBacking.moduleClass(colorSpec, colorRootDescriptor))
        val loader = classpathLoader(tmp)

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)
        val red = colorClass.getField("RED").get(null)

        assertEquals(0, moduleClass.getMethod("ordinal", colorClass).invoke(module, red))
        assertEquals(0, moduleClass.getMethod("ordinal", Any::class.java).invoke(module, red))
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    private fun backedFixture(tmp: Path): Triple<URLClassLoader, Class<*>, Class<*>> {
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes())
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        write(tmp, "kettle/sample/Color", result.value.rootBytes)
        write(tmp, "kettle/sample/Color$", result.value.moduleBytes)
        val loader = classpathLoader(tmp)
        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        return Triple(loader, colorClass, moduleClass)
    }

    @Test
    fun `apply augments the root class with the enum protocol and the module class`(
        @TempDir tmp: Path,
    ) {
        val (_, colorClass, _) = backedFixture(tmp)
        val interfaceNames = colorClass.interfaces.map { it.name }
        assertTrue(interfaceNames.contains("scala.Product"))
        assertTrue(interfaceNames.contains("scala.reflect.Enum"))

        assertTrue(colorClass.getMethod("canEqual", Any::class.java) != null)
        assertTrue(colorClass.getMethod("productArity") != null)
        assertTrue(colorClass.getMethod("productElement", Int::class.javaPrimitiveType) != null)
        assertTrue(colorClass.getMethod("productPrefix") != null)
        // originals survive
        assertTrue(colorClass.getMethod("values") != null)
        assertTrue(colorClass.getMethod("valueOf", String::class.java) != null)
    }

    @Test
    fun `augmented Color executes canEqual, productArity, productElement, productPrefix, ordinal`(
        @TempDir tmp: Path,
    ) {
        val (_, colorClass, _) = backedFixture(tmp)
        val red = colorClass.getField("RED").get(null)

        assertEquals(true, colorClass.getMethod("canEqual", Any::class.java).invoke(red, red))
        assertEquals(false, colorClass.getMethod("canEqual", Any::class.java).invoke(red, "s"))
        assertEquals(0, colorClass.getMethod("productArity").invoke(red))
        assertEquals("RED", colorClass.getMethod("productPrefix").invoke(red))
        assertEquals(0, colorClass.getMethod("ordinal").invoke(red))

        val ex = assertThrows(InvocationTargetException::class.java) {
            colorClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(red, 0)
        }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `apply is idempotent when run against its own output`(
        @TempDir tmp: Path,
    ) {
        val first = EnumRuntimeBacking.apply(colorSpec, stubColorBytes())
        check(first is BackingResult.Backed)

        val second = EnumRuntimeBacking.apply(colorSpec, first.value.rootBytes)
        check(second is BackingResult.Backed)

        assertEquals(
            ClassFileFacts.read(first.value.rootBytes).methodSignatures,
            ClassFileFacts.read(second.value.rootBytes).methodSignatures,
        )
    }

    @Test
    fun `apply returns Skipped naming the missing enum constant when a declared entry has no matching field`() {
        // stub Color missing the BLUE constant entirely.
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes(entryNames = listOf("RED", "GREEN")))

        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("has no enum constant 'BLUE'"), "reason was: ${result.reason}")
        assertFalse(result.reason.isBlank())
    }
}
