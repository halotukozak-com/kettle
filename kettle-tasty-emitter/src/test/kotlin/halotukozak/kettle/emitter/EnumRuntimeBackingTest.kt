package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.EnumRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.support.scalaRuntimeClassLoaderOf
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveField
import halotukozak.kettle.testkit.shouldHaveInternalName
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import java.lang.reflect.InvocationTargetException

/**
 * Proves [EnumRuntimeBacking] produces real, loadable, EXECUTABLE bytecode for the Scala 3 enum runtime
 * protocol — both the module class (`Color$`) and the augmentation of kotlinc's own root class (`Color`).
 * Every assertion goes through actual invocation on a loaded class, same rule as
 * `CaseClassRuntimeBackingTest` (04-11): byte inspection alone cannot detect a `VerifyError`.
 */
class EnumRuntimeBackingTest {
    private val colorSpec = RuntimeBackingSpec.EnumClass(
        rootInternalName = JvmInternalName("kettle/sample/Color"),
        moduleInternalName = JvmInternalName("kettle/sample/Color$"),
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
    private fun stubColorBytes(
        entryNames: List<String> = ["RED", "GREEN", "BLUE"],
        withProperties: Boolean = false,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        val internalName = "kettle/sample/Color"
        val descriptor = "L$internalName;"
        val arrayDescriptor = "[$descriptor"
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.ENUM,
            JvmInternalName(internalName),
            signature = "Ljava/lang/Enum<L$internalName;>;",
            superName = JvmInternalName("java/lang/Enum"),
        )

        entryNames.forEach { name ->
            visitField(
                AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.ENUM,
                NES(name),
                Descriptor(descriptor),
            )
        }
        visitField(
            AccessFlag.PRIVATE or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.SYNTHETIC,
            NES($$"$VALUES"),
            Descriptor(arrayDescriptor),
        )
        if (withProperties) {
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("weight"), Descriptor("I"))
            with(
                visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, NES("getLabel"), Descriptor("()Ljava/lang/String;"))
                    .shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn("kotlin-label")
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }

