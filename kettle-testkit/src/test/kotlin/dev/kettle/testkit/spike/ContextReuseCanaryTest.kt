package dev.kettle.testkit.spike

import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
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
        else -> error("Unknown kettle.spike.contextReuse.mode='$raw' (expected 'isolated' or 'reuse')")
    }

    private val oracle = ContextReuseOracle(classMode)

    @AfterAll
    fun closeOracle() {
        oracle.close()
    }

    @Test
    fun `both context strategies compile real Scala 3 and report real diagnostics`(@TempDir tmp: Path) {
        ContextReuseOracle(ContextStrategy.ISOLATED).use { isolated ->
            val outDir = tmp.resolve("smoke-isolated")
            val ok = isolated.compile(mapOf("Smoke.scala" to smokeSource("c0smoke")), outDir)
            assertTrue(ok.success, "[isolated] smoke compile must succeed:\n${ok.output}")
            assertEquals(0, ok.errorCount, "[isolated] smoke compile must report no errors:\n${ok.output}")
            assertTrue(
                Files.exists(outDir.resolve("c0smoke/Smoke.tasty")),
                "[isolated] smoke compile must write c0smoke/Smoke.tasty under $outDir, found: ${listing(outDir)}",
            )

            val broken = isolated.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-isolated-broken"))
            assertFalse(broken.success, "[isolated] a deliberately broken source must not compile:\n${broken.output}")
            assertTrue(
                broken.output.contains("Not found"),
                "[isolated] the reporter must carry dotc's own 'Not found' text:\n${broken.output}",
            )
        }

        ContextReuseOracle(ContextStrategy.REUSE).use { reused ->
            val outA = tmp.resolve("smoke-reuse-a")
            val a = reused.compile(mapOf("SmokeA.scala" to smokeSource("c0smokeA")), outA)
            assertTrue(a.success, "[reuse] first compile must succeed:\n${a.output}")
            assertTrue(
                Files.exists(outA.resolve("c0smokeA/Smoke.tasty")),
                "[reuse] first compile must write c0smokeA/Smoke.tasty under $outA, found: ${listing(outA)}",
            )

            val outB = tmp.resolve("smoke-reuse-b")
            val b = reused.compile(mapOf("SmokeB.scala" to smokeSource("c0smokeB")), outB)
            assertTrue(b.success, "[reuse] second compile on the same shared ContextBase must succeed:\n${b.output}")
            assertTrue(
                Files.exists(outB.resolve("c0smokeB/Smoke.tasty")),
                "[reuse] the second compile must route output to its OWN -d directory $outB, found: ${listing(outB)}",
            )

            val broken = reused.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-reuse-broken"))
            assertFalse(broken.success, "[reuse] a deliberately broken source must not compile:\n${broken.output}")
            assertTrue(
                broken.output.contains("Not found"),
                "[reuse] the reporter must carry dotc's own 'Not found' text:\n${broken.output}",
            )
        }
    }

    @Test
    fun `canary 1 - a later unrelated compile must not resolve a symbol from an earlier compile`(@TempDir tmp: Path) {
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
            extraClasspath = emptyList(),
        )
        assertTrue(a.success, "$label canary 1 step A must define c1lib cleanly -- $redMeans:\n${a.output}")

        val b = target.compile(
            sources = mapOf("B.scala" to C1_USE_CLASS),
            outDir = root.resolve("b"),
            extraClasspath = emptyList(),
        )
        assertFalse(
            b.success,
            "$label canary 1 step B referenced c1lib.Leaked with c1lib NOT on -classpath and still " +
                "compiled -- $redMeans:\n${b.output}",
        )
        assertTrue(
            b.output.contains("Not found: c1lib"),
            "$label canary 1 step B must fail with dotc's own 'Not found: c1lib' -- $redMeans:\n${b.output}",
        )

        val c = target.compile(
            sources = mapOf("C.scala" to C1_USE_OBJECT),
            outDir = root.resolve("c"),
            extraClasspath = emptyList(),
        )
        assertFalse(
            c.success,
            "$label canary 1 step C read c1lib.LeakedObj.k with c1lib NOT on -classpath and still " +
                "compiled -- $redMeans:\n${c.output}",
        )
        assertTrue(
            c.output.contains("Not found: c1lib"),
            "$label canary 1 step C must fail with dotc's own 'Not found: c1lib' -- $redMeans:\n${c.output}",
        )
    }

    @Test
    fun `canary 2 - a stale source symbol must not shadow the artifact on extraClasspath`(@TempDir tmp: Path) {
        // The artifact under test is built by its own always-isolated oracle, so the arm being measured can
        // never contaminate the thing it is measured against.
        val artifactDir = tmp.resolve("artifact")
        ContextReuseOracle(ContextStrategy.ISOLATED).use { artifactOracle ->
            val artifact = artifactOracle.compile(
                sources = mapOf("Artifact.scala" to C2_ARTIFACT),
                outDir = artifactDir,
            )
            assertTrue(artifact.success, "canary 2: the two-arg c2kf.Sample artifact must compile:\n${artifact.output}")
        }
        val artifactTasty = artifactDir.resolve("c2kf/Sample.tasty")
        assertTrue(
            Files.exists(artifactTasty),
            "canary 2: the artifact must really exist at $artifactTasty before any consumer depends on it, " +
                "found: ${listing(artifactDir)}",
        )

        ContextReuseOracle(ContextStrategy.ISOLATED).use { control ->
            val consumer = control.compile(
                sources = mapOf("Consumer.scala" to C2_CONSUMER),
                outDir = tmp.resolve("control-consumer"),
                extraClasspath = listOf(artifactDir),
            )
            assertTrue(
                consumer.success,
                "[control mode=ISOLATED] canary 2: the consumer must typecheck against the two-arg artifact -- " +
                    "a red control means this canary's fixture or harness is broken, NOT that leakage was " +
                    "found:\n${consumer.output}",
            )
        }

        // The stale output directory is never put on any extraClasspath: if it were, the shadowing below
        // would be ordinary classpath precedence rather than in-memory symbol leakage.
        val stale = oracle.compile(
            sources = mapOf("Stale.scala" to C2_STALE),
            outDir = tmp.resolve("stale"),
        )
        assertTrue(stale.success, "[mode=$classMode] canary 2: the one-arg c2kf.Sample must compile:\n${stale.output}")

        val consumer = oracle.compile(
            sources = mapOf("Consumer.scala" to C2_CONSUMER),
            outDir = tmp.resolve("consumer"),
            extraClasspath = listOf(artifactDir),
        )
        assertTrue(
            consumer.success,
            "[mode=$classMode] canary 2: the consumer must typecheck against the two-arg ARTIFACT on " +
                "extraClasspath, not against the one-arg source symbol compiled earlier in this arm -- a red " +
                "here (with the control green) means the oracle has stopped being an oracle:\n${consumer.output}",
        )
    }

    private fun smokeSource(pkg: String): String = """
        package $pkg
        final case class Smoke(a: Int)
    """.trimIndent()

    private fun listing(dir: Path): List<String> =
        if (!Files.exists(dir)) {
            emptyList()
        } else {
            Files.walk(dir).use { paths -> paths.filter(Files::isRegularFile).map { dir.relativize(it).toString() }.toList() }
        }

    private companion object {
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
