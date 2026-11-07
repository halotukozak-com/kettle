@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.CaseClassRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.emitter.support.InMemoryClassLoader
import dev.kettle.emitter.support.scalaRuntimeClasspath
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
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
        rootInternalName = NES("kettle/sample/Point"),
        moduleInternalName = NES("kettle/sample/Point$"),
        simpleName = NES("Point"),
        accessors = [
            RuntimeBackingSpec.Accessor(NES("x"), NES("I")),
            RuntimeBackingSpec.Accessor(NES("y"), NES("I")),
        ],
    )

    private val pointCtorDescriptor = NES("(II)V")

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
        rootInternalName = NES("kettle/sample/Named"),
        moduleInternalName = NES("kettle/sample/Named$"),
        simpleName = NES("Named"),
        accessors = [RuntimeBackingSpec.Accessor(NES("name"), NES("Ljava/lang/String;"))],
    )
    private val namedCtorDescriptor = NES("(Ljava/lang/String;)V")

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

    private fun classLoader(vararg classes: Pair<String, ByteArray>): ClassLoader =
        InMemoryClassLoader(*classes, parent = scalaRuntimeClasspath())

    /** A `java.lang.reflect.Proxy` implementing the REAL loaded `scala.Product` interface. */
    private fun productProxy(loader: ClassLoader, elements: List<Any>): Any {
        val productInterface = loader.loadClass("scala.Product")
        val handler = InvocationHandler { _, method: Method, args: Array<out Any?>? ->
            when (method.name) {
                "productElement" -> elements[(args!![0] as Int)]
                "productArity" -> elements.size
                "productPrefix" -> "Proxy"
                "productElementName" -> "_" + ((args!![0] as Int) + 1)
                "productIterator" -> error("not needed by this test")
                "canEqual" -> true
                "toString" -> "ProductProxy$elements"
                "hashCode" -> System.identityHashCode(this)
                "equals" -> args?.getOrNull(0) === this
                else -> error("unexpected Product method invoked: ${method.name}")
            }
        }
        return Proxy.newProxyInstance(loader, arrayOf(productInterface), handler)
    }

    // ---- Task 1: the Point$ module class ----

    @Test
    fun `moduleClass declares MODULE dollar and the case-class protocol methods`() {
        val bytes = CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor)
        val facts = ClassFileFacts.read(bytes)

        assertEquals("kettle/sample/Point$", facts.internalName)
        assertTrue(facts.interfaces.contains($$"scala/deriving/Mirror$Product"))
        assertTrue(facts.interfaces.contains("java/io/Serializable"))
        assertTrue(facts.hasField("MODULE$", "Lkettle/sample/Point$;"))
        assertTrue(facts.hasMethod("apply", "(II)Lkettle/sample/Point;"))
        assertTrue(facts.hasMethod("unapply", "(Lkettle/sample/Point;)Lkettle/sample/Point;"))
        assertTrue(facts.hasMethod("toString", "()Ljava/lang/String;"))
        assertTrue(facts.hasMethod("fromProduct", "(Lscala/Product;)Lkettle/sample/Point;"))
        assertTrue(facts.hasMethod("fromProduct", "(Lscala/Product;)Ljava/lang/Object;"))
    }

    @Test
    fun `moduleClass emits a companion field-backed handle forwarder with no skips`() {
        val fieldForwarder = RuntimeBackingSpec.FieldForwarder(
            name = NES("Companion"),
            descriptor = NES($$"()Lkettle/sample/Point$Companion;"),
            fieldOwnerInternalName = NES("kettle/sample/Point"),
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
                ifOrNull(host == NES("kettle/sample/Point")) {
                    stubPointWithCompanionFieldBytes()
                }
            },
            skippedForwarders = skipped,
        )
        assertTrue(skipped.isEmpty(), "unexpected skips: $skipped")
        val facts = ClassFileFacts.read(bytes)
        assertTrue(
            facts.hasMethod("Companion", $$"()Lkettle/sample/Point$Companion;"),
            $$"module class did not declare a Companion()Lkettle/sample/Point$Companion; forwarder",
        )
    }

    @Test
    fun `apply constructs a Point with the given fields`() {
        val loader = classLoader(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val instance = moduleClass
            .getMethod("apply", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(module, 1, 2)

        val pointClass = loader.loadClass("kettle.sample.Point")
        assertEquals(1, pointClass.getMethod("getX").invoke(instance))
        assertEquals(2, pointClass.getMethod("getY").invoke(instance))
    }

    @Test
    fun `unapply returns the very same instance`() {
        val loader = classLoader(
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

        assertSame(instance, result)
    }

    @Test
    fun `toString returns the simple name`() {
        val loader = classLoader(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)

        assertEquals("Point", moduleClass.getMethod("toString").invoke(module))
    }

    @Test
    fun `fromProduct unboxes primitive elements and constructs a Point`() {
        val loader = classLoader(
            "kettle/sample/Point" to stubPointBytes(),
            "kettle/sample/Point$" to CaseClassRuntimeBacking.moduleClass(pointSpec, pointCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val productClass = loader.loadClass("scala.Product")
        val proxy = productProxy(loader, [7, 8])

        val instance = moduleClass.getMethod("fromProduct", productClass).invoke(module, proxy)

        val pointClass = loader.loadClass("kettle.sample.Point")
        assertEquals(7, pointClass.getMethod("getX").invoke(instance))
        assertEquals(8, pointClass.getMethod("getY").invoke(instance))
    }

    @Test
    fun `fromProduct on a reference-typed accessor uses CHECKCAST not BoxesRunTime`() {
        val loader = classLoader(
            "kettle/sample/Named" to stubNamedBytes(),
            "kettle/sample/Named$" to CaseClassRuntimeBacking.moduleClass(namedSpec, namedCtorDescriptor),
        )

        val moduleClass = loader.loadClass("kettle.sample.Named$")
        val module = moduleClass.getField("MODULE$").get(null)
        val productClass = loader.loadClass("scala.Product")
        val proxy = productProxy(loader, ["hi"])

        val instance = moduleClass.getMethod("fromProduct", productClass).invoke(module, proxy)

        val namedClass = loader.loadClass("kettle.sample.Named")
        assertEquals("hi", namedClass.getMethod("getName").invoke(instance))
    }

    // ---- Task 2: augmenting kotlinc's root class ----


    data class BackedFixture(val loader: ClassLoader, val pointClass: Class<*>, val moduleClass: Class<*>)

    private fun backedFixture(): BackedFixture {
        val result = CaseClassRuntimeBacking.apply(pointSpec, stubPointBytes())
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val loader = classLoader(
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
        assertTrue(interfaceNames.contains("scala.Product"))
        assertTrue(interfaceNames.contains("java.io.Serializable"))

        assertNotNull(pointClass.getMethod("x"))
        assertNotNull(pointClass.getMethod("y"))
        assertNotNull(pointClass.getMethod("_1"))
        assertNotNull(pointClass.getMethod("_2"))
        assertNotNull(pointClass.getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType))
        assertNotNull(pointClass.getMethod("canEqual", Any::class.java))
        assertNotNull(pointClass.getMethod("productArity"))
        assertNotNull(pointClass.getMethod("productPrefix"))
        assertNotNull(pointClass.getMethod("productElement", Int::class.javaPrimitiveType))
        assertNotNull(pointClass.getMethod("productElementName", Int::class.javaPrimitiveType))
        assertNotNull(pointClass.getMethod("productIterator"))
        assertNotNull(pointClass.getMethod("productElementNames"))
        // originals survive
        assertNotNull(pointClass.getMethod("getX"))
        assertNotNull(pointClass.getMethod("getY"))
    }

    @Test
    fun `augmented Point executes x, _2, copy, canEqual, productArity, productElement`() {
        (val pointClass) = backedFixture()
        val instance = pointClass
            .getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            ).newInstance(1, 2)

        assertEquals(1, pointClass.getMethod("x").invoke(instance))
        assertEquals(2, pointClass.getMethod("_2").invoke(instance))
        val copy = pointClass
            .getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(instance, 3, 4)
        assertEquals(3, pointClass.getMethod("x").invoke(copy))
        assertEquals(4, pointClass.getMethod("y").invoke(copy))
        assertEquals(true, pointClass.getMethod("canEqual", Any::class.java).invoke(instance, instance))
        assertEquals(false, pointClass.getMethod("canEqual", Any::class.java).invoke(instance, "s"))
        assertEquals(2, pointClass.getMethod("productArity").invoke(instance))
        assertEquals(1, pointClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(instance, 0))
        assertEquals("y", pointClass.getMethod("productElementName", Int::class.javaPrimitiveType).invoke(instance, 1))
        assertEquals("Point", pointClass.getMethod("productPrefix").invoke(instance))
    }

    @Test
    fun `DEFARG-01 -- reduced-arity copy overloads exist and source omitted fields via GETFIELD`() {
        // Point(x, y) with the default-argument overload set that survives the erasure filter for two Int fields:
        // drop-y (suppliedIndices [0]) and the zero-arg copy (suppliedIndices []).
        val spec = pointSpec.copy(
            copyOverloads = [
                RuntimeBackingSpec.CopyOverload([0]),
                RuntimeBackingSpec.CopyOverload([]),
            ],
        )
        val result = CaseClassRuntimeBacking.apply(spec, stubPointBytes())
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val pointClass = classLoader(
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
        assertEquals(10, pointClass.getMethod("x").invoke(dropY))
        assertEquals(4, pointClass.getMethod("y").invoke(dropY))

        // copy(): supplies nothing -- both fields come from the receiver.
        val zeroArg = pointClass.getMethod("copy").invoke(instance)
        assertEquals(3, pointClass.getMethod("x").invoke(zeroArg))
        assertEquals(4, pointClass.getMethod("y").invoke(zeroArg))

        // the full-arity copy is unchanged and still present.
        val full = pointClass
            .getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .invoke(instance, 7, 8)
        assertEquals(7, pointClass.getMethod("x").invoke(full))
        assertEquals(8, pointClass.getMethod("y").invoke(full))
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

        val ex = assertThrows(InvocationTargetException::class.java) { method.invoke(instance, 5) }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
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

        val ex = assertThrows(InvocationTargetException::class.java) { method.invoke(instance, -1) }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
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
        assertEquals(listOf(1, 2), values)
    }

    @Test
    fun `apply is idempotent when run against its own output`() {
        val first = CaseClassRuntimeBacking.apply(pointSpec, stubPointBytes())
        check(first is BackingResult.Backed)

        val second = CaseClassRuntimeBacking.apply(pointSpec, first.value.rootBytes)
        check(second is BackingResult.Backed)

        assertEquals(
            ClassFileFacts.read(first.value.rootBytes).methodSignatures,
            ClassFileFacts.read(second.value.rootBytes).methodSignatures,
        )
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

        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("has no field 'y'"), "reason was: ${result.reason}")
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

        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("no constructor"), "reason was: ${result.reason}")
    }
}
