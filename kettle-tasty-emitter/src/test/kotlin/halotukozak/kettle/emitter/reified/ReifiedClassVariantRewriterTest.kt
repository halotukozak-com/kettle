@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.forwarderLine
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.parseForwarder
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Ok
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Skip
import halotukozak.kettle.emitter.support.InMemoryClassLoader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldBeBlank
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.Label
import org.objectweb.asm.Opcodes
import org.objectweb.asm.util.CheckClassAdapter
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.net.URLClassLoader
import kotlin.jvm.internal.Reflection
import kotlin.reflect.KType
import kotlin.reflect.KTypeProjection
import kotlin.reflect.typeOf
import org.objectweb.asm.Type as AsmType

private const val TYPE_OF_KIND = 6

/**
 * Proves [ReifiedClassVariantRewriter] on host methods hand-built to the exact shape `javap` shows for
 * kotlinc 2.4 output of `inline fun <reified T> ...` (marker call, then the placeholder operation on
 * `java.lang.Object`). The rewritten instructions are replayed into a real instance method that is loaded
 * and executed on a real JVM, which also runs the bytecode verifier.
 */
class ReifiedClassVariantRewriterTest {
    private val rkt = JvmInternalName("kettle/sample/RKt")
    private val marker = NES("reifiedOperationMarker")
    private val intrinsics = JvmInternalName("kotlin/jvm/internal/Intrinsics")

