package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * FUTURE-07 (`.planning/FEATURE-PARITY.md`): a Kotlin function literal WITH a receiver (`T.() -> R`, e.g. a
 * builder-DSL parameter) is usable from Scala 3.
 *
 * Verification-first probe (the FIDELITY-07 precedent this directly builds on): `Scala3TypeMapping`'s own
 * `isKotlinFunctionType` KDoc already documents that Kotlin's IR represents `Recv.(A) -> B` IDENTICALLY to
 * `(Recv, A) -> B` — `kotlin.FunctionN<..., R>` with the receiver folded into the LEADING type-argument
 * slot, at both the IR level AND the real compiled JVM descriptor (kotlinc has no separate erasure for
 * "receiver-ness"; it is a purely Kotlin-SOURCE-level convenience with zero runtime representation).
 * FIDELITY-07 already made every `kotlin.jvm.functions.FunctionN` representable generically, regardless of
 * whether a given argument slot "started life" as a receiver — so a Kotlin function taking `T.() -> R`
 * should already be callable from Scala 3 with an ordinary lambda literal treating the receiver as a normal
 * leading positional parameter.
 *
 * **Scope note**: this does NOT give a Scala caller Kotlin's own implicit-receiver DSL ergonomics (writing
 * `foo()` inside the lambda body to implicitly mean `receiver.foo()`) — Scala 3 has no direct syntactic
 * equivalent to `T.() -> R`. The Scala caller must reference the receiver explicitly (`t => t.foo()`). This
 * is a full FUNCTIONAL capability (correct, real execution), not full DSL-ergonomics parity — an honest,
 * real distinction from the row's original "preserving receiver/DSL scoping" framing.
 */
class FunctionLiteralWithReceiverAcceptanceTest {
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

            class Builder {
                var text: String = ""
                fun append(s: String) { text += s }
            }

            fun build(block: Builder.() -> Unit): String {
                val b = Builder()
                b.block()
                return b.text
            }

            fun applyReceiver(x: Int, block: Int.(Int) -> Int): Int = x.block(10)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Receiver.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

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
            "kettle.consumer.receiverfn.$name",
            "run",
        )
    }

    @Test
    fun `a Kotlin function taking a receiver-scoped Unit-returning function type is called with an ordinary Scala lambda`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "BuildConsumer",
                //language=Scala
                """
                package kettle.consumer.receiverfn
                import kettle.sample.{Builder, build}

                object BuildConsumer:
                  def run: String = build((b: Builder) => b.append("hi"))
                """.trimIndent(),
            )
        assertEquals("hi", result, "expected build(b => b.append(\"hi\")) = \"hi\"; got: $result")
    }

    @Test
    fun `a Kotlin function taking a receiver-scoped value-returning function type is called with an ordinary Scala lambda`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "ApplyReceiverConsumer",
                //language=Scala
                """
                package kettle.consumer.receiverfn
                import kettle.sample.applyReceiver

                object ApplyReceiverConsumer:
                  def run: Int = applyReceiver(3, (recv: Int, arg: Int) => recv + arg)
                """.trimIndent(),
            )
        assertEquals(13, result, "expected applyReceiver(3, (recv, arg) => recv+arg) = 3+10 = 13; got: $result")
    }
}
