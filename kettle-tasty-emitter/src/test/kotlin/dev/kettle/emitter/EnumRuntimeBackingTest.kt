package dev.kettle.emitter

import dev.kettle.emitter.asm.AccessFlag
import dev.kettle.emitter.asm.ClassFileVersion
import dev.kettle.emitter.asm.ClassWriter
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.EnumRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.support.InMemoryClassLoader
import dev.kettle.emitter.support.scalaRuntimeClasspath
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.lang.reflect.InvocationTargetException

/**
 * Proves [EnumRuntimeBacking] produces real, loadable, EXECUTABLE bytecode for the Scala 3 enum runtime
 * protocol — both the module class (`Color$`) and the augmentation of kotlinc's own root class (`Color`).
 * Every assertion goes through actual invocation on a loaded class, same rule as
 * `CaseClassRuntimeBackingTest` (04-11): byte inspection alone cannot detect a `VerifyError`.
 */
class EnumRuntimeBackingTest {
    private val colorSpec = RuntimeBackingSpec.EnumClass(
        rootInternalName = NES("kettle/sample/Color"),
        moduleInternalName = NES("kettle/sample/Color$"),
        simpleName = NES("Color"),
        entryNames = [NES("RED"), NES("GREEN"), NES("BLUE")],
    )

    private val colorRootDescriptor = "Lkettle/sample/Color;"

