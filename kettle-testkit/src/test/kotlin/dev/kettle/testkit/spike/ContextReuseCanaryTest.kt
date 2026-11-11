package dev.kettle.testkit.spike

import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.condition.EnabledIfSystemProperty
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
    fun `both context strategies compile real Scala 3 and report real diagnostics`(
        @TempDir tmp: Path,
    ) {
        ContextReuseOracle(ContextStrategy.ISOLATED).use { isolated ->
            val outDir = tmp.resolve("smoke-isolated")
            val ok = isolated.compile(mapOf("Smoke.scala" to smokeSource("c0smoke")), outDir)
            withClue("[isolated] smoke compile must succeed:\n${ok.output}") {
                ok.success.shouldBeTrue()
            }
            assertEquals(0, ok.errorCount, "[isolated] smoke compile must report no errors:\n${ok.output}")
            withClue("[isolated] smoke compile must write c0smoke/Smoke.tasty under $outDir, found: ${listing(outDir)}") {
                outDir.resolve("c0smoke/Smoke.tasty").shouldExist()
            }

            val broken = isolated.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-isolated-broken"))
            withClue("[isolated] a deliberately broken source must not compile:\n${broken.output}") {
                broken.success.shouldBeFalse()
            }
            withClue("[isolated] the reporter must carry dotc's own 'Not found' text:\n${broken.output}") {
                broken.output shouldContain "Not found"
            }
        }

        ContextReuseOracle(ContextStrategy.REUSE).use { reused ->
            val outA = tmp.resolve("smoke-reuse-a")
            val a = reused.compile(mapOf("SmokeA.scala" to smokeSource("c0smokeA")), outA)
            withClue("[reuse] first compile must succeed:\n${a.output}") {
                a.success.shouldBeTrue()
            }
            withClue("[reuse] first compile must write c0smokeA/Smoke.tasty under $outA, found: ${listing(outA)}") {
                outA.resolve("c0smokeA/Smoke.tasty").shouldExist()
            }

            val outB = tmp.resolve("smoke-reuse-b")
            val b = reused.compile(mapOf("SmokeB.scala" to smokeSource("c0smokeB")), outB)
            withClue("[reuse] second compile on the same shared ContextBase must succeed:\n${b.output}") {
                b.success.shouldBeTrue()
            }
            withClue("[reuse] the second compile must route output to its OWN -d directory $outB, found: ${listing(outB)}") {
                outB.resolve("c0smokeB/Smoke.tasty").shouldExist()
            }

            val broken = reused.compile(mapOf("Broken.scala" to BROKEN_SOURCE), tmp.resolve("smoke-reuse-broken"))
            withClue("[reuse] a deliberately broken source must not compile:\n${broken.output}") {
                broken.success.shouldBeFalse()
            }
            withClue("[reuse] the reporter must carry dotc's own 'Not found' text:\n${broken.output}") {
                broken.output shouldContain "Not found"
            }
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
            withClue("canary 2: the two-arg c2kf.Sample artifact must compile:\n${artifact.output}") {
                artifact.success.shouldBeTrue()
            }
        }
        val artifactTasty = artifactDir.resolve("c2kf/Sample.tasty")
        withClue(
            "canary 2: the artifact must really exist at $artifactTasty before any consumer depends on it, " +
                "found: ${listing(artifactDir)}",
        ) {
            artifactTasty.shouldExist()
        }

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
        withClue("[mode=$classMode] canary 2: the one-arg c2kf.Sample must compile:\n${stale.output}") {
            stale.success.shouldBeTrue()
        }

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

    /**
     * Wall-clock comparison of the two strategies, disabled unless `kettle.spike.contextReuse.bench` is
     * `true` so the committed suite never pays for it.
     *
     * Both strategies are measured in this one method, so they share the worker JVM's classloading and JIT
     * state; both are warmed before anything is recorded; and the two orders (fresh-first, reuse-first) are
     * both run so JIT drift cannot be read as the effect. Every compile gets a package name no other compile
     * in this JVM has used, so the reused arm is never handed a redefinition workload real code would not
     * produce.
     *
     * Nothing is asserted about the ratio: a hardware-dependent speed threshold in an assertion would be a
     * flake and would decide the answer in advance. The only assertions are that every compile succeeded and
     * that the report was written.
     */
    @Test
    @EnabledIfSystemProperty(named = "kettle.spike.contextReuse.bench", matches = "true")
    fun `wall clock - per-compile ContextBase versus shared ContextBase`(
        @TempDir tmp: Path,
    ) {
        val reportPath = Path.of(
            System.getProperty(BENCH_OUT_PROPERTY)
                ?: error("System property $BENCH_OUT_PROPERTY is not set"),
        )

        val windows: List<BenchWindow>
        ContextReuseOracle(ContextStrategy.ISOLATED).use { freshOracle ->
            ContextReuseOracle(ContextStrategy.REUSE).use { reuseOracle ->
                repeat(BENCH_WARMUP) { i -> benchCompile(freshOracle, tmp, "bwfresh$i") }
                repeat(BENCH_WARMUP) { i -> benchCompile(reuseOracle, tmp, "bwreuse$i") }

                windows = [
                    benchWindow(freshOracle, tmp, window = 1, mode = "fresh", order = "fresh-first"),
                    benchWindow(reuseOracle, tmp, window = 2, mode = "reuse", order = "fresh-first"),
                    benchWindow(reuseOracle, tmp, window = 3, mode = "reuse", order = "reuse-first"),
                    benchWindow(freshOracle, tmp, window = 4, mode = "fresh", order = "reuse-first"),
                ]
            }
        }

        val freshAvg = windows.filter { it.mode == "fresh" }.map { it.avgMs }.average()
        val reuseAvg = windows.filter { it.mode == "reuse" }.map { it.avgMs }.average()

        val report = buildString {
            appendLine("BENCH-SCALA-VERSION: ${ScalaOracle.scalaVersion}")
            appendLine("BENCH-WARMUP-PER-MODE: $BENCH_WARMUP")
            appendLine("BENCH-MEASURED-PER-WINDOW: $BENCH_MEASURED")
            windows.forEach { w ->
                appendLine(
                    "window=${w.window} mode=${w.mode} order=${w.order} n=${w.samples.size} " +
                        "totalMs=${w.samples.sum()} avgMs=${"%.1f".format(w.avgMs)}",
                )
            }
            windows.forEach { w ->
                appendLine("series window=${w.window} [${w.samples.joinToString(", ")}]")
            }
            appendLine("BENCH-FRESH-AVG-MS: ${Math.round(freshAvg)}")
            appendLine("BENCH-REUSE-AVG-MS: ${Math.round(reuseAvg)}")
            appendLine("BENCH-RATIO: ${"%.2f".format(freshAvg / reuseAvg)}")
        }
        Files.createDirectories(reportPath.parent)
        Files.writeString(reportPath, report)
        withClue("the benchmark report must be written to $reportPath") {
            reportPath.shouldExist()
        }
    }

    private class BenchWindow(
        val window: Int,
        val mode: String,
        val order: String,
        val samples: List<Long>,
    ) {
        val avgMs: Double get() = samples.sum().toDouble() / samples.size
    }

    private fun benchWindow(
        target: ContextReuseOracle,
        tmp: Path,
        window: Int,
        mode: String,
        order: String,
    ): BenchWindow = BenchWindow(
        window = window,
        mode = mode,
        order = order,
        samples = (0 until BENCH_MEASURED).map { i -> benchCompile(target, tmp, "b${window}w$i") },
    )

    /** Compiles one unique-package unit and returns its elapsed milliseconds. */
    @IgnorableReturnValue
    private fun benchCompile(
        target: ContextReuseOracle,
        tmp: Path,
        pkg: String,
    ): Long {
        val started = System.nanoTime()
        val result = target.compile(mapOf("Bench.scala" to benchSource(pkg)), tmp.resolve(pkg))
        val elapsed = (System.nanoTime() - started) / 1_000_000
        withClue("benchmark compile of package $pkg must succeed:\n${result.output}") {
            result.success.shouldBeTrue()
        }
        return elapsed
    }

    private fun benchSource(pkg: String): String = """
        package $pkg
        final case class Bench(a: Int, b: String) {
          def v: Int = a + b.length
          def l: List[Int] = List(a, a + 1)
          def o: Option[String] = Some(b)
        }
        object BenchUse { val x: Int = Bench(1, "y").v + Bench(2, "zz").l.sum }
        """.trimIndent()

    private fun smokeSource(pkg: String): String = """
        package $pkg
        final case class Smoke(a: Int)
        """.trimIndent()

    private fun listing(dir: Path): List<String> = if (!Files.exists(dir)) {
        []
    } else {
        Files.walk(dir).use { paths ->
            paths.filter(Files::isRegularFile).map { dir.relativize(it).toString() }.toList()
        }
    }

    companion {
        /** Where the benchmark report goes; supplied by `kettle-testkit/build.gradle.kts`. */
        private const val BENCH_OUT_PROPERTY = "kettle.spike.contextReuse.out"

        /** Discarded compiles per mode before any window is recorded. */
        private const val BENCH_WARMUP = 4

        /** Recorded compiles per measurement window. */
        private const val BENCH_MEASURED = 8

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
