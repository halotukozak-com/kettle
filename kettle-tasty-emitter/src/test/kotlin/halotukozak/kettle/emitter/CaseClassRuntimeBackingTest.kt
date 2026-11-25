@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.CaseClassRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.support.scalaRuntimeClassLoaderOf
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveField
import halotukozak.kettle.testkit.shouldHaveInternalName
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.fail
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy

/**
 * Proves [CaseClassRuntimeBacking] produces real, loadable, EXECUTABLE bytecode for the Scala 3 case-class
 * runtime protocol — both the module class (`Point$`) and the augmentation of kotlinc's own root class
 * (`Point`). Every assertion goes through actual invocation on a loaded class: byte inspection alone
 * cannot detect a `VerifyError`.
 */
class CaseClassRuntimeBackingTest {
    private val pointSpec = RuntimeBackingSpec.CaseClass(
        rootInternalName = JvmInternalName("kettle/sample/Point"),
        moduleInternalName = JvmInternalName("kettle/sample/Point$"),
        simpleName = NES("Point"),
        accessors = [
            RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I")),
            RuntimeBackingSpec.Accessor(NES("y"), Descriptor("I")),
        ],
    )

    private val pointCtorDescriptor = Descriptor("(II)V")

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

            for ((first, second) in ["x" to "getX", "y" to "getY"]) {
                with(visitMethod(Opcodes.ACC_PUBLIC, second, "()I", null, null)) {
                    visitCode()
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/Point", first, "I")
                    visitInsn(Opcodes.IRETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    /** [stubPointBytes] plus a `public static final Point$Companion Companion` field -- the real shape a
     *  Kotlin data class with a companion object compiles, used to prove the companion field-backed handle
     *  forwarder's host-shape check against a genuinely matching static field. */
    private fun stubPointWithCompanionFieldBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Point",
                null,
                "java/lang/Object",
                null,
            )
            visitField(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL,
                "Companion",
                $$"Lkettle/sample/Point$Companion;",
                null,
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /** A second fixture with a reference-typed accessor, to cover the CHECKCAST bullet. */
    private val namedSpec = RuntimeBackingSpec.CaseClass(
        rootInternalName = JvmInternalName("kettle/sample/Named"),
        moduleInternalName = JvmInternalName("kettle/sample/Named$"),
        simpleName = NES("Named"),
        accessors = [RuntimeBackingSpec.Accessor(NES("name"), Descriptor("Ljava/lang/String;"))],
    )
    private val namedCtorDescriptor = Descriptor("(Ljava/lang/String;)V")

    private fun stubNamedBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Named",
                null,
                "java/lang/Object",
                null,
            )
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "name", "Ljava/lang/String;", null, null)

            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ALOAD, 1)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Named", "name", "Ljava/lang/String;")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(Opcodes.ACC_PUBLIC, "getName", "()Ljava/lang/String;", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitFieldInsn(Opcodes.GETFIELD, "kettle/sample/Named", "name", "Ljava/lang/String;")
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /** A `java.lang.reflect.Proxy` implementing the REAL loaded `scala.Product` interface. */
    private fun productProxy(loader: ClassLoader, elements: List<Any>): Any {
        val productInterface = loader.loadClass("scala.Product")
        val handler = InvocationHandler { _, method: Method, args: Array<out Any?>? ->
            when (method.name) {
                "productElement" -> elements[(args.shouldNotBeNull()[0] as Int)]
                "productArity" -> elements.size
                "productPrefix" -> "Proxy"
                "productElementName" -> "_" + ((args.shouldNotBeNull()[0] as Int) + 1)
                "productIterator" -> fail("not needed by this test")
                "canEqual" -> true
                "toString" -> "ProductProxy$elements"
                "hashCode" -> System.identityHashCode(this)
                "equals" -> args?.getOrNull(0) === this
                else -> fail("unexpected Product method invoked: ${method.name}")
            }
        }
        return Proxy.newProxyInstance(loader, arrayOf(productInterface), handler)
    }

