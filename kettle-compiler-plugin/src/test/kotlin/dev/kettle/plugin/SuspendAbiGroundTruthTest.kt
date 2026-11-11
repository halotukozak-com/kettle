package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * A re-runnable measurement against the exact pinned `kotlin-compiler-embeddable`/`kotlin-stdlib` 2.4.0
 * toolchain this repo builds with. If a future kotlinc bump changes the suspend ABI or the
 * `COROUTINE_SUSPENDED` accessor, THIS test is what goes red.
 *
 * SC1 (the first four tests): the suspend calling convention
 * (`(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`) does not depend on whether a function
 * actually suspends, and a primitive return is still erased to `Object`.
 *
 * SC2 (the remaining tests): the real public JVM accessor for `COROUTINE_SUSPENDED` -- its declaring
 * class, that class's visibility, the public facade a caller must name, and a real invocation proving
 * singleton identity.
 */
class SuspendAbiGroundTruthTest {
    /**
     * Compiles [sources] ONCE with the real Kettle-attached kotlinc, asserts success, then reads back
     * every `.class` file kotlinc wrote with ASM, keyed by method name -> JVM descriptor.
     */
    private fun descriptorsOf(tmp: Path, vararg sources: Pair<String, String>): Map<String, String> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(*sources, workingDir = tmp.toFile(), outputDir = out.toFile())
        withClue("reference compile failed:\n" + result.messages) { result.success.shouldBeTrue() }
        val found = mutableMapOf<String, String>()
        Files.walk(out).use { paths ->
            paths.filter { it.name.endsWith(".class") }.forEach { classFile ->
                ClassReader(Files.readAllBytes(classFile)).accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ): MethodVisitor? {
                            found.merge(name, descriptor) { a, b ->
                                error("method name '$name' is not unique in this fixture: '$a' vs '$b'")
                            }
                            return null
                        }
                    },
                    ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                )
            }
        }
        return found
    }

    //language=kotlin
    private val fixture = $$"""
        package kettle.sample

        // Fixture A: a real suspension point.
        suspend fun genuinelySuspends(x: Int): String = kotlin.coroutines.suspendCoroutine { it.resumeWith(Result.success("v=$x")) }

        // Fixture B: the synchronous fast path -- kotlinc's own tail-call-optimizable case.
        suspend fun neverSuspends(x: Int): String = "v=$x"

        // Fixture C: primitive return -- this project's own highest-risk erasure class.
        suspend fun primitiveReturn(x: Int): Int = x + 1

        // Fixture D: non-suspend control with the same parameter list.
        fun plainString(x: Int): String = "v=$x"

        // Fixture E: a suspend function TYPE as an ordinary parameter (SC4's construct, ABI half).
        fun higherOrder(cb: suspend (Int) -> String): String = "unused"
    """.trimIndent()

    @Test
    fun `SC1 -- a genuinely-suspending and a synchronous-fast-path fun compile to byte-identical descriptors`(
        @TempDir tmp: Path,
    ) {
        val descriptors = descriptorsOf(tmp, "SuspendAbi.kt" to fixture)
        assertEquals(
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            descriptors["genuinelySuspends"],
        )
        assertEquals(
            descriptors["genuinelySuspends"],
            descriptors["neverSuspends"],
            "the suspend ABI must be suspension-point-shape-invariant; v1.7's whole design assumes it",
        )
    }

    @Test
    fun `SC1 -- a primitive-returning suspend fun still erases its return to Object`(
        @TempDir tmp: Path,
    ) {
        val descriptors = descriptorsOf(tmp, "SuspendAbi.kt" to fixture)
        assertEquals(
            "(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            descriptors["primitiveReturn"],
        )
    }

    @Test
    fun `SC1 falsifiability control -- a non-suspend fun has a visibly different descriptor`(
        @TempDir tmp: Path,
    ) {
        val descriptors = descriptorsOf(tmp, "SuspendAbi.kt" to fixture)
        assertEquals("(I)Ljava/lang/String;", descriptors["plainString"])
        assertNotEquals(descriptors["plainString"], descriptors["neverSuspends"])
    }

    @Test
    fun `SC4 supporting evidence -- a suspend function TYPE parameter compiles to an arity-bumped Function2`(
        @TempDir tmp: Path,
    ) {
        // The two front-ends' pre-lowering views of this same construct are covered elsewhere.
        // This assertion pins only the real COMPILED shape: the suspend function TYPE's arity is
        // bumped 1 -> 2, with Continuation folded in as the extra Function2 parameter.
        val descriptors = descriptorsOf(tmp, "SuspendAbi.kt" to fixture)
        assertEquals(
            "(Lkotlin/jvm/functions/Function2;)Ljava/lang/String;",
            descriptors["higherOrder"],
        )
    }

    /** One class's access flags/superName plus its declared `(name, descriptor, access)` triples. */
    private data class ClassFacts(
        val access: Int,
        val superName: String?,
        val methods: List<Triple<String, String, Int>>,
    )

    /**
     * Reads a class off the real test classpath by binary name. ASM's `ClassReader(String)` resolves
     * `.class` resources from the current classloader, so this works directly against the pinned
     * `kotlin-stdlib-2.4.0.jar` without locating the jar file by hand.
     */
    private fun classFacts(binaryName: String): ClassFacts {
        var access = 0
        var superName: String? = null
        val methods = mutableListOf<Triple<String, String, Int>>()
        ClassReader(binaryName).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visit(
                    version: Int,
                    a: Int,
                    name: String,
                    signature: String?,
                    superName_: String?,
                    interfaces: Array<out String>?,
                ) {
                    access = a
                    superName = superName_
                }

                override fun visitMethod(
                    a: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    methods += Triple(name, descriptor, a)
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return ClassFacts(access, superName, methods)
    }

    @Test
    fun `SC2 -- the public facade IntrinsicsKt does not declare the accessor, it inherits it from a package-private class`() {
        val facade = classFacts("kotlin.coroutines.intrinsics.IntrinsicsKt")
        withClue("IntrinsicsKt must be public -- it is the name a caller writes") {
            (facade.access and Opcodes.ACC_PUBLIC != 0).shouldBeTrue()
        }
        assertEquals("kotlin/coroutines/intrinsics/IntrinsicsKt__IntrinsicsKt", facade.superName)
        withClue(
            "measured 2026-09-23: the multifile facade declares only a private ctor and INHERITS the " +
                "accessor; if it now declares a forwarder, any binding logic that relies on this shape " +
                "must be re-derived",
        ) {
            facade.methods.filter { it.first == "getCOROUTINE_SUSPENDED" }.shouldBeEmpty()
        }

        val impl = classFacts("kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt")
        withClue("the DECLARING class is package-private -- this is exactly why a caller must name the facade") {
            (impl.access and Opcodes.ACC_PUBLIC == 0).shouldBeTrue()
        }
        val accessor = impl.methods.single { it.first == "getCOROUTINE_SUSPENDED" }
        assertEquals("()Ljava/lang/Object;", accessor.second)
        (accessor.third and Opcodes.ACC_PUBLIC != 0).shouldBeTrue()
        (accessor.third and Opcodes.ACC_STATIC != 0).shouldBeTrue()
        withClue("measured: accessor.third=${accessor.third}") {
            (accessor.third and Opcodes.ACC_FINAL != 0).shouldBeTrue()
        }
    }

    @Test
    fun `SC2 -- the accessor really returns the singleton CoroutineSingletons COROUTINE_SUSPENDED`() {
        val facadeClass = Class.forName("kotlin.coroutines.intrinsics.IntrinsicsKt")
        val handle = MethodHandles
            .publicLookup()
            .findStatic(facadeClass, "getCOROUTINE_SUSPENDED", MethodType.methodType(Any::class.java))
        val first = handle.invoke() as Any
        val second = handle.invoke() as Any
        assertSame(
            first,
            second,
            "the sentinel must be a stable singleton -- SUSPEND-07's reference-identity check depends on it",
        )
        assertEquals("kotlin.coroutines.intrinsics.CoroutineSingletons", first.javaClass.name)
        assertEquals("COROUTINE_SUSPENDED", first.toString())
        val enumConstant = Class
            .forName("kotlin.coroutines.intrinsics.CoroutineSingletons")
            .getField("COROUTINE_SUSPENDED")
            .get(null)
        assertSame(enumConstant, first, "the accessor must return the real enum constant, not a copy")
    }

    /**
     * Pinned MEASUREMENT of a JVM access-control asymmetry, not a bug. Core reflection checks the
     * resolved method's DECLARING class (package-private); real `invokestatic` against the public
     * facade, and `MethodHandles.publicLookup()`, both check the symbolic reference's class (public)
     * and succeed. The real implementation must therefore bind the sentinel by a normal compiled call to
     * `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()`, never by
     * `getMethod(...).invoke(...)`.
     */
    @Test
    fun `SC2 -- plain core reflection on the facade is NOT a valid access path (named trap for Phase 50)`() {
        val m = Class
            .forName("kotlin.coroutines.intrinsics.IntrinsicsKt")
            .getMethod("getCOROUTINE_SUSPENDED")
        assertEquals("kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt", m.declaringClass.name)
        assertThrows<IllegalAccessException> { m.invoke(null) }
    }
}
