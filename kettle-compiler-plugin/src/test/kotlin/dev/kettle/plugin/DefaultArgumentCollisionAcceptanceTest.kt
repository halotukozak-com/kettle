package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * DEFARG-02's mandatory erased-signature collision guard, proven at rung-3 (real kotlinc 2.4.0 -> real
 * Kettle plugin -> real scalac -> real JVM). Lives in its OWN fixture so it can deliberately produce ONE
 * Kettle warning without polluting `DefaultArgumentAcceptanceTest`'s `kettleWarnings.isEmpty()` assertions.
 *
 * `clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` has a trailing default run of 1 (`d`), so the synthesized
 * overloads are drop-`d` `[a,b,c]` and drop-`b` `[a,c,d]` — both erase to `(III)`. The first-seen (drop-`d`)
 * survives; drop-`b` is refused with a located diagnostic and the module still compiles.
 *
 * Do not weaken an assertion, drop `-Werror`, or replace `invokeObjectMethod` with a typecheck-only
 * assertion — a red test here is a production finding to triage.
 */
class DefaultArgumentCollisionAcceptanceTest {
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

            fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2): Int = a + b + c + d

            fun safe(x: Int, y: Int = 5): Int = x + y
            """
    }

    private fun fixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(tmp, "Clash.kt" to FIXTURE_SOURCE.trimIndent())

    private fun runConsumer(
        tmp: Path,
        out: KettleEmittedOutput,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.collision.$name",
            "run",
        )
    }

    @Test
    fun `a colliding non-trailing default overload is refused with a located diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertEquals(1, out.kettleWarnings.size, "warnings were: ${out.kettleWarnings}")
        val warning = out.kettleWarnings.single()
        assertTrue(warning.contains("clash"), "warning was: $warning")
        assertTrue(warning.contains("Clash.kt"), "warning was: $warning")
        assertTrue(Regex("Clash\\.kt:\\d+").containsMatchIn(warning), "warning was: $warning")
        assertTrue(
            warning.contains("[default argument; tracked as FIDELITY-01]"),
            "warning was: $warning",
        )
        // A refused overload must never be emitted-then-skipped at runtime-backing time; it must never be
        // emitted at all.
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
    }

    @Test
    fun `the module still compiles and the surviving overloads execute -- skip with warning, never abort`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val result =
            runConsumer(
                tmp,
                out,
                "ClashConsumer",
                //language=Scala
                """
                package kettle.consumer.collision
                import kettle.sample.clash

                object ClashConsumer:
                  def run: Int = clash(1, 2, 3, 4) + clash(1, 2, 3)
                """.trimIndent(),
            )
        // Full arity clash(1,2,3,4) = 10; the surviving drop-d overload clash(1,2,3) = 1+2+3 + real
        // default d(2) = 8. Total 18. (The plan's stated 16 came from an arithmetic slip -- 1+2+3+2 is 8,
        // not 6 -- the first-seen-wins order it predicted, drop-d surviving, is correct.)
        assertEquals(18, result, "expected clash(1,2,3,4)=10 plus surviving drop-d clash(1,2,3)=8; got: $result")
    }

    @Test
    fun `an unrelated function in the same file is unaffected`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val result =
            runConsumer(
                tmp,
                out,
                "SafeConsumer",
                //language=Scala
                """
                package kettle.consumer.collision

                object SafeConsumer:
                  def run: Int = kettle.sample.safe(3)
                """.trimIndent(),
            )
        assertEquals(8, result, "expected safe(3) = 3 + real default 5 = 8; got: $result")
    }
}
