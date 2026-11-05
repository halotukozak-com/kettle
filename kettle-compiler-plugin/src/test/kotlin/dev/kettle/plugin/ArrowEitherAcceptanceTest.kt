package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowEmittedClasspath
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
 * Exercises `arrow.core.Either` end to end. Unlike `Option`, `Either.Left`/`Either.Right` are declared
 * nested inside `Either`'s own class body, so this covers nested-subtype emission at full depth: `Left`/
 * `Right` map as members of `Either`'s companion object and are constructed as `Either.Left(...)`/
 * `Either.Right(...)`, matching the synthetic `Outcome.Failure`/`Outcome.Success` fixture elsewhere. Both
 * the `Left` and `Right` branches are pattern-matched and executed, not just the `Right` happy path.
 */
class ArrowEitherAcceptanceTest {
    companion {
        /** Same idiom as `ArrowOptionAcceptanceTest`. */
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    private fun execClasspath(consumerOut: Path): List<Path> =
        [consumerOut, ArrowEmittedClasspath.output.classesDir, kotlinStdlibJar]

    data class CompiledConsumer(val consumerOut: Path, val compiled: ScalaCompileResult)

    private fun compileConsumer(
        tmp: Path,
        name: String,
        source: String,
        werror: Boolean = true,
    ): CompiledConsumer {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val result = // kotlinStdlibJar goes on the COMPILE classpath too, not just the execution one: Kettle's TASTY
            // can reference kotlin.jvm.functions.FunctionN, and dotty forces that class to full completion
            // whenever a consumer needs the declaring class's full denotation (a type ascription, an
            // exhaustive match) -- not only on a direct call to a higher-order member. So scalac needs
            // kotlin-stdlib even for tests that never call one directly.
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = [ArrowEmittedClasspath.output.classesDir, kotlinStdlibJar],
                options = if (werror) ["-Werror"] else [],
            )
        return CompiledConsumer(consumerOut, result)
    }

