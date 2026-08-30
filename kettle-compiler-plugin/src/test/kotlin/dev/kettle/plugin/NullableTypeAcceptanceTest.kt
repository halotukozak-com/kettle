package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * FIDELITY-03 (`.planning/FEATURE-PARITY.md`): Kotlin nullable types (`T?`) usable from Scala 3.
 *
 * Verification-first probe (the MIRROR-01/FIDELITY-06/FUTURE-07/11 precedent): `KTypeRef.isNullable` is
 * already extracted from real Kotlin IR (`IrModuleExtractor`), but `Scala3TypeMapping` never reads it — a
 * Kotlin `String?` and a Kotlin `String` map to the IDENTICAL Scala 3 type reference (plain `String`), with
 * no `T | Null` union or any other marker. This was ASSUMED to be an open gap ("`T | Null` vs. plain-type
 * (undecided)"), but the real question is whether that assumption is even true in practice: **Scala 3's
 * DEFAULT compilation mode (no `-Yexplicit-nulls`, which essentially no real-world project enables — it is
 * an experimental, opt-in flag) does not track nullability in its type system at all** — `null` is
 * assignable to any `AnyRef`-derived type regardless of whether the Kotlin source marked it nullable. So
 * for the overwhelming majority of real Scala 3 consumers:
 *  - passing `null` where Kotlin expects `String?` already works (Scala's plain `String` accepts `null`)
 *  - passing `null` where Kotlin expects a NON-nullable `String` is still safely REJECTED at runtime by
 *    Kotlin's OWN compiled null-check intrinsic (`Intrinsics.checkNotNullParameter`), independent of
 *    anything Scala's type checker does or does not track
 *  - a Kotlin function that legitimately RETURNS `null` for a `T?` return type already returns a real,
 *    usable `null` a Scala caller can pattern-match/compare against
 *
 * This class proves all three real-pipeline, EXECUTED. The narrower, genuinely-unaddressed remainder — a
 * Scala 3 project that explicitly opts into `-Yexplicit-nulls` wanting a real `T | Null` union type in
 * Kettle-emitted TASTY — stays out of scope: TASTY is compiled once and consumed by many projects, Kettle
 * cannot know at emission time whether any given consumer will enable that experimental flag, and emitting
 * `T | Null` unconditionally would make every ordinary (non-explicit-nulls) caller worse off for zero
 * benefit to the default case.
 */
class NullableTypeAcceptanceTest {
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

            fun greetNullable(name: String?): String = "hello " + (name ?: "nobody")

            fun greetNonNull(name: String): String = "hello " + name

            fun findEven(x: Int): Int? = if (x % 2 == 0) x else null
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Nullable.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        werror: Boolean = true,
    ): ScalaCompileResult {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = if (werror) listOf("-Werror") else emptyList(),
        )
    }

    private fun runAndInvoke(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val compiled = run(tmp, name, source)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val out = fixture(tmp)
        return ScalaOracle.invokeObjectMethod(
            listOf(tmp.resolve(name), out.classesDir, kotlinStdlibJar),
            "kettle.consumer.nullable.$name",
            "run",
        )
    }

    @Test
    fun `passing null where Kotlin expects a nullable String already works and executes correctly`(
        @TempDir tmp: Path,
    ) {
        val result =
            runAndInvoke(
                tmp,
                "NullArgConsumer",
                //language=Scala
                """
                package kettle.consumer.nullable
                import kettle.sample.greetNullable

                object NullArgConsumer:
                  def run: String = greetNullable(null)
                """.trimIndent(),
            )
        assertEquals("hello nobody", result, "expected greetNullable(null) = \"hello nobody\"; got: $result")
    }

    @Test
    fun `a Kotlin function returning a nullable type returns a real usable null to Scala`(
        @TempDir tmp: Path,
    ) {
        val result =
            runAndInvoke(
                tmp,
                "NullableReturnConsumer",
                //language=Scala
                """
                package kettle.consumer.nullable
                import kettle.sample.findEven

                object NullableReturnConsumer:
                  def run: String =
                    val odd = findEven(3)
                    val even = findEven(4)
                    (if odd == null then "null" else odd.toString) + "," + (if even == null then "null" else even.toString)
                """.trimIndent(),
            )
        assertEquals("null,4", result, "expected findEven(3)=null, findEven(4)=4; got: $result")
    }

    @Test
    fun `a nullable Int return boxes to a real java lang Integer at the JVM boundary`(
        @TempDir tmp: Path,
    ) {
        val result =
            runAndInvoke(
                tmp,
                "BoxedReturnConsumer",
                //language=Scala
                """
                package kettle.consumer.nullable
                import kettle.sample.findEven

                object BoxedReturnConsumer:
                  def run: String =
                    val v: Any = findEven(4)
                    v.getClass.getName
                """.trimIndent(),
            )
        assertEquals(
            "java.lang.Integer",
            result,
            "Int? must box to its real java.lang wrapper (Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES); got: $result",
        )
    }

    @Test
    fun `passing null where Kotlin expects a NON-nullable String is rejected at runtime by Kotlin's own null-check`(
        @TempDir tmp: Path,
    ) {
        // Scala's default (non-explicit-nulls) type checker does not reject this at COMPILE time -- plain
        // String accepts null regardless of the Kotlin source's own non-null intent. The real safety net is
        // Kotlin's OWN compiled Intrinsics.checkNotNullParameter, which still fires at the call boundary.
        val compiled =
            run(
                tmp,
                "NullNonNullConsumer",
                //language=Scala
                """
                package kettle.consumer.nullable
                import kettle.sample.greetNonNull

                object NullNonNullConsumer:
                  def run: String = greetNonNull(null)
                """.trimIndent(),
            )
        assertTrue(compiled.success, "expected this to COMPILE clean (Scala's default mode has no null-tracking); output:\n" + compiled.output)
        val out = fixture(tmp)
        val ex =
            org.junit.jupiter.api.Assertions.assertThrows(java.lang.reflect.InvocationTargetException::class.java) {
                ScalaOracle.invokeObjectMethod(
                    listOf(tmp.resolve("NullNonNullConsumer"), out.classesDir, kotlinStdlibJar),
                    "kettle.consumer.nullable.NullNonNullConsumer",
                    "run",
                )
            }
        val cause = ex.cause
        assertTrue(
            cause is NullPointerException || cause is IllegalArgumentException,
            "expected Kotlin's own null-check intrinsic to reject null at runtime with NPE/IAE; got: $cause",
        )
    }
}
