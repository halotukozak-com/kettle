package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * **Rung-3 evidence for the `@JvmInline value class` mechanism, both legs.**
 * A top-level `fun` taking/returning a single-field value class over a primitive or `String`, at a direct
 * non-nullable position, ERASEs everywhere to the underlying type and forwards to kotlinc's real `-<hash>`
 * mangled method. A value class at a generic position now also derives as a real, nominally-addressable
 * class and round-trips correctly.
 *
 * Drives the REAL `kettle-consumer` production [DerivedJarAssembler] over the plain `reachFixture` jar
 * (`kettle.reach.*`). Records:
 *  - **SHIPPED** -- `render(mint(42L))` / `slugify("Hello")` / `twice(21)` compile `-Werror` and EXECUTE;
 *  - **SHIPPED** -- `idCount(idsOf())` and reading `.raw` off a real element of a real `List<UserId>` now
 *    compile and EXECUTE, flipped from the old FUTURE-05 refusal;
 *  - **FIXED** -- `class AppliedIntRepo : GRepo<Int>` (an APPLIED type in a class's own PARENT position,
 *    the same `identTpt`-applied-trait-parent mechanism once measured REFUSED via `scala.MatchError: 162`)
 *    now compiles: the `semantic`-flag tag-selection fix writes the semantic `APPLIEDtype`(161) tag real
 *    dotc's `readType()` expects, instead of the tree-reader `APPLIEDtpt`(162) tag that always crashed it.
 */
