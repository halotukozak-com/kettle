package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **CPARITY-04's rung-3 evidence, both legs.** Drives the REAL `kettle-consumer` production
 * [DerivedJarAssembler] (never a hand-built stand-in) over the plain, un-Kettle'd `extContextFixture` jar
 * (this plan's Task 1), and proves with [ConsumerJarOracle.assertRoundTrips] that a real Scala 3 consumer
 * compiles `-Werror` and a real JVM EXECUTES concrete values for:
 *  - a plain Kotlin extension function, called via Scala 3 dot-syntax (`point.doubled()`) — Pattern 2
 *    (22-RESEARCH.md), already-shipped Phase 6 mapping, proven here for the FIRST time against a
 *    metadata-sourced (not IR-sourced) `KFunctionDecl`;
 *  - a Kotlin `context(logger: Logger)` function, resolved via BOTH implicit `given` and explicit `using`
 *    — Pattern 1 (22-RESEARCH.md), already-shipped Phase 10 mapping.
 *
 * It ALSO proves the extension-operator's symbolic form: `p1.plus(p2)` (dot-syntax on the operator's plain
 * name) AND `p1 + p2` (symbolic operator syntax) both resolve and execute, both legs. 22-01 originally
 * recorded `p1 + p2` as a MEASURED GAP (`KotlinToScala3Mapper.mapFunction`'s line-1314 early-return made the
 * operator-alias block unreachable for any extension function) — 22-02 closed that gap (mapper relaxation +
 * an emitter-side `Forwarder` composition change), and this test's own last case was FLIPPED from a negative
 * control (a bare `ConsumerJarOracle.compile` call asserting failure) to a positive `assertRoundTrips`
 * assertion to match, so this class stays the single source of truth for both the "before" and "after"
 * state — never a stale negative assertion left uncorrected alongside a real fix.
 *
 * **Two genuine measured findings, both real Scala 3 semantics rather than Kettle bugs, corrected in this
 * test's OWN call-site source rather than in any production code:**
 *  1. A real top-level Kotlin extension function/operator maps to a genuine Scala 3 top-level `extension`
 *     member (not a class member of the receiver) — like any Scala 3 extension method, dot-syntax
 *     (`point.doubled()`) needs the extension method itself in scope (`import kettle.extctx.doubled` /
 *     `import kettle.extctx.plus`), exactly as dotc's own "could be made available as an extension method"
 *     diagnostic suggests when the import is missing. This is standard Scala 3 extension-method resolution,
 *     not a representability gap — Phase 20's `CoreSurfaceProofTest.sum()` never exercised this path because
 *     that fixture's `sum()` is a genuine Kotlin class MEMBER, not an extension function.
 *  2. Kotlin context parameters map to a LEADING Scala 3 `using` clause (`KotlinToScala3Mapper`'s own
 *     comment) — the real emitted signature is `def weight(using logger: Logger)(x: Int): Int`. The
 *     EXPLICIT call-site form must therefore match clause order: `weight(using myLogger)(5)`, not
 *     `weight(5)(using myLogger)` (the latter fails: Scala eagerly tries to auto-fill the leading `using`
 *     clause via implicit search the moment it sees the first argument list).
 *
 * Typecheck-only success has repeatedly hidden real gaps in this project — only real JVM execution counts,
 * and only on both matrix legs (3.3.8 and 3.8.4), run strictly sequentially.
 */
