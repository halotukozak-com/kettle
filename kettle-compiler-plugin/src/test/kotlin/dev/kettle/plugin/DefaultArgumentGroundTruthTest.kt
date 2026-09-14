package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * MEASUREMENT test, against the real pinned kotlinc 2.4.0 — changes NO production code. Mirrors
 * `FacadeJvmGroundTruthTest`'s (08-05) own template: measure once against a real compiler, freeze the
 * result as named `companion object` constants, and where a measurement is load-bearing for runtime
 * bytecode (like an invoke opcode/argument shape), prove it by REAL REFLECTIVE EXECUTION, not just by
 * reading the descriptor back with ASM.
 *
 * This is the permanent ground-truth record for FIDELITY-01's default-VALUE half (`.planning/FEATURE-PARITY.md`):
 * for a Kotlin function/method with a default-valued parameter, kotlinc ALWAYS additionally compiles a
 * synthetic STATIC `<name>$default(<receiver?>, <all original value-parameter types>, int mask, Object
 * marker)` method, `INVOKESTATIC`-callable even when the original is an instance method (the receiver is
 * then an explicit leading parameter). Every fact this test freezes is exactly what
 * `KotlinToScala3Mapper`'s trailing-suffix overloads and `kettle-tasty-emitter`'s runtime backing rely on.
 */
class DefaultArgumentGroundTruthTest {
    /** One class's declared members, read back from real, kotlinc-emitted bytecode via ASM. */
    private data class ClassMembers(
        val methods: List<String>,
        val fields: List<String>,
        val staticMethods: List<String>,
    )

