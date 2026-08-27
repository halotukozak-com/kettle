package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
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
 * **What this proves:** BODY-02 as ROADMAP.md words it, in both halves — (a) a real Kotlin `when` over a real
 * Kotlin sealed hierarchy dispatches correctly at runtime for a real Scala 3 caller, and (b) a Scala 3
 * consumer's own `match` over that same hierarchy gets genuine, working exhaustiveness checking.
 *
 * **The measured finding this test permanently pins (07-RESEARCH.md Patterns 1-2):** exhaustiveness checking
 * is a property of the SEALED/`@Child` TYPE declaration Phase 5 already emits, checked when scalac typechecks
 * the CONSUMER's own source — NOT of the producing Kotlin method's body tree, which no non-inline consumer
 * ever re-typechecks. Kettle emits `Describer.describe` as a body-less `DEFDEF` with no `MATCH`/`CASEDEF`
 * nodes at all, and both halves of BODY-02 still hold. 07-RESEARCH.md Pattern 3 records the ground-truth
 * `MATCH`/`CASEDEF`/`UNAPPLY`/`BIND` TASTY shape as reference only, should a FUTURE phase (e.g. `inline`
 * support, `FUTURE-01`, where bodies ARE re-typechecked at the call site) ever need it.
 *
 * **Relationship to Phase 5:** `SealedHierarchyAcceptanceTest`/`NestedSealedHierarchyAcceptanceTest` already
 * own the broad exhaustiveness coverage (roots, object subtypes, multi-file discovery, nested hierarchies).
 * This class deliberately adds only the ONE exhaustiveness pair tied to the hierarchy a Kotlin `when`
 * dispatches over — it reuses that pattern rather than duplicating that coverage.
 *
 * **What this does NOT prove:** subject-less boolean `when` chains, range checks, or multi-label branches
 * (not named in either ROADMAP success criterion, and out of PROJECT.md's v1 scope); and nothing about
 * top-level/extension functions (the separate `$package$` facade `MODULE$` runtime gap, 07-RESEARCH.md
 * Pitfall 1, tracked as a Phase 8 risk).
 *
 * **Bookkeeping:** Task 2 of `07-02-PLAN.md` is the only place BODY-02 may be ticked in
 * `.planning/REQUIREMENTS.md`.
 */
class WhenOverSealedAcceptanceTest {
    companion object {
        private const val DISPATCH_CONSUMER_FQN = "kettle.consumer.body.DescriberConsumer"
        private const val MATCH_CONSUMER_FQN = "kettle.consumer.body.ScalaMatchConsumer"

        /**
         * Test-harness-only classpath addition, naming `kotlin.NoWhenBranchMatchedException` explicitly:
         * kotlinc compiles a defensive `else -> throw NoWhenBranchMatchedException()` into every exhaustive
         * `when`-as-expression, and `ScalaOracle`'s invocation classpath is Scala-only (07-RESEARCH.md
         * Pitfall 2). Without this the test fails with `NoClassDefFoundError:
         * kotlin/NoWhenBranchMatchedException` even though the branch taken is correct.
         */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        private fun shapeFixture(tmp: Path): KettleEmittedOutput =
            KettleEmittedClasspath.from(
                tmp,
                "Shape.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    sealed interface Shape

                    data class Circle(val radius: Double) : Shape

                    data class Square(val side: Double) : Shape

                    class Describer {
                        fun describe(s: Shape): String =
                            when (s) {
                                is Circle -> "circle:" + s.radius
                                is Square -> "square:" + s.side
                            }
                    }
                    """.trimIndent(),
            )

        //language=Scala
        private val DISPATCH_CONSUMER_SOURCE =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object DescriberConsumer:
              def run: String =
                val d = new kettle.sample.Describer
                d.describe(Circle(1.5)) + "|" + d.describe(Square(2.0))
            """.trimIndent()

        //language=Scala
        private val MATCH_CONSUMER_SOURCE =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object ScalaMatchConsumer:
              def label(s: Shape): String = s match
                case c: Circle => "circle:" + c.radius
                case q: Square => "square:" + q.side

              def run: String = label(Circle(1.5)) + "|" + label(Square(2.0))
            """.trimIndent()

        //language=Scala
        private val PARTIAL_MATCH_CONSUMER_SOURCE =
            """
            package kettle.consumer.body
            import kettle.sample.*

            object PartialMatchConsumer:
              def label(s: Shape): String = s match
                case c: Circle => "circle:" + c.radius
            """.trimIndent()
    }

    @Test
    fun `a Kotlin when-over-sealed dispatch method compiles through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Shape.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Circle.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Square.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Describer.tasty"), "files were: " + out.files)
    }

    @Test
    fun `a Scala 3 consumer of the when-dispatching method typechecks cleanly under -Werror`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-dispatch"))
        val compiled =
            ScalaOracle.compile(
                mapOf("DescriberConsumer.scala" to DISPATCH_CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
    }

    @Test
    fun `the Scala 3 caller EXECUTES the Kotlin when-over-sealed dispatch and gets the correct runtime result per branch`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-dispatch-exec"))
        val compiled =
            ScalaOracle.compile(
                mapOf("DescriberConsumer.scala" to DISPATCH_CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                DISPATCH_CONSUMER_FQN,
                "run",
            ) as String
        assertEquals(
            "circle:1.5|square:2.0",
            result,
            "expected both when branches (Circle, Square) to dispatch correctly; got: $result",
        )
    }

    @Test
    fun `a Scala 3 consumer's own exhaustive match over the Kotlin-derived sealed hierarchy compiles clean under -Werror`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-match"))
        val compiled =
            ScalaOracle.compile(
                mapOf("ScalaMatchConsumer.scala" to MATCH_CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "exhaustive match rejected under -Werror:\n" + compiled.output)
        assertFalse(
            compiled.output.contains("E029"),
            "expected zero exhaustivity diagnostics on an exhaustive match, got:\n" + compiled.output,
        )
    }

    @Test
    fun `the same match minus the Square case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-partial-match"))
        val compiled =
            ScalaOracle.compile(
                mapOf("PartialMatchConsumer.scala" to PARTIAL_MATCH_CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        // -Werror is required on this leg, not optional: 05-06 measured that scalac 3.3.8 reports this as a
        // hard Pattern Match Exhaustivity Error while 3.8.4 reports it as a WARNING, so only under -Werror
        // does the assertion hold identically on both matrix legs.
        assertFalse(compiled.success, "expected a match missing the Square case to be diagnosed:\n" + compiled.output)
        assertTrue(
            compiled.output.contains("E029"),
            "expected the E029 exhaustivity diagnostic code:\n" + compiled.output,
        )
    }

    @Test
    fun `the Scala 3 consumer's own exhaustive match EXECUTES correctly against Kettle-emitted case classes`(
        @TempDir tmp: Path,
    ) {
        val out = shapeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-match-exec"))
        val compiled =
            ScalaOracle.compile(
                mapOf("ScalaMatchConsumer.scala" to MATCH_CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                MATCH_CONSUMER_FQN,
                "run",
            ) as String
        assertEquals(
            "circle:1.5|square:2.0",
            result,
            "expected the consumer's own exhaustive match over Circle/Square to yield the same result " +
                "as the Kotlin-side dispatch; got: $result",
        )
    }
}