    private fun MethodVisitor.marker(kind: Int, name: String) {
        if (kind > 5) {
            visitIntInsn(Opcode.BIPUSH, kind)
        } else {
            visitInsn(
                when (kind) {
                    0 -> Opcode.ICONST_0
                    1 -> Opcode.ICONST_1
                    2 -> Opcode.ICONST_2
                    3 -> Opcode.ICONST_3
                    4 -> Opcode.ICONST_4
                    else -> Opcode.ICONST_5
                },
            )
        }
        visitLdcInsn(name)
        visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, marker, Descriptor("(ILjava/lang/String;)V"), false)
    }

    private fun hostWith(vararg methods: Triple<String, String, MethodVisitor.() -> Unit>): ByteArray =
        classWith(rkt, *methods)

    private fun classWith(
        className: JvmInternalName,
        vararg methods: Triple<String, String, MethodVisitor.() -> Unit>,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            className,
            superName = JvmInternalName("java/lang/Object"),
        )
        for ((name, descriptor, body) in methods) {
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                    NES(name),
                    Descriptor(descriptor),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                body()
                visitMaxs(0, 0)
                visitEnd()
            }
        }
        visitEnd()
        toByteArray()
    }

    /** `isA`: `iconst_0; istore_1; aload_0; marker(3, "T"); instanceof Object; ireturn`. */
    private val isA: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isA", "(Ljava/lang/Object;)Z") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
        }

    /** `classNameOfT`: `T::class.java.simpleName`. */
    private val classNameOfT: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("classNameOfT", "()Ljava/lang/String;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 0)
            marker(4, "T")
            visitLdcInsn(AsmType.getObjectType("java/lang/Object"))
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Class"))
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/Class"),
                NES("getSimpleName"),
                Descriptor("()Ljava/lang/String;"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }

    /** `newArrayOfT`: `arrayOfNulls<T>(n)`, kind 0 named `T?` followed by the placeholder `anewarray`. */
    private val newArrayOfT: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("newArrayOfT", "(I)[Ljava/lang/Object;") {
            visitVarInsn(Opcode.ILOAD, 0)
            marker(0, "T?")
            visitTypeInsn(Opcode.ANEWARRAY, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.ARETURN)
        }

    /** `enumConstantsOfT`: `enumValues<T>()`, kind 5 followed by the placeholder `iconst_0; anewarray Enum`. */
    private val enumConstantsOfT: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("enumConstantsOfT", "()[Ljava/lang/Enum;") {
            marker(5, "T")
            visitInsn(Opcode.ICONST_0)
            visitTypeInsn(Opcode.ANEWARRAY, JvmInternalName("java/lang/Enum"))
            visitInsn(Opcode.ARETURN)
        }

    /** `castTo`: `x as T`. */
    private val castTo: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("castTo", "(Ljava/lang/Object;)Ljava/lang/Object;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(1, "T")
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.ARETURN)
        }

    /** `either<T, U>(a: Long, x: Any?)`: `x is T || x is U`, a wide parameter, a branch and a local. */
    private val either: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("either", "(JLjava/lang/Object;)Z") {
            val yes = Label()
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 3)
            visitVarInsn(Opcode.ALOAD, 2)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitJumpInsn(Opcode.IFNE, yes)
            visitVarInsn(Opcode.ALOAD, 2)
            marker(3, "U")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
            visitLabel(yes)
            visitInsn(Opcode.ICONST_1)
            visitInsn(Opcode.IRETURN)
        }

    /** `isA$default(x, mask, marker)`: `x = null` when bit 0 of the mask is set, then `x is T`, with a local above the marker. */
    private val isADefault: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isA\$default", "(Ljava/lang/Object;ILjava/lang/Object;)Z") {
            val supplied = Label()
            visitVarInsn(Opcode.ILOAD, 1)
            visitInsn(Opcode.ICONST_1)
            visitInsn(Opcode.IAND)
            visitJumpInsn(Opcode.IFEQ, supplied)
            visitInsn(Opcode.ACONST_NULL)
            visitVarInsn(Opcode.ASTORE, 0)
            visitLabel(supplied)
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 3)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
        }

    /** `isA$default(x, mask, marker)` whose default for `x` is the string `"dflt"`. */
    private val isAStringDefault: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isA\$default", "(Ljava/lang/Object;ILjava/lang/Object;)Z") {
            val supplied = Label()
            visitVarInsn(Opcode.ILOAD, 1)
            visitInsn(Opcode.ICONST_1)
            visitInsn(Opcode.IAND)
            visitJumpInsn(Opcode.IFEQ, supplied)
            visitLdcInsn("dflt")
            visitVarInsn(Opcode.ASTORE, 0)
            visitLabel(supplied)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
        }

    private val singleton = JvmInternalName("kettle/sample/RKt\$block\$1")

    /**
     * `object : Predicate<Any?> { override fun test(x) = x is T }` as kotlinc compiles a stateless default lambda of
     * a reified function: a private constructor, an `INSTANCE` field and a class initializer that opens with
     * `needClassReification`.
     */
    private val singletonLambda: ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            singleton,
            superName = JvmInternalName("java/lang/Object"),
            interfaces = listOf(JvmInternalName("java/util/function/Predicate")),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("L$singleton;"),
            null,
            null,
        )?.visitEnd()
        with(visitMethod(AccessFlag.PRIVATE, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.PUBLIC, NES("test"), Descriptor("(Ljava/lang/Object;)Z")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 1)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, NES("needClassReification"), Descriptor("()V"), false)
            visitTypeInsn(Opcode.NEW, singleton)
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, singleton, NES("<init>"), Descriptor("()V"), false)
            visitFieldInsn(Opcode.PUTSTATIC, singleton, NES("INSTANCE"), Descriptor("L$singleton;"))
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    /** `matches$default(p, mask, marker)`: `p` defaults to the singleton lambda; then `p.test("s")`. */
    private val matchesDefault: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("matches\$default", "(Ljava/lang/Object;ILjava/lang/Object;)Z") {
            val supplied = Label()
            visitVarInsn(Opcode.ILOAD, 1)
            visitInsn(Opcode.ICONST_1)
            visitInsn(Opcode.IAND)
            visitJumpInsn(Opcode.IFEQ, supplied)
            visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, NES("needClassReification"), Descriptor("()V"), false)
            visitFieldInsn(Opcode.GETSTATIC, singleton, NES("INSTANCE"), Descriptor("L$singleton;"))
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/util/function/Predicate"))
            visitVarInsn(Opcode.ASTORE, 0)
            visitLabel(supplied)
            visitVarInsn(Opcode.ALOAD, 0)
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/util/function/Predicate"))
            visitLdcInsn("s")
            visitMethodInsn(
                Opcode.INVOKEINTERFACE,
                JvmInternalName("java/util/function/Predicate"),
                NES("test"),
                Descriptor("(Ljava/lang/Object;)Z"),
                true,
            )
            visitInsn(Opcode.IRETURN)
        }

    private fun rewrite(
        hostBytes: ByteArray,
        name: String,
        descriptor: String,
        vararg reified: String,
        hostClassBytes: (JvmInternalName) -> ByteArray? = { null },
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        kTypeParameters: Set<String> = emptySet(),
    ): ReifiedClassVariantRewriter.Result = ReifiedClassVariantRewriter.rewrite(
        hostBytes,
        NES(name),
        Descriptor(descriptor),
        reified.map { NES(it) },
        hostClassBytes = hostClassBytes,
        externalClassBytes = externalClassBytes,
        kTypeParameters = kTypeParameters.mapTo(mutableSetOf()) { NES(it) },
    )

    private fun emptyClass(access: AccessFlag): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            access or AccessFlag.SUPER,
            JvmInternalName("kettle/sample/Other"),
            superName = JvmInternalName("java/lang/Object"),
        )
        visitEnd()
        toByteArray()
    }

    private fun classWithPublicConstructor(access: AccessFlag): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                access or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/Other"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/Object"),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(1, 1)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    /** A reified `is` check on a null whose result is dropped, so a body under test still holds a marker. */
    private fun MethodVisitor.markedIsCheck() {
        visitInsn(Opcode.ACONST_NULL)
        marker(3, "T")
        visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
        visitInsn(Opcode.POP)
    }

    private val newOther: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("newOther", "()Ljava/lang/Object;") {
            markedIsCheck()
            visitTypeInsn(Opcode.NEW, JvmInternalName("kettle/sample/Other"))
            visitInsn(Opcode.DUP)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("kettle/sample/Other"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }

    private val instanceOfOther: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isOther", "(Ljava/lang/Object;)Z") {
            markedIsCheck()
            visitVarInsn(Opcode.ALOAD, 0)
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("kettle/sample/Other"))
            visitInsn(Opcode.IRETURN)
        }

    /** Loads a facade whose single instance method [name]`[descriptor]` carries [ops] plus [returnOpcode]. */
    private fun loadFacade(
        name: String,
        descriptor: String,
        ops: List<(MethodVisitor) -> Unit>,
        returnOpcode: Opcode,
        extraClasses: Map<JvmInternalName, ByteArray> = emptyMap(),
        parent: ClassLoader? = null,
    ): Any = loadVariantFacade(name, descriptor, ops, returnOpcode, extraClasses, parent, javaClass.classLoader)

    /** A real `scala.reflect.ClassTag` for [cls], built reflectively as the module has no Scala dependency. */
    private fun tag(cls: Class<*>): Any {
        val companion = Class.forName("scala.reflect.ClassTag\$").getField("MODULE\$").get(null)
        return companion.javaClass.methods
            .single { it.name == "apply" }
            .invoke(companion, cls)
    }

    private fun Any.call(name: String, vararg args: Any?): Any? =
        javaClass.methods.single { it.name == name }.invoke(this, *args)

    @Test
    fun `an is-check variant takes a Class and matches the Kotlin result on a real JVM`() {
        val result = rewrite(hostWith(isA), "isA", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade("isA", "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z", result.ops, Opcode.IRETURN)

        facade.call("isA", "s", tag(String::class.java)) shouldEqual true
        facade.call("isA", 1, tag(String::class.java)) shouldEqual false
        facade.call("isA", null, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `a default bridge variant takes the ClassTag before the mask and runs with the default taken and with the value supplied`() {
        val result = rewrite(hostWith(isADefault), "isA\$default", "(Ljava/lang/Object;ILjava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "isA\$default",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;ILjava/lang/Object;)Z",
            result.ops,
            Opcode.IRETURN,
        )

        facade.call("isA\$default", "s", tag(String::class.java), 0, null) shouldEqual true
        facade.call("isA\$default", 1, tag(String::class.java), 0, null) shouldEqual false
        facade.call("isA\$default", "s", tag(String::class.java), 1, null) shouldEqual false
        facade.call("isA\$default", 5, tag(Int::class.javaPrimitiveType!!), 0, null) shouldEqual true
    }

    @Test
    fun `an is-check on a primitive type parameter matches the boxed value`() {
        val result = rewrite(hostWith(isA), "isA", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade("isA", "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z", result.ops, Opcode.IRETURN)

        facade.call("isA", 5, tag(Int::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("isA", 5L, tag(Int::class.javaPrimitiveType!!)) shouldEqual false
        facade.call("isA", 5L, tag(Long::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("isA", true, tag(Boolean::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("isA", "s", tag(Boolean::class.javaPrimitiveType!!)) shouldEqual false
    }

    @Test
    fun `an as-cast on a primitive type parameter returns the boxed value`() {
        val result = rewrite(hostWith(castTo), "castTo", "(Ljava/lang/Object;)Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "castTo",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("castTo", 3, tag(Int::class.javaPrimitiveType!!)) shouldEqual 3
        facade.call("castTo", 3L, tag(Long::class.javaPrimitiveType!!)) shouldEqual 3L
        shouldThrow<InvocationTargetException> { facade.call("castTo", 3L, tag(Int::class.javaPrimitiveType!!)) }
            .targetException
            .shouldBeInstanceOf<ClassCastException>()
    }

    @Test
    fun `a class-literal variant returns the Class it was given`() {
        val result = rewrite(hostWith(classNameOfT), "classNameOfT", "()Ljava/lang/String;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade =
            loadFacade("classNameOfT", "(Lscala/reflect/ClassTag;)Ljava/lang/String;", result.ops, Opcode.ARETURN)

        facade.call("classNameOfT", tag(String::class.java)) shouldEqual "String"
        facade.call("classNameOfT", tag(Int::class.javaPrimitiveType!!)) shouldEqual "int"
    }

    @Test
    fun `an array creation variant builds an array of the boxed class`() {
        val result = rewrite(hostWith(newArrayOfT), "newArrayOfT", "(I)[Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade =
            loadFacade("newArrayOfT", "(ILscala/reflect/ClassTag;)[Ljava/lang/Object;", result.ops, Opcode.ARETURN)

        (facade.call("newArrayOfT", 2, tag(String::class.java)) as Array<*>).javaClass.name shouldEqual
            "[Ljava.lang.String;"
        (facade.call("newArrayOfT", 3, tag(Int::class.javaPrimitiveType!!)) as Array<*>).javaClass.name shouldEqual
            "[Ljava.lang.Integer;"
    }

    @Test
    fun `an enum constants variant returns the constants of the class it was given`() {
        val result = rewrite(hostWith(enumConstantsOfT), "enumConstantsOfT", "()[Ljava/lang/Enum;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade =
            loadFacade("enumConstantsOfT", "(Lscala/reflect/ClassTag;)[Ljava/lang/Enum;", result.ops, Opcode.ARETURN)

        (facade.call("enumConstantsOfT", tag(Thread.State::class.java)) as Array<*>).toList() shouldEqual
            Thread.State.entries
    }

    @Test
    fun `an as-cast variant casts through the Class and throws on a mismatch`() {
        val result = rewrite(hostWith(castTo), "castTo", "(Ljava/lang/Object;)Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "castTo",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("castTo", "s", tag(String::class.java)) shouldEqual "s"
        shouldThrow<InvocationTargetException> { facade.call("castTo", 1, tag(String::class.java)) }
            .targetException
            .shouldBeInstanceOf<ClassCastException>()
    }

    @Test
    fun `two reified parameters, a wide parameter, a branch and a local keep their slots apart`() {
        val result = rewrite(hostWith(either), "either", "(JLjava/lang/Object;)Z", "T", "U")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "either",
            "(JLjava/lang/Object;Lscala/reflect/ClassTag;Lscala/reflect/ClassTag;)Z",
            result.ops,
            Opcode.IRETURN,
        )

        facade.call("either", 7L, "s", tag(String::class.java), tag(Int::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("either", 7L, 5, tag(String::class.java), tag(Int::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("either", 7L, 2.0, tag(String::class.java), tag(Int::class.javaPrimitiveType!!)) shouldEqual false
    }

    @Test
    fun `an unknown marker kind is refused with its kind named`() {
        val typeOf: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("typeOfT", "()Ljava/lang/Object;") {
                visitIntInsn(Opcode.BIPUSH, 7)
                visitLdcInsn("T")
                visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, marker, Descriptor("(ILjava/lang/String;)V"), false)
                visitInsn(Opcode.ACONST_NULL)
                visitInsn(Opcode.ARETURN)
            }
        val result = rewrite(hostWith(typeOf), "typeOfT", "()Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "marker kind 7"
    }

    @Test
    fun `a type instruction on a public class of the same input is kept`() {
        val result = rewrite(
            hostWith(instanceOfOther),
            "isOther",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = { emptyClass(AccessFlag.PUBLIC) },
        )
        result.shouldBeInstanceOf<Ok>()
    }

    @Test
    fun `a type instruction on a non-public class of the same input is refused`() {
        val result = rewrite(
            hostWith(instanceOfOther),
            "isOther",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = { emptyClass(AccessFlag(0)) },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "kettle/sample/Other"
    }

    @Test
    fun `a public constructor of a public class of the same input is kept`() {
        val result = rewrite(
            hostWith(newOther),
            "newOther",
            "()Ljava/lang/Object;",
            "T",
            hostClassBytes = { classWithPublicConstructor(AccessFlag.PUBLIC) },
        )
        result.shouldBeInstanceOf<Ok>()
    }

    @Test
    fun `a constructor of a non-public class of the same input is refused`() {
        val result = rewrite(
            hostWith(newOther),
            "newOther",
            "()Ljava/lang/Object;",
            "T",
            hostClassBytes = { classWithPublicConstructor(AccessFlag(0)) },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "kettle/sample/Other"
    }

    @Test
    fun `a type instruction on a class absent from the input is refused`() {
        val result = rewrite(hostWith(instanceOfOther), "isOther", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a marker naming a type parameter that has no Class parameter is refused`() {
        val result = rewrite(hostWith(isA), "isA", "(Ljava/lang/Object;)Z", "U")
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "T"
    }

    private val part = JvmInternalName("kettle/sample/RKt__Part")

    /** The multi-file facade stub kotlinc emits: loads the parameters and forwards to the part's method. */
    private val isAStub: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isA", "(Ljava/lang/Object;)Z") {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESTATIC, part, NES("isAReified"), Descriptor("(Ljava/lang/Object;)Z"), false)
            visitInsn(Opcode.IRETURN)
        }

    private val partBytes: ByteArray = classWith(part, Triple("isAReified", isA.second, isA.third))

    private fun stubInput(owner: JvmInternalName): ByteArray? = if (owner == part) partBytes else null

    @Test
    fun `a multi-file facade stub is resolved to its part class and the part body is rewritten`() {
        val result = rewrite(
            hostWith(isAStub),
            "isA",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = ::stubInput,
        )
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade("isA", "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z", result.ops, Opcode.IRETURN)

        facade.call("isA", "s", tag(String::class.java)) shouldEqual true
        facade.call("isA", 1, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `a multi-file facade stub whose part is absent from the input is refused`() {
        val result = rewrite(hostWith(isAStub), "isA", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a host that never uses its type parameter reifiedly is replayed unchanged`() {
        val unmarked: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("unmarked", "(Ljava/lang/Object;)Z") {
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.IRETURN)
            }

        rewrite(hostWith(unmarked), "unmarked", "(Ljava/lang/Object;)Z", "T").shouldBeInstanceOf<Ok>()
    }

    @Test
    fun `a host holding no marker that calls a marker-holding method of its own class is refused`() {
        val delegating: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("delegating", "(Ljava/lang/Object;)Z") {
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(Opcode.INVOKESTATIC, rkt, NES("isA"), Descriptor("(Ljava/lang/Object;)Z"), false)
                visitInsn(Opcode.IRETURN)
            }
        val hostBytes = hostWith(isA, delegating)

        val result = rewrite(
            hostBytes,
            "delegating",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = { name -> hostBytes.takeIf { name == rkt } },
        )

        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "marker"
    }

    @Test
    fun `a host that does not declare the method is refused`() {
        val result = rewrite(hostWith(isA), "missing", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Skip>()
    }

    private val comparable = AsmType.getObjectType("java/lang/Comparable")

    /** `inline fun <reified T : Comparable<T>> boundName()`: the class literal placeholder is the bound. */
    private val boundedClassLiteral: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("boundName", "()Ljava/lang/String;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 0)
            marker(4, "T")
            visitLdcInsn(comparable)
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Class"))
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/Class"),
                NES("getSimpleName"),
                Descriptor("()Ljava/lang/String;"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }

    /** `inline fun <reified T : Throwable> isThrowable(x: Any?)`: the `is` placeholder is the bound. */
    private val boundedIs: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("isThrowable", "(Ljava/lang/Object;)Z") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Throwable"))
            visitInsn(Opcode.IRETURN)
        }

    /** `inline fun <reified T : Throwable> messageOf(x: Any?)`: `(x as T).message` needs the static type. */
    private val boundedAs: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("messageOf", "(Ljava/lang/Object;)Ljava/lang/String;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(1, "T")
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Throwable"))
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/Throwable"),
                NES("getMessage"),
                Descriptor("()Ljava/lang/String;"),
                false,
            )
            visitInsn(Opcode.ARETURN)
        }

    @Test
    fun `a bounded class literal placeholder is replaced by the raw class`() {
        val result = rewrite(hostWith(boundedClassLiteral), "boundName", "()Ljava/lang/String;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade =
            loadFacade("boundName", "(Lscala/reflect/ClassTag;)Ljava/lang/String;", result.ops, Opcode.ARETURN)

        facade.call("boundName", tag(String::class.java)) shouldEqual "String"
    }

    @Test
    fun `a bounded is-check placeholder becomes isInstance on the boxed class`() {
        val result = rewrite(hostWith(boundedIs), "isThrowable", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade =
            loadFacade("isThrowable", "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z", result.ops, Opcode.IRETURN)

        facade.call("isThrowable", IllegalStateException("x"), tag(IllegalStateException::class.java)) shouldEqual true
        facade.call("isThrowable", "s", tag(IllegalStateException::class.java)) shouldEqual false
    }

    @Test
    fun `a bounded as-cast keeps the bound as the static type for later bytecode`() {
        val result = rewrite(hostWith(boundedAs), "messageOf", "(Ljava/lang/Object;)Ljava/lang/String;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "messageOf",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/String;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("messageOf", IllegalStateException("boom"), tag(IllegalStateException::class.java)) shouldEqual
            "boom"
        shouldThrow<InvocationTargetException> {
            facade.call("messageOf", "s", tag(IllegalStateException::class.java))
        }.targetException.shouldBeInstanceOf<ClassCastException>()
    }

    private val external = JvmInternalName("kettle/ext/Target")

    private fun externalClass(classAccess: AccessFlag, methodAccess: AccessFlag): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                classAccess or AccessFlag.SUPER,
                external,
                superName = JvmInternalName("java/lang/Object"),
            )
            with(visitMethod(methodAccess or AccessFlag.STATIC, NES("m"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    private val callsExternalHost: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("callsExternal", "()V") {
            markedIsCheck()
            visitMethodInsn(Opcode.INVOKESTATIC, external, NES("m"), Descriptor("()V"), false)
            visitInsn(Opcode.RETURN)
        }

    private fun callsExternal(
        input: (JvmInternalName) -> ByteArray? = { null },
        outside: (JvmInternalName) -> ByteArray? = { null },
    ) = rewrite(
        hostWith(callsExternalHost),
        "callsExternal",
        "()V",
        "T",
        hostClassBytes = input,
        externalClassBytes = outside,
    )

    private fun only(bytes: ByteArray): (JvmInternalName) -> ByteArray? = { name -> bytes.takeIf { name == external } }

    @Test
    fun `a public member of a public class outside the input is accepted through the external source`() {
        callsExternal(outside = only(externalClass(AccessFlag.PUBLIC, AccessFlag.PUBLIC))).shouldBeInstanceOf<Ok>()
    }

    @Test
    fun `a protected member of a classpath class is refused`() {
        val result = callsExternal(outside = only(externalClass(AccessFlag.PUBLIC, AccessFlag.PROTECTED)))
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "kettle/ext/Target"
    }

    @Test
    fun `a package-private member of a classpath class is refused`() {
        callsExternal(outside = only(externalClass(AccessFlag.PUBLIC, AccessFlag(0)))).shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a public member of a non-public classpath class is refused`() {
        callsExternal(outside = only(externalClass(AccessFlag(0), AccessFlag.PUBLIC))).shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a call outside the input is refused without an external source`() {
        callsExternal().shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a private member of a class of the input is refused even when the external source has a public one`() {
        callsExternal(
            input = only(externalClass(AccessFlag.PUBLIC, AccessFlag.PRIVATE)),
            outside = only(externalClass(AccessFlag.PUBLIC, AccessFlag.PUBLIC)),
        ).shouldBeInstanceOf<Skip>()
    }

    @Test
    fun `a multi-file part found only through the external source is not followed`() {
        val result = rewrite(
            hostWith(isAStub),
            "isA",
            "(Ljava/lang/Object;)Z",
            "T",
            externalClassBytes = ::stubInput,
        )
        result.shouldBeInstanceOf<Skip>()
    }

    private val concatBootstrap = org.objectweb.asm.Handle(
        org.objectweb.asm.Opcodes.H_INVOKESTATIC,
        "java/lang/invoke/StringConcatFactory",
        "makeConcatWithConstants",
        "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
            "Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",
        false,
    )

    private val lambdaBootstrap = org.objectweb.asm.Handle(
        org.objectweb.asm.Opcodes.H_INVOKESTATIC,
        "java/lang/invoke/LambdaMetafactory",
        "metafactory",
        "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
            "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)" +
            "Ljava/lang/invoke/CallSite;",
        false,
    )

    private val concatenating: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("describe", "(Ljava/lang/Object;)Ljava/lang/String;") {
            markedIsCheck()
            visitVarInsn(Opcode.ALOAD, 0)
            visitInvokeDynamicInsn(
                NES("makeConcatWithConstants"),
                Descriptor("(Ljava/lang/Object;)Ljava/lang/String;"),
                concatBootstrap,
                "got \u0001!",
            )
            visitInsn(Opcode.ARETURN)
        }

    private val withLambda: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("supplier", "()Ljava/lang/Object;") {
            markedIsCheck()
            visitInvokeDynamicInsn(
                NES("get"),
                Descriptor("()Ljava/util/function/Supplier;"),
                lambdaBootstrap,
                AsmType.getMethodType("()Ljava/lang/Object;"),
                org.objectweb.asm.Handle(
                    org.objectweb.asm.Opcodes.H_INVOKESTATIC,
                    "kettle/sample/RKt",
                    "lambda\$0",
                    "()Ljava/lang/Object;",
                    false,
                ),
                AsmType.getMethodType("()Ljava/lang/Object;"),
            )
            visitInsn(Opcode.ARETURN)
        }

    @Test
    fun `a string-concat invokedynamic is replayed`() {
        val result = rewrite(hostWith(concatenating), "describe", "(Ljava/lang/Object;)Ljava/lang/String;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "describe",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/String;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("describe", 42, tag(String::class.java)) shouldEqual "got 42!"
    }

    private val typeSwitchBootstrap = org.objectweb.asm.Handle(
        org.objectweb.asm.Opcodes.H_INVOKESTATIC,
        "java/lang/runtime/SwitchBootstraps",
        "typeSwitch",
        "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
            "[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",
        false,
    )

    /** `when (x) { is String -> "s"; is <second> -> "i"; else -> "other" }` as kotlinc compiles it for Java 21+. */
    private fun typeSwitching(second: String): Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("kind", "(Ljava/lang/Object;)Ljava/lang/String;") {
            val string = Label()
            val other = Label()
            val fallback = Label()
            markedIsCheck()
            visitVarInsn(Opcode.ALOAD, 0)
            visitInsn(Opcode.ICONST_0)
            visitInvokeDynamicInsn(
                NES("typeSwitch"),
                Descriptor("(Ljava/lang/Object;I)I"),
                typeSwitchBootstrap,
                AsmType.getObjectType("java/lang/String"),
                AsmType.getObjectType(second),
            )
            visitTableSwitchInsn(0, 1, fallback, string, other)
            visitLabel(string)
            visitLdcInsn("s")
            visitInsn(Opcode.ARETURN)
            visitLabel(other)
            visitLdcInsn("i")
            visitInsn(Opcode.ARETURN)
            visitLabel(fallback)
            visitLdcInsn("other")
            visitInsn(Opcode.ARETURN)
        }

    @Test
    fun `a typeSwitch invokedynamic and its tableswitch are replayed`() {
        val result = rewrite(
            hostWith(typeSwitching("java/lang/Integer")),
            "kind",
            "(Ljava/lang/Object;)Ljava/lang/String;",
            "T",
        )
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "kind",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/String;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("kind", "a", tag(String::class.java)) shouldEqual "s"
        facade.call("kind", 2, tag(String::class.java)) shouldEqual "i"
        facade.call("kind", 3L, tag(String::class.java)) shouldEqual "other"
    }

    @Test
    fun `a typeSwitch over a non-public class of the input is refused`() {
        val result = rewrite(
            hostWith(typeSwitching("kettle/sample/Other")),
            "kind",
            "(Ljava/lang/Object;)Ljava/lang/String;",
            "T",
            hostClassBytes = { emptyClass(AccessFlag(0)) },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "typeSwitch"
    }

    @Test
    fun `a lambda invokedynamic is still refused`() {
        val result = rewrite(hostWith(withLambda), "supplier", "()Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "invokedynamic"
    }

    /** `try { x.toString(); return x is T } catch (NullPointerException) { return false }`. */
    private fun guardedIs(handlerType: String): Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("guarded", "(Ljava/lang/Object;)Z") {
            val start = Label()
            val end = Label()
            val handler = Label()
            visitTryCatchBlock(
                start,
                end,
                handler,
                halotukozak.kettle.emitter.asm.Type
                    .getObjectType(JvmInternalName(handlerType)),
            )
            visitLabel(start)
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/Object"),
                NES("toString"),
                Descriptor("()Ljava/lang/String;"),
                false,
            )
            visitInsn(Opcode.POP)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
            visitLabel(end)
            visitLabel(handler)
            visitInsn(Opcode.POP)
            visitInsn(Opcode.ICONST_0)
            visitInsn(Opcode.IRETURN)
        }

    /** `try { x.toString(); return "ok" } catch (t: Throwable) { if (t is T) return t else throw t }`. */
    private val rethrowingUnlessT: Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("catching", "(Ljava/lang/Object;)Ljava/lang/Object;") {
            val start = Label()
            val end = Label()
            val handler = Label()
            val rethrow = Label()
            visitTryCatchBlock(
                start,
                end,
                handler,
                halotukozak.kettle.emitter.asm.Type
                    .getObjectType(JvmInternalName("java/lang/Throwable")),
            )
            visitLabel(start)
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/Object"),
                NES("toString"),
                Descriptor("()Ljava/lang/String;"),
                false,
            )
            visitInsn(Opcode.POP)
            visitLdcInsn("ok")
            visitInsn(Opcode.ARETURN)
            visitLabel(end)
            visitLabel(handler)
            visitVarInsn(Opcode.ASTORE, 1)
            visitVarInsn(Opcode.ALOAD, 1)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitJumpInsn(Opcode.IFEQ, rethrow)
            visitVarInsn(Opcode.ALOAD, 1)
            visitInsn(Opcode.ARETURN)
            visitLabel(rethrow)
            visitVarInsn(Opcode.ALOAD, 1)
            visitInsn(Opcode.ATHROW)
        }

    @Test
    fun `a try-catch block with a platform handler type is replayed and its handler runs`() {
        val descriptor = "(Ljava/lang/Object;)Z"
        val result = rewrite(hostWith(guardedIs("java/lang/NullPointerException")), "guarded", descriptor, "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade("guarded", "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z", result.ops, Opcode.IRETURN)

        facade.call("guarded", "s", tag(String::class.java)) shouldEqual true
        facade.call("guarded", 1, tag(String::class.java)) shouldEqual false
        facade.call("guarded", null, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `a catch-all handler that tests the caught value against the tag rethrows a non-matching one`() {
        val result = rewrite(hostWith(rethrowingUnlessT), "catching", "(Ljava/lang/Object;)Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "catching",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("catching", "s", tag(NullPointerException::class.java)) shouldEqual "ok"
        facade
            .call("catching", null, tag(NullPointerException::class.java))
            .shouldBeInstanceOf<NullPointerException>()
        shouldThrow<InvocationTargetException> {
            facade.call("catching", null, tag(IllegalStateException::class.java))
        }.targetException.shouldBeInstanceOf<NullPointerException>()
    }

    @Test
    fun `a replayed try-catch body passes the bytecode checker inside the module facade`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("guarded"),
            descriptor = Descriptor("(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z"),
            hostInternalName = rkt,
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/Object;)Z"),
            reifiedClassParams = [NES("T")],
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Tops\$package"),
            moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [forwarder], defaultForwarders = []),
        )
        val hostBytes = hostWith(guardedIs("java/lang/NullPointerException"))
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host.toString() == rkt.toString()) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()
    }

    @Test
    fun `a try-catch block whose handler type is a non-public class is refused`() {
        val result = rewrite(
            hostWith(guardedIs("kettle/sample/Other")),
            "guarded",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = { emptyClass(AccessFlag(0)) },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "kettle/sample/Other"
    }

    @Test
    fun `the module facade backs a Class-taking forwarder with the rewritten host body and the sidecar keeps it`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("isA"),
            descriptor = Descriptor("(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z"),
            hostInternalName = rkt,
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/Object;)Z"),
            reifiedClassParams = [NES("T")],
        )
        parseForwarder("forwarder", forwarderLine("forwarder", forwarder).removePrefix("forwarder ")) shouldEqual
            forwarder

        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Tops\$package"),
            moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [forwarder], defaultForwarders = []),
        )
        val hostBytes = hostWith(isA)
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host.toString() == rkt.toString()) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()

        val loader = InMemoryClassLoader(
            "kettle/sample/Tops\$package\$" to result.value.moduleBytes,
            parent = javaClass.classLoader,
        )
        val module = Class.forName("kettle.sample.Tops\$package\$", true, loader).getField("MODULE\$").get(null)
        module.call("isA", "s", tag(String::class.java)) shouldEqual true
        module.call("isA", 1, tag(String::class.java)) shouldEqual false
    }

    /**
     * A host class `kettle/sample/Comp` with a static `INSTANCE` and two final instance methods:
     * `yes()Z` returning true and `isA(Object)Z`, whose body is an is-check on its argument that then asks
     * `this.yes()`, so it only verifies when `this` is a real `Comp`.
     */
    private fun instanceHost(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        val comp = JvmInternalName("kettle/sample/Comp")
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            comp,
            superName = JvmInternalName("java/lang/Object"),
        )
        visitField(
            AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
            NES("INSTANCE"),
            Descriptor("Lkettle/sample/Comp;"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.STATIC, NES("<clinit>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitTypeInsn(Opcode.NEW, comp)
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, comp, NES("<init>"), Descriptor("()V"), false)
            visitFieldInsn(Opcode.PUTSTATIC, comp, NES("INSTANCE"), Descriptor("Lkettle/sample/Comp;"))
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, NES("yes"), Descriptor("()Z")).shouldNotBeNull(),
        ) {
            visitCode()
            visitInsn(Opcode.ICONST_1)
            visitInsn(Opcode.IRETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, NES("isA"), Descriptor("(Ljava/lang/Object;)Z"))
                .shouldNotBeNull(),
        ) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 1)
            marker(3, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitVarInsn(Opcode.ISTORE, 2)
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKEVIRTUAL, comp, NES("yes"), Descriptor("()Z"), false)
            visitVarInsn(Opcode.ILOAD, 2)
            visitInsn(Opcode.IAND)
            visitInsn(Opcode.IRETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `the module facade backs a final instance host through its INSTANCE and keeps this pointing at it`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("isA"),
            descriptor = Descriptor("(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z"),
            hostInternalName = JvmInternalName("kettle/sample/Comp"),
            hostIsStatic = false,
            hostDescriptor = Descriptor("(Ljava/lang/Object;)Z"),
            reifiedClassParams = [NES("T")],
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Comp"),
            moduleInternalName = JvmInternalName("kettle/sample/Comp\$Facade"),
            simpleName = NES("Comp"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [forwarder], defaultForwarders = []),
        )
        val hostBytes = instanceHost()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host.toString() == "kettle/sample/Comp") {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()

        val loader = InMemoryClassLoader(
            "kettle/sample/Comp" to hostBytes,
            "kettle/sample/Comp\$Facade" to result.value.moduleBytes,
            parent = javaClass.classLoader,
        )
        val module = Class.forName("kettle.sample.Comp\$Facade", true, loader).getField("MODULE\$").get(null)
        module.call("isA", "s", tag(String::class.java)) shouldEqual true
        module.call("isA", 1, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `the module facade backs a reified default overload through the rewritten default bridge and the sidecar keeps it`() {
        val full = RuntimeBackingSpec.Forwarder(
            name = NES("isA"),
            descriptor = Descriptor("(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z"),
            hostInternalName = rkt,
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/Object;)Z"),
            reifiedClassParams = [NES("T")],
        )
        val dropped = RuntimeBackingSpec.DefaultForwarder(
            name = NES("isA"),
            descriptor = Descriptor("(Lscala/reflect/ClassTag;)Z"),
            hostInternalName = rkt,
            defaultMethodDescriptor = Descriptor("(Ljava/lang/Object;ILjava/lang/Object;)Z"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = [Descriptor("Ljava/lang/Object;")],
            reifiedClassParams = [NES("T")],
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Tops\$package"),
            moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [full], defaultForwarders = [dropped]),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec

        val hostBytes = hostWith(isA, isAStringDefault)
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host.toString() == rkt.toString()) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(
            org.objectweb.asm.ClassReader(result.value.moduleBytes),
            false,
            PrintWriter(verifyOutput),
        )
        verifyOutput.toString().shouldBeBlank()

        val loader = InMemoryClassLoader(
            "kettle/sample/Tops\$package\$" to result.value.moduleBytes,
            parent = javaClass.classLoader,
        )
        val module = Class.forName("kettle.sample.Tops\$package\$", true, loader).getField("MODULE\$").get(null)
        module.javaClass.methods
            .single { it.name == "isA" && it.parameterCount == 1 }
            .let { method ->
                method.invoke(module, tag(String::class.java)) shouldEqual true
                method.invoke(module, tag(Int::class.javaPrimitiveType!!)) shouldEqual false
            }
        module.javaClass.methods
            .single { it.name == "isA" && it.parameterCount == 2 }
            .invoke(module, "s", tag(String::class.java)) shouldEqual true
    }

    @Test
    fun `a default bridge that reads a singleton lambda gets a clone built from the tags`() {
        val result = ReifiedClassVariantRewriter.rewrite(
            hostWith(matchesDefault),
            NES("matches\$default"),
            Descriptor("(Ljava/lang/Object;ILjava/lang/Object;)Z"),
            [NES("T")],
            hostClassBytes = { name -> singletonLambda.takeIf { name == singleton } },
        )
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "matches\$default",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;ILjava/lang/Object;)Z",
            result.ops,
            Opcode.IRETURN,
            result.extraClasses,
        )

        facade.call("matches\$default", null, tag(String::class.java), 1, null) shouldEqual true
        facade.call("matches\$default", null, tag(Int::class.javaPrimitiveType!!), 1, null) shouldEqual false
        val never = java.util.function.Predicate<Any?> { false }
        facade.call("matches\$default", never, tag(String::class.java), 0, null) shouldEqual false
    }

    @Test
    fun `a singleton lambda reached by instantiation is still refused`() {
        val result = ReifiedClassVariantRewriter.rewrite(
            hostWith(
                Triple("make", "()Ljava/lang/Object;") {
                    markedIsCheck()
                    visitTypeInsn(Opcode.NEW, singleton)
                    visitInsn(Opcode.DUP)
                    visitMethodInsn(Opcode.INVOKESPECIAL, singleton, NES("<init>"), Descriptor("()V"), false)
                    visitInsn(Opcode.ARETURN)
                },
            ),
            NES("make"),
            Descriptor("()Ljava/lang/Object;"),
            [NES("T")],
            hostClassBytes = { name -> singletonLambda.takeIf { name == singleton } },
        )

        result.shouldBeInstanceOf<Skip>().reason shouldContain "singleton lambda"
    }

    private val anonymous = JvmInternalName("kettle/sample/RKt\$matcher\$1")
    private val anonymousClone = JvmInternalName("kettle/sample/RKt\$matcher\$1\$ct")

    private fun anonymousClass(
        superName: String = "java/lang/Object",
        signature: String? = null,
        body: MethodVisitor.() -> Unit,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            anonymous,
            signature,
            JvmInternalName(superName),
            listOf(JvmInternalName("java/util/function/Predicate")),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, JvmInternalName(superName), NES("<init>"), Descriptor("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(AccessFlag.PUBLIC, NES("test"), Descriptor("(Ljava/lang/Object;)Z")).shouldNotBeNull()) {
            visitCode()
            body()
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    /** `x is T` inside the anonymous class, as kotlinc leaves it in the original of a regenerated object. */
    private val markerBearingMatcher: ByteArray = anonymousClass {
        visitVarInsn(Opcode.ALOAD, 1)
        marker(3, "T")
        visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
        visitInsn(Opcode.IRETURN)
    }

    /** `object : Predicate<Any?> { override fun test(x) = x != null }`: no marker, no reification call. */
    private val markerFreeMatcher: ByteArray = anonymousClass {
        visitVarInsn(Opcode.ALOAD, 1)
        visitInsn(Opcode.ACONST_NULL)
        val isNull = Label()
        val end = Label()
        visitJumpInsn(Opcode.IF_ACMPEQ, isNull)
        visitInsn(Opcode.ICONST_1)
        visitJumpInsn(Opcode.GOTO, end)
        visitLabel(isNull)
        visitInsn(Opcode.ICONST_0)
        visitLabel(end)
        visitInsn(Opcode.IRETURN)
    }

    private fun matcherHost(markerFree: Boolean = false): Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("matcher", "()Ljava/lang/Object;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 0)
            if (markerFree) {
                markedIsCheck()
            } else {
                visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, NES("needClassReification"), Descriptor("()V"), false)
            }
            visitTypeInsn(Opcode.NEW, anonymous)
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, anonymous, NES("<init>"), Descriptor("()V"), false)
            visitInsn(Opcode.ARETURN)
        }

    private fun rewriteMatcher(
        anonymousBytes: ByteArray,
        markerFree: Boolean = false,
    ): ReifiedClassVariantRewriter.Result = rewrite(
        hostWith(matcherHost(markerFree)),
        "matcher",
        "()Ljava/lang/Object;",
        "T",
        hostClassBytes = { name -> anonymousBytes.takeIf { name == anonymous } },
    )

    private fun Any.test(value: Any?): Boolean = javaClass.methods
        .single { it.name == "test" && it.parameterTypes.single() == Any::class.java }
        .apply { isAccessible = true }
        .invoke(this, value) as Boolean

    @Test
    fun `a host spawning a marker-bearing anonymous class yields a variant and a clone that carries the tag`() {
        val result = rewriteMatcher(markerBearingMatcher)
        result.shouldBeInstanceOf<Ok>()
        result.extraClasses.keys.toList() shouldEqual listOf(anonymousClone)

        val facade = loadFacade(
            "matcher",
            "(Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
        )

        val strings = facade.call("matcher", tag(String::class.java))!!
        strings.test("s") shouldEqual true
        strings.test(1) shouldEqual false
        val ints = facade.call("matcher", tag(Int::class.javaPrimitiveType!!))!!
        ints.test(5) shouldEqual true
        ints.test("s") shouldEqual false
    }

    @Test
    fun `a member call on the instantiated anonymous class is retargeted to its clone`() {
        val host = Triple<String, String, MethodVisitor.() -> Unit>("isKind", "(Ljava/lang/Object;)Z") {
            visitMethodInsn(Opcode.INVOKESTATIC, intrinsics, NES("needClassReification"), Descriptor("()V"), false)
            visitTypeInsn(Opcode.NEW, anonymous)
            visitInsn(Opcode.DUP)
            visitMethodInsn(Opcode.INVOKESPECIAL, anonymous, NES("<init>"), Descriptor("()V"), false)
            visitTypeInsn(Opcode.CHECKCAST, anonymous)
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKEVIRTUAL, anonymous, NES("test"), Descriptor("(Ljava/lang/Object;)Z"), false)
            visitInsn(Opcode.IRETURN)
        }
        val result = rewrite(
            hostWith(host),
            "isKind",
            "(Ljava/lang/Object;)Z",
            "T",
            hostClassBytes = { name -> markerBearingMatcher.takeIf { name == anonymous } },
        )
        result.shouldBeInstanceOf<Ok>()

        val facade = loadFacade(
            "isKind",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z",
            result.ops,
            Opcode.IRETURN,
            result.extraClasses,
        )

        facade.call("isKind", "s", tag(String::class.java)) shouldEqual true
        facade.call("isKind", 1, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `the cloned anonymous class passes the bytecode checker and no longer calls the reification intrinsics`() {
        val result = rewriteMatcher(markerBearingMatcher)
        result.shouldBeInstanceOf<Ok>()

        val cloneBytes = result.extraClasses.getValue(anonymousClone)
        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(org.objectweb.asm.ClassReader(cloneBytes), false, PrintWriter(verifyOutput))
        verifyOutput.toString().shouldBeBlank()
        String(cloneBytes, Charsets.ISO_8859_1) shouldNotContain "reifiedOperationMarker"
        String(cloneBytes, Charsets.ISO_8859_1) shouldNotContain "needClassReification"
    }

    @Test
    fun `a marker-free public anonymous class is replayed as it is and nothing is cloned`() {
        val result = rewriteMatcher(markerFreeMatcher, markerFree = true)
        result.shouldBeInstanceOf<Ok>()
        result.extraClasses.shouldBeEmpty()
    }

    @Test
    fun `an anonymous class extending a continuation state machine base is refused`() {
        val result = rewriteMatcher(
            anonymousClass(superName = "kotlin/coroutines/jvm/internal/RestrictedContinuationImpl") {
                visitVarInsn(Opcode.ALOAD, 1)
                marker(3, "T")
                visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
                visitInsn(Opcode.IRETURN)
            },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "coroutine state machine"
    }

    @Test
    fun `an anonymous class whose superclass is generic in the reified parameter is refused`() {
        val result = rewriteMatcher(
            anonymousClass(signature = "Lkettle/sample/Base<TT;>;Ljava/util/function/Predicate<Ljava/lang/Object;>;") {
                visitVarInsn(Opcode.ALOAD, 1)
                marker(3, "T")
                visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
                visitInsn(Opcode.IRETURN)
            },
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "generic superclass"
    }

    @Test
    fun `a clone's bytes are produced for the module facade and reported with the backed members`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("matcher"),
            descriptor = Descriptor("(Lscala/reflect/ClassTag;)Ljava/lang/Object;"),
            hostInternalName = rkt,
            hostIsStatic = true,
            hostDescriptor = Descriptor("()Ljava/lang/Object;"),
            reifiedClassParams = [NES("T")],
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Tops\$package"),
            moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
            simpleName = NES("Tops"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [forwarder], defaultForwarders = []),
        )
        val hostBytes = hostWith(matcherHost())
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            when (host.toString()) {
                rkt.toString() -> hostBytes
                anonymous.toString() -> markerBearingMatcher
                else -> null
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        result.value.extraClasses.keys
            .map { it.toString() } shouldEqual listOf(anonymousClone.toString())
    }

    @Test
    fun `a nullable as-cast marker names its parameter without the question mark and lets null through`() {
        val nullableCast: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("castToNullable", "(Ljava/lang/Object;)Ljava/lang/Object;") {
                visitInsn(Opcode.ICONST_0)
                visitVarInsn(Opcode.ISTORE, 1)
                visitVarInsn(Opcode.ALOAD, 0)
                marker(1, "T?")
                visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Object"))
                visitInsn(Opcode.ARETURN)
            }
        val result = rewrite(hostWith(nullableCast), "castToNullable", "(Ljava/lang/Object;)Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "castToNullable",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
        )

        facade.call("castToNullable", "s", tag(String::class.java)) shouldEqual "s"
        facade.call("castToNullable", null, tag(String::class.java)) shouldEqual null
        shouldThrow<InvocationTargetException> { facade.call("castToNullable", 1, tag(String::class.java)) }
            .targetException
            .shouldBeInstanceOf<ClassCastException>()
    }

    /** `x as? T`: marker kind 2, then the placeholder `checkcast` to [bound]. */
    private fun safeCastTo(bound: String): Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("safeCastTo", "(Ljava/lang/Object;)Ljava/lang/Object;") {
            visitInsn(Opcode.ICONST_0)
            visitVarInsn(Opcode.ISTORE, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            marker(2, "T")
            visitTypeInsn(Opcode.CHECKCAST, JvmInternalName(bound))
            visitInsn(Opcode.ARETURN)
        }

    private fun safeCastFacade(bound: String): Any {
        val result =
            rewrite(hostWith(safeCastTo(bound)), "safeCastTo", "(Ljava/lang/Object;)Ljava/lang/Object;", "T")
        result.shouldBeInstanceOf<Ok>()
        return loadFacade(
            "safeCastTo",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
        )
    }

    @Test
    fun `a safe-cast variant returns the value for an instance and null otherwise`() {
        val facade = safeCastFacade("java/lang/Object")

        facade.call("safeCastTo", "s", tag(String::class.java)) shouldEqual "s"
        facade.call("safeCastTo", 1, tag(String::class.java)) shouldEqual null
        facade.call("safeCastTo", null, tag(String::class.java)) shouldEqual null
    }

    @Test
    fun `a safe-cast on a primitive type parameter matches the boxed value`() {
        val facade = safeCastFacade("java/lang/Object")

        facade.call("safeCastTo", 3, tag(Int::class.javaPrimitiveType!!)) shouldEqual 3
        facade.call("safeCastTo", 3L, tag(Int::class.javaPrimitiveType!!)) shouldEqual null
    }

    @Test
    fun `a bounded safe-cast keeps the bound as the static type`() {
        val facade = safeCastFacade("java/lang/Throwable")

        val failure = IllegalStateException("x")
        facade.call("safeCastTo", failure, tag(IllegalStateException::class.java)) shouldEqual failure
        facade.call("safeCastTo", "s", tag(IllegalStateException::class.java)) shouldEqual null
    }

    /** `x as? T != null` inside the anonymous class, the shape of `Prism.getOrModify` in a regenerated object. */
    private val safeCastMatcher: ByteArray = anonymousClass {
        val absent = Label()
        visitVarInsn(Opcode.ALOAD, 1)
        marker(2, "T")
        visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("java/lang/Object"))
        visitJumpInsn(Opcode.IFNULL, absent)
        visitInsn(Opcode.ICONST_1)
        visitInsn(Opcode.IRETURN)
        visitLabel(absent)
        visitInsn(Opcode.ICONST_0)
        visitInsn(Opcode.IRETURN)
    }

    @Test
    fun `a host spawning an anonymous class that holds a safe-cast yields a clone that matches by class`() {
        val result = rewriteMatcher(safeCastMatcher)
        result.shouldBeInstanceOf<Ok>()
        result.extraClasses.keys.toList() shouldEqual listOf(anonymousClone)

        val cloneBytes = result.extraClasses.getValue(anonymousClone)
        val verifyOutput = StringWriter()
        CheckClassAdapter.verify(org.objectweb.asm.ClassReader(cloneBytes), false, PrintWriter(verifyOutput))
        verifyOutput.toString().shouldBeBlank()

        val facade = loadFacade(
            "matcher",
            "(Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
        )
        val strings = facade.call("matcher", tag(String::class.java))!!
        strings.test("s") shouldEqual true
        strings.test(1) shouldEqual false
        strings.test(null) shouldEqual false
    }

    /** `x is T?`: marker kind 3 named `T?`, then `instanceof Object`, as kotlinc emits it in the inline template. */
    private fun nullableIsFacade(): Any {
        val nullableIs: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("isNullable", "(Ljava/lang/Object;)Z") {
                visitInsn(Opcode.ICONST_0)
                visitVarInsn(Opcode.ISTORE, 1)
                visitVarInsn(Opcode.ALOAD, 0)
                marker(3, "T?")
                visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
                visitInsn(Opcode.IRETURN)
            }
        val result = rewrite(hostWith(nullableIs), "isNullable", "(Ljava/lang/Object;)Z", "T")
        result.shouldBeInstanceOf<Ok>()
        return loadFacade(
            "isNullable",
            "(Ljava/lang/Object;Lscala/reflect/ClassTag;)Z",
            result.ops,
            Opcode.IRETURN,
        )
    }

    @Test
    fun `a nullable is-check answers true for null and isInstance otherwise like kotlinc dup ifnull instanceof`() {
        val facade = nullableIsFacade()

        facade.call("isNullable", null, tag(String::class.java)) shouldEqual true
        facade.call("isNullable", "s", tag(String::class.java)) shouldEqual true
        facade.call("isNullable", 1, tag(String::class.java)) shouldEqual false
    }

    @Test
    fun `a nullable is-check on a primitive type parameter tests the boxed class`() {
        val facade = nullableIsFacade()

        facade.call("isNullable", null, tag(Int::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("isNullable", 3, tag(Int::class.javaPrimitiveType!!)) shouldEqual true
        facade.call("isNullable", 3L, tag(Int::class.javaPrimitiveType!!)) shouldEqual false
    }

    private val classTagParameter = "Lscala/reflect/ClassTag;"
    private val kTypeParameter = "Lkotlin/reflect/KType;"
    private val typeOfHosts: Class<*> = Class.forName("halotukozak.kettle.emitter.reified.TypeOfHosts")
    private val typeOfHostBytes: ByteArray = typeOfHosts
        .getResourceAsStream("TypeOfHosts.class")
        .shouldNotBeNull()
        .use { it.readBytes() }

    private fun typeOfHostDescriptor(name: String): String =
        AsmType.getMethodDescriptor(typeOfHosts.declaredMethods.single { it.name == name })

    /** The host descriptor with one evidence parameter per entry of [evidence], before the `$default` tail if any. */
    private fun variantDescriptor(
        name: String,
        hostDescriptor: String,
        evidence: List<String>
    ): String {
        val tail = if (name.endsWith("\$default")) "ILjava/lang/Object;)" else ")"
        val at = hostDescriptor.lastIndexOf(tail)
        return hostDescriptor.substring(0, at) + evidence.joinToString("") + hostDescriptor.substring(at)
    }

    /** A loaded variant of the compiled `TypeOfHosts` function [name], rewritten for [evidence] per reified parameter. */
    private fun typeOfVariant(
        name: String,
        reified: List<String>,
        evidence: List<String>
    ): Any {
        val hostDescriptor = typeOfHostDescriptor(name)
        val kTypes = reified.filterIndexed { index, _ -> evidence[index] == kTypeParameter }.toSet()
        val result = rewrite(typeOfHostBytes, name, hostDescriptor, *reified.toTypedArray(), kTypeParameters = kTypes)
        result.shouldBeInstanceOf<Ok>()
        return loadFacade(
            name,
            variantDescriptor(name, hostDescriptor, evidence),
            result.ops,
            Opcode(AsmType.getReturnType(hostDescriptor).getOpcode(Opcodes.IRETURN)),
            parent = javaClass.classLoader,
        )
    }

    private fun kTypeOf(cls: Class<*>, vararg arguments: KType): KType = when {
        arguments.isEmpty() -> Reflection.typeOf(cls)
        else -> Reflection.typeOf(cls, *arguments.map { KTypeProjection.invariant(it) }.toTypedArray())
    }

    private val userType = kTypeOf(User::class.java)
    private val listOfUser = kTypeOf(List::class.java, userType)

    @Test
    fun `a typeOf marker becomes the KType the variant receives, whatever its depth`() {
        val plain = typeOfVariant("plainType", listOf("T"), listOf(kTypeParameter))

        plain.call("plainType", listOfUser) shouldEqual typeOf<List<User>>()
        plain.call("plainType", kTypeOf(String::class.java)) shouldEqual typeOf<String>()
        plain.call("plainType", kTypeOf(List::class.java, listOfUser)) shouldEqual typeOf<List<List<User>>>()
    }

    @Test
    fun `a nullable typeOf marker makes the type nullable and leaves a nullable type alone`() {
        val nullable = typeOfVariant("nullableType", listOf("T"), listOf(kTypeParameter))

        nullable.call("nullableType", kTypeOf(String::class.java)) shouldEqual typeOf<String?>()
        nullable.call("nullableType", listOfUser) shouldEqual typeOf<List<User>?>()
        nullable.call("nullableType", typeOf<String?>()) shouldEqual typeOf<String?>()
    }

    @Test
    fun `a typeOf marker nested in a type argument is replaced in place`() {
        val nested = typeOfVariant("nestedType", listOf("T"), listOf(kTypeParameter))

        nested.call("nestedType", userType) shouldEqual typeOf<List<User>>()
        nested.call("nestedType", listOfUser) shouldEqual typeOf<List<List<User>>>()
    }

    @Test
    fun `two reified parameters each get their own KType`() {
        val pair = typeOfVariant("pairType", listOf("A", "B"), listOf(kTypeParameter, kTypeParameter))
        val listOfInt = kTypeOf(List::class.java, kTypeOf(Int::class.javaPrimitiveType!!))

        pair.call("pairType", kTypeOf(String::class.java), listOfInt) shouldEqual typeOf<Map<String, List<Int>>>()
        pair.call("pairType", listOfUser, userType) shouldEqual typeOf<Map<List<User>, User>>()
    }

    @Test
    fun `a typeOf marker inside a try-catch region next to a class literal runs on a real JVM`() {
        val info = typeOfVariant("info", listOf("T"), listOf(kTypeParameter))

        info.call("info", listOfUser) shouldEqual info<List<User>>()
        info.call("info", kTypeOf(String::class.java)) shouldEqual info<String>()
        // kotlinc's own inline `T::class.java` is the boxed class for Int; every variant, ClassTag or KType, returns int
        info.call("info", kTypeOf(Int::class.javaPrimitiveType!!)) shouldEqual
            (Int::class.javaPrimitiveType to typeOf<Int>())
    }

    @Test
    fun `a default bridge takes the KType before the mask`() {
        val bridge = typeOfVariant("typeWithDefault\$default", listOf("T"), listOf(kTypeParameter))

        bridge.call("typeWithDefault\$default", null, listOfUser, 1, null) shouldEqual typeWithDefault<List<User>>()
        bridge.call("typeWithDefault\$default", "x", listOfUser, 0, null) shouldEqual
            typeWithDefault<List<User>>("x")
    }

    @Test
    fun `a KType as the only evidence answers is, as and class literal like a ClassTag`() {
        val types = listOf(
            userType to User::class.java,
            listOfUser to List::class.java,
            kTypeOf(Int::class.javaPrimitiveType!!) to Int::class.javaPrimitiveType!!,
            typeOf<Array<User>>() to Array<User>::class.java,
        )
        val values = listOf(User(), listOf(User()), 5, arrayOf(User()), "s")
        val checkByType = typeOfVariant("checkAndClass", listOf("T"), listOf(kTypeParameter))
        val checkByTag = typeOfVariant("checkAndClass", listOf("T"), listOf(classTagParameter))
        val castByType = typeOfVariant("castTo", listOf("T"), listOf(kTypeParameter))
        val castByTag = typeOfVariant("castTo", listOf("T"), listOf(classTagParameter))

        for ((kType, cls) in types) {
            for (value in values) {
                checkByType.call("checkAndClass", value, kType) shouldEqual
                    checkByTag.call("checkAndClass", value, tag(cls))
                outcome { castByType.call("castTo", value, kType) } shouldEqual
                    outcome { castByTag.call("castTo", value, tag(cls)) }
            }
            (checkByType.call("checkAndClass", null, kType) as Pair<*, *>).second shouldEqual cls
        }
        val everything = typeOfVariant("everything", listOf("T"), listOf(kTypeParameter))
        val user = User()
        everything.call("everything", user, userType) shouldEqual everything<User>(user)
        everything.call("everything", "s", kTypeOf(String::class.java)) shouldEqual everything<String>("s")
        everything.call("everything", 5, kTypeOf(Int::class.javaPrimitiveType!!)) shouldEqual
            Triple(true, Int::class.javaPrimitiveType, typeOf<Int>())
    }

    private fun outcome(block: () -> Any?): Any? = try {
        block()
    } catch (e: InvocationTargetException) {
        e.targetException.javaClass
    }

    @Test
    fun `the result lists the parameters that reach a typeOf marker`() {
        val pair = rewrite(
            typeOfHostBytes,
            "pairType",
            typeOfHostDescriptor("pairType"),
            "A",
            "B",
            kTypeParameters = setOf("A", "B"),
        )
        pair.shouldBeInstanceOf<Ok>()
        pair.kTypeParameters shouldEqual listOf(NES("A"), NES("B"))

        val classOnly = rewrite(typeOfHostBytes, "checkAndClass", typeOfHostDescriptor("checkAndClass"), "T")
        classOnly.shouldBeInstanceOf<Ok>()
        classOnly.kTypeParameters shouldEqual emptyList()
    }

    @Test
    fun `the real ktor raise records the generic type it is given`() {
        val urls = System
            .getProperty("kettle.arrowRaiseKtorServer.classpath")
            .shouldNotBeNull()
            .split(File.pathSeparator)
            .map { File(it).toURI().toURL() }
        val probe = URLClassLoader(urls.toTypedArray(), javaClass.classLoader)
        val arrowOnly = URLClassLoader(arrayOf(urls.single { "arrow-raise-ktor-server-jvm" in it.path }), null)

        fun bytes(loader: ClassLoader, name: JvmInternalName): ByteArray? =
            loader.getResourceAsStream("$name.class")?.use { it.readBytes() }

        val host = JvmInternalName("arrow/raise/ktor/server/response/RespondOrRaiseKt")
        val hostDescriptor =
            "(Larrow/core/raise/Raise;Lio/ktor/http/HttpStatusCode;Ljava/lang/Object;)Ljava/lang/Void;"
        val result = ReifiedClassVariantRewriter.rewrite(
            bytes(arrowOnly, host).shouldNotBeNull(),
            NES("raise"),
            Descriptor(hostDescriptor),
            listOf(NES("T")),
            hostClassBytes = { bytes(arrowOnly, it) },
            externalClassBytes = { bytes(probe, it) },
            kTypeParameters = setOf(NES("T")),
        )
        result.shouldBeInstanceOf<Ok>()
        val facade = loadFacade(
            "raise",
            variantDescriptor("raise", hostDescriptor, listOf(kTypeParameter)),
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
            parent = probe,
        )

        val raise = Proxy.newProxyInstance(probe, arrayOf(probe.loadClass("arrow.core.raise.Raise"))) {
            _,
            _,
            arguments
            ->
            throw Raised(arguments.first())
        }
        val statusCode = probe.loadClass("io.ktor.http.HttpStatusCode")
        val companion = statusCode.getField("Companion").get(null)
        val ok = companion.javaClass.getMethod("getOK").invoke(companion)
        val rows = listOf(
            Triple(listOf(User()), listOfUser, typeOf<List<User>>()),
            Triple("s", kTypeOf(String::class.java), typeOf<String>()),
            Triple(listOf(listOf(User())), kTypeOf(List::class.java, listOfUser), typeOf<List<List<User>>>()),
        )
        for ((content, given, expected) in rows) {
            val response = shouldThrow<InvocationTargetException> { facade.call("raise", raise, ok, content, given) }
                .targetException
                .shouldBeInstanceOf<Raised>()
                .response
                .shouldNotBeNull()
            val typed = response.javaClass
                .getMethod("getTypeInfo")
                .apply { isAccessible = true }
                .invoke(response)
            typed.javaClass.getMethod("getKotlinType").invoke(typed) shouldEqual expected
        }
    }

    private class Raised(val response: Any?) : RuntimeException()

    @Test
    fun `hosts without a typeOf marker keep the exact number of instructions they had`() {
        fun opCount(host: Triple<String, String, MethodVisitor.() -> Unit>, vararg reified: String): Int {
            val result = rewrite(hostWith(host), host.first, host.second, *reified)
            result.shouldBeInstanceOf<Ok>()
            return result.ops.size
        }

        listOf(
            opCount(isA, "T"),
            opCount(castTo, "T"),
            opCount(classNameOfT, "T"),
            opCount(either, "T", "U"),
            opCount(isADefault, "T"),
        ) shouldEqual listOf(5, 5, 6, 12, 12)
    }

    @Test
    fun `a typeOf marker for a parameter that has no KType parameter is refused`() {
        val result = rewrite(typeOfHostBytes, "plainType", typeOfHostDescriptor("plainType"), "T")
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "KType"
    }

    @Test
    fun `a typeOf marker naming an unknown parameter is refused`() {
        val result = rewrite(
            typeOfHostBytes,
            "plainType",
            typeOfHostDescriptor("plainType"),
            "U",
            kTypeParameters = setOf("U"),
        )
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "T"
    }

    private fun unsupportedKind(kind: Int): Triple<String, String, MethodVisitor.() -> Unit> =
        Triple("kind$kind", "(Ljava/lang/Object;)Z") {
            visitVarInsn(Opcode.ALOAD, 0)
            marker(kind, "T")
            visitTypeInsn(Opcode.INSTANCEOF, JvmInternalName("java/lang/Object"))
            visitInsn(Opcode.IRETURN)
        }

    @Test
    fun `an unknown marker kind is still refused beside typeOf`() {
        for (kind in listOf(7)) {
            val result = rewrite(
                hostWith(unsupportedKind(kind)),
                "kind$kind",
                "(Ljava/lang/Object;)Z",
                "T",
                kTypeParameters = setOf("T"),
            )
            result.shouldBeInstanceOf<Skip>()
            result.reason shouldContain "marker kind $kind"
        }
    }

    @Test
    fun `a typeOf marker not followed by its placeholder is refused`() {
        val unplaced: Triple<String, String, MethodVisitor.() -> Unit> =
            Triple("unplaced", "()Ljava/lang/Object;") {
                marker(TYPE_OF_KIND, "T")
                visitLdcInsn("x")
                visitInsn(Opcode.ARETURN)
            }
        val result = rewrite(hostWith(unplaced), "unplaced", "()Ljava/lang/Object;", "T", kTypeParameters = setOf("T"))
        result.shouldBeInstanceOf<Skip>()
        result.reason shouldContain "placeholder"
    }
}