        // private <init>(String, int) — the mandatory java.lang.Enum constructor shape.
        with(
            visitMethod(AccessFlag.PRIVATE, NES("<init>"), Descriptor("(Ljava/lang/String;I)V")).shouldNotBeNull(),
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ALOAD, 1)
            visitVarInsn(Opcode.ILOAD, 2)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Enum"),
                NES("<init>"),
                Descriptor("(Ljava/lang/String;I)V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            entryNames.forEachIndexed { index, name ->
                visitTypeInsn(Opcode.NEW, JvmInternalName(internalName))
                visitInsn(Opcode.DUP)
                visitLdcInsn(name)
                visitLdcInsn(index)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName(internalName),
                    NES("<init>"),
                    Descriptor("(Ljava/lang/String;I)V"),
                    false,
                )
                visitFieldInsn(
                    Opcode.PUTSTATIC,
                    JvmInternalName(internalName),
                    NES(name),
                    Descriptor(descriptor),
                )
            }
            visitLdcInsn(entryNames.size)
            visitTypeInsn(Opcode.ANEWARRAY, JvmInternalName(internalName))
            entryNames.forEachIndexed { index, name ->
                visitInsn(Opcode.DUP)
                visitLdcInsn(index)
                visitFieldInsn(
                    Opcode.GETSTATIC,
                    JvmInternalName(internalName),
                    NES(name),
                    Descriptor(descriptor),
                )
                visitInsn(Opcode.AASTORE)
            }
            visitFieldInsn(
                Opcode.PUTSTATIC,
                JvmInternalName(internalName),
                NES($$"$VALUES"),
                Descriptor(arrayDescriptor),
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.STATIC,
                NES("values"),
                Descriptor("()$arrayDescriptor"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitFieldInsn(
                Opcode.GETSTATIC,
                JvmInternalName(internalName),
                NES($$"$VALUES"),
                Descriptor(arrayDescriptor),
            )
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName(arrayDescriptor),
                NES("clone"),
                Descriptor("()Ljava/lang/Object;"),
                false,
            )
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName(arrayDescriptor))
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.STATIC,
                NES("valueOf"),
                Descriptor("(Ljava/lang/String;)$descriptor"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitLdcInsn(
                org.objectweb.asm.Type
                    .getObjectType(internalName),
            )
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmInternalName("java/lang/Enum"),
                NES("valueOf"),
                Descriptor("(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;"),
                false,
            )
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName(internalName))
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        visitEnd()
        toByteArray()
    }

    // ---- Task 1: the Color$ module class ----

    @Test
    fun `moduleClass declares MODULE dollar and the enum protocol methods`() {
        val bytes = EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor))
        val facts = ClassFileFacts.read(bytes)

        facts shouldHaveInternalName JvmInternalName("kettle/sample/Color$")
        facts.interfaces shouldContain JvmInternalName($$"scala/deriving/Mirror$Sum")
        facts.interfaces shouldContain JvmInternalName("java/io/Serializable")
        facts shouldHaveField ("MODULE$" to "Lkettle/sample/Color$;")
        facts shouldHaveField ("RED" to colorRootDescriptor)
        facts shouldHaveField ("GREEN" to colorRootDescriptor)
        facts shouldHaveField ("BLUE" to colorRootDescriptor)
        facts shouldHaveMethod ("values" to "()[Lkettle/sample/Color;")
        facts shouldHaveMethod ("valueOf" to "(Ljava/lang/String;)Lkettle/sample/Color;")
        facts shouldHaveMethod ("fromOrdinal" to "(I)Lkettle/sample/Color;")
        facts shouldHaveMethod ("ordinal" to "(Lkettle/sample/Color;)I")
        facts shouldHaveMethod ("ordinal" to "(Ljava/lang/Object;)I")
    }

    @Test
    fun `Color dollar case fields are reference-equal to kotlinc's own real enum constants`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor)),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val nativeRed = colorClass.getField("RED").get(null)
        val moduleRed = moduleClass.getField("RED").get(module)
        moduleRed shouldBeSameInstanceAs nativeRed
    }

    @Test
    fun `values returns the three instances in ordinal order`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor)),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val values = moduleClass.getMethod("values").invoke(module) as Array<*>
        values shouldHaveSize 3
        values[0] shouldBeSameInstanceAs colorClass.getField("RED").get(null)
        values[1] shouldBeSameInstanceAs colorClass.getField("GREEN").get(null)
        values[2] shouldBeSameInstanceAs colorClass.getField("BLUE").get(null)
    }

    @Test
    fun `valueOf resolves a known name and throws for an unknown one`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor)),
        )

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("valueOf", String::class.java).invoke(module, "GREEN")
        green shouldBeSameInstanceAs moduleClass.getField("GREEN").get(module)

        val ex = shouldThrow<InvocationTargetException> {
            moduleClass.getMethod("valueOf", String::class.java).invoke(module, "nope")
        }
        ex.cause.shouldBeInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun `fromOrdinal resolves a known index and throws IndexOutOfBoundsException for an unknown one`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor)),
        )

        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)

        val green = moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 1)
        green shouldBeSameInstanceAs moduleClass.getField("GREEN").get(module)

        val ex = shouldThrow<InvocationTargetException> {
            moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType).invoke(module, 9)
        }
        ex.cause.shouldBeInstanceOf<IndexOutOfBoundsException>()
    }

    @Test
    fun `ordinal returns the JVM-native ordinal and the bridge delegates to it`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to stubColorBytes(),
            "kettle/sample/Color$" to EnumRuntimeBacking.moduleClass(colorSpec, Descriptor(colorRootDescriptor)),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)
        val red = colorClass.getField("RED").get(null)

        moduleClass.getMethod("ordinal", colorClass).invoke(module, red) shouldEqual 0
        moduleClass.getMethod("ordinal", Any::class.java).invoke(module, red) shouldEqual 0
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    data class BackedFixture(
        val loader: ClassLoader,
        val colorClass: Class<*>,
        val moduleClass: Class<*>,
    )

    private fun backedFixture(): BackedFixture {
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<EnumRuntimeBacking.Applied>>()
        val loader = scalaRuntimeClassLoaderOf(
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
        interfaceNames shouldContain "scala.Product"
        interfaceNames shouldContain "scala.reflect.Enum"

        colorClass.getMethod("canEqual", Any::class.java).shouldNotBeNull()
        colorClass.getMethod("productArity").shouldNotBeNull()
        colorClass.getMethod("productElement", Int::class.javaPrimitiveType).shouldNotBeNull()
        colorClass.getMethod("productPrefix").shouldNotBeNull()
        // originals survive
        colorClass.getMethod("values").shouldNotBeNull()
        colorClass.getMethod("valueOf", String::class.java).shouldNotBeNull()
    }

    @Test
    fun `augmented Color executes canEqual, productArity, productElement, productPrefix, ordinal`() {
        val colorClass = backedFixture().colorClass
        val red = colorClass.getField("RED").get(null)

        colorClass.getMethod("canEqual", Any::class.java).invoke(red, red) shouldEqual true
        colorClass.getMethod("canEqual", Any::class.java).invoke(red, "s") shouldEqual false
        colorClass.getMethod("productArity").invoke(red) shouldEqual 0
        colorClass.getMethod("productPrefix").invoke(red) shouldEqual "RED"
        colorClass.getMethod("ordinal").invoke(red) shouldEqual 0

        val ex = shouldThrow<InvocationTargetException> {
            colorClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(red, 0)
        }
        ex.cause.shouldBeInstanceOf<IndexOutOfBoundsException>()
    }

    @Test
    fun `apply is idempotent when run against its own output`() {
        val first = EnumRuntimeBacking.apply(colorSpec, stubColorBytes())
        first.shouldBeInstanceOf<BackingResult.Backed<EnumRuntimeBacking.Applied>>()

        val second = EnumRuntimeBacking.apply(colorSpec, first.value.rootBytes)
        second.shouldBeInstanceOf<BackingResult.Backed<EnumRuntimeBacking.Applied>>()

        ClassFileFacts.read(second.value.rootBytes).methodSignatures shouldEqual
            ClassFileFacts.read(first.value.rootBytes).methodSignatures
    }

    @Test
    fun `apply returns Skipped naming the missing enum constant when a declared entry has no matching field`() {
        // stub Color missing the BLUE constant entirely.
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes(entryNames = ["RED", "GREEN"]))

        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "has no enum constant 'BLUE'"
        result.reason.shouldNotBeBlank()
    }

    private val propertySpec = RuntimeBackingSpec.EnumClass(
        rootInternalName = JvmInternalName("kettle/sample/Color"),
        moduleInternalName = JvmInternalName("kettle/sample/Color$"),
        simpleName = NES("Color"),
        entryNames = [NES("RED"), NES("GREEN"), NES("BLUE")],
        accessors = [
            RuntimeBackingSpec.Accessor(NES("weight"), Descriptor("I")),
            RuntimeBackingSpec.Accessor(NES("label"), Descriptor("Ljava/lang/String;")),
        ],
    )

    @Test
    fun `apply backs the public property accessors with forwarders to the Kotlin field and getter`() {
        val result = EnumRuntimeBacking.apply(propertySpec, stubColorBytes(withProperties = true))
        result.shouldBeInstanceOf<BackingResult.Backed<EnumRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.rootBytes).let {
            it shouldHaveMethod ("weight" to "()I")
            it shouldHaveMethod ("label" to "()Ljava/lang/String;")
        }

        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Color" to result.value.rootBytes,
            "kettle/sample/Color$" to result.value.moduleBytes,
        )
        val colorClass = loader.loadClass("kettle.sample.Color")
        val red = colorClass.getField("RED").get(null)
        colorClass.getDeclaredField("weight").apply { isAccessible = true }.setInt(red, 5)

        colorClass.getMethod("weight").invoke(red) shouldEqual 5
        colorClass.getMethod("label").invoke(red) shouldEqual "kotlin-label"
    }

    @Test
    fun `an enum spec without accessors adds no property methods`() {
        val result = EnumRuntimeBacking.apply(colorSpec, stubColorBytes(withProperties = true))
        result.shouldBeInstanceOf<BackingResult.Backed<EnumRuntimeBacking.Applied>>()
        ClassFileFacts.read(result.value.rootBytes).methodSignatures.none { it.startsWith("weight(") } shouldEqual true
    }
}