    /**
     * Compiles [sources] with the real Kettle-attached kotlinc, asserts success, then reads back EVERY
     * `.class` file kotlinc wrote under [tmp]'s output directory with ASM (`SKIP_CODE or SKIP_DEBUG or
     * SKIP_FRAMES`, the same idiom `ClassFileEditor.declaredMembersOf`/`FacadeJvmGroundTruthTest` use),
     * keyed by '/'-separated internal class name. Also returns the output directory so a caller can load
     * the real classes for reflective execution.
     */
    private fun compiledMembers(
        tmp: Path,
        vararg sources: Pair<String, String>,
    ): Pair<Path, Map<String, ClassMembers>> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result =
            KettleCompilation.compile(
                *sources,
                workingDir = tmp.toFile(),
                outputDir = out.toFile(),
            )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        val members =
            Files
                .walk(out)
                .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
                .associate { classFile ->
                    val methods = mutableListOf<String>()
                    val fields = mutableListOf<String>()
                    val staticMethods = mutableListOf<String>()
                    var internalName = ""
                    ClassReader(Files.readAllBytes(classFile)).accept(
                        object : ClassVisitor(Opcodes.ASM9) {
                            override fun visit(
                                version: Int,
                                access: Int,
                                name: String,
                                signature: String?,
                                superName: String?,
                                interfaces: Array<out String>?,
                            ) {
                                internalName = name
                            }

                            override fun visitMethod(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                exceptions: Array<out String>?,
                            ): MethodVisitor? {
                                val entry = "$name $descriptor"
                                methods += entry
                                if (access and Opcodes.ACC_STATIC != 0) staticMethods += entry
                                return null
                            }

                            override fun visitField(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                value: Any?,
                            ): FieldVisitor? {
                                fields += "$name $descriptor"
                                return null
                            }
                        },
                        ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                    )
                    internalName to ClassMembers(methods, fields, staticMethods)
                }
        return out to members
    }

    companion object {
        //language=kotlin
        private val FIXTURE_SOURCE =
            """
            package kettle.sample

            fun greet(name: String, greeting: String = "hello"): String = greeting + ", " + name

            fun threeDefaults(a: Int, b: Int = 10, c: Int = 100): Int = a + b + c

            class Box(val w: Int, val h: Int) {
                fun resize(newW: Int, newH: Int = 5): Int = newW + newH
            }
            """.trimIndent()

        /** The real host class for top-level functions of `Tops.kt`. */
        const val FACADE_CLASS_NAME: String = "kettle/sample/TopsKt"

        const val BOX_CLASS_NAME: String = "kettle/sample/Box"

        /**
         * MEASURED: alongside the real `greet(String,String)String`, kotlinc ALSO compiles a synthetic
         * STATIC `greet$default(String,String,int,Object)String` -- (all original value-parameter types in
         * order), then `int` (the mask), then `java.lang.Object` (the marker).
         */
        const val GREET_DEFAULT_MEMBER: String =
            "greet\$default (Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"

        /** MEASURED: `resize$default` on `Box` -- the RECEIVER (`Box`) is an explicit LEADING parameter, `INVOKESTATIC`-callable. */
        const val RESIZE_DEFAULT_MEMBER: String = "resize\$default (Lkettle/sample/Box;IIILjava/lang/Object;)I"

        /** MEASURED: `threeDefaults$default`, for the two/three-dropped-trailing-parameter acceptance cases. */
        const val THREE_DEFAULTS_DEFAULT_MEMBER: String = "threeDefaults\$default (IIIILjava/lang/Object;)I"

        /** MEASURED: every `$default` method kotlinc generates is `ACC_STATIC`, even for an instance method. */
        const val DEFAULT_METHOD_IS_ALWAYS_STATIC: Boolean = true

        /** MEASURED: the mask bit for value-parameter index `i` (0-indexed among VALUE PARAMETERS ONLY, receiver excluded) is `1 shl i`. */
        fun maskFor(vararg droppedZeroBasedIndices: Int): Int = droppedZeroBasedIndices.sumOf { 1 shl it }
    }

    @Test
    fun `a default-valued trailing parameter compiles to a real static dollar-default method alongside the real one`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)

        assertTrue(members.containsKey(FACADE_CLASS_NAME), "measured: $members")
        val facadeStatics = members.getValue(FACADE_CLASS_NAME).staticMethods
        assertTrue(
            facadeStatics.contains(GREET_DEFAULT_MEMBER),
            "expected '$GREET_DEFAULT_MEMBER' on $FACADE_CLASS_NAME; measured statics: $facadeStatics",
        )
        assertTrue(
            facadeStatics.contains(THREE_DEFAULTS_DEFAULT_MEMBER),
            "expected '$THREE_DEFAULTS_DEFAULT_MEMBER' on $FACADE_CLASS_NAME; measured statics: $facadeStatics",
        )
        assertTrue(DEFAULT_METHOD_IS_ALWAYS_STATIC)
    }

    @Test
    fun `an instance method's dollar-default is also static, with the receiver as an explicit leading parameter`(
        @TempDir tmp: Path,
    ) {
        val (_, members) = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)

        assertTrue(members.containsKey(BOX_CLASS_NAME), "measured: $members")
        val boxStatics = members.getValue(BOX_CLASS_NAME).staticMethods
        assertTrue(
            boxStatics.contains(RESIZE_DEFAULT_MEMBER),
            "expected '$RESIZE_DEFAULT_MEMBER' on $BOX_CLASS_NAME (Box as leading receiver param, INVOKESTATIC-callable " +
                "even though resize() itself is an instance method); measured statics: $boxStatics",
        )
        assertFalse(
            members.getValue(BOX_CLASS_NAME).methods.filter {
                !boxStatics.contains(it)
            }.any { it.startsWith("resize\$default ") },
            "resize\$default must be STATIC, not an instance method; measured: $members",
        )
    }

    @Test
    fun `calling dollar-default with the mask bit set for a dropped parameter ignores the dummy value passed there`(
        @TempDir tmp: Path,
    ) {
        val (out, members) = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        assertTrue(members.getValue(FACADE_CLASS_NAME).staticMethods.contains(GREET_DEFAULT_MEMBER))

        URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader).use { loader ->
            val topsKt = loader.loadClass("kettle.sample.TopsKt")
            val default = topsKt.getMethod(
                "greet\$default",
                String::class.java,
                String::class.java,
                Int::class.java,
                Any::class.java,
            )

            // bit 1 (greeting, value-parameter index 1) set -> greeting arg is DROPPED; garbage there must
            // not affect the result, which must use the REAL Kotlin default "hello".
            val withGarbage = default.invoke(null, "bob", "TOTALLY_WRONG_GARBAGE", maskFor(1), null)
            assertEquals("hello, bob", withGarbage, "measured: dropped-parameter dummy value must be ignored")

            // mask = 0 (nothing dropped) -> the explicitly supplied value is honoured, unchanged.
            val noneDropped = default.invoke(null, "bob", "hi", maskFor(), null)
            assertEquals("hi, bob", noneDropped, "measured: an explicitly supplied value with mask=0 must be honoured")
        }
    }

    @Test
    fun `calling an instance dollar-default passes the receiver as the leading argument and ignores its dropped dummy`(
        @TempDir tmp: Path,
    ) {
        val (out, members) = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        assertTrue(members.getValue(BOX_CLASS_NAME).staticMethods.contains(RESIZE_DEFAULT_MEMBER))

        URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader).use { loader ->
            val boxClass = loader.loadClass("kettle.sample.Box")
            val ctor = boxClass.getConstructor(Int::class.java, Int::class.java)
            val box = ctor.newInstance(1, 2)

            val default = boxClass.getMethod(
                "resize\$default",
                boxClass,
                Int::class.java,
                Int::class.java,
                Int::class.java,
                Any::class.java,
            )
            // bit 1 (newH, value-parameter index 1) dropped -> real default (5) is used, garbage 9999 ignored.
            val result = default.invoke(null, box, 7, 9999, maskFor(1), null)
            assertEquals(12, result, "measured: 7 + real default 5 = 12, garbage newH must be ignored")
        }
    }

    @Test
    fun `dropping two of three trailing defaulted parameters at once works, mask is the sum of both bits`(
        @TempDir tmp: Path,
    ) {
        val (out, members) = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        assertTrue(members.getValue(FACADE_CLASS_NAME).staticMethods.contains(THREE_DEFAULTS_DEFAULT_MEMBER))

        URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader).use { loader ->
            val topsKt = loader.loadClass("kettle.sample.TopsKt")
            val default =
                topsKt.getMethod(
                    "threeDefaults\$default",
                    Int::class.java,
                    Int::class.java,
                    Int::class.java,
                    Int::class.java,
                    Any::class.java,
                )
            // b (index 1) and c (index 2) both dropped -> mask = (1 shl 1) + (1 shl 2) = 6.
            assertEquals(6, maskFor(1, 2))
            val result = default.invoke(null, 1, -777, -777, maskFor(1, 2), null)
            assertEquals(111, result, "measured: 1 + real default 10 + real default 100 = 111")
        }
    }
}
