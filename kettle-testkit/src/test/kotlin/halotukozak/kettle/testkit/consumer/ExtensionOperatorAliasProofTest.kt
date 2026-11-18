package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.ZipFile
import halotukozak.kettle.util.sha256
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **The operator-alias rung-3 close for the extension-operator clause.** Drives the REAL `kettle-consumer`
 * production [DerivedJarAssembler] over the `extContextFixture` jar and proves, on BOTH Scala 3 matrix
 * legs, that:
 *  1. `(Point(1, 1) + Point(2, 2)).x == 3` -- the symbolic extension-operator form -- executes via
 *     [ConsumerJarOracle.assertRoundTrips] (never `.compile(...).success` alone).
 *  2. The dependency jar's own real, kotlinc-compiled classes carrying the `plus`/`doubled` methods
 *     (`kettle/extctx/PointKt.class`, `kettle/extctx/WeighingKt.class`) are BYTE-IDENTICAL, by SHA-256,
 *     before and after assembly -- the operator alias landed ENTIRELY on the Kettle-authored
 *     `Point$package$` facade class (a genuinely NEW class entry, absent from the original jar), never a
 *     patched copy of the real ones. `kettle/extctx/Point.class`/`kettle/extctx/Logger.class` are the ONLY
 *     two real classes this fixture family ever gives a genuine TASTY-attribute patch (measured by
 *     `TastyAttributionPass.Report`: `patched=[Logger.class, Point.class]`) and are excluded from this
 *     specific check by name.
 *  3. `derived.skipped` is empty.
 *
 * `ExtensionContextParamProofTest`'s own former negative control (`p1 + p2` expected to FAIL) is updated in
 * place, not superseded by a second test class -- see that file's own test 5.
 */
class ExtensionOperatorAliasProofTest {
    private val extContextFixtureJar: Path = Path.of(
        withClue("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.extContextFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    /** Reused verbatim from `ExtensionContextParamProofTest` (22-01) -- see that file's own KDoc. */
    private fun derived(tmp: Path): DerivedJarResult {
        val d = DerivedJarAssembler.assemble(
            plainJar = extContextFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("ext-context-operator-derived.jar"),
        )
        withClue({ "front-end diagnostics: ${d.frontEndDiagnostics}" }) { d.frontEndDiagnostics.shouldBeEmpty() }
        return DerivedJarResult(d.jar, d.skipped)
    }

    private fun entryNames(jar: Path): Set<String> = ZipFile(jar.toFile()).files().names

    @Test
    fun `p1 + p2 resolves and executes via the real derived jar -- empty skip list`(
        @TempDir tmp: Path,
    ) {
        val derivedResult = derived(tmp)
        derivedResult.skipped.shouldBeEmpty()

        val src = """
            package kettle.consumer
            import kettle.extctx.Point
            import kettle.extctx.+
            object OperatorAliasPlusConsumer {
              def run(): Int = (Point(1, 1) + Point(2, 2)).x
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("OperatorAliasPlusConsumer.scala" to src),
                tmp.resolve("out-operator-alias-plus"),
                derivedResult,
                "kettle.consumer.OperatorAliasPlusConsumer",
                "run",
                3,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ExtensionOperatorAliasProofTest (Point(1,1) + Point(2,2)).x FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue("expected (Point(1, 1) + Point(2, 2)).x == 3 on Scala ${ScalaOracle.scalaVersion}") {
            value shouldEqual 3
        }
        println(
            "[ExtensionOperatorAliasProofTest] leg=${ScalaOracle.scalaVersion} " +
                "(Point(1,1) + Point(2,2)).x = $value, derived.skipped=${derivedResult.skipped}",
        )
    }

    /**
     * The never-mutated guarantee: every real, kotlinc-compiled class this fixture's operator alias could
     * possibly have needed to patch directly (`PointKt.class`/`WeighingKt.class` -- the classes that
     * literally declare the `plus`/`doubled`/`weight` methods) is byte-for-byte IDENTICAL, by SHA-256, in
     * the derived jar vs. the original `extContextFixtureJar`. `Point.class`/`Logger.class` are the ONLY two
     * real classes this fixture family gives a genuine TASTY-attribute patch (22-01's own measured
     * `TastyAttributionPass.Report`) and are excluded from this specific byte-equality check by name -- the
     * operator alias itself landed entirely on `Point$package$.class`, a genuinely NEW class entry absent
     * from the original jar altogether (confirmed by [entryNames] below).
     */
    @Test
    fun `PointKt class and WeighingKt class -- the real hosts of plus doubled weight -- are byte-unchanged`(
        @TempDir tmp: Path,
    ) {
        val derivedResult = derived(tmp)
        val neverPatched = ["kettle/extctx/PointKt.class", "kettle/extctx/WeighingKt.class"]
        val excludedByName = ["kettle/extctx/Point.class", "kettle/extctx/Logger.class"]

        for (name in neverPatched) {
            val before = withClue("$name missing from the original fixture jar") {
                entryBytes(extContextFixtureJar, name).shouldNotBeNull()
            }
            val after = withClue("$name missing from the derived jar") {
                entryBytes(derivedResult.derivedJar, name).shouldNotBeNull()
            }
            val beforeDigest = sha256(before)
            val afterDigest = sha256(after)
            withClue(
                "$name must be byte-unchanged (SHA-256) -- the operator alias must never mutate the real host class",
            ) {
                afterDigest shouldEqual beforeDigest
            }
            println(
                "[ExtensionOperatorAliasProofTest] leg=${ScalaOracle.scalaVersion} $name SHA-256 before=$beforeDigest after=$afterDigest",
            )
        }

        // The new alias landed on a genuinely NEW class entry, not present in the original jar at all.
        val originalNames = entryNames(extContextFixtureJar)
        originalNames shouldNotContain "kettle/extctx/Point\$package\$.class"
        entryNames(derivedResult.derivedJar) shouldContain "kettle/extctx/Point\$package\$.class"

        // Excluded-by-name classes are still present (never dropped), just not asserted byte-identical here.
        excludedByName.forAll { name -> entryBytes(derivedResult.derivedJar, name).shouldNotBeNull() }
    }
}
