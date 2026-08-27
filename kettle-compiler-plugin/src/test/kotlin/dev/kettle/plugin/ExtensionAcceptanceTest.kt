package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * EXT-01, proven the way ROADMAP.md words it: from REAL Kotlin source, through the real Kettle compiler
 * plugin, into TASTY a real Scala 3 compiler resolves and typechecks via dot-syntax on the receiver — not
 * from hand-built fixtures.
 *
 * 06-03's `ExtensionShapeAcceptanceTest` already proved the same TASTY shapes from hand-built
 * `Scala3SourceUnit`s, exactly the pattern `03-VERIFICATION.md` scored insufficient on its own for a
 * requirement whose wording says "generated TASTY represents Kotlin X". The difference here is the input: a
 * real `fun T.foo()` compiled by a real kotlinc with the real `KettlePluginRegistrar` attached.
 *
 * **What this class proves:** a real Kotlin top-level extension function, one declared inside a Kotlin
 * `object`, and one declared inside a Kotlin class body all compile through the real plugin with zero Kettle
 * diagnostics; the top-level and object-member ones are dot-callable from a real Scala 3 consumer on both CI
 * matrix legs; and a genuine negative control (a plain, non-extension top-level function taking the same
 * first parameter) proves the emitted `EXTENSION` tagging — not some unrelated shape coincidence — is what
 * makes dot-syntax resolve.
 *
 * **What this class does NOT prove:**
 *  - EXT-02 (same-named extensions from different sources resolving without ambiguity) — see
 *    `ExtensionAmbiguityAcceptanceTest`
 *  - runtime execution of any emitted extension method — Phase 6 emits signature-only `DEFDEF`s (bodies are
 *    Phase 7/BODY-01), so a Kettle-emitted extension method must never be invoked reflectively here; this
 *    mirrors TYPE-04/TYPE-05's own acceptance rung (`TopLevelAndObjectAcceptanceTest`)
 *  - dot-calling a CLASS-MEMBER extension specifically, which needs a live instance of the enclosing class in
 *    scope — Phase 6 emits no constructor backing to produce one (see test 8's own KDoc below)
 *
 * Task 3 of `06-06-PLAN.md` is the only place EXT-01 may be ticked in `.planning/REQUIREMENTS.md`.
 */
class ExtensionAcceptanceTest {
    private fun consumerResult(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("C.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
            options = listOf("-Werror"),
        )

    /** For the pure-rejection legs: an error is expected, not a warning, so `-Werror` is not needed. */
    private fun consumerResultWithoutWerror(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("D.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
        )

    private fun topLevelFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Ext.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Box(val value: Int)

                fun Box.double(): Int = value * 2
                fun Box.plus(n: Int): Int = value + n
                fun plainDouble(b: Box): Int = b.value * 2
                """.trimIndent(),
        )

    private fun objectMemberFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Helpers.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Money(val cents: Int)

                object Helpers {
                    fun Money.doubled(): Int = cents * 2
                }
                """.trimIndent(),
        )

    private fun classMemberFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Holder.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Bar(val z: Int)

                class Holder(val prefix: Int) {
                    fun Bar.combined(): Int = prefix + z
                }
                """.trimIndent(),
        )

    @Test
    fun `a Kotlin extension function compiles through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = topLevelFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(
            out.files.contains($$"kettle/sample/Ext$package.tasty"),
            "files were: " + out.files,
        )
        assertTrue(out.files.contains("kettle/sample/Box.tasty"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer calls the Kotlin extension function with dot-syntax on the receiver`(
        @TempDir tmp: Path,
    ) {
        val out = topLevelFixture(tmp)
        val consumer =
            //language=Scala
            """
            package kettle.consumer

            import kettle.sample.*

            object C {
              def use(b: Box): Int = b.double()
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected dot-syntax resolution of the Kotlin extension function:\n" + ok.output)
    }

    @Test
    fun `a Scala 3 consumer calls an extension function that has its own parameter`(
        @TempDir tmp: Path,
    ) {
        val out = topLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.*

            object C {
              def use(b: Box): Int = b.plus(3)
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(
            ok.success,
            "scalac rejected dot-syntax resolution of the extension function with its own parameter:\n" + ok.output,
        )
    }

    @Test
    fun `the consumer never names Kotlin's ExtKt facade or Scala's package facade`(
        @TempDir tmp: Path,
    ) {
        val consumer =
            //language=Scala
            """
            package kettle.consumer

            import kettle.sample.*

            object C {
              def use(b: Box): Int = b.double()
            }
            """.trimIndent()
        assertFalse(consumer.contains("ExtKt"), "the consumer must not name Kotlin's own JVM facade")
        assertFalse(consumer.contains($$"Ext$package"), "the consumer must not name Scala's package facade")
    }

    @Test
    fun `a plain non-extension Kotlin top-level function is NOT dot-callable`(
        @TempDir tmp: Path,
    ) {
        val out = topLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.*

            object D {
              def use(b: Box): Int = b.plainDouble()
            }
            """.trimIndent()
        val ok = consumerResultWithoutWerror(out, tmp, consumer)
        assertFalse(
            ok.success,
            "expected the plain, non-extension top-level function to be rejected as NOT dot-callable, " +
                "but it compiled:\n" + ok.output,
        )
        assertTrue(
            ok.output.contains("plainDouble"),
            "expected the diagnostic to mention the missing member 'plainDouble':\n" + ok.output,
        )
    }

    @Test
    fun `a plain non-extension Kotlin top-level function is still callable the ordinary way`(
        @TempDir tmp: Path,
    ) {
        val out = topLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.*

            object C {
              def use(b: Box): Int = plainDouble(b)
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(
            ok.success,
            "expected plainDouble to still be callable the ordinary (non-dot-syntax) way:\n" + ok.output,
        )
    }

    @Test
    fun `an extension function declared inside a Kotlin object is dot-callable after importing that object`(
        @TempDir tmp: Path,
    ) {
        val out = objectMemberFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.Helpers.*

            object E {
              def use(m: kettle.sample.Money): Int = m.doubled()
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected dot-syntax resolution of an object-member extension:\n" + ok.output)
    }

    /**
     * Dot-calling a class-member extension needs a `Holder` INSTANCE in scope, and Phase 6 emits no bodies or
     * constructor backing to produce one, so instantiation is out of scope. 06-RESEARCH.md Pattern 4 already
     * measured that the pickled shape for the class-member position is IDENTICAL to the top-level position,
     * and tests 2/3 above prove that shape resolves live; full dot-call proof for this position is deferred
     * to Phase 7, when bodies and instantiation become available. This test instead proves the round trip
     * into loadable TASTY, that the type itself is a valid consumer-referenceable type under `-Werror`, and
     * that the `combined` member is genuinely present via `TastyInspector` — never by attempting to
     * instantiate `Holder`.
     */
    @Test
    fun `an extension function declared inside a Kotlin class body round-trips into loadable TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = classMemberFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Holder.tasty"), "files were: " + out.files)

        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              def use(h: kettle.sample.Holder): kettle.sample.Holder = h
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected referencing the Holder type:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val holder = inspector.topLevelClass("kettle.sample.Holder")
        assertTrue(
            inspector.declaredNames(holder).contains("combined"),
            "Holder's declared members were: " + inspector.declaredNames(holder),
        )
    }
}
