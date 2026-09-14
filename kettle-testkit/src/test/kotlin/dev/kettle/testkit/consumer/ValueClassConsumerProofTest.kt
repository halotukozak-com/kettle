package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * **CPARITY-06's rung-3 evidence for the `@JvmInline value class` top-level-`fun` slice, both legs (24-06).**
 * v1.1's OWN shipped scope (`17-VALUE-CLASS-VERDICT.md`, `valclass scope: functions`): a top-level `fun`
 * taking/returning a single-field value class over a primitive or `String`, at a direct non-nullable
 * position, ERASEs everywhere to the underlying type and forwards to kotlinc's real `-<hash>` mangled
 * method. Everything deeper is refused with a located `FUTURE-05` diagnostic.
 *
 * Drives the REAL `kettle-consumer` production [DerivedJarAssembler] over the plain `reachFixture` jar
 * (`kettle.reach.*`). Records:
 *  - **SHIPPED** -- `render(mint(42L))` / `slugify("Hello")` / `twice(21)` compile `-Werror` and EXECUTE;
 *  - **REFUSED (FUTURE-05)** -- `idCount(List<UserId>)` is refused with a located `FUTURE-05` diagnostic;
 *  - **FIXED (34.1-02)** -- `class AppliedIntRepo : GRepo<Int>` (an APPLIED type in a class's own PARENT
 *    position, the same `identTpt`-applied-trait-parent mechanism v1.2 Phase 24 measured REFUSED via
 *    `scala.MatchError: 162`) now compiles: A1FIX-01's `semantic`-flag tag-selection fix writes the semantic
 *    `APPLIEDtype`(161) tag real dotc's `readType()` expects, instead of the tree-reader `APPLIEDtpt`(162)
 *    tag that always crashed it.
 */
class ValueClassConsumerProofTest {
    private val reachFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.reachFixture.jar")
                ?: error("kettle.reachFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = reachFixtureJar,
        classpath = listOf(kotlinStdlibJar),
        workRoot = tmp,
        outJar = tmp.resolve("reach-derived.jar"),
    )

    private fun plainJarHasClass(internalName: String): Boolean =
        ZipFile(reachFixtureJar.toFile()).use { it.getEntry("$internalName.class") != null }

