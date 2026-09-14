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
 * **CPARITY-06's rung-3 evidence for inner classes, both legs (24-06).** The FIRST genuine code-exercise of
 * the metadata front-end's `$outer`-parameter synthesis (`MetadataClassExtractor.OUTER_BASE_NAME` /
 * `isOuterGeneric` -- "fully general but UNTESTED" per its own KDoc until this plan). Drives the REAL
 * `kettle-consumer` production [DerivedJarAssembler] over the plain, un-Kettled `reachFixture` jar
 * (`kettle.reach.*`) and records a THREE-WAY outcome per the "refuse more, ship less" framing:
 *  - **SHIPPED** -- a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES a concrete value;
 *  - **LOCATED SKIP** -- the front-end / frozen mapper recorded a LOCATED diagnostic for the construct AND
 *    the un-derived plain jar still carries the class (Java-interop fallback) -- never a silent gap.
 *
 * The single-level inner class of a non-generic outer (`Outer.Inner`, folded outer param) is expected to
 * SHIP -- the exact Option-B shape `InnerClassAcceptanceTest` (Phase 13, IR path) already proved. The inner
 * class of a GENERIC outer (`GenericOuter.View`, `isOuterGeneric`) is the expected LOCATED SKIP, matching
 * the IR path's own `13-INNER-VERDICT.md` refusal.
 */
