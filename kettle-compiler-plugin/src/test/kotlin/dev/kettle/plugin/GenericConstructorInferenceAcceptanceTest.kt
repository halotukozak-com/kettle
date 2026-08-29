package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * Row 27 (`.planning/FEATURE-PARITY.md`, found 2026-08-29 building `examples/feature-showcase`): Scala 3's
 * own type-argument INFERENCE against a Kettle-emitted GENERIC class's primary constructor is broken --
 * `new Box(Circle(1.0))` (type argument omitted, meant to be INFERRED) fails to typecheck with
 * `Found: Circle, Required: Nothing & Box#T`, even though the EXPLICIT-type-argument form
 * (`new Box[Circle](Circle(1.0))`, used throughout every other acceptance test in this suite and this
 * project's real examples) always works fine. This is broader than Scala 3's own "Creator Applications"
 * bare-`Foo(args)`-without-`new` sugar (also broken, confirmed the same way) — it is ANY implicit
 * type-argument inference against the constructor, `new` or not.
 *
 * **Root cause, measured (not attempted to fix here):** real scalac pickles a class's OWN primary
 * constructor's type-parameter clause as a `SHAREDtype` address back-reference to the SAME type-parameter
 * SYMBOL the enclosing class itself declares (dotc's typed trees literally reuse one `Symbol` for both the
 * class's own type parameter and its primary constructor's matching one; pickling just de-duplicates that
 * shared reference). `Scala3TreePickler.constructorLevelTypeParam` instead writes a FRESH, independently-
 * bounded `TYPEPARAM` node (same name, same declared bounds, but a genuinely DIFFERENT symbol once
 * unpickled) -- the pickler's own documented "Invariant 1" (`Scala3TreePickler`'s class KDoc: never do
 * address bookkeeping, always write a referenced node out again by name), which is proven to work for
 * ordinary typechecking/execution (nothing here needs the constructor's OWN type-parameter symbol identity)
 * but breaks type-argument INFERENCE specifically, which does.
 *
 * A real fix needs genuine address-based symbol sharing between the class-level `TYPEPARAM` (written first,
 * in the TEMPLATE) and the constructor DEFDEF's own type-parameter clause (written later, referencing
 * backward) -- the SAME class of mechanism 08-06 already added for a NARROWER case (a method type
 * parameter's OWN bound self-referencing a SIBLING method type parameter, via `TYPEREFdirect` + this
 * pickler's `Picked`/label/patch machinery), but applied across a TEMPLATE/DEFDEF scope boundary instead of
 * within one DEFDEF -- a genuine architectural departure from Invariant 1, not a quick patch. Deliberately
 * NOT attempted in this pass; this test PINS the current (broken) behavior so a future fix has a concrete,
 * executable target to turn green, and existing/future acceptance tests keep using the always-working
 * explicit-type-argument form.
 */
class GenericConstructorInferenceAcceptanceTest {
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

            class Box<out T>(val value: T)

            class Circle(val radius: Double)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "GenericCtor.kt" to FIXTURE_SOURCE.trimIndent())

    private fun compile(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        werror: Boolean = true,
    ): dev.kettle.testkit.ScalaCompileResult {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = if (werror) listOf("-Werror") else emptyList(),
        )
    }

    @Test
    fun `an explicit type argument always works -- regression control, and every other test's own workaround`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "ExplicitTypeArg",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object ExplicitTypeArg:
                  def run: Double =
                    val b: Box[Circle] = new Box[Circle](new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
            )
        assertTrue(compiled.success, "explicit type argument should always typecheck:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, fixture(tmp).classesDir, kotlinStdlibJar),
                "kettle.consumer.genericctor.ExplicitTypeArg",
                "run",
            )
        assertEquals(1.0, result, "expected b.value.radius = 1.0; got: $result")
    }

    @Test
    fun `PINNED, KNOWN GAP -- an inferred type argument via new fails to typecheck (row 27)`(
        @TempDir tmp: Path,
    ) {
        // No -Werror: a genuine type-mismatch error is the known, current, documented behavior here.
        val compiled =
            compile(
                tmp,
                "InferredWithNew",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object InferredWithNew:
                  def run: Double =
                    val b: Box[Circle] = new Box(new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
                werror = false,
            )
        assertFalse(
            compiled.success,
            "if this now SUCCEEDS, row 27 in FEATURE-PARITY.md has been fixed -- flip this assertion, " +
                "update the row's status, and delete this test's own PINNED framing:\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("Box#T") || compiled.output.contains("Nothing"),
            "expected the measured Found/Required type-mismatch shape naming Box#T or Nothing; got:\n" + compiled.output,
        )
    }

    @Test
    fun `PINNED, KNOWN GAP -- bare construction with no new also fails to typecheck (Scala 3 Creator Applications)`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "BareConstruction",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object BareConstruction:
                  def run: Double =
                    val b: Box[Circle] = Box(new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
                werror = false,
            )
        assertFalse(
            compiled.success,
            "if this now SUCCEEDS, row 27 in FEATURE-PARITY.md has been fixed -- flip this assertion, " +
                "update the row's status, and delete this test's own PINNED framing:\n" + compiled.output,
        )
    }
}