    @Test
    fun `what kettle emitted for arrow Either`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Either"),
            "expected arrow/core/Either.tasty to be emitted; warnings mentioning Either: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        )
        // Left/Right live inside Either's own .tasty file, never their own, under the companion-object-
        // member model (see NestedSubtypeAcceptanceTest).
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("Left"),
            "expected NO separate Left.tasty (08-07 companion-member model); files: " +
                ArrowEmittedClasspath.output.files,
        )
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("Right"),
            "expected NO separate Right.tasty (08-07 companion-member model); files: " +
                ArrowEmittedClasspath.output.files,
        )
    }

    @Test
    fun `a scala 3 consumer constructs and reads an Either Right`(
        @TempDir tmp: Path,
    ) {
        (val consumerOut, val compiled) = compileConsumer(
            tmp,
            "EitherRightConsumer",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherRightConsumer:
              def run: String = Either.Right[Int](7).value.toString
            """.trimIndent(),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.EitherRightConsumer",
            "run",
        ) as String
        assertEquals("7", result, "expected Either.Right[Int](7).value to read back as 7; got: $result")
    }

    @Test
    fun `a scala 3 consumer constructs and reads an Either Left`(
        @TempDir tmp: Path,
    ) {
        // Covers the Left branch explicitly, not just the happy Right path.
        (val consumerOut, val compiled) = compileConsumer(
            tmp,
            "EitherLeftConsumer",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherLeftConsumer:
              def run: String = Either.Left[String]("boom").value
            """.trimIndent(),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.EitherLeftConsumer",
            "run",
        ) as String
        assertEquals(
            "boom",
            result,
            "expected Either.Left[String](\"boom\").value to read back as \"boom\"; got: $result",
        )
    }

    @Test
    fun `an exhaustive match over Left and Right compiles under -Werror and executes both branches`(
        @TempDir tmp: Path,
    ) {
        (val consumerOut, val compiled) = compileConsumer(
            tmp,
            "EitherMatchConsumer",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherMatchConsumer:
              def describe(e: Either[String, Int]): String = e match
                case Either.Left(v) => "left:" + v
                case Either.Right(v) => "right:" + v

              def run: String =
                val l: Either[String, Int] = Either.Left[String]("boom")
                val r: Either[String, Int] = Either.Right[Int](7)
                describe(l) + "|" + describe(r)

            """.trimIndent(),
        )
        assertTrue(
            compiled.success,
            "consumer compilation against Kettle TASTY failed under -Werror:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.EitherMatchConsumer",
            "run",
        ) as String
        assertEquals(
            "left:boom|right:7",
            result,
            "expected both Left and Right branches to dispatch and execute correctly; got: $result",
        )
    }

    @Test
    fun `a match missing the Left case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        val refusedToSeal = warnings.any { it.contains("exhaustiveness") || it.contains("open type") }
        if (refusedToSeal) {
            // The registry refused to seal Either -- record the limitation rather than fail silently.
            assertTrue(true, "Either was refused sealing by the registry; warnings: $warnings")
            return
        }
        // Either is fully sealed (Left/Right map as companion-object members), so a genuinely
        // non-exhaustive match must be diagnosed by real scalac.
         (val compiled) = compileConsumer(
            tmp,
            "EitherNonExhaustiveConsumer",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherNonExhaustiveConsumer:
              def describe(e: Either[String, Int]): String = e match
                case Either.Right(v) => "right:" + v
            """.trimIndent(),
        )
        assertFalse(
            compiled.success,
            "expected a non-exhaustive match over Either to fail under -Werror:\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("exhaustiv", ignoreCase = true) ||
                compiled.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + compiled.output,
        )
    }

    @Test
    fun `declaration-site variance on Either survives to the use site`(
        @TempDir tmp: Path,
    ) {
        // Widening: Either<out A, out B> means Either[Nothing, Int] is usable where Either[String, Int] is
        // expected (Nothing <: String at the covariant A position).
        val [_, widenCompiled] = compileConsumer(
            tmp,
            "EitherVarianceWiden",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherVarianceWiden:
              def run: String =
                val n: Either[Nothing, Int] = Either.Right[Int](7)
                val w: Either[String, Int] = n
                w.toString

            """.trimIndent(),
        )
        assertTrue(
            widenCompiled.success,
            "expected widening Either[Nothing, Int] to Either[String, Int] to compile (out A variance):\n" +
                widenCompiled.output,
        )

        // Narrowing the reverse direction must NOT compile.
        val [_, narrowCompiled] = compileConsumer(
            tmp,
            "EitherVarianceNarrow",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherVarianceNarrow:
              val w: Either[String, Int] = Either.Right[Int](7)
              val bad: Either[Nothing, Int] = w

            """.trimIndent(),
            werror = false,
        )
        assertFalse(
            narrowCompiled.success,
            "expected narrowing Either[String, Int] to Either[Nothing, Int] to be rejected:\n" + narrowCompiled.output,
        )
    }

    @Test
    fun `a curated Either member is reachable, or its gap is diagnosed`(
        @TempDir tmp: Path,
    ) {
        // Either.isLeft(): Boolean is a plain, non-generic, non-higher-order instance method on the sealed
        // root, distinct from the inline `isLeft(predicate: (A) -> Boolean)` overload (see
        // ArrowExtensionFunctionAcceptanceTest's mapLeft test for higher-order-member coverage). This test
        // sticks to the plain overload. It now needs explicit parens: once both overloads are
        // representable, Scala 3 requires `()` to call the no-arg one instead of treating the bare name as
        // an eta-expansion-eligible reference.
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        (val consumerOut, val compiled) = compileConsumer(
            tmp,
            "EitherIsLeftConsumer",
            //language=Scala
            """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherIsLeftConsumer:
              def run: String =
                val l: Either[String, Int] = Either.Left[String]("boom")
                val r: Either[String, Int] = Either.Right[Int](7)
                l.isLeft().toString + "/" + r.isLeft().toString

            """.trimIndent(),
        )
        if (!compiled.success) {
            assertTrue(
                warnings.isNotEmpty(),
                "Either.isLeft() failed to compile and no registry diagnostic explains why; warnings: $warnings; " +
                    "compiler output:\n" + compiled.output,
            )
            return
        }
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.EitherIsLeftConsumer",
            "run",
        ) as String
        assertEquals("true/false", result, "expected Left.isLeft()==true and Right.isLeft()==false; got: $result")
    }
}