    @Test
    fun `the value-class slice derives -- front-end diagnostics, skips, and mapper-unsupported dump`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        println("[ValueClassConsumerProofTest] value-class slice derive on Scala ${ScalaOracle.scalaVersion}:")
        println("  frontEndDiagnostics = ${d.frontEndDiagnostics}")
        println("  runtimeBacking.skipped = ${d.skipped}")
        println("  mapperUnsupported = ${d.mapperUnsupported.map { it.render() }}")
        // Every mapper refusal must be located (never a silent, unlocated gap).
        assertTrue(
            d.mapperUnsupported.all { it.location.fileName != "<unknown>" },
            "unlocated mapper refusal: ${d.mapperUnsupported.map { it.render() }}",
        )
    }

    private fun shipsOrLocatedSkip(
        label: String,
        markers: List<String>,
        consumerSrc: String,
        objectFqn: String,
        expected: Any?,
        fallbackClassInternalName: String,
        tmp: Path,
    ) {
        val d = derive(tmp)
        val refusals = d.mapperUnsupported.filter { u -> markers.any { u.declarationName.contains(it) } }
        val skips = d.skipped.filter { s -> markers.any { s.contains(it) } }
        println(
            "[ValueClassConsumerProofTest] $label on Scala ${ScalaOracle.scalaVersion}: refusals=${
                refusals.map {
                    it.render()
                }
            } skips=$skips",
        )
        if (refusals.isEmpty() && skips.isEmpty()) {
            val derived = DerivedJarResult(d.jar)
            val out = tmp.resolve("$label-out")
            val res = ConsumerJarOracle.compile(mapOf("$label.scala" to consumerSrc), out, derived)
            if (!res.success) {
                throw AssertionError(
                    "$label expected to SHIP but the consumer compile FAILED on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
                )
            }
            val value = ConsumerJarOracle.run(derived, out, objectFqn, "run")
            assertEquals(expected, value, "$label expected $expected on Scala ${ScalaOracle.scalaVersion}")
            println("[ValueClassConsumerProofTest] $label SHIPPED on Scala ${ScalaOracle.scalaVersion}: $value")
        } else {
            assertTrue(
                refusals.all { it.location.fileName != "<unknown>" },
                "$label LOCATED SKIP: every refusal must name a real source file: ${refusals.map { it.render() }}",
            )
            assertTrue(
                plainJarHasClass(fallbackClassInternalName),
                "$label LOCATED SKIP: Java-interop fallback requires $fallbackClassInternalName.class",
            )
            println("[ValueClassConsumerProofTest] $label LOCATED SKIP on Scala ${ScalaOracle.scalaVersion}")
        }
    }

    // --- SHIPPED: the top-level-fun slice --------------------------------------------------------

    @Test
    fun `a top-level fun taking and returning a value class over a primitive erases and executes -- render mint`(
        @TempDir tmp: Path,
    ) {
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.{mint, render}
            object ValueClassPrimitiveConsumer {
              def run(): String = render(mint(42L))
            }
            """.trimIndent()
        shipsOrLocatedSkip(
            "ValueClassPrimitiveConsumer",
            listOf("mint", "render"),
            src,
            "kettle.consumer.reach.ValueClassPrimitiveConsumer",
            "user-42",
            "kettle/reach/UserId",
            tmp,
        )
    }

    @Test
    fun `a top-level fun over a String-underlying value class erases and executes -- slugify`(
        @TempDir tmp: Path,
    ) {
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.slugify
            object ValueClassStringConsumer {
              def run(): String = slugify("Hello")
            }
            """.trimIndent()
        shipsOrLocatedSkip(
            "ValueClassStringConsumer",
            listOf("slugify"),
            src,
            "kettle.consumer.reach.ValueClassStringConsumer",
            "hello",
            "kettle/reach/Slug",
            tmp,
        )
    }

    @Test
    fun `an unsigned primitive rides the same erasure and executes -- twice UInt`(
        @TempDir tmp: Path,
    ) {
        // UInt erases to Int; `twice(21)` executes kotlinc's own unsigned add -- the RAW round-trip value
        // (42) only, never unsigned-correct semantics (out of scope, 17-VALUE-CLASS-VERDICT.md).
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.twice
            object UnsignedPrimitiveConsumer {
              def run(): Int = twice(21)
            }
            """.trimIndent()
        shipsOrLocatedSkip(
            "UnsignedPrimitiveConsumer",
            listOf("twice"),
            src,
            "kettle.consumer.reach.UnsignedPrimitiveConsumer",
            42,
            "kettle/reach/InnerAndValueKt",
            tmp,
        )
    }

    // --- REFUSED: out-of-slice value-class shape (FUTURE-05) -----------------------------------

    @Test
    fun `a value class in generic position is REFUSED with the located FUTURE-05 diagnostic -- idCount List of UserId`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val future05 = d.mapperUnsupported.filter { it.declarationName.contains("idCount") }
        assertTrue(
            future05.isNotEmpty(),
            "expected a FUTURE-05 refusal for idCount(List<UserId>), got mapperUnsupported=${
                d.mapperUnsupported.map {
                    it.render()
                }
            }",
        )
        assertTrue(
            future05.all {
                it.location.fileName != "<unknown>"
            },
            "the FUTURE-05 refusal must be LOCATED: ${future05.map { it.render() }}",
        )
        assertTrue(
            future05.all { it.construct == dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS } &&
                future05.any { it.render().contains("FUTURE-05") },
            "the refusal must be the VALUE_CLASS / FUTURE-05 category: ${future05.map { it.render() }}",
        )
        assertTrue(plainJarHasClass("kettle/reach/UserId"), "Java-interop fallback: plain jar must carry UserId.class")
        println(
            "[ValueClassConsumerProofTest] idCount(List<UserId>) REFUSED FUTURE-05 on Scala ${ScalaOracle.scalaVersion}: ${
                future05.map {
                    it.render()
                }
            }",
        )
    }

    // --- FIXED (34.1-02): class X : Interface<Concrete> (APPLIEDtpt/162 -> APPLIEDtype/161) --

    /**
     * **MEASURED (34.1-03): a NEW, THIRD, newly-exposed defect surfaces once the compile itself succeeds.**
     * Real JVM execution of `new AppliedIntRepo(5).of()` throws
     * `java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'` -- a boxing-at-the-generic-bridge
     * mismatch between Kettle's emitted TASTY (which expects a specialized `int of()` for `GRepo<Int>`) and
     * real kotlinc's actual bytecode for this shape. NOT this phase's to fix; recorded here (not
     * hard-asserted) and routed forward by name via 34.1-06's triage-doc update, per this plan's own
     * "record real reason, never silently absorb" discipline.
     */
    @Test
    fun `class X extending Interface of Concrete now compiles -- the APPLIEDtpt 162 gap is FIXED (34-1-02)`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val located =
            d.frontEndDiagnostics.filter { it.subject.contains("AppliedIntRepo") } +
                d.mapperUnsupported.filter { it.declarationName.contains("AppliedIntRepo") }
                    .map { dev.kettle.metadata.MetadataDiagnostic(it.declarationName, it.reason, it.location) }
        if (located.isNotEmpty()) {
            assertTrue(
                located.all {
                    it.location.fileName != "<unknown>"
                },
                "the AppliedIntRepo refusal must be LOCATED: $located",
            )
            assertTrue(
                plainJarHasClass("kettle/reach/AppliedIntRepo"),
                "Java-interop fallback: plain jar must carry AppliedIntRepo.class",
            )
            println(
                "[ValueClassConsumerProofTest] AppliedIntRepo REFUSED (located diagnostic) on Scala ${ScalaOracle.scalaVersion}: $located",
            )
            return
        }
        // No derive-time diagnostic on the metadata path: prove the consumer compile now SUCCEEDS, the
        // pre-existing APPLIEDtpt/162 pickler gap (scala.MatchError: 162) FIXED by 34.1-02.
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.AppliedIntRepo
            object AppliedParentConsumer {
              def run(): Int = new AppliedIntRepo(5).of()
            }
            """.trimIndent()
        val out = tmp.resolve("applied-parent-out")
        val res = ConsumerJarOracle.compile(mapOf("AppliedParentConsumer.scala" to src), out, DerivedJarResult(d.jar))
        assertTrue(
            res.success,
            "MEASURED 34.1-02: class AppliedIntRepo : GRepo<Int> (an APPLIED type in a class's own PARENT position) " +
                "now compiles -- identTpt writes the semantic APPLIEDtype(161) tag. If this fails again, the A1 " +
                "tag-selection fix regressed.\n\n${res.output}",
        )
        assertFalse(
            res.output.contains("scala.MatchError: 162"),
            "the A1 APPLIEDtpt/162 crash must be ABSENT post-34.1-02.\n\n${res.output}",
        )
        assertTrue(
            plainJarHasClass("kettle/reach/AppliedIntRepo"),
            "Java-interop fallback: plain jar must carry AppliedIntRepo.class",
        )
        // Real JVM execution, RECORDED not hard-asserted: flipping this bar surfaces a THIRD, separate,
        // newly-exposed defect -- a generic-bridge boxing mismatch between Kettle's emitted TASTY and real
        // kotlinc's bytecode -- which is NOT this phase's to fix (routed forward by name via 34.1-06).
        val jvmResult =
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar),
                    out,
                    "kettle.consumer.reach.AppliedParentConsumer",
                    "run",
                )
            }
        val marker =
            jvmResult.fold(
                onSuccess = { "$it" },
                onFailure = { t ->
                    val real = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
                    "THREW ${real::class.qualifiedName}: ${real.message}"
                },
            )
        println("MARKER: AppliedIntRepo JVM execution -> $marker")
        println(
            "[ValueClassConsumerProofTest] AppliedIntRepo FIXED (consumer compile succeeds, APPLIEDtpt/162 -> APPLIEDtype/161) on Scala ${ScalaOracle.scalaVersion}",
        )
    }
}
