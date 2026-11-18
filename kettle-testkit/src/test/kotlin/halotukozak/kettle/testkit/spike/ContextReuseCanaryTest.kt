package halotukozak.kettle.testkit.spike

import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldContainPath
import halotukozak.kettle.testkit.testing.shouldNotCompile
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Measures whether a dotc `ContextBase` can safely outlive a single compile.
 *
 * The class-scoped [oracle] below is the thing under test: in `reuse` mode every canary here compiles
 * through ONE shared `ContextBase`, and that sharing IS the hypothesis. Each canary therefore owns a
 * disjoint package prefix (`c0*`, `c1*`, `c2*`) so one canary's leftover symbols can never explain another
 * canary's verdict, and each canary keeps its whole A-to-B(-to-C) sequence inside a single `@Test`: JUnit 5
 * applies no `MethodOrderer` by default, so any verdict that depended on method order would be a flake.
 *
 * Every canary also runs an always-isolated control arm FIRST. A red control means the fixture or the
 * harness is wrong; a green control plus a red mode-under-test arm is attributable to the shared
 * `ContextBase` and to nothing else.
 *
 * No fatal-warnings compiler flag may appear anywhere in this class: a reused compile legitimately emits
 * `Option -d was updated` / `Option -classpath was updated`, which would fail the build for a reason that
 * has nothing to do with symbol leakage.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContextReuseCanaryTest {
    private val classMode: ContextStrategy = when (
        val raw = System.getProperty("kettle.spike.contextReuse.mode", "isolated")
    ) {
        "isolated" -> ContextStrategy.ISOLATED
        "reuse" -> ContextStrategy.REUSE
        else -> fail("Unknown kettle.spike.contextReuse.mode='$raw' (expected 'isolated' or 'reuse')")
    }

    private val oracle = ContextReuseOracle(classMode)

    @AfterAll
    fun closeOracle() {
        oracle.close()
    }

    @Test
    fun `both context strategies compile real Scala 3 and report real diagnostics`(
        @TempDir tmp: Path,
    ) {
        ContextReuseOracle(ContextStrategy.ISOLATED).use { isolated ->
            val outDir = tmp.resolve("smoke-isolated")
            val ok = isolated.compile(mapOf("Smoke.scala" to smokeSource("c0smoke")), outDir)
            ok.shouldCompile()
            withClue("[isolated] smoke compile must report no errors:\n${ok.output}") { ok.errorCount shouldEqual 0 }
            outDir shouldContainPath "c0smoke/Smoke.tasty"

            val broken = isolated.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-isolated-broken"))
            broken.shouldNotCompile()
            broken.output shouldContain "Not found"
        }

        ContextReuseOracle(ContextStrategy.REUSE).use { reused ->
            val outA = tmp.resolve("smoke-reuse-a")
            val a = reused.compile(mapOf("SmokeA.scala" to smokeSource("c0smokeA")), outA)
            a.shouldCompile()
            outA shouldContainPath "c0smokeA/Smoke.tasty"

            val outB = tmp.resolve("smoke-reuse-b")
            val b = reused.compile(mapOf("SmokeB.scala" to smokeSource("c0smokeB")), outB)
            b.shouldCompile()
            outB shouldContainPath "c0smokeB/Smoke.tasty"

            val broken = reused.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-reuse-broken"))
            broken.shouldNotCompile()
            broken.output shouldContain "Not found"
        }
    }

    @Test
    fun `canary 1 - a later unrelated compile must not resolve a symbol from an earlier compile`(
        @TempDir tmp: Path,
    ) {
        ContextReuseOracle(ContextStrategy.ISOLATED).use { control ->
            assertNoCrossCompileLeak(
                target = control,
                root = tmp.resolve("control"),
                label = "[control mode=ISOLATED]",
                redMeans = "a red control means this canary's fixture or harness is broken, NOT that leakage was found",
            )
        }
        assertNoCrossCompileLeak(
            target = oracle,
            root = tmp.resolve("mode-under-test"),
            label = "[mode=$classMode]",
            redMeans = "a red here (with the control green) means an earlier compile's symbol leaked into a later, " +
                "unrelated one through the shared ContextBase",
        )
    }

    /**
     * The sound outcome: `c1lib` is defined only by compile A, whose output directory is never handed to
     * anything as `-classpath`, so compiles B and C must not be able to see it. dotc never puts a `-d`
     * directory on the classpath itself, which is what makes this a leakage check rather than a harness
     * artifact.
     */
    private fun assertNoCrossCompileLeak(
        target: ContextReuseOracle,
        root: Path,
        label: String,
        redMeans: String,
    ) {
        val a = target.compile(
            sources = mapOf("A.scala" to C1_DEFINER),
            outDir = root.resolve("a"),
            extraClasspath = [],
        )
        withClue("$label canary 1 step A must define c1lib cleanly -- $redMeans:\n${a.output}") {
            a.success.shouldBeTrue()
        }

        val b = target.compile(
            sources = mapOf("B.scala" to C1_USE_CLASS),
            outDir = root.resolve("b"),
            extraClasspath = [],
        )
        withClue(
            "$label canary 1 step B referenced c1lib.Leaked with c1lib NOT on -classpath and still " +
                "compiled -- $redMeans:\n${b.output}",
        ) {
            b.success.shouldBeFalse()
        }
        withClue("$label canary 1 step B must fail with dotc's own 'Not found: c1lib' -- $redMeans:\n${b.output}") {
            b.output shouldContain "Not found: c1lib"
        }

        val c = target.compile(
            sources = mapOf("C.scala" to C1_USE_OBJECT),
            outDir = root.resolve("c"),
            extraClasspath = [],
        )
        withClue(
            "$label canary 1 step C read c1lib.LeakedObj.k with c1lib NOT on -classpath and still " +
                "compiled -- $redMeans:\n${c.output}",
        ) {
            c.success.shouldBeFalse()
        }
        withClue("$label canary 1 step C must fail with dotc's own 'Not found: c1lib' -- $redMeans:\n${c.output}") {
            c.output shouldContain "Not found: c1lib"
        }
    }

    @Test
    fun `canary 2 - a stale source symbol must not shadow the artifact on extraClasspath`(
        @TempDir tmp: Path,
    ) {
        // The artifact under test is built by its own always-isolated oracle, so the arm being measured can
        // never contaminate the thing it is measured against.
        val artifactDir = tmp.resolve("artifact")
        ContextReuseOracle(ContextStrategy.ISOLATED).use { artifactOracle ->
            val artifact = artifactOracle.compile(
                sources = mapOf("Artifact.scala" to C2_ARTIFACT),
                outDir = artifactDir,
            )
            artifact.shouldCompile()
        }
        artifactDir shouldContainPath "c2kf/Sample.tasty"

        ContextReuseOracle(ContextStrategy.ISOLATED).use { control ->
            val consumer = control.compile(
                sources = mapOf("Consumer.scala" to C2_CONSUMER),
                outDir = tmp.resolve("control-consumer"),
                extraClasspath = [artifactDir],
            )
            withClue(
                "[control mode=ISOLATED] canary 2: the consumer must typecheck against the two-arg artifact -- " +
                    "a red control means this canary's fixture or harness is broken, NOT that leakage was " +
                    "found:\n${consumer.output}",
            ) {
                consumer.success.shouldBeTrue()
            }
        }

        // The stale output directory is never put on any extraClasspath: if it were, the shadowing below
        // would be ordinary classpath precedence rather than in-memory symbol leakage.
        val stale = oracle.compile(
            sources = mapOf("Stale.scala" to C2_STALE),
            outDir = tmp.resolve("stale"),
        )
        stale.shouldCompile()

        val consumer = oracle.compile(
            sources = mapOf("Consumer.scala" to C2_CONSUMER),
            outDir = tmp.resolve("consumer"),
            extraClasspath = [artifactDir],
        )
        withClue(
            "[mode=$classMode] canary 2: the consumer must typecheck against the two-arg ARTIFACT on " +
                "extraClasspath, not against the one-arg source symbol compiled earlier in this arm -- a red " +
                "here (with the control green) means the oracle has stopped being an oracle:\n${consumer.output}",
        ) {
            consumer.success.shouldBeTrue()
        }
    }

    private fun smokeSource(pkg: String): String = """
        package $pkg
        final case class Smoke(a: Int)
        """.trimIndent()

    companion {
        private val BROKEN_SOURCE = """
            package c0broken
            object X { val y = undefinedThing }
        """.trimIndent()

        private val C1_DEFINER = """
            package c1lib
            class Leaked { def v: Int = 41 }
            object LeakedObj { val k: Int = 7 }
        """.trimIndent()

        private val C1_USE_CLASS = """
            package c1useA
            object UseA { def f(x: c1lib.Leaked): Int = x.v + 1 }
        """.trimIndent()

        private val C1_USE_OBJECT = """
            package c1useB
            object UseB { def g: Int = c1lib.LeakedObj.k }
        """.trimIndent()

        /** Compiled from source through the arm under test; its output is never put on a classpath. */
        private val C2_STALE = """
            package c2kf
            final case class Sample(a: Int)
        """.trimIndent()

        /** The real artifact the consumer must typecheck against, always built in isolation. */
        private val C2_ARTIFACT = """
            package c2kf
            final case class Sample(a: Int, b: String)
        """.trimIndent()

        private val C2_CONSUMER = """
            package c2usr
            object U { val s: c2kf.Sample = c2kf.Sample(1, "x") }
        """.trimIndent()
    }
}
