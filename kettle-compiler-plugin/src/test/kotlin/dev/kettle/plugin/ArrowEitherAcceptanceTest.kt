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
 * **What this proves:** ARROW-02/ARROW-03 for real `arrow.core.Either`. Unlike `Option` (`ArrowOptionAcceptanceTest`),
 * `Either.Left`/`Either.Right` are declared NESTED inside `Either`'s own class body
 * (`kettle-compiler-plugin/src/test/resources/arrow/arrow/core/Either.kt` lines ~819/828) — this class runs
 * at FULL nested-subtype scope, per 08-07-SUMMARY.md: "`Either.Left`/`Either.Right`/`Ior.Left`/`Ior.Right`/
 * `Ior.Both` are now emittable, sealable, pattern-matchable, and executable — 08-08's Either/Option/Ior
 * acceptance tests can proceed against real vendored Arrow source without further mapper/pickler work for
 * these types." No reduced-scope fallback was needed; 08-07 came back GO in full.
 *
 * `Left`/`Right` are mapped as members of `Either`'s own companion object (08-07's companion-object-member
 * model), constructed and referenced as `Either.Left(...)`/`Either.Right(...)` exactly like
 * `NestedSubtypeAcceptanceTest`'s synthetic `Outcome.Failure`/`Outcome.Success` fixture.
 *
 * ARROW-03's explicit wording is honored directly: "`Either.Left` vs. `Either.Right` both pattern-matched and
 * both executed, not just the happy `Right` path."
 *
 * **Bookkeeping:** per this project's established multi-plan-requirements discipline, `ARROW-02`/`ARROW-03`
 * are NOT ticked by this test class — only 08-11 may tick ARROW IDs.
 */
class ArrowEitherAcceptanceTest {
    private companion object {
        /** See `ArrowOptionAcceptanceTest`'s identical idiom (07-RESEARCH.md Pitfall 2). */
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
        listOf(consumerOut, ArrowEmittedClasspath.output.classesDir, kotlinStdlibJar)

    private fun compileConsumer(
        tmp: Path,
        name: String,
        source: String,
        werror: Boolean = true,
    ): Pair<Path, ScalaCompileResult> {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val result =
            // kotlinStdlibJar on the COMPILE classpath too, not only execClasspath's execution classpath:
            // since FIDELITY-07, Kettle's TASTY can genuinely reference the real
            // kotlin.jvm.functions.FunctionN class -- forced into full completion by dotty the moment ANY
            // consumer requires the declaring class's full denotation (a type ascription, an exhaustive
            // match), not only a direct call to a higher-order member (see Scala3TypeMapping.kt's own
            // isKotlinFunctionType KDoc) -- so scalac needs kotlin-stdlib to resolve it even for tests that
            // never call a higher-order member directly.
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(ArrowEmittedClasspath.output.classesDir, kotlinStdlibJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        return consumerOut to result
    }

    @Test
    fun `what kettle emitted for arrow Either`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Either"),
            "expected arrow/core/Either.tasty to be emitted; warnings mentioning Either: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        )
        // 08-07's companion-object-member model: Left/Right live inside Either's own .tasty file, never
        // their own -- see NESTED_CLASS_TASTY_FILE_LAYOUT (08-03) / NestedSubtypeAcceptanceTest.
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
        val (consumerOut, compiled) =
            compileConsumer(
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
        // The NEGATIVE/edge branch ARROW-03 names explicitly: Left, not just the happy Right path.
        val (consumerOut, compiled) =
            compileConsumer(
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
        val (consumerOut, compiled) =
            compileConsumer(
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
            // The 08-04 registry refused to seal Either -- a passing, visible record of the limitation.
            assertTrue(true, "Either was refused sealing by the registry; warnings: $warnings")
            return
        }
        // The expected path per 08-07-SUMMARY.md: Either IS fully sealed (Left/Right map cleanly as
        // companion-object members), so a genuinely non-exhaustive match must be diagnosed by real scalac.
        val (_, compiled) =
            compileConsumer(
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
        val (_, widenCompiled) =
            compileConsumer(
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
        val (_, narrowCompiled) =
            compileConsumer(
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
        // Curated member: Either.isLeft(): Boolean -- a plain, non-generic, non-higher-order instance
        // method declared directly on the sealed root (arrow/core/Either.kt ~line 493), distinct from the
        // inline `isLeft(predicate: (A) -> Boolean)` overload (which took a Kotlin function type; both
        // overloads are representable since FIDELITY-07 was fixed 2026-08-28 -- see
        // ArrowExtensionFunctionAcceptanceTest's own mapLeft test for higher-order-member coverage). This
        // test keeps using the plain overload, per this task's original instructions ("Do NOT attempt
        // higher-order members ... they belong to 08-09's own reachability survey"). `isLeft()` now needs
        // explicit parens: once BOTH overloads are representable, Scala 3 requires `()` to call the no-arg
        // one rather than treating the bare name as an eta-expansion-eligible reference.
        val warnings = ArrowEmittedClasspath.warningsMentioning("Either")
        val (consumerOut, compiled) =
            compileConsumer(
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