    /**
     * A stub `Color` mimicking kotlinc's real JVM-enum shape: `public final class Color extends
     * java.lang.Enum<Color>`, three `RED`/`GREEN`/`BLUE` constants built via the standard
     * `NEW; DUP; <name>; <ordinal>; INVOKESPECIAL <init>(Ljava/lang/String;I)V` JVM-enum construction
     * pattern in `<clinit>`, plus the compiler-generated `values()[LColor;`/`valueOf(String)LColor;`
     * statics and the inherited (final, from `java.lang.Enum`) `ordinal()I`.
     */
    private fun stubColorBytes(entryNames: List<String> = ["RED", "GREEN", "BLUE"]): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            val internalName = "kettle/sample/Color"
            val descriptor = "L$internalName;"
            val arrayDescriptor = "[$descriptor"
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.ENUM,
                NES(internalName),
                signature = "Ljava/lang/Enum<L$internalName;>;",
                superName = NES("java/lang/Enum"),
            )

            entryNames.forEach { name ->
                visitField(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.ENUM,
                    NES(name),
                    NES(descriptor),
                )
            }
            visitField(
                AccessFlag.PRIVATE or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.SYNTHETIC,
                NES($$"$VALUES"),
                NES(arrayDescriptor),
            )

            // private <init>(String, int) — the mandatory java.lang.Enum constructor shape.
            with(
                visitMethod(AccessFlag.PRIVATE, NES("<init>"), NES("(Ljava/lang/String;I)V"))!!,
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitVarInsn(Opcode.ILOAD, 2)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    NES("java/lang/Enum"),
                    NES("<init>"),
                    NES("(Ljava/lang/String;I)V"),
                    false,
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), NES("()V"))!!) {
                visitCode()
                entryNames.forEachIndexed { index, name ->
                    visitTypeInsn(Opcode.NEW, NES(internalName))
                    visitInsn(Opcode.DUP)
                    visitLdcInsn(name)
                    visitLdcInsn(index)
                    visitMethodInsn(
                        Opcode.INVOKESPECIAL,
                        NES(internalName),
                        NES("<init>"),
                        NES("(Ljava/lang/String;I)V"),
                        false,
                    )
                    visitFieldInsn(
                        Opcode.PUTSTATIC,
                        NES(internalName),
                        NES(name),
                        NES(descriptor),
                    )
                }
                visitLdcInsn(entryNames.size)
                visitTypeInsn(Opcode.ANEWARRAY, NES(internalName))
                entryNames.forEachIndexed { index, name ->
                    visitInsn(Opcode.DUP)
                    visitLdcInsn(index)
                    visitFieldInsn(
                        Opcode.GETSTATIC,
                        NES(internalName),
                        NES(name),
                        NES(descriptor),
                    )
                    visitInsn(Opcode.AASTORE)
                }
                visitFieldInsn(
                    Opcode.PUTSTATIC,
                    NES(internalName),
                    NES($$"$VALUES"),
                    NES(arrayDescriptor),
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("values"),
                    NES("()$arrayDescriptor"),
                )!!,
            ) {
                visitCode()
                visitFieldInsn(
                    Opcode.GETSTATIC,
                    NES(internalName),
                    NES($$"$VALUES"),
                    NES(arrayDescriptor),
                )
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    NES(arrayDescriptor),
                    NES("clone"),
                    NES("()Ljava/lang/Object;"),
                    false,
                )
                visitTypeInsn(Opcode.CHECKCAST, NES(arrayDescriptor))
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("valueOf"),
                    NES("(Ljava/lang/String;)$descriptor"),
                )!!,
            ) {
                visitCode()
                visitLdcInsn(
                    org.objectweb.asm.Type
                        .getObjectType(internalName),
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    NES("java/lang/Enum"),
                    NES("valueOf"),
                    NES("(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;"),
                    false,
                )
                visitTypeInsn(Opcode.CHECKCAST, NES(internalName))
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }

    private fun classLoader(vararg classes: Pair<String, ByteArray>): ClassLoader =
        InMemoryClassLoader(*classes, parent = scalaRuntimeClasspath())

    // ---- Task 1: the Color$ module class ----

    @Test
    fun `moduleClass declares MODULE dollar and the enum protocol methods`() {
        val bytes = EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor))
        val facts = ClassFileFacts.read(bytes)

        assertEquals("kettle/sample/Color$", facts.internalName)
        assertTrue($$"scala/deriving/Mirror$Sum" in facts.interfaces)
        assertTrue("java/io/Serializable" in facts.interfaces)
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
    fun `Color dollar case fields are reference-equal to kotlinc's own real enum constants`() {
        val loader = classLoader(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor)),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val nativeRed = colorClass.getField("RED").get(null)
        val moduleRed = moduleClass.getField("RED").get(module)
        assertSame(nativeRed, moduleRed)
    }

    @Test
    fun `values returns the three instances in ordinal order`() {
        val loader = classLoader(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor)),
        )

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
    fun `valueOf resolves a known name and throws for an unknown one`() {
        val loader = classLoader(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor)),
        )

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("valueOf", String::class.java).invoke(module, "GREEN")
        assertSame(moduleClass.getField("GREEN").get(module), green)

        val ex = assertThrows<InvocationTargetException> {
            moduleClass.getMethod("valueOf", String::class.java).invoke(module, "nope")
        }
        assertTrue(ex.cause is IllegalArgumentException, "cause was ${ex.cause}")
    }

    @Test
    fun `fromOrdinal resolves a known index and throws IndexOutOfBoundsException for an unknown one`() {
        val loader = classLoader(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor)),
        )

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 1)
        assertSame(moduleClass.getField("GREEN").get(module), green)

        val ex = assertThrows<InvocationTargetException> {
            moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 9)
        }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `ordinal returns the JVM-native ordinal and the bridge delegates to it`() {
        val loader = classLoader(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, NES(colorRootDescriptor)),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)
        val red = colorClass.getField("RED").get(null)

        assertEquals(0, moduleClass.getMethod("ordinal", colorClass).invoke(module, red))
        assertEquals(0, moduleClass.getMethod("ordinal", Any::class.java).invoke(module, red))
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    data class BackedFixture(
        val loader: ClassLoader, val colorClass: Class<*>, val moduleClass: Class<*>,
    )

    private fun backedFixture(): BackedFixture {
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes())
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val loader = classLoader(
            "kettle/sample/Color" to result.value.rootBytes,
            "kettle/sample/Color$" to result.value.moduleBytes,
        )
        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        return BackedFixture(loader, colorClass, moduleClass)
    }

    @Test
    fun `apply augments the root class with the enum protocol and the module class`() {
        val colorClass = backedFixture().colorClass
        val interfaceNames = colorClass.interfaces.map { it.name }
        assertTrue("scala.Product" in interfaceNames)
        assertTrue("scala.reflect.Enum" in interfaceNames)

        assertTrue(colorClass.getMethod("canEqual", Any::class.java) != null)
        assertTrue(colorClass.getMethod("productArity") != null)
        assertTrue(colorClass.getMethod("productElement", Int::class.javaPrimitiveType) != null)
        assertTrue(colorClass.getMethod("productPrefix") != null)
        // originals survive
        assertTrue(colorClass.getMethod("values") != null)
        assertTrue(colorClass.getMethod("valueOf", String::class.java) != null)
    }

    @Test
    fun `augmented Color executes canEqual, productArity, productElement, productPrefix, ordinal`() {
        val colorClass = backedFixture().colorClass
        val red = colorClass.getField("RED").get(null)

        assertEquals(true, colorClass.getMethod("canEqual", Any::class.java).invoke(red, red))
        assertEquals(false, colorClass.getMethod("canEqual", Any::class.java).invoke(red, "s"))
        assertEquals(0, colorClass.getMethod("productArity").invoke(red))
        assertEquals("RED", colorClass.getMethod("productPrefix").invoke(red))
        assertEquals(0, colorClass.getMethod("ordinal").invoke(red))

        val ex = assertThrows<InvocationTargetException> {
            colorClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(red, 0)
        }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `apply is idempotent when run against its own output`() {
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
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes(entryNames = ["RED", "GREEN"]))

        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue("has no enum constant 'BLUE'" in result.reason, "reason was: ${result.reason}")
        assertFalse(result.reason.isBlank())
    }
}
