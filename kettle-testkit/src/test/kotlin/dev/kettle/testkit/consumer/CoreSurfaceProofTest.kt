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
 * — never a hand-built stand-in the way Phase 19's toy proof used — and that `KModule` drives the SAME throwaway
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
     * mapper/emitter/attribution passes -- never a hand-built stand-in. */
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
        assertEquals(
            7,
            value,
            "expected Crate[Any] widening to typecheck and c.item == 7 on Scala ${ScalaOracle.scalaVersion}",
        )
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
        assertEquals(
            1,
            value,
            "expected Sink[Int] narrowing to typecheck and accept(7) == 1 on Scala ${ScalaOracle.scalaVersion}",
        )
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

    @Test
    fun `a Kotlin object is a Scala 3 object -- Registry`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)

        val greetSrc =
            """
            package kettle.consumer
            import kettle.core.Registry
            object RegistryGreetConsumer {
              def run(): String = Registry.greet()
            }
            """.trimIndent()
        val greetValue =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("RegistryGreetConsumer.scala" to greetSrc),
                    tmp.resolve("out-registry-greet"),
                    derived,
                    "kettle.consumer.RegistryGreetConsumer",
                    "run",
                    "registry",
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Registry.greet() FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            "registry",
            greetValue,
            "expected Registry.greet() == \"registry\" on Scala ${ScalaOracle.scalaVersion}",
        )

        val sizeSrc =
            """
            package kettle.consumer
            import kettle.core.Registry
            object RegistrySizeConsumer {
              def run(): Int = Registry.size
            }
            """.trimIndent()
        val sizeValue =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("RegistrySizeConsumer.scala" to sizeSrc),
                    tmp.resolve("out-registry-size"),
                    derived,
                    "kettle.consumer.RegistrySizeConsumer",
                    "run",
                    3,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Registry.size FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(3, sizeValue, "expected Registry.size == 3 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `a Kotlin companion object is reached as the real Scala companion -- Widget`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.Widget
            object WidgetConsumer {
              def run(): Int = Widget.create(5).id
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("WidgetConsumer.scala" to src),
                    tmp.resolve("out-widget"),
                    derived,
                    "kettle.consumer.WidgetConsumer",
                    "run",
                    5,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Widget.create FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(5, value, "expected Widget.create(5).id == 5 on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * The `@JvmMultifileClass` two-file top-level facade (`UtilsA.kt`/`UtilsB.kt`), both parts sharing one
     * real JVM host (`kettle/core/Utils`, `20-04-SUMMARY.md`). TYPE-04's own discriminator, mirrored from
     * `TopLevelAndObjectAcceptanceTest`: the consumer SOURCE must never name Kotlin's own facade
     * (`"Utils"`) nor Scala's synthesized module (`"$package"`) — a test that only checked "the call
     * compiles" could pass while quietly naming one.
     *
     * MULTIFILE-01 (Phase 33): the two halves' members now resolve through ONE merged `$package` module
     * instead of two independently emitted ones — this test's assertions are the anti-regression value of
     * that merge and are left byte-unchanged; `alpha(1) + beta(3) + alphaTag.length == 13` must still hold
     * exactly as before through the merged facade.
     */
    @Test
    fun `the JvmMultifileClass facade resolves through a bare wildcard import -- UtilsA UtilsB`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.core.*
            object FacadeConsumer {
              def run(): Int = alpha(1) + beta(3) + alphaTag.length
            }
            """.trimIndent()
        assertTrue(!src.contains("Utils"), "the consumer must not name Kotlin's own multifile facade class")
        assertTrue(!src.contains($$"$package"), "the consumer must not name Scala's synthesized module")

        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("FacadeConsumer.scala" to src),
                    tmp.resolve("out-utils"),
                    derived,
                    "kettle.consumer.FacadeConsumer",
                    "run",
                    13,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "CoreSurfaceProofTest Utils facade FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            13,
            value,
            "expected alpha(1) + beta(3) + alphaTag.length == 2 + 6 + 5 == 13 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * The load-bearing new risk this plan carries (`20-06-PLAN.md` Task 2): before Phase 33 this asserted two
     * independently emitted units (`UtilsA$package`, `UtilsB$package`), both targeting the SAME single
     * `kettle/core/Utils` facade host class. MULTIFILE-01 (Phase 33) merges the two multi-file-class parts
     * into ONE `KFileDecl` at extraction time, so exactly ONE `Utils$package` unit is now emitted, whose
     * members all still target the same host; the real `Utils.class` facade itself is still never patched.
     * Asserts the measured [dev.kettle.emitter.classfile.TastyAttributionPass.Report] explicitly and records
     * it verbatim for the SUMMARY — Phase 21's real assembler inherits this exact shape.
     */
    @Test
    fun `assembleReporting -- the measured Report for the whole core fixture, the merged multifile facade backed without conflict`(
        @TempDir tmp: Path,
    ) {
        val extracted = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))
        check(extracted.diagnostics.isEmpty()) { "front-end diagnostics: ${extracted.diagnostics}" }
        val (_, report) =
            DerivedJarAssembler.assembleReporting(
                plainJar = coreFixtureJar,
                module = extracted.module,
                workRoot = tmp,
                outJar = tmp.resolve("core-derived-test9.jar"),
            )

        // Recorded verbatim for the SUMMARY (Phase 21's real assembler inherits this exact shape).
        println("[CPARITY-01] TastyAttributionPass.Report for the whole core fixture:")
        println("  patched=${report.patched.map { it.fileName }}")
        println("  created=${report.created.map { it.fileName }}")
        println("  alreadyAttributed=${report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${report.runtimeBacking.skipped}")

        assertTrue(
            report.runtimeBacking.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${report.runtimeBacking.skipped}",
        )

        val patchedNames = report.patched.map { it.fileName.toString() }.toSet()
        listOf(
            "Point.class",
            "Greeter.class",
            "EnglishGreeter.class",
            "Crate.class",
            "Sink.class",
            "Registry.class",
            "Widget.class",
        ).forEach { name ->
            assertTrue(patchedNames.contains(name), "expected $name to be patched, patched was: $patchedNames")
        }

        // MULTIFILE-01's merge: ONE synthesized $package module class is backed -- a thin INVOKESTATIC
        // forwarder onto the SAME real kettle/core/Utils host class -- and NEITHER per-part module class
        // exists any more (the real Utils.class itself is still never patched; only the one synthetic module
        // class is).
        val backedNames = report.runtimeBacking.backed.map { it.fileName.toString() }
        assertTrue(
            backedNames.contains($$"Utils$package$.class"),
            "expected the single merged Utils\$package module class to be backed against the shared " +
                "kettle/core/Utils host, runtimeBacking.backed was: $backedNames",
        )
        assertTrue(
            backedNames.none { it == $$"UtilsA$package$.class" || it == $$"UtilsB$package$.class" },
            "expected NO per-part \$package module classes after MULTIFILE-01's merge, backed was: $backedNames",
        )
    }
}