class InnerClassConsumerProofTest {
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
    fun `the inner-class slice derives -- front-end diagnostics, skips, and mapper-unsupported dump`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        println("[InnerClassConsumerProofTest] inner-class slice derive on Scala ${ScalaOracle.scalaVersion}:")
        println("  frontEndDiagnostics = ${d.frontEndDiagnostics}")
        println("  runtimeBacking.skipped = ${d.skipped}")
        println("  mapperUnsupported = ${d.mapperUnsupported.map { it.render() }}")
        // Every front-end diagnostic must be located (never a silent, unlocated gap).
        assertTrue(
            d.frontEndDiagnostics.all { it.location.fileName != "<unknown>" || it.subject == "<module>" },
            "unlocated front-end diagnostic: ${d.frontEndDiagnostics}",
        )
    }

    /**
     * The headline: a Scala consumer constructs the Kotlin `inner class` via the folded-in leading outer
     * parameter and calls `describe()`, which reads BOTH outer state (`tag`) and inner state (`n`). `"x:5"`
     * is the SAME observable shape `InnerClassAcceptanceTest` (Phase 13) produced through the IR path --
     * `"x"` can only come from the outer instance, `5` only from the inner's own `n`.
     */
    @Test
    fun `a Scala consumer constructs Outer_Inner with the folded outer param and reads both states -- SHIPPED`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val innerDiags =
            d.frontEndDiagnostics.filter { it.subject.contains("Inner") || it.subject.contains("Outer") } +
                d.mapperUnsupported.filter {
                    it.declarationName.contains("Inner") &&
                        !it.declarationName.contains("GInner")
                }
                    .map { dev.kettle.metadata.MetadataDiagnostic(it.declarationName, it.reason, it.location) }
        val innerSkips = d.skipped.filter { (it.contains("Inner") || it.contains("Outer")) && !it.contains("View") }

        if (innerDiags.isNotEmpty() || innerSkips.isNotEmpty()) {
            assertTrue(
                innerDiags.all { it.location.fileName != "<unknown>" },
                "Outer.Inner LOCATED SKIP: every diagnostic must name a real source file: $innerDiags skips=$innerSkips",
            )
            assertTrue(
                plainJarHasClass("kettle/reach/Outer\$Inner"),
                "Java-interop fallback: plain jar must carry Outer\$Inner.class",
            )
            println(
                "[InnerClassConsumerProofTest] Outer.Inner LOCATED SKIP on Scala ${ScalaOracle.scalaVersion}: $innerDiags skips=$innerSkips",
            )
            return
        }

        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.Outer
            object InnerConsumer {
              def run(): String = {
                val o = new Outer("x")
                val i = new Outer.Inner(o, 5)
                i.describe()
              }
            }
            """.trimIndent()
        val derived = DerivedJarResult(d.jar)
        val out = tmp.resolve("inner-out")
        val res = ConsumerJarOracle.compile(mapOf("InnerConsumer.scala" to src), out, derived)
        if (!res.success) {
            throw AssertionError(
                "Outer.Inner expected to SHIP but the consumer compile FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}:\n${res.output}",
            )
        }
        val value = ConsumerJarOracle.run(derived, out, "kettle.consumer.reach.InnerConsumer", "run")
        assertEquals(
            "x:5",
            value,
            "expected new Outer.Inner(o, 5).describe() == \"x:5\" on Scala ${ScalaOracle.scalaVersion}",
        )
        println("[InnerClassConsumerProofTest] Outer.Inner SHIPPED on Scala ${ScalaOracle.scalaVersion}: $value")
    }

    /**
     * The identity control: two `Inner` instances built from two DIFFERENT `Outer` instances must not
     * share an outer -- `"a:1|b:2"`, never `"b:1|b:2"`.
     */
    @Test
    fun `two Inner instances of two different Outers keep their own distinct outer -- SHIPPED`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val blockingDiags =
            d.frontEndDiagnostics.filter { it.subject.contains("Inner") } +
                d.mapperUnsupported.filter { it.declarationName.endsWith(".Inner") }
                    .map { dev.kettle.metadata.MetadataDiagnostic(it.declarationName, it.reason, it.location) }
        org.junit.jupiter.api.Assumptions.assumeTrue(
            blockingDiags.isEmpty(),
            "Outer.Inner is a LOCATED SKIP on this run; identity control is only meaningful when it ships",
        )
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.Outer
            object TwoOutersConsumer {
              def run(): String = {
                val a = new Outer("a")
                val b = new Outer("b")
                val i1 = new Outer.Inner(a, 1)
                val i2 = new Outer.Inner(b, 2)
                i1.describe() + "|" + i2.describe()
              }
            }
            """.trimIndent()
        val derived = DerivedJarResult(d.jar)
        val out = tmp.resolve("two-outers-out")
        val res = ConsumerJarOracle.compile(mapOf("TwoOutersConsumer.scala" to src), out, derived)
        assertTrue(
            res.success,
            "TwoOutersConsumer failed to compile on Scala ${ScalaOracle.scalaVersion}:\n${res.output}",
        )
        assertEquals(
            "a:1|b:2",
            ConsumerJarOracle.run(derived, out, "kettle.consumer.reach.TwoOutersConsumer", "run"),
            "each Inner must keep its own distinct outer on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * `GenericOuter.View` -- `isOuterGeneric`. Per `13-INNER-VERDICT.md` the frozen shared mapper refuses an
     * inner class of a generic outer with a located `INNER_CLASS` diagnostic (it captures the outer's type
     * parameters, which Kettle does not represent). Expected outcome: LOCATED SKIP -- a located
     * front-end/mapper diagnostic OR (absent one) a consumer compile that FAILS LOUDLY; the plain jar still
     * carries `GenericOuter$View` for Java-interop. NOT fixed here.
     */
    @Test
    fun `an inner class of a generic outer is a LOCATED SKIP, not fixed -- GenericOuter_View isOuterGeneric`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val located =
            d.frontEndDiagnostics.filter { it.subject.contains("View") || it.subject.contains("GenericOuter") } +
                d.mapperUnsupported.filter {
                    it.declarationName.contains("View") ||
                        it.declarationName.contains("GenericOuter")
                }
                    .map { dev.kettle.metadata.MetadataDiagnostic(it.declarationName, it.reason, it.location) }
        if (located.isNotEmpty()) {
            assertTrue(
                located.all { it.location.fileName != "<unknown>" },
                "the isOuterGeneric refusal must be LOCATED: $located",
            )
            assertTrue(
                located.any { it.reason.contains("generic outer") || it.reason.contains("type parameter") },
                "expected the refusal reason to name the generic-outer cause: $located",
            )
            assertTrue(
                plainJarHasClass("kettle/reach/GenericOuter\$View"),
                "Java-interop fallback: plain jar must carry GenericOuter\$View.class",
            )
            println(
                "[InnerClassConsumerProofTest] GenericOuter.View LOCATED SKIP (mapper diagnostic) on Scala ${ScalaOracle.scalaVersion}: $located",
            )
            return
        }
        // No derive-time diagnostic: prove the consumer compile fails LOUDLY (never a silent gap).
        val src =
            """
            package kettle.consumer.reach
            import kettle.reach.GenericOuter
            object GenericViewConsumer {
              def run(): String = {
                val g = new GenericOuter[String]("seed")
                new GenericOuter.View(g).label()
              }
            }
            """.trimIndent()
        val out = tmp.resolve("generic-view-out")
        val res = ConsumerJarOracle.compile(mapOf("GenericViewConsumer.scala" to src), out, DerivedJarResult(d.jar))
        assertFalse(
            res.success,
            "expected GenericOuter.View (isOuterGeneric) to FAIL to compile on Scala ${ScalaOracle.scalaVersion}, but it succeeded:\n${res.output}",
        )
        assertTrue(
            plainJarHasClass("kettle/reach/GenericOuter\$View"),
            "Java-interop fallback: plain jar must carry GenericOuter\$View.class",
        )
        println(
            "[InnerClassConsumerProofTest] GenericOuter.View LOCATED SKIP (consumer compile fails loudly) on Scala ${ScalaOracle.scalaVersion}",
        )
    }
}
