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

/**
 * **Criterion 4's substitution proof, with the REAL `kettle-consumer` `DerivedJarAssembler` (21-03), both
 * matrix legs.** Re-confirms `19-SPIKE-VERDICT.md` §1's MEASURED "original jar first on the classpath"
 * control -- the justification for Phase 23's dependency SUBSTITUTION delivery mechanism -- against the
 * production assembler this phase promoted, not Phase 19's throwaway helper.
 *
 * Four controls, all against the SAME source and the SAME two jars (the plain `dataEnumSealedFixture` jar
 * and its derived counterpart):
 *  - **A (the flip)**: original jar ONLY -> FAILS (no Scala `apply`/`copy` surface on a plain Kotlin class).
 *  - **B (substitution)**: derived jar ONLY -> succeeds and EXECUTES to a concrete value.
 *  - **C (order matters)**: `[original, derived]`, original FIRST -> fails the same way as A -- delivery must
 *    be substitution, never prepending.
 *  - **D (derived-first coexistence)**: `[derived, original]` -> succeeds AND real JVM execution returns the
 *    concrete value -- the derived jar's TASTY-attributed classes are what resolve even with the original
 *    transitively present.
 *
 * Every control asserts the MEASURED compiler text; per-leg wording differences are recorded, not
 * normalized (`19-SPIKE-VERDICT.md`'s own documented pattern).
 */
class DerivedJarSubstitutionTest {
    private val dataEnumSealedFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.dataEnumSealedFixture.jar")
                ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    // A real, already-on-the-test-classpath stdlib jar -- kotlin.Unit's own class file lives inside it, the
    // same "borrow a real class's own jar" trick 20-02/20-04/20-05/20-06/21-04's own tests already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * Drives the REAL `kettle-consumer` [DerivedJarAssembler] -- the production module promoted in 21-03,
     * never a throwaway helper -- over [dataEnumSealedFixtureJar], adapting its own `DerivedJar` result type
     * to [ConsumerJarOracle]'s [DerivedJarResult]. Mirrors 21-04's `DataEnumSealedProofTest.derived(tmp)`.
     */
    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("substitution-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        check(d.skipped.isEmpty()) { "runtime-backing skipped: ${d.skipped}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    private val moneySrc =
        """
        package kettle.consumer
        import kettle.dataenum.Money
        object MoneySubstitutionConsumer {
          def run(): Int = Money(3, "EUR").copy(amount = 5).amount
        }
        """.trimIndent()

    @Test
    fun `Control A -- the flip -- original jar alone fails to compile, no Scala apply-copy surface`(
        @TempDir tmp: Path,
    ) {
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("MoneySubstitutionConsumer.scala" to moneySrc),
                tmp.resolve("out-control-a"),
                classpath = listOf(dataEnumSealedFixtureJar),
            )
        assertFalse(
            result.success,
            "expected the ORIGINAL plain fixture jar alone to FAIL -Werror compilation " +
                "(no Scala apply/copy surface on a plain Kotlin class) on Scala ${ScalaOracle.scalaVersion}",
        )
        println(
            "[DerivedJarSubstitutionTest] Control A (${ScalaOracle.scalaVersion}) compiler output:\n${result.output}",
        )
    }

    @Test
    fun `Control B -- substitution -- derived jar alone compiles and executes`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val value =
            try {
                ConsumerJarOracle.assertRoundTrips(
                    mapOf("MoneySubstitutionConsumer.scala" to moneySrc),
                    tmp.resolve("out-control-b"),
                    derived,
                    "kettle.consumer.MoneySubstitutionConsumer",
                    "run",
                    5,
                )
            } catch (e: IllegalStateException) {
                throw AssertionError(
                    "Control B (substitution) FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                    e,
                )
            }
        assertEquals(
            5,
            value,
            "expected Money(3, \"EUR\").copy(amount = 5).amount == 5 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    @Test
    fun `Control C -- order matters -- original jar first fails the same way as Control A`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("MoneySubstitutionConsumer.scala" to moneySrc),
                tmp.resolve("out-control-c"),
                classpath = listOf(dataEnumSealedFixtureJar, derived.derivedJar),
            )
        assertFalse(
            result.success,
            "expected the derived jar to LOSE when the ORIGINAL jar precedes it on the classpath -- " +
                "delivery must be substitution, never prepending. Scala ${ScalaOracle.scalaVersion} output:\n${result.output}",
        )
        println(
            "[DerivedJarSubstitutionTest] Control C (${ScalaOracle.scalaVersion}) compiler output:\n${result.output}",
        )
    }

    @Test
    fun `Control D -- derived-first coexistence -- derived jar wins and executes even with the original transitively present`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val outDir = tmp.resolve("out-control-d")
        val compiled =
            ConsumerJarOracle.compileAgainst(
                mapOf("MoneySubstitutionConsumer.scala" to moneySrc),
                outDir,
                classpath = listOf(derived.derivedJar, dataEnumSealedFixtureJar),
            )
        assertTrue(
            compiled.success,
            "expected the derived jar to WIN when it precedes the original on the classpath -- Scala " +
                "${ScalaOracle.scalaVersion} output:\n${compiled.output}",
        )

        // The ORDER actually under test is the one actually executed.
        val value =
            ScalaOracle.invokeObjectMethod(
                classpath = listOf(outDir, derived.derivedJar, dataEnumSealedFixtureJar, kotlinStdlibJar),
                objectFqn = "kettle.consumer.MoneySubstitutionConsumer",
                methodName = "run",
            )
        assertEquals(
            5,
            value,
            "expected real JVM execution (derived jar's TASTY-attributed classes resolving even with the " +
                "original transitively present) to return 5 on Scala ${ScalaOracle.scalaVersion}, got: $value",
        )
    }
}
