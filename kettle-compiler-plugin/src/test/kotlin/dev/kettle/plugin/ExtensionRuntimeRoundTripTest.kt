package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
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
 * **This is the FIRST test in this repository to EXECUTE a Kettle-emitted top-level function, extension
 * function or object method.** `ExtensionAcceptanceTest` and `TopLevelAndObjectAcceptanceTest` (Phase 6)
 * assert real-scalac TYPECHECK success only — never execution — which is exactly why the
 * `NoSuchFieldError: MODULE$` gap survived from Phase 3 all the way to Phase 7 without a single CI failure
 * catching it: `KettleClassFileWriter.emptyClass()`'s zero-member `$package$`/`Solo$` module classes
 * typecheck perfectly (TASTY drives typechecking) but throw at the FIRST real `GETSTATIC ...MODULE$` the
 * JVM executes against them. 08-CONTEXT.md locked "fix it as part of Phase 8, not defer again" as this
 * phase's early prerequisite; this test is that fix's proof.
 *
 * Every test here goes all the way: real Kotlin source, through the real `KettlePluginRegistrar` (via
 * [KettleEmittedClasspath.from]), through [dev.kettle.emitter.classfile.TastyAttributionPass] (which now
 * also runs [dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking] to give every `$package$`/`Solo$`
 * class a real `MODULE$` and real forwarder bodies), into a real Scala 3 consumer compiled by real scalac
 * under `-Werror`, EXECUTED on a real JVM via [ScalaOracle.invokeObjectMethod].
 */
class ExtensionRuntimeRoundTripTest {
    companion object {
        //language=kotlin
        private val FACADE_SOURCE =
            """
            package kettle.sample

            fun greet(name: String): String = "hi ${'$'}name"

            fun Int.doubled(): Int = this * 2

            fun String.joinWith(other: String, sep: String): String = this + sep + other

            object Solo {
                fun hi(): String = "solo"
            }
            """.trimIndent()

        private fun facadeFixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "Facade.kt" to FACADE_SOURCE)

        /**
         * Test-harness-only classpath addition: `ScalaOracle`'s own invocation classpath is Scala-only, but
         * a real consumer of a Kettle-built Kotlin library gets `kotlin-stdlib` transitively
         * (07-RESEARCH.md Pitfall 2 / `MethodBodyAcceptanceTest`'s own idiom).
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        private fun compile(
            out: KettleEmittedOutput,
            tmp: Path,
            fileName: String,
            source: String,
            werror: Boolean = true,
        ): ScalaCompileResult = ScalaOracle.compile(
            mapOf(fileName to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
            options = if (werror) listOf("-Werror") else emptyList(),
        )
    }

    @Test
    fun `a scala 3 consumer executes a kotlin top level function`(
        @TempDir tmp: Path,
    ) {
        val out = facadeFixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.facade
            import kettle.sample.greet

            object TopLevelConsumer:
              def run: String = greet("world")
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-toplevel"))
        val compiled = compile(out, consumerOut, "TopLevelConsumer.scala", consumerSource)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.facade.TopLevelConsumer",
                "run",
            ) as String
        assertEquals("hi world", result)
    }

    @Test
    fun `a scala 3 consumer executes a kotlin extension function with dot syntax`(
        @TempDir tmp: Path,
    ) {
        val out = facadeFixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.facade
            import kettle.sample.doubled

            object ExtConsumer:
              def run: String = 21.doubled().toString
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-ext"))
        val compiled = compile(out, consumerOut, "ExtConsumer.scala", consumerSource)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.facade.ExtConsumer",
                "run",
            ) as String
        assertEquals("42", result)
    }

    @Test
    fun `a scala 3 consumer executes an extension function with its own parameters`(
        @TempDir tmp: Path,
    ) {
        val out = facadeFixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.facade
            import kettle.sample.joinWith

            object JoinConsumer:
              def run: String = "a".joinWith("b", "-")
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-join"))
        val compiled = compile(out, consumerOut, "JoinConsumer.scala", consumerSource)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.facade.JoinConsumer",
                "run",
            ) as String
        assertEquals("a-b", result)
    }

    @Test
    fun `a scala 3 consumer executes a method on a kotlin object`(
        @TempDir tmp: Path,
    ) {
        val out = facadeFixture(tmp)
        //language=Scala
        val consumerSource =
            """
            package kettle.consumer.facade
            import kettle.sample.Solo

            object ObjectConsumer:
              def run: String = Solo.hi()
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-object"))
        val compiled = compile(out, consumerOut, "ObjectConsumer.scala", consumerSource)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.facade.ObjectConsumer",
                "run",
            ) as String
        assertEquals("solo", result)
    }

    @Test
    fun `a negative control proves the result comes from Kettle-emitted TASTY, not from something that would compile regardless`(
        @TempDir tmp: Path,
    ) {
        val out = facadeFixture(tmp)
        //language=Scala
        val wrongArgConsumer =
            """
            package kettle.consumer.facade
            import kettle.sample.greet

            object WrongArgConsumer:
              def run: String = greet(42)
            """.trimIndent()
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-wrongarg"))
        // no -Werror needed for a pure rejection leg: a genuine type-mismatch error is expected, not a
        // warning promoted to an error (SealedHierarchyAcceptanceTest's consumerResultWithoutWerror idiom).
        val compiled = compile(out, consumerOut, "WrongArgConsumer.scala", wrongArgConsumer, werror = false)

        assertFalse(
            compiled.success,
            "expected greet(42) -- a String param called with Int -- to be rejected:\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("greet") || compiled.output.lowercase().contains("found") ||
                compiled.output.contains("Int"),
            "expected the diagnostic to mention a type mismatch:\n" + compiled.output,
        )
    }
}
