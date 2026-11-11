package dev.kettle.emitter

import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * This file changes NO production code.
 *
 * Real scalac's exact TASTY shape for an INTERSECTION upper bound (`T <: A & B`, both the two-bound and
 * three-bound cases, both the class-level and method-level encodings) is now pinned by the folder-per-test
 * `TastyDumpFixture` golden dumps `scala-intersection-bound-class-andtype`,
 * `scala-intersection-bound-method-appliedtpt`, `scala-class-three-bound-intersection-left-nest`, and
 * `scala-method-three-bound-intersection-left-nest` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`)
 * -- the exact-match dumps there fully subsume the bare-TYPEREF-vs-IDENTtpt-wrapped and
 * no-inter-operand-SHAREDtype facts this file used to assert by hand. The real-JVM-execution measurement
 * is migrated to the folder-per-test pure-Scala execution fixture `intersection-bound-declarations-exec`
 * (`kettle-tasty-emitter/src/test/resources/scalaExecFixtures/`).
 *
 * This file now keeps only the one test no fixture harness covers: a multi-module compile ACCEPT/REJECT
 * check (a dependency module plus two separately-compiled consumer modules, one that must resolve the
 * dumped TASTY and one that must be rejected) -- not a single golden dump or value.
 */
class IntersectionBoundGroundTruthTest {
    companion {
        //language=Scala
        private val DEP_SOURCE = """
            package kettle.ref

            trait A { def a: Int }
            trait B { def b: Int }

            final class AB(val a: Int, val b: Int) extends A, B, java.io.Serializable

            object Bounds:
              def pick[T <: A & B](x: T): Int = x.a + x.b

            class Holder[T <: A & B](val value: T):
              def sum: Int = value.a + value.b

            object BoundsProbe:
              def run: Int =
                val ab = AB(3, 4)
                Bounds.pick(ab) + Holder(ab).sum
        """.trimIndent()

        //language=Scala
        private val CONSUMER_OK_SOURCE = """
            package kettle.consumer

            object Use:
              def f(x: kettle.ref.AB): Int = kettle.ref.Bounds.pick(x) + new kettle.ref.Holder(x).sum
        """.trimIndent()

        //language=Scala
        private val CONSUMER_BAD_SOURCE = """
            package kettle.consumer

            class OnlyA extends kettle.ref.A:
              def a: Int = 1

            object BadUse:
              def f(x: OnlyA): Int = kettle.ref.Bounds.pick(x)
        """.trimIndent()
    }

    @Test
    fun `scalac ACCEPTS the dumped intersection bound — a consumer module resolves it`() {
        val dep = Files.createTempDirectory("kettle-intersectionbound-dep")
        val depResult = ScalaOracle.compile(mapOf("Dep.scala" to DEP_SOURCE), dep, options = ["-Werror"])
        withClue("dep compile failed:\n" + depResult.output) { depResult.success.shouldBeTrue() }

        val okOut = Files.createTempDirectory("kettle-intersectionbound-consumer-ok")
        val ok = ScalaOracle.compile(
            mapOf("Use.scala" to CONSUMER_OK_SOURCE),
            okOut,
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "a consumer module could not resolve `Bounds.pick` / `Holder` from the dumped TASTY — scalac " +
                "failed to unpickle its own intersection bound:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }

        val badOut = Files.createTempDirectory("kettle-intersectionbound-consumer-bad")
        val bad = ScalaOracle.compile(
            mapOf("BadUse.scala" to CONSUMER_BAD_SOURCE),
            badOut,
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "a type satisfying only bound `A` (not `B`) must be REJECTED at scalac compile time — the " +
                "negative control that makes the acceptance meaningful:\n" + bad.output,
        ) {
            bad.success.shouldBeFalse()
        }
    }
}