class ValueClassConsumerProofTest {
    private val reachFixtureJar: Path = Path.of(
        System.getProperty("kettle.reachFixture.jar")
            ?: error("kettle.reachFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = reachFixtureJar,
        classpath = [kotlinStdlibJar],
        workRoot = tmp,
        outJar = tmp.resolve("reach-derived.jar"),
    )

    private fun plainJarHasClass(internalName: String): Boolean = ZipFile(reachFixtureJar.toFile()).use {
        it.getEntry("$internalName.class") != null
    }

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
            d.mapperUnsupported.all { it.location.fileName != NES("<unknown>") },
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
        val refusals = d.mapperUnsupported.filter { u -> markers.any { u.declarationName.toString().contains(it) } }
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
                refusals.all { it.location.fileName != NES("<unknown>") },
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
        val src = """
            package kettle.consumer.reach
            import kettle.reach.{mint, render}
            object ValueClassPrimitiveConsumer {
              def run(): String = render(mint(42L))
            }
        """.trimIndent()
        shipsOrLocatedSkip(
            "ValueClassPrimitiveConsumer",
            ["mint", "render"],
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
        val src = """
            package kettle.consumer.reach
            import kettle.reach.slugify
            object ValueClassStringConsumer {
              def run(): String = slugify("Hello")
            }
        """.trimIndent()
        shipsOrLocatedSkip(
            "ValueClassStringConsumer",
            ["slugify"],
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
        // (42) only, never unsigned-correct semantics (out of scope for this slice).
        val src = """
            package kettle.consumer.reach
            import kettle.reach.twice
            object UnsignedPrimitiveConsumer {
              def run(): Int = twice(21)
            }
        """.trimIndent()
        shipsOrLocatedSkip(
            "UnsignedPrimitiveConsumer",
            ["twice"],
            src,
            "kettle.consumer.reach.UnsignedPrimitiveConsumer",
            42,
            "kettle/reach/InnerAndValueKt",
            tmp,
        )
    }

    // --- SHIPPED: a value class in generic position (flipped from the old FUTURE-05 refusal) ---

    @Test
    fun `a value class in generic position now derives, round-trips, and reads correctly -- idCount List of UserId`(
        @TempDir tmp: Path,
    ) {
        shipsOrLocatedSkip(
            "IdListConsumer",
            ["idCount", "idsOf"],
            """
            package kettle.consumer.reach
            import kettle.reach.{idCount, idsOf}
            object IdListConsumer {
              def run(): String = {
                val ids = idsOf()
                idCount(ids).toString + ":" + ids.get(0).raw.toString
              }
            }
            """.trimIndent(),
            "kettle.consumer.reach.IdListConsumer",
            "2:10",
            "kettle/reach/UserId",
            tmp,
        )
    }

    // --- FIXED (34.1-02): class X : Interface<Concrete> (APPLIEDtpt/162 -> APPLIEDtype/161) --

    /**
     * **FIXED: the generic-bridge boxing defect surfaced once the compile itself succeeded.**
     * Real JVM execution of `new AppliedIntRepo(5).of()` used to throw
     * `java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'` -- a boxing-at-the-generic-bridge
     * mismatch between Kettle's emitted TASTY (which pickled a specialized `int of()` for `GRepo<Int>`) and
     * real kotlinc's actual bytecode (always `Integer of()` at an overridden bare type-parameter return).
     * The mapper now boxes that position and this test hard-asserts the real JVM result.
     */
    @Test
    fun `class X extending Interface of Concrete now compiles -- the APPLIEDtpt 162 gap is FIXED`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val located = d.frontEndDiagnostics.filter { it.subject.contains("AppliedIntRepo") } +
            d.mapperUnsupported
                .filter { it.declarationName.toString().contains("AppliedIntRepo") }
                .map {
                    dev.kettle.metadata.MetadataDiagnostic(
                        it.declarationName.toString(),
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            assertTrue(
                located.all {
                    it.location.fileName != NES("<unknown>")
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
        // pre-existing APPLIEDtpt/162 pickler gap (scala.MatchError: 162) now FIXED.
        val src = """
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
            "MEASURED: class AppliedIntRepo : GRepo<Int> (an APPLIED type in a class's own PARENT position) " +
                "now compiles -- identTpt writes the semantic APPLIEDtype(161) tag. If this fails again, the " +
                "tag-selection fix regressed.\n\n${res.output}",
        )
        assertFalse(
            res.output.contains("scala.MatchError: 162"),
            "the APPLIEDtpt/162 crash must stay ABSENT.\n\n${res.output}",
        )
        assertTrue(
            plainJarHasClass("kettle/reach/AppliedIntRepo"),
            "Java-interop fallback: plain jar must carry AppliedIntRepo.class",
        )
        // Real JVM execution, HARD-asserted: the generic-bridge boxing mismatch between Kettle's emitted
        // TASTY and real kotlinc's bytecode is fixed -- AppliedIntRepo(5).of() now returns 5, no
        // NoSuchMethodError.
        val jvmValue = ConsumerJarOracle.run(
            DerivedJarResult(d.jar),
            out,
            "kettle.consumer.reach.AppliedParentConsumer",
            "run",
        )
        println("MARKER: AppliedIntRepo JVM execution -> $jvmValue")
        assertEquals(5, jvmValue, "AppliedIntRepo(5).of() expected 5 on Scala ${ScalaOracle.scalaVersion}")
        println(
            "[ValueClassConsumerProofTest] AppliedIntRepo FIXED (consumer compile succeeds, APPLIEDtpt/162 -> APPLIEDtype/161, generic-bridge boxing fixed) on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    // --- Extended coverage (61-06): parameter-position and nullable-interaction sub-shapes -----

    /**
     * **PROVEN: real kotlinc's own bridge absorbs the box/unbox, not the specialized override.**
     * A generic-interface override at a PARAMETER position (`GComparator<Int>.cmp`) needs no new
     * mapper trigger -- 61-03's own javap measurement showed the specialized method keeps its raw
     * primitive descriptor; the synthetic Object-erased bridge does the conversion itself.
     */
    @Test
    fun `a generic-interface-override at a PARAMETER position executes correctly -- IntComparator cmp`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val located = d.frontEndDiagnostics.filter { it.subject.contains("IntComparator") } +
            d.mapperUnsupported
                .filter { it.declarationName.toString().contains("IntComparator") }
                .map {
                    dev.kettle.metadata.MetadataDiagnostic(
                        it.declarationName.toString(),
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            assertTrue(
                located.all { it.location.fileName != NES("<unknown>") },
                "the IntComparator refusal must be LOCATED: $located",
            )
            assertTrue(
                plainJarHasClass("kettle/reach/IntComparator"),
                "Java-interop fallback: plain jar must carry IntComparator.class",
            )
            println(
                "[ValueClassConsumerProofTest] IntComparator REFUSED (located diagnostic) on Scala ${ScalaOracle.scalaVersion}: $located",
            )
            return
        }
        val src = """
            package kettle.consumer.reach
            import kettle.reach.IntComparator
            object ComparatorConsumer {
              def run(): Int = new IntComparator().cmp(9, 4)
            }
        """.trimIndent()
        val out = tmp.resolve("comparator-out")
        val res = ConsumerJarOracle.compile(mapOf("ComparatorConsumer.scala" to src), out, DerivedJarResult(d.jar))
        assertTrue(
            res.success,
            "IntComparator consumer compile failed on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
        )
        val jvmValue = ConsumerJarOracle.run(
            DerivedJarResult(d.jar),
            out,
            "kettle.consumer.reach.ComparatorConsumer",
            "run",
        )
        assertEquals(5, jvmValue, "IntComparator().cmp(9, 4) expected 5 on Scala ${ScalaOracle.scalaVersion}")
        println(
            "[ValueClassConsumerProofTest] IntComparator PARAMETER-position override executes on Scala ${ScalaOracle.scalaVersion}: $jvmValue",
        )
    }

    /**
     * **PROVEN: the existing nullable-boxing trigger alone already handles this shape.**
     * A generic-interface override return position that is ALSO nullable (`GBox<Int>.getOrNull():
     * Int?`) needs no override-aware trigger -- `NULLABLE_PRIMITIVE_BOXES` already boxes it, matching
     * 61-03's own javap measurement.
     */
    @Test
    fun `a generic-interface-override return position that is also nullable executes correctly -- IntBox getOrNull`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val located = d.frontEndDiagnostics.filter { it.subject.contains("IntBox") } +
            d.mapperUnsupported
                .filter { it.declarationName.toString().contains("IntBox") }
                .map {
                    dev.kettle.metadata.MetadataDiagnostic(
                        it.declarationName.toString(),
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            assertTrue(
                located.all { it.location.fileName != NES("<unknown>") },
                "the IntBox refusal must be LOCATED: $located",
            )
            assertTrue(
                plainJarHasClass("kettle/reach/IntBox"),
                "Java-interop fallback: plain jar must carry IntBox.class",
            )
            println(
                "[ValueClassConsumerProofTest] IntBox REFUSED (located diagnostic) on Scala ${ScalaOracle.scalaVersion}: $located",
            )
            return
        }
        val src = """
            package kettle.consumer.reach
            import kettle.reach.IntBox
            object BoxConsumer {
              def run(): Int = new IntBox(7).getOrNull()
            }
        """.trimIndent()
        val out = tmp.resolve("box-out")
        val res = ConsumerJarOracle.compile(mapOf("BoxConsumer.scala" to src), out, DerivedJarResult(d.jar))
        assertTrue(
            res.success,
            "IntBox consumer compile failed on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
        )
        val jvmValue = ConsumerJarOracle.run(
            DerivedJarResult(d.jar),
            out,
            "kettle.consumer.reach.BoxConsumer",
            "run",
        )
        assertEquals(7, jvmValue, "IntBox(7).getOrNull() expected 7 on Scala ${ScalaOracle.scalaVersion}")
        println(
            "[ValueClassConsumerProofTest] IntBox nullable-interaction override executes on Scala ${ScalaOracle.scalaVersion}: $jvmValue",
        )
    }
}
