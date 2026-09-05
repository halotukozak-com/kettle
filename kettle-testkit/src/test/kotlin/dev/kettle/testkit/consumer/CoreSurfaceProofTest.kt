package dev.kettle.testkit.consumer

import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **CPARITY-01's rung-3 evidence, both legs.** Closes the loop end to end: the REAL metadata front-end
 * (`MetadataModuleExtractor`, plan 20-04) extracts a `KModule` from the plain, un-Kettle'd `coreFixture` jar
 * — never a hand-built stand-in like `ToyKModule` — and that `KModule` drives the SAME throwaway
 * `DerivedJarAssembler` (Phase 19) over the SAME unchanged mapper/emitter/attribution passes. A real Scala 3
 * consumer must compile `-Werror` and a real JVM must EXECUTE a concrete asserted value for every one of the
 * four locked rung-3 constructs (plain class, both variance directions, object+companion, the
 * `@JvmMultifileClass` top-level facade) — typecheck-only success has historically hidden real gaps in this
 * project; only real JVM execution counts.
 *
 * Must be run on BOTH Scala 3 matrix legs (3.3.8 and 3.8.4) INDEPENDENTLY (`20-06-PLAN.md` Task 3).
 */
class CoreSurfaceProofTest {
    private val coreFixtureJar: Path =
        Path.of(System.getProperty("kettle.coreFixture.jar") ?: error("kettle.coreFixture.jar is not set"))

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it,
    // the same "borrow a real class's own jar" trick 20-02/20-04/20-05's own tests already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /** Drives the REAL metadata front-end over the plain [coreFixtureJar], then assembles a derived jar
     * from its extracted [dev.kettle.model.intermediate.KModule] with the UNCHANGED shipped
     * mapper/emitter/attribution passes -- never `ToyKModule`, never a hand-built stand-in. */
    private fun derived(tmp: Path): DerivedJarResult {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))
        check(extracted.diagnostics.isEmpty()) { "front-end diagnostics: ${extracted.diagnostics}" }
        return DerivedJarAssembler.assemble(
            plainJar = coreFixtureJar,
            module = extracted.module,
            workRoot = tmp,
            outJar = tmp.resolve("core-derived.jar"),
        )
    }

    @Test
    fun `the derived jar assembles from the real front-ends KModule with zero skips`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))
        assertTrue(
            extracted.diagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean core fixture, got: ${extracted.diagnostics}",
        )
        val (_, report) =
            DerivedJarAssembler.assembleReporting(
                plainJar = coreFixtureJar,
                module = extracted.module,
                workRoot = tmp,
                outJar = tmp.resolve("core-derived-test1.jar"),
            )
        assertTrue(
            report.runtimeBacking.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${report.runtimeBacking.skipped}",
        )
    }

    @Test
    fun `a plain published class executes as a native Scala field, not a Java getter -- Point`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.Point
            object PointConsumer {
              def run(): Int = {
                val p = new Point(1, 2)
                p.x + p.sum()
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("PointConsumer.scala" to src),
                    tmp.resolve("out-point"),
                    derived,
                    "kettle.consumer.PointConsumer",
                    "run",
                    4,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Point FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(4, value, "expected 1 + (1+2) == 4 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `declaration-site out-variance widens correctly -- Crate`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.Crate
            object CrateConsumer {
              def run(): Int = {
                val c: Crate[Int] = new Crate(7)
                val widened: Crate[Any] = c
                c.item
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("CrateConsumer.scala" to src),
                    tmp.resolve("out-crate"),
                    derived,
                    "kettle.consumer.CrateConsumer",
                    "run",
                    7,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Crate FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(7, value, "expected Crate[Any] widening to typecheck and c.item == 7 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `declaration-site in-variance narrows correctly -- Sink`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.Sink
            object SinkConsumer {
              def run(): Int = {
                val s: Sink[Any] = new Sink[Any]()
                val narrowed: Sink[Int] = s
                narrowed.accept(7)
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("SinkConsumer.scala" to src),
                    tmp.resolve("out-sink"),
                    derived,
                    "kettle.consumer.SinkConsumer",
                    "run",
                    1,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Sink FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(1, value, "expected Sink[Int] narrowing to typecheck and accept(7) == 1 on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * Interface + inheritance -- NOT one of ROADMAP.md success-criterion-3's four locked constructs.
     * Documented contingency (`20-06-PLAN.md` Task 1): if this is refused by the mapper or fails on either
     * leg, remove it here and record the refusal verbatim in the SUMMARY as a named Phase-21/24 carry item,
     * keeping the other rung-3 tests green. As measured by `DifferentialEquivalenceTest` (20-05), `Greeter`/
     * `EnglishGreeter` already matches the IR oracle exactly, so this is expected to hold.
     */
    @Test
    fun `interface implementation resolves through the interface type -- Greeter EnglishGreeter`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.Greeter
            import kettle.core.EnglishGreeter
            object GreeterConsumer {
              def run(): String = {
                val g: Greeter = new EnglishGreeter("bob")
                g.greet()
              }
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("GreeterConsumer.scala" to src),
                    tmp.resolve("out-greeter"),
                    derived,
                    "kettle.consumer.GreeterConsumer",
                    "run",
                    "hi bob",
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Greeter/EnglishGreeter FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals("hi bob", value, "expected g.greet() == \"hi bob\" on Scala ${ScalaOracle.scalaVersion}")
    }
}
