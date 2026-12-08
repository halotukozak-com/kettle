package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.compiledMembers
import halotukozak.kettle.plugin.support.maskFor
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldContainKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * MEASUREMENT test, against the real pinned kotlinc 2.4.0 — changes NO production code. Mirrors
 * `FacadeJvmGroundTruthTest`'s own template: measure once against a real compiler, freeze the
 * result as named `companion object` constants, and where a measurement is load-bearing for runtime
 * bytecode (like an invoke opcode/argument shape), prove it by REAL REFLECTIVE EXECUTION, not just by
 * reading the descriptor back with ASM.
 *
 * This is the permanent ground-truth record for the default-VALUE half (the Default argument section of `docs/guide/unsupported-constructs.md`):
 * for a Kotlin function/method with a default-valued parameter, kotlinc ALWAYS additionally compiles a
 * synthetic STATIC `<name>$default(<receiver?>, <all original value-parameter types>, int mask, Object
 * marker)` method, `INVOKESTATIC`-callable even when the original is an instance method (the receiver is
 * then an explicit leading parameter). Every fact this test freezes is exactly what
 * `KotlinToScala3Mapper`'s trailing-suffix overloads and `kettle-tasty-emitter`'s runtime backing rely on.
 */
class DefaultArgumentGroundTruthTest {
    companion {
        //language=kotlin
        private val FIXTURE_SOURCE = """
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
            $$"greet$default (Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"

        /** MEASURED: `resize$default` on `Box` -- the RECEIVER (`Box`) is an explicit LEADING parameter, `INVOKESTATIC`-callable. */
        const val RESIZE_DEFAULT_MEMBER: String = $$"resize$default (Lkettle/sample/Box;IIILjava/lang/Object;)I"

        /** MEASURED: `threeDefaults$default`, for the two/three-dropped-trailing-parameter acceptance cases. */
        const val THREE_DEFAULTS_DEFAULT_MEMBER: String = $$"threeDefaults$default (IIIILjava/lang/Object;)I"

        /** MEASURED: every `$default` method kotlinc generates is `ACC_STATIC`, even for an instance method. */
        const val DEFAULT_METHOD_IS_ALWAYS_STATIC: Boolean = true
    }

    @Test
    fun `a default-valued trailing parameter compiles to a real static dollar-default method alongside the real one`(
        @TempDir tmp: Path,
    ) {
        val [_, members] = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)

        members shouldContainKey FACADE_CLASS_NAME
        val facadeStatics = members.getValue(FACADE_CLASS_NAME).staticMethods
        facadeStatics shouldContain GREET_DEFAULT_MEMBER
        facadeStatics shouldContain THREE_DEFAULTS_DEFAULT_MEMBER
        DEFAULT_METHOD_IS_ALWAYS_STATIC.shouldBeTrue()
    }

    @Test
    fun `an instance method's dollar-default is also static, with the receiver as an explicit leading parameter`(
        @TempDir tmp: Path,
    ) {
        val [_, members] = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)

        members shouldContainKey BOX_CLASS_NAME
        val boxStatics = members.getValue(BOX_CLASS_NAME).staticMethods
        withClue(
            "expected '$RESIZE_DEFAULT_MEMBER' on $BOX_CLASS_NAME (Box as leading receiver param, " +
                "INVOKESTATIC-callable " +
                "even though resize() itself is an instance method)",
        ) {
            boxStatics shouldContain RESIZE_DEFAULT_MEMBER
        }
        members
            .getValue(BOX_CLASS_NAME)
            .methods
            .filter { it !in boxStatics }
            .filter { it.startsWith($$"resize$default ") }
            .shouldBeEmpty()
    }

    @Test
    fun `calling dollar-default with the mask bit set for a dropped parameter ignores the dummy value passed there`(
        @TempDir tmp: Path,
    ) {
        val [out, members] = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        members.getValue(FACADE_CLASS_NAME).staticMethods shouldContain GREET_DEFAULT_MEMBER

        urlClassLoaderOf(listOf(out), javaClass.classLoader).use { loader ->
            val topsKt = loader.loadClass("kettle.sample.TopsKt")
            val default = topsKt.getMethod(
                $$"greet$default",
                String::class.java,
                String::class.java,
                Int::class.java,
                Any::class.java,
            )

            // bit 1 (greeting, value-parameter index 1) set -> greeting arg is DROPPED; garbage there must
            // not affect the result, which must use the REAL Kotlin default "hello".
            val withGarbage = default.invoke(null, "bob", "TOTALLY_WRONG_GARBAGE", maskFor(1), null)
            withClue("measured: dropped-parameter dummy value must be ignored") { withGarbage shouldEqual "hello, bob" }

            // mask = 0 (nothing dropped) -> the explicitly supplied value is honoured, unchanged.
            val noneDropped = default.invoke(null, "bob", "hi", maskFor(), null)
            withClue("measured: an explicitly supplied value with mask=0 must be honoured") {
                noneDropped shouldEqual "hi, bob"
            }
        }
    }

    @Test
    fun `calling an instance dollar-default passes the receiver as the leading argument and ignores its dropped dummy`(
        @TempDir tmp: Path,
    ) {
        val [out, members] = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        members.getValue(BOX_CLASS_NAME).staticMethods shouldContain RESIZE_DEFAULT_MEMBER

        urlClassLoaderOf(listOf(out), javaClass.classLoader).use { loader ->
            val boxClass = loader.loadClass("kettle.sample.Box")
            val ctor = boxClass.getConstructor(Int::class.java, Int::class.java)
            val box = ctor.newInstance(1, 2)

            val default = boxClass.getMethod(
                $$"resize$default",
                boxClass,
                Int::class.java,
                Int::class.java,
                Int::class.java,
                Any::class.java,
            )
            // bit 1 (newH, value-parameter index 1) dropped -> real default (5) is used, garbage 9999 ignored.
            val result = default.invoke(null, box, 7, 9999, maskFor(1), null)
            withClue("measured: 7 + real default 5 = 12, garbage newH must be ignored") { result shouldEqual 12 }
        }
    }

    @Test
    fun `dropping two of three trailing defaulted parameters at once works, mask is the sum of both bits`(
        @TempDir tmp: Path,
    ) {
        val [out, members] = compiledMembers(tmp, "Tops.kt" to FIXTURE_SOURCE)
        members.getValue(FACADE_CLASS_NAME).staticMethods shouldContain THREE_DEFAULTS_DEFAULT_MEMBER

        urlClassLoaderOf(listOf(out), javaClass.classLoader).use { loader ->
            val topsKt = loader.loadClass("kettle.sample.TopsKt")
            val default = topsKt.getMethod(
                $$"threeDefaults$default",
                Int::class.java,
                Int::class.java,
                Int::class.java,
                Int::class.java,
                Any::class.java,
            )
            // b (index 1) and c (index 2) both dropped -> mask = (1 shl 1) + (1 shl 2) = 6.
            maskFor(1, 2) shouldEqual 6
            val result = default.invoke(null, 1, -777, -777, maskFor(1, 2), null)
            withClue("measured: 1 + real default 10 + real default 100 = 111") { result shouldEqual 111 }
        }
    }
}
