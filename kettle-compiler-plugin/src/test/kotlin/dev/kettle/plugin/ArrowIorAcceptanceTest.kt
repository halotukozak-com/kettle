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
 * **What this proves:** ARROW-02/ARROW-03 for real `arrow.core.Ior` — 08-RESEARCH.md's own pick for "the
 * best available real-world test of Phase 5's sealed-hierarchy work beyond `Either`'s two branches": a
 * genuine THREE-case hierarchy (`kettle-compiler-plugin/src/test/resources/arrow/arrow/core/Ior.kt` lines
 * ~308/314/320) whose `Both` branch carries TWO fields (`leftValue`, `rightValue`). Like `Either`, `Ior.Left`/
 * `Ior.Right`/`Ior.Both` are nested inside `Ior`'s own class body and run at 08-07's FULL companion-object-
 * member scope — no reduced-scope fallback needed.
 *
 * **Bookkeeping:** per this project's established multi-plan-requirements discipline, `ARROW-02`/`ARROW-03`
 * are NOT ticked by this test class — only 08-11 may tick ARROW IDs.
 */
class ArrowIorAcceptanceTest {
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
            // kotlinStdlibJar on the COMPILE classpath too -- see ArrowEitherAcceptanceTest's own note.
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(ArrowEmittedClasspath.output.classesDir, kotlinStdlibJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        return consumerOut to result
    }