    // ---- Task 1: the Point$ module class ----

    @Test
    fun `moduleClass declares MODULE dollar and the case-class protocol methods`() {
        val bytes = CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor)
        val facts = ClassFileFacts.read(bytes)

        facts shouldHaveInternalName JvmInternalName("kettle/sample/Point$")
        facts.interfaces shouldContain JvmInternalName($$"scala/deriving/Mirror$Product")
        facts.interfaces shouldContain JvmInternalName("java/io/Serializable")
        facts shouldHaveField ("MODULE$" to "Lkettle/sample/Point$;")
        facts shouldHaveMethod ("apply" to "(II)Lkettle/sample/Point;")
        facts shouldHaveMethod ("unapply" to "(Lkettle/sample/Point;)Lkettle/sample/Point;")
        facts shouldHaveMethod ("toString" to "()Ljava/lang/String;")
        facts shouldHaveMethod ("fromProduct" to "(Lscala/Product;)Lkettle/sample/Point;")
        facts shouldHaveMethod ("fromProduct" to "(Lscala/Product;)Ljava/lang/Object;")
    }

    @Test
    fun `moduleClass emits a companion field-backed handle forwarder with no skips`() {
        val fieldForwarder = RuntimeBackingSpec.FieldForwarder(
            name = NES("Companion"),
            descriptor = Descriptor($$"()Lkettle/sample/Point$Companion;"),
            fieldOwnerInternalName = JvmInternalName("kettle/sample/Point"),
            fieldName = NES("Companion"),
        )
        val spec = pointSpec.copy(
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [fieldForwarder],
            ),
        )
        val skipped = mutableListOf<String>()
        val bytes = CaseClassRuntimeBacking.moduleClass(
            spec,
            pointCtorDescriptor,
            hostClassBytes = { host ->
                ifOrNull(host == JvmInternalName("kettle/sample/Point")) {
                    stubPointWithCompanionFieldBytes()
                }
            },
            skippedForwarders = skipped,
        )
        skipped.shouldBeEmpty()
        val facts = ClassFileFacts.read(bytes)
        facts shouldHaveMethod ("Companion" to $$"()Lkettle/sample/Point$Companion;")
    }

    @Test
    fun `apply constructs a Point with the given fields`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val instance = moduleClass
            .getMethod("apply", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(module, 1, 2)

        val pointClass = loader.loadClass("kettle.sample.Point")
        pointClass.getMethod("getX").invoke(instance) shouldEqual 1
        pointClass.getMethod("getY").invoke(instance) shouldEqual 2
    }

    @Test
    fun `unapply returns the very same instance`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val pointClass = loader.loadClass("kettle.sample.Point")
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(5, 6)

        val result = moduleClass.getMethod("unapply", pointClass).invoke(module, instance)

        result shouldBeSameInstanceAs instance
    }

    @Test
    fun `toString returns the simple name`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)

        moduleClass.getMethod("toString").invoke(module) shouldEqual "Point"
    }

    @Test
    fun `fromProduct unboxes primitive elements and constructs a Point`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val productClass = loader.loadClass("scala.Product")
        val proxy = productProxy(loader, [7, 8])

        val instance = moduleClass.getMethod("fromProduct", productClass).invoke(module, proxy)

        val pointClass = loader.loadClass("kettle.sample.Point")
        pointClass.getMethod("getX").invoke(instance) shouldEqual 7
        pointClass.getMethod("getY").invoke(instance) shouldEqual 8
    }

    @Test
    fun `fromProduct on a reference-typed accessor uses CHECKCAST not BoxesRunTime`() {
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Named" to stubNamedBytes(),
            "kettle/sample/Named$" to CaseClassRuntimeBacking.moduleClass(namedSpec, namedCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Named$")
        val module = moduleClass.getField("MODULE$").get(null)
        val productClass = loader.loadClass("scala.Product")
        val proxy = productProxy(loader, ["hi"])

        val instance = moduleClass.getMethod("fromProduct", productClass).invoke(module, proxy)

        val namedClass = loader.loadClass("kettle.sample.Named")
        namedClass.getMethod("getName").invoke(instance) shouldEqual "hi"
    }

    // ---- Task 2: augmenting kotlinc's root class ----

    data class BackedFixture(
        val loader: ClassLoader,
        val pointClass: Class<*>,
        val moduleClass: Class<*>
    )

    private fun backedFixture(): BackedFixture {
        val result = CaseClassRuntimeBacking.apply(pointSpec, stubPointBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()
        val loader = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to result.value.rootBytes,
            "kettle/sample/Point$" to result.value.moduleBytes,
        )
        val pointClass = loader.loadClass("kettle.sample.Point")
        val moduleClass = loader.loadClass("kettle.sample.Point$")
        return BackedFixture(loader, pointClass, moduleClass)
    }

    @Test
    fun `apply augments the root class with the full case-class protocol`() {
        (val pointClass) = backedFixture()
        val interfaceNames = pointClass.interfaces.map { it.name }
        interfaceNames shouldContain "scala.Product"
        interfaceNames shouldContain "java.io.Serializable"

        pointClass.getMethod("x").shouldNotBeNull()
        pointClass.getMethod("y").shouldNotBeNull()
        pointClass.getMethod("_1").shouldNotBeNull()
        pointClass.getMethod("_2").shouldNotBeNull()
        pointClass.getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType).shouldNotBeNull()
        pointClass.getMethod("canEqual", Any::class.java).shouldNotBeNull()
        pointClass.getMethod("productArity").shouldNotBeNull()
        pointClass.getMethod("productPrefix").shouldNotBeNull()
        pointClass.getMethod("productElement", Int::class.javaPrimitiveType).shouldNotBeNull()
        pointClass.getMethod("productElementName", Int::class.javaPrimitiveType).shouldNotBeNull()
        pointClass.getMethod("productIterator").shouldNotBeNull()
        pointClass.getMethod("productElementNames").shouldNotBeNull()
        // originals survive
        pointClass.getMethod("getX").shouldNotBeNull()
        pointClass.getMethod("getY").shouldNotBeNull()
    }

    @Test
    fun `augmented Point executes x, _2, copy, canEqual, productArity, productElement`() {
        (val pointClass) = backedFixture()
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(1, 2)

        pointClass.getMethod("x").invoke(instance) shouldEqual 1
        pointClass.getMethod("_2").invoke(instance) shouldEqual 2
        val copy = pointClass
            .getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(instance, 3, 4)
        pointClass.getMethod("x").invoke(copy) shouldEqual 3
        pointClass.getMethod("y").invoke(copy) shouldEqual 4
        pointClass.getMethod("canEqual", Any::class.java).invoke(instance, instance) shouldEqual true
        pointClass.getMethod("canEqual", Any::class.java).invoke(instance, "s") shouldEqual false
        pointClass.getMethod("productArity").invoke(instance) shouldEqual 2
        pointClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(instance, 0) shouldEqual 1
        pointClass.getMethod("productElementName", Int::class.javaPrimitiveType).invoke(instance, 1) shouldEqual "y"
        pointClass.getMethod("productPrefix").invoke(instance) shouldEqual "Point"
    }

    @Test
    fun `reduced-arity copy overloads exist and source omitted fields via GETFIELD`() {
        // Point(x, y) with the default-argument overload set that survives the erasure filter for two Int fields:
        // drop-y (suppliedIndices [0]) and the zero-arg copy (suppliedIndices []).
        val spec = pointSpec.copy(
            copyOverloads = [
                RuntimeBackingSpec.CopyOverload([0]),
                RuntimeBackingSpec.CopyOverload([]),
            ],
        )
        val result = CaseClassRuntimeBacking.apply(spec, stubPointBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()
        val pointClass = scalaRuntimeClassLoaderOf(
            "kettle/sample/Point" to result.value.rootBytes,
            "kettle/sample/Point$" to result.value.moduleBytes,
        ).loadClass("kettle.sample.Point")

        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(3, 4)

        // copy(Int): supplies x, omits y -- y must come from the receiver's CURRENT field, not a dummy.
        val dropY = pointClass.getMethod("copy", Int::class.javaPrimitiveType).invoke(instance, 10)
        pointClass.getMethod("x").invoke(dropY) shouldEqual 10
        pointClass.getMethod("y").invoke(dropY) shouldEqual 4

        // copy(): supplies nothing -- both fields come from the receiver.
        val zeroArg = pointClass.getMethod("copy").invoke(instance)
        pointClass.getMethod("x").invoke(zeroArg) shouldEqual 3
        pointClass.getMethod("y").invoke(zeroArg) shouldEqual 4

        // the full-arity copy is unchanged and still present.
        val full = pointClass
            .getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(instance, 7, 8)
        pointClass.getMethod("x").invoke(full) shouldEqual 7
        pointClass.getMethod("y").invoke(full) shouldEqual 8
    }

    @Test
    fun `productElement out of range throws IndexOutOfBoundsException`() {
        (val pointClass) = backedFixture()
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(1, 2)
        val method = pointClass.getMethod("productElement", Int::class.javaPrimitiveType)

        val ex = shouldThrow<InvocationTargetException> { method.invoke(instance, 5) }
        ex.cause.shouldBeInstanceOf<IndexOutOfBoundsException>()
    }

    @Test
    fun `productElementName out of range throws IndexOutOfBoundsException`() {
        (val pointClass) = backedFixture()
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(1, 2)
        val method = pointClass.getMethod("productElementName", Int::class.javaPrimitiveType)

        val ex = shouldThrow<InvocationTargetException> { method.invoke(instance, -1) }
        ex.cause.shouldBeInstanceOf<IndexOutOfBoundsException>()
    }

    @Test
    fun `productIterator yields 1 then 2`() {
        (val loader, val pointClass) = backedFixture()
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(1, 2)

        val iterator = pointClass.getMethod("productIterator").invoke(instance)
        val iteratorClass = loader.loadClass("scala.collection.Iterator")
        val hasNext = iteratorClass.getMethod("hasNext")
        val next = iteratorClass.getMethod("next")

        val values = mutableListOf<Any?>()
        while (hasNext.invoke(iterator) as Boolean) {
            values += next.invoke(iterator)
        }
        values shouldEqual listOf<Any?>(1, 2)
    }

    @Test
    fun `apply is idempotent when run against its own output`() {
        val first = CaseClassRuntimeBacking.apply(pointSpec, stubPointBytes())
        first.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()

        val second = CaseClassRuntimeBacking.apply(pointSpec, first.value.rootBytes)
        second.shouldBeInstanceOf<BackingResult.Backed<CaseClassRuntimeBacking.Applied>>()

        ClassFileFacts.read(second.value.rootBytes).methodSignatures shouldEqual
            ClassFileFacts.read(first.value.rootBytes).methodSignatures
    }

    @Test
    fun `apply returns Skipped with the field name when a declared accessor has no matching field`() {
        // stub Point that is missing the 'y' field entirely.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                "kettle/sample/Point",
                null,
                "java/lang/Object",
                null,
            )
            visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, "x", "I", null, null)
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitVarInsn(Opcodes.ALOAD, 0)
                visitVarInsn(Opcodes.ILOAD, 1)
                visitFieldInsn(Opcodes.PUTFIELD, "kettle/sample/Point", "x", "I")
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }

        val result = CaseClassRuntimeBacking.apply(pointSpec, cw.toByteArray())

        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "has no field 'y'"
    }

    @Test
    fun `apply returns Skipped when no constructor matches the real field descriptors`() {
        // stub Point whose <init> descriptor does not match (I I) built from the real fields.
        val cw = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
        with(cw) {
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
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
        }

        val result = CaseClassRuntimeBacking.apply(pointSpec, cw.toByteArray())

        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "no constructor"
    }
}
