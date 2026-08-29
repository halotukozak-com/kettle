package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * FUTURE-05 (`.planning/FEATURE-PARITY.md`): a `@JvmInline value class` is refused, not silently mapped as
 * an ordinary class.
 *
 * **Found, not assumed** (2026-08-29, same investigation session as FUTURE-01/reified): a Kotlin function
 * taking or returning a value class (`fun takesWrapper(w: Wrapper): Int`) used to be mapped as if `Wrapper`
 * were an ordinary reference type — TYPECHECKED fine from a real Scala 3 consumer, then genuinely THREW
 * `InvocationTargetException` at runtime the moment it was actually called. Measured root cause (real javap-
 * equivalent bytecode dump, see this class's own fixture): a value class's real compiled ABI is fundamentally
 * incompatible with ordinary-class mapping —
 *  - its real `<init>` is PRIVATE+SYNTHETIC (`new Wrapper(5)` from outside the class is a genuine compile
 *    error even in ordinary Kotlin-to-Kotlin interop); construction instead goes through a static
 *    `constructor-impl(int): int` factory that returns the UNBOXED underlying value directly, never a
 *    `Wrapper` reference, in the common (non-boxed) case;
 *  - any function taking the value class as a PARAMETER gets kotlinc's own undocumented internal
 *    name-mangling hash suffix on the REAL compiled method (`takesWrapper` → `takesWrapper-jj2u0mU`), to
 *    avoid an erasure collision with an unmangled overload.
 *
 * `KTypeRef.isValueClass` (threaded from `IrType.classOrNull.owner.isValue`) lets
 * `Scala3TypeMapping.unrepresentableReason` treat a value-class reference as intrinsically unrepresentable —
 * refusing every function/property that uses one as a parameter/return/property type, with a located,
 * categorised warning, instead of silently exposing a runtime trap. The value class's OWN declaration was
 * ALREADY (silently, since Phase 8/08-01, unrelated to and predating this fix) excluded from extraction
 * entirely — `IrModuleExtractor.extractClass`'s own `irClass.isValue` early-return — so `Wrapper` itself
 * never had a diagnosable-vs-silent question to begin with; this fix is specifically about every OTHER
 * declaration that references one. Full mangling/box-unbox support is a separately-scoped, materially larger
 * feature, NOT attempted here.
 */
class ValueClassAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            @JvmInline
            value class Wrapper(val raw: Int) {
                fun doubled(): Int = raw * 2
            }

            fun takesWrapper(w: Wrapper): Int = w.doubled()

            fun makeWrapper(x: Int): Wrapper = Wrapper(x)

            fun unrelated(x: Int): Int = x + 1
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "VC.kt" to FIXTURE_SOURCE.trimIndent())

    @Test
    fun `a function taking or returning a value class is refused with a located, categorised warning naming FUTURE-05`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertTrue(
            out.kettleWarnings.any { it.contains("takesWrapper") && it.contains("FUTURE-05") },
            "expected a FUTURE-05 warning naming takesWrapper (parameter is a value class); got:\n$warningsText",
        )
        assertTrue(
            out.kettleWarnings.any { it.contains("makeWrapper") && it.contains("FUTURE-05") },
            "expected a FUTURE-05 warning naming makeWrapper (return type is a value class); got:\n$warningsText",
        )
        // The ORDINARY declaration alongside them must NOT be refused -- one unrepresentable declaration
        // doesn't sacrifice the rest of the module.
        assertFalse(
            out.kettleWarnings.any { it.contains("unrelated") },
            "the ordinary, unrelated `unrelated` function should not be refused; got:\n$warningsText",
        )
    }

    @Test
    fun `a value-class-typed function is genuinely ABSENT from Kettle-emitted TASTY, not merely warned about`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package kettle.consumer.vc
                        import kettle.sample.makeWrapper

                        object Consumer:
                          def run: Int = makeWrapper(5)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(
            compiled.success,
            "expected makeWrapper to be genuinely unresolvable from Scala (not silently present and " +
                "broken at runtime):\n" + compiled.output,
        )
    }

    @Test
    fun `an ordinary function in the SAME module as a refused value-class-typed one still works end to end`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer2"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer2.scala" to
                        """
                        package kettle.consumer.vc
                        import kettle.sample.unrelated

                        object Consumer2:
                          def run: Int = unrelated(5)
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "unrelated should compile fine despite its value-class-typed siblings:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.vc.Consumer2",
                "run",
            )
        assertEquals(6, result)
    }
}