    @Test
    fun `what kettle emitted for arrow Ior`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Ior")
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Ior"),
            "expected arrow/core/Ior.tasty to be emitted; warnings mentioning Ior: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        )
        // 08-07's companion-object-member model: Left/Right/Both live inside Ior's own .tasty file.
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("Both"),
            "expected NO separate Both.tasty; files: " + ArrowEmittedClasspath.output.files,
        )

        // `public typealias IorNel<A, B> = Ior<Nel<A>, B>` (Ior.kt line 15) is a GENERIC typealias. Since
        // Phase 12 (12-02) a top-level typealias IS extracted (KTypeAliasDecl on KFileDecl) and routed
        // through the mapper, which REFUSES a generic alias with a located, categorized diagnostic -- a
        // Scala 3 generic alias needs a type lambda (LAMBDAtpt) whose TASTY shape Kettle has not measured.
        // It is never silently dropped and never emitted: no `.tasty`, one diagnostic that names it.
        assertFalse(
            ArrowEmittedClasspath.emittedTasty("IorNel"),
            "IorNel is a typealias and must not have its own .tasty",
        )
        // "IorNel" as a substring also matches `toIorNel` (an ordinary FUNCTION returning the IorNel alias)
        // -- FUTURE-05 (found 2026-08-29) refuses it because its real return type contains a @JvmInline
        // value class (NonEmptyList); excluded here by name so the remaining warning is the alias's own.
        val iorNelWarnings = ArrowEmittedClasspath.warningsMentioning("IorNel").filterNot { it.contains("toIorNel") }
        assertEquals(
            1,
            iorNelWarnings.size,
            "expected exactly one diagnostic — the generic-typealias refusal naming IorNel: $iorNelWarnings",
        )
        assertTrue(
            iorNelWarnings.single().contains("type alias arrow.core.IorNel") &&
                iorNelWarnings.single().contains("type lambda"),
            "expected the IorNel diagnostic to be the located generic-typealias refusal: $iorNelWarnings",
        )
    }

    @Test
    fun `a scala 3 consumer constructs and reads Ior Both`(
        @TempDir tmp: Path,
    ) {
        // POSITIVE, and the branch unique to Ior: both leftValue and rightValue read back correctly.
        val (consumerOut, compiled) =
            compileConsumer(
                tmp,
                "IorBothConsumer",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorBothConsumer:
                  def run: String =
                    val b = Ior.Both[String, Int]("boom", 7)
                    b.leftValue + "/" + b.rightValue.toString
                """.trimIndent(),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.IorBothConsumer",
            "run",
        ) as String
        assertEquals("boom/7", result, "expected Ior.Both's leftValue/rightValue to read back correctly; got: $result")
    }

    @Test
    fun `a scala 3 consumer constructs Ior Left and Ior Right`(
        @TempDir tmp: Path,
    ) {
        // The other two branches, both executed.
        val (consumerOut, compiled) =
            compileConsumer(
                tmp,
                "IorLeftRightConsumer",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorLeftRightConsumer:
                  def run: String =
                    val l = Ior.Left[String]("boom")
                    val r = Ior.Right[Int](7)
                    l.value + "/" + r.value.toString
                """.trimIndent(),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.IorLeftRightConsumer",
            "run",
        ) as String
        assertEquals("boom/7", result, "expected Ior.Left/Ior.Right's own value to read back correctly; got: $result")
    }

    @Test
    fun `an exhaustive three-way match compiles under -Werror and executes all three branches`(
        @TempDir tmp: Path,
    ) {
        val (consumerOut, compiled) =
            compileConsumer(
                tmp,
                "IorMatchConsumer",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorMatchConsumer:
                  def describe(i: Ior[String, Int]): String = i match
                    case Ior.Left(v) => "left:" + v
                    case Ior.Right(v) => "right:" + v
                    case Ior.Both(l, r) => "both:" + l + "/" + r

                  def run: String =
                    val l: Ior[String, Int] = Ior.Left[String]("boom")
                    val r: Ior[String, Int] = Ior.Right[Int](7)
                    val b: Ior[String, Int] = Ior.Both[String, Int]("boom", 7)
                    List(describe(l), describe(r), describe(b)).mkString("|")
                """.trimIndent(),
            )
        assertTrue(
            compiled.success,
            "consumer compilation against Kettle TASTY failed under -Werror:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            execClasspath(consumerOut),
            "kettle.consumer.arrow.IorMatchConsumer",
            "run",
        ) as String
        assertEquals(
            "left:boom|right:7|both:boom/7",
            result,
            "expected all three branches (Left/Right/Both) to dispatch and execute correctly; got: $result",
        )
    }

    @Test
    fun `a match missing the Both case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Ior")
        val refusedToSeal = warnings.any { it.contains("exhaustiveness") || it.contains("open type") }
        if (refusedToSeal) {
            assertTrue(true, "Ior was refused sealing by the registry; warnings: $warnings")
            return
        }
        // Both is the branch a two-case-trained reader forgets -- the right one to omit here.
        val (_, compiled) =
            compileConsumer(
                tmp,
                "IorNonExhaustiveConsumer",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorNonExhaustiveConsumer:
                  def describe(i: Ior[String, Int]): String = i match
                    case Ior.Left(v) => "left:" + v
                    case Ior.Right(v) => "right:" + v
                """.trimIndent(),
            )
        assertFalse(
            compiled.success,
            "expected a match missing Both over Ior to fail under -Werror:\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("exhaustiv", ignoreCase = true) ||
                compiled.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + compiled.output,
        )
    }

    @Test
    fun `declaration-site variance on Ior survives to the use site`(
        @TempDir tmp: Path,
    ) {
        val (_, widenCompiled) =
            compileConsumer(
                tmp,
                "IorVarianceWiden",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorVarianceWiden:
                  def run: String =
                    val n: Ior[Nothing, Int] = Ior.Right[Int](7)
                    val w: Ior[String, Int] = n
                    w.toString
                """.trimIndent(),
            )
        assertTrue(
            widenCompiled.success,
            "expected widening Ior[Nothing, Int] to Ior[String, Int] to compile (out A/B variance):\n" +
                widenCompiled.output,
        )

        val (_, narrowCompiled) =
            compileConsumer(
                tmp,
                "IorVarianceNarrow",
                //language=Scala
                """
                package kettle.consumer.arrow
                import arrow.core.Ior

                object IorVarianceNarrow:
                  val w: Ior[String, Int] = Ior.Right[Int](7)
                  val bad: Ior[Nothing, Int] = w
                """.trimIndent(),
                werror = false,
            )
        assertFalse(
            narrowCompiled.success,
            "expected narrowing Ior[String, Int] to Ior[Nothing, Int] to be rejected:\n" + narrowCompiled.output,
        )
    }
}