class ExtensionContextParamProofTest {
    private val extContextFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.extContextFixture.jar")
                ?: error("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick this project's other rung-3 proof tests already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * Drives the REAL `kettle-consumer` [DerivedJarAssembler] over [extContextFixtureJar], adapting its own
     * `DerivedJar` result type to [ConsumerJarOracle]'s [DerivedJarResult].
     */
    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = extContextFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("ext-context-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `the derived jar assembles from the real front-end with zero front-end diagnostics`(
        @TempDir tmp: Path,
    ) {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = extContextFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )
        assertTrue(
            d.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics on the clean ext-context fixture, got: ${d.frontEndDiagnostics}",
        )

        // Recorded verbatim for the SUMMARY (this run, this leg).
        println("[ExtensionContextParamProofTest] TastyAttributionPass.Report for the whole ext-context fixture:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }

    /**
     * The plain (non-operator) extension function, dot-syntax. Pattern 2 (22-RESEARCH.md): a real top-level
     * Kotlin extension function's compiled bytecode is already a static method with the receiver as
     * parameter 0 -- the IDENTICAL shape Scala 3 uses for a compiled `extension` method -- so NO
     * runtime-backing forwarder is expected for this construct: `derived.skipped` (the whole assembly's
     * skip list) must be EMPTY.
     */
    @Test
    fun `a plain extension function resolves via Scala 3 dot-syntax -- Point doubled`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        assertTrue(derived.skipped.isEmpty(), "expected zero runtime-backing skips, got: ${derived.skipped}")
        val src =
            """
            package kettle.consumer
            import kettle.extctx.Point
            import kettle.extctx.doubled
            object DoubledConsumer {
              def run(): Int = Point(3, 4).doubled().x
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("DoubledConsumer.scala" to src),
                    tmp.resolve("out-doubled"),
                    derived,
                    "kettle.consumer.DoubledConsumer",
                    "run",
                    6,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "ExtensionContextParamProofTest Point.doubled() dot-syntax FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(6, value, "expected Point(3, 4).doubled().x == 6 on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * The context-parameter function, resolved via IMPLICIT `given` resolution -- Pattern 1 (22-RESEARCH.md).
     */
    @Test
    fun `a context parameter function resolves via implicit given -- weight`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.extctx.{Logger, weight}
            object WeightGivenConsumer {
              given Logger with {
                def tag(): Int = 10
              }
              def run(): Int = weight(5)
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("WeightGivenConsumer.scala" to src),
                    tmp.resolve("out-weight-given"),
                    derived,
                    "kettle.consumer.WeightGivenConsumer",
                    "run",
                    15,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "ExtensionContextParamProofTest weight(5) implicit given FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            15,
            value,
            "expected weight(5) with given Logger(tag()=10) == 15 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * The SAME `weight` call, written with an EXPLICIT `using` argument, no `given` in implicit scope --
     * proves the mapper's `using`-clause shape accepts both call styles, not just implicit resolution.
     *
     * MEASURED call-site shape: `KotlinToScala3Mapper`'s own comment says context parameters become a
     * "leading" using clause -- confirmed here empirically: the context clause comes BEFORE the ordinary
     * value-parameter clause, so the real Scala 3 signature is `def weight(using logger: Logger)(x: Int): Int`,
     * and the correct explicit call syntax is `weight(using myLogger)(5)`, not `weight(5)(using myLogger)`
     * (the latter form fails: Scala eagerly tries to auto-fill the LEADING using clause via implicit search
     * the moment it sees the first argument list, and there is deliberately no `given` in scope in this test).
     */
    @Test
    fun `the same context parameter function resolves via explicit using -- weight`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.extctx.{Logger, weight}
            object WeightUsingConsumer {
              val myLogger: Logger = new Logger {
                def tag(): Int = 10
              }
              def run(): Int = weight(using myLogger)(5)
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("WeightUsingConsumer.scala" to src),
                    tmp.resolve("out-weight-using"),
                    derived,
                    "kettle.consumer.WeightUsingConsumer",
                    "run",
                    15,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "ExtensionContextParamProofTest weight(5)(using myLogger) explicit using FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            15,
            value,
            "expected weight(5)(using myLogger) with myLogger.tag()=10 == 15 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * The extension-operator's plain (dot-syntax) name resolves fine -- proves the real, unaliased method
     * resolves, independent of the symbolic-operator gap measured by the next test.
     */
    @Test
    fun `the extension operator's dot-syntax name resolves -- Point plus`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.extctx.Point
            import kettle.extctx.plus
            object PlusDotConsumer {
              def run(): Int = Point(1, 1).plus(Point(2, 2)).x
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("PlusDotConsumer.scala" to src),
                    tmp.resolve("out-plus-dot"),
                    derived,
                    "kettle.consumer.PlusDotConsumer",
                    "run",
                    3,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "ExtensionContextParamProofTest Point.plus() dot-syntax FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(3, value, "expected Point(1, 1).plus(Point(2, 2)).x == 3 on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * **FLIPPED by 22-02 (was the load-bearing measured "gap" control in 22-01).** The symbolic operator
     * form `p1 + p2` was EXPECTED to fail as of 22-01 -- `KotlinToScala3Mapper.mapFunction`'s (then) line-1314
     * early-return (`receiverParam != null -> return listOf(primary)`) made the operator-alias-building block
     * unreachable for any function carrying an extension receiver, byte-identically quoted on both legs:
     * `value + is not a member of kettle.extctx.Point`. 22-02 relaxed that early-return (Task 1) and routed
     * the extension operator's alias through an ordinary, real-descriptor-verified `Forwarder` (Task 2) --
     * this test now asserts the POSITIVE outcome via `ConsumerJarOracle.assertRoundTrips` (never
     * `ConsumerJarOracle.compile` alone), both legs. A regression in EITHER direction -- a control that used
     * to correctly fail now failing to detect a real break -- must stay visible, which is why this edit
     * updates the SAME test rather than adding a new one alongside a stale negative assertion.
     */
    @Test
    fun `the symbolic extension operator p1 + p2 now resolves and executes -- 22-02`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src =
            """
            package kettle.consumer
            import kettle.extctx.Point
            import kettle.extctx.+
            object PlusSymbolicConsumer {
              def run(): Int = (Point(1, 1) + Point(2, 2)).x
            }
            """.trimIndent()
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("PlusSymbolicConsumer.scala" to src),
                    tmp.resolve("out-plus-symbolic"),
                    derived,
                    "kettle.consumer.PlusSymbolicConsumer",
                    "run",
                    3,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "ExtensionContextParamProofTest Point(1,1) + Point(2,2) symbolic operator FAILED on Scala " +
                        "${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(3, value, "expected (Point(1, 1) + Point(2, 2)).x == 3 on Scala ${ScalaOracle.scalaVersion}")
    }
}
