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
 * Rung 3 of 08-06: real Kotlin generic signatures — applied parameter/return types, a generic extension
 * function with its own type parameter, a generic top-level function, and declaration-site variance at
 * USE-site depth — survive the whole real pipeline (real kotlinc + `KettlePluginRegistrar`, into TASTY a
 * real scalac resolves, typechecks under `-Werror`, and EXECUTES) shaped deliberately like Arrow's own
 * surface (`Either<out A, out B>`; `fun <A> A.left(): Either<A, Nothing>`).
 *
 * This does NOT prove anything about nested classes (08-07's job), nor about Arrow specifically
 * (08-08/08-09's job) — only that ordinary applied generics and method-level type parameters, as a real
 * Kotlin author would actually write them, round-trip end to end. [AppliedGenericMappingTest][
 * dev.kettle.mapper.AppliedGenericMappingTest] and [AppliedGenericShapeAcceptanceTest][
 * dev.kettle.emitter.AppliedGenericShapeAcceptanceTest] already cover the mapper-unit and hand-built-shape
 * rungs; this class is the third and final rung of evidence for 08-06.
 */
class GenericSignatureAcceptanceTest {
    companion object {
        //language=kotlin
        private val GENERICS_SOURCE =
            """
            package kettle.sample

            class Box<out A>(val value: A)

            class Boxes {
                fun unwrap(b: Box<String>): String = b.value

                fun describe(b: Box<Int>): String = "box(" + b.value + ")"
            }

            fun <A> A.boxed(): Box<A> = Box(this)

            fun <A> unboxOrDefault(b: Box<A>, fallback: A): A = b.value ?: fallback
            """.trimIndent()

        /**
         * The registry-refusal fixture. Kotlin has NO syntax for a genuinely higher-kinded reference
         * (`F<A>` for an unconstrained `F`), and BOUNDS-01 (Phase 15) lifted the multiple-upper-bounds
         * refusal this fixture used to exercise (`where A : Named, A : Aged` is now emitted as a Scala 3
         * intersection bound `A <: Named & Aged`). Per this class's own instruction ("this fixture must be
         * changed to a construct that is still genuinely out of v1 scope... do not simply delete the
         * negative case"), the closest still-refused Kotlin-expressible construct is now a REIFIED type
         * parameter — `UnsupportedConstruct.REIFIED_TYPE_PARAMETER`, tracked as `FUTURE-01`.
         */
        //language=kotlin
        private val REFUSED_SOURCE =
            """
            package kettle.sample

            inline fun <reified T> nameOf(value: T): String = T::class.simpleName ?: "?"
            """.trimIndent()

        /**
         * The OLD `REFUSED_SOURCE` body, now a POSITIVE fixture: after BOUNDS-01 a multi-upper-bound type
         * parameter is emitted, not refused.
         */
        //language=kotlin
        private val MULTI_BOUND_SOURCE =
            """
            package kettle.sample

            interface Named {
                val displayName: String
            }

            interface Aged {
                val age: Int
            }

            fun <A> combine(a: A): String where A : Named, A : Aged = a.displayName + " (" + a.age + ")"
            """.trimIndent()

        private fun genericsFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
            tmp,
            "Generics.kt" to GENERICS_SOURCE,
        )

        /** Test-harness-only classpath addition — same idiom as `ExtensionRuntimeRoundTripTest`. */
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
    fun `an applied parameter type typechecks and executes`(
        @TempDir tmp: Path,
    ) {
        val out = genericsFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        //language=Scala
        val consumer =
            """
            package kettle.consumer.generics

            object UnwrapConsumer:
              def run: String = new kettle.sample.Boxes().unwrap(new kettle.sample.Box[String]("hi"))
            """.trimIndent()
        val compiled = compile(out, tmp, "UnwrapConsumer.scala", consumer)
        assertTrue(compiled.success, "scalac rejected an applied parameter type call:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.generics.UnwrapConsumer",
                "run",
            ) as String
        assertEquals("hi", result)
    }

    @Test
    fun `declaration-site variance survives to the use site`(
        @TempDir tmp: Path,
    ) {
        val out = genericsFixture(tmp)
        //language=Scala
        val widenConsumer =
            """
            package kettle.consumer.generics

            object WidenConsumer:
              def run: kettle.sample.Box[Any] =
                val s: kettle.sample.Box[String] = new kettle.sample.Box[String]("v")
                val a: kettle.sample.Box[Any] = s
                a
            """.trimIndent()
        val widenOk = compile(out, tmp, "WidenConsumer.scala", widenConsumer)
        assertTrue(
            widenOk.success,
            "scalac rejected widening Box[String] to Box[Any] -- declaration-site +A is not reaching scalac:\n" +
                widenOk.output,
        )

        //language=Scala
        val narrowConsumer =
            """
            package kettle.consumer.generics

            object NarrowConsumer:
              def run: kettle.sample.Box[String] =
                val a: kettle.sample.Box[Any] = new kettle.sample.Box[Any]("v")
                val s: kettle.sample.Box[String] = a
                s
            """.trimIndent()
        // No -Werror: a genuine type-mismatch error is expected here, not a warning.
        val narrowBad = compile(out, tmp, "NarrowConsumer.scala", narrowConsumer, werror = false)
        assertFalse(
            narrowBad.success,
            "expected narrowing Box[Any] to Box[String] to be rejected -- +A must not reach scalac as invariant:\n" +
                narrowBad.output,
        )
        assertTrue(narrowBad.errorCount >= 1)
    }

    @Test
    fun `a generic extension function with its own type parameter executes`(
        @TempDir tmp: Path,
    ) {
        val out = genericsFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer.generics
            import kettle.sample.boxed

            object BoxedConsumer:
              // Round-trips through Boxes.unwrap (already proven executable, test 1) rather than reading
              // Box's own `value` property directly from Scala: a plain (non-data, non-enum) Kotlin
              // class's property accessor is a real, pre-existing, out-of-08-06-scope gap (kotlinc compiles
              // `val value: A` to a `getValue()` JVM method, but Kettle's VALDEF pickling has never carried
              // any JVM accessor-name translation -- unlike Scala3DefDef, Scala3ValDef has no
              // jvmOwnerInternalName forwarding at all). This test's actual claim -- that a generic
              // extension function with its OWN type parameter executes and returns a real, usable value
              // -- is fully proven without touching that unrelated gap.
              def run: String = new kettle.sample.Boxes().unwrap("hi".boxed())
            """.trimIndent()
        val compiled = compile(out, tmp, "BoxedConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "scalac rejected a generic extension function with its own type parameter:\n" + compiled.output,
        )
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.generics.BoxedConsumer",
                "run",
            ) as String
        assertEquals(
            "hi",
            result,
            "if this fails with NoSuchMethodError rather than a compile error, the erased-descriptor decision " +
                "in 08-06 Task 2 (RuntimeBackingSpec.facadeForwarders dropping the typeParams filter) is what needs fixing",
        )
    }

    @Test
    fun `a generic top-level function with an applied parameter executes`(
        @TempDir tmp: Path,
    ) {
        val out = genericsFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer.generics
            import kettle.sample.unboxOrDefault

            object UnboxConsumer:
              def run: String = unboxOrDefault(new kettle.sample.Box[String]("x"), "y")
            """.trimIndent()
        val compiled = compile(out, tmp, "UnboxConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "scalac rejected a generic top-level function with an applied parameter:\n" + compiled.output,
        )
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.generics.UnboxConsumer",
                "run",
            ) as String
        assertEquals("x", result)
    }

    @Test
    fun `a reified declaration is refused with a diagnosable warning, not a crash`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Generics.kt" to GENERICS_SOURCE, "Refused.kt" to REFUSED_SOURCE)

        // The rest of the module still emitted: the SAME real-pipeline call this class's first test makes
        // still typechecks and executes, proving the whole compilation was not aborted by the one
        // unsupported declaration alongside it.
        //language=Scala
        val consumer =
            """
            package kettle.consumer.generics

            object StillWorksConsumer:
              def run: String = new kettle.sample.Boxes().unwrap(new kettle.sample.Box[String]("hi"))
            """.trimIndent()
        val compiled = compile(out, tmp, "StillWorksConsumer.scala", consumer)
        assertTrue(compiled.success, "the rest of the module must still typecheck:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.generics.StillWorksConsumer",
                "run",
            ) as String
        assertEquals("hi", result)

        assertEquals(1, out.kettleWarnings.size, "expected exactly one Kettle diagnostic: " + out.kettleWarnings)
        assertTrue(
            out.kettleWarnings.single().contains("nameOf"),
            "expected the diagnostic to name the refused 'nameOf' declaration: " + out.kettleWarnings,
        )
    }

    @Test
    fun `a declaration with a multi-upper-bound type parameter is now emitted, not refused`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "MultiBound.kt" to MULTI_BOUND_SOURCE)
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "a multi-upper-bound type parameter must not be refused: " + out.kettleWarnings,
        )

        //language=Scala
        val consumer =
            """
            package kettle.consumer.generics

            class Person extends kettle.sample.Named, kettle.sample.Aged:
              val displayName: String = "p"
              val age: Int = 3

            object CombineConsumer:
              def run: String = kettle.sample.combine(new Person)
            """.trimIndent()
        val compiled = compile(out, tmp, "CombineConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "scalac rejected a call to a Kotlin `where A : Named, A : Aged` function:\n" + compiled.output,
        )
    }
}
