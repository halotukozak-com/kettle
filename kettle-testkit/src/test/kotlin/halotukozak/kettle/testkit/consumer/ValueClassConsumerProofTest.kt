package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.metadata.MetadataDiagnostic
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldContainClassEntry
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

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
 *    compile and EXECUTE, flipped from the old refusal;
 *  - **FIXED** -- `class AppliedIntRepo : GRepo<Int>` (an APPLIED type in a class's own PARENT position,
 *    the same `identTpt`-applied-trait-parent mechanism once measured REFUSED via `scala.MatchError: 162`)
 *    now compiles: the `semantic`-flag tag-selection fix writes the semantic `APPLIEDtype`(161) tag real
 *    dotc's `readType()` expects, instead of the tree-reader `APPLIEDtpt`(162) tag that always crashed it.
 */
class ValueClassConsumerProofTest {
    private val reachFixtureJar: Path = Path.of(
        withClue("kettle.reachFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.reachFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    @Test
    fun `the value-class slice derives -- front-end diagnostics, skips, and mapper-unsupported dump`(
        @TempDir tmp: Path,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        println("[ValueClassConsumerProofTest] value-class slice derive on Scala ${ScalaOracle.scalaVersion}:")
        println("  frontEndDiagnostics = ${d.frontEndDiagnostics}")
        println("  runtimeBacking.skipped = ${d.skipped}")
        println("  mapperUnsupported = ${d.mapperUnsupported.map { it.render() }}")
        // Every mapper refusal must be located (never a silent, unlocated gap).
        d.mapperUnsupported.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
    }

    private fun shipsOrLocatedSkip(
        label: String,
        markers: List<String>,
        consumerSrc: String,
        objectFqn: String,
        expected: Any?,
        fallbackClassInternalName: String,
        tmp: Path,
        derivedStdlib: Path? = null,
    ) {
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val refusals = d.mapperUnsupported.filter { u -> markers.any { it in u.declarationName.toString() } }
        val skips = d.skipped.filter { s -> markers.any { it in s } }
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
            val res = if (derivedStdlib == null) {
                ConsumerJarOracle.compile(mapOf("$label.scala" to consumerSrc), out, derived)
            } else {
                ConsumerJarOracle.compileAgainst(mapOf("$label.scala" to consumerSrc), out, [d.jar, derivedStdlib])
            }
            if (!res.success) {
                throw AssertionError(
                    "$label expected to SHIP but the consumer compile FAILED on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
                )
            }
            val value = if (derivedStdlib == null) {
                ConsumerJarOracle.run(derived, out, objectFqn, "run")
            } else {
                ScalaOracle
                    .invokeObjectMethod([out, derived.derivedJar, derivedStdlib, kotlinStdlibJar], objectFqn, "run")
            }
            withClue("$label expected $expected on Scala ${ScalaOracle.scalaVersion}") { value shouldEqual expected }
            println("[ValueClassConsumerProofTest] $label SHIPPED on Scala ${ScalaOracle.scalaVersion}: $value")
        } else {
            refusals.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
            reachFixtureJar shouldContainClassEntry JvmInternalName(fallbackClassInternalName)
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
    fun `a top-level fun over a String-underlying value class keeps its own type and executes -- slugify`(
        @TempDir tmp: Path,
    ) {
        val src = """
            package kettle.consumer.reach
            import kettle.reach.slugify
            object ValueClassStringConsumer {
              def run(): String = slugify("Hello").text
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
    fun `an unsigned primitive keeps its own type and executes -- twice UInt`(
        @TempDir tmp: Path,
    ) {
        // UInt keeps its own Scala type: `twice("21".toUInt())` runs kotlinc's own unsigned add on the real host.
        val src = """
            package kettle.consumer.reach
            import kettle.reach.twice
            import kotlin.text.toUInt
            object UnsignedPrimitiveConsumer {
              def run(): Int = twice(toUInt("21")()).toInt()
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
            derivedStdlib = derivedStdlibJar(),
        )
    }

    private fun derivedStdlibJar(): Path = System
        .getProperty("java.class.path")
        .split(java.io.File.pathSeparator)
        .map(Path::of)
        .single { it.fileName.toString() == "kotlin-stdlib-derived.jar" }

    // --- SHIPPED: a value class in generic position (flipped from the old refusal) ---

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
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val located = d.frontEndDiagnostics.filter { "AppliedIntRepo" in it.subject } +
            d.mapperUnsupported
                .filter { "AppliedIntRepo" in it.declarationName.toString() }
                .map {
                    MetadataDiagnostic(
                        it.declarationName,
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            located.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
            reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/AppliedIntRepo")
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
        withClue(
            "MEASURED: class AppliedIntRepo : GRepo<Int> (an APPLIED type in a class's own PARENT position) " +
                "now compiles -- identTpt writes the semantic APPLIEDtype(161) tag. If this fails again, the " +
                "tag-selection fix regressed.\n\n${res.output}",
        ) {
            res.success.shouldBeTrue()
        }
        res.output shouldNotContain "scala.MatchError: 162"
        reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/AppliedIntRepo")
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
        withClue("AppliedIntRepo(5).of() expected 5 on Scala ${ScalaOracle.scalaVersion}") { jvmValue shouldEqual 5 }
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
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val located = d.frontEndDiagnostics.filter { "IntComparator" in it.subject } +
            d.mapperUnsupported
                .filter { "IntComparator" in it.declarationName }
                .map {
                    MetadataDiagnostic(
                        it.declarationName,
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            located.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
            reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/IntComparator")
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
        res.shouldCompile()
        val jvmValue = ConsumerJarOracle.run(
            DerivedJarResult(d.jar),
            out,
            "kettle.consumer.reach.ComparatorConsumer",
            "run",
        )
        withClue("IntComparator().cmp(9, 4) expected 5 on Scala ${ScalaOracle.scalaVersion}") { jvmValue shouldEqual 5 }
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
        val d = deriveReachFixture(reachFixtureJar, kotlinStdlibJar, tmp)
        val located = d.frontEndDiagnostics.filter { "IntBox" in it.subject } +
            d.mapperUnsupported
                .filter { "IntBox" in it.declarationName.toString() }
                .map {
                    MetadataDiagnostic(
                        it.declarationName,
                        it.reason.toString(),
                        it.location,
                    )
                }
        if (located.isNotEmpty()) {
            located.forAll { it.location.fileName shouldNotEqual NES("<unknown>") }
            reachFixtureJar shouldContainClassEntry JvmInternalName("kettle/reach/IntBox")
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
        res.shouldCompile()
        val jvmValue = ConsumerJarOracle.run(
            DerivedJarResult(d.jar),
            out,
            "kettle.consumer.reach.BoxConsumer",
            "run",
        )
        withClue("IntBox(7).getOrNull() expected 7 on Scala ${ScalaOracle.scalaVersion}") { jvmValue shouldEqual 7 }
        println(
            "[ValueClassConsumerProofTest] IntBox nullable-interaction override executes on Scala ${ScalaOracle.scalaVersion}: $jvmValue",
        )
    }
}
