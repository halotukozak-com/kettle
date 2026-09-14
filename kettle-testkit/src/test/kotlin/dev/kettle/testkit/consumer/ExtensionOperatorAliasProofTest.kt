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
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * **22-02's own rung-3 close for CPARITY-04's operator-alias clause.** Drives the REAL `kettle-consumer`
 * production [DerivedJarAssembler] over the 22-01 `extContextFixture` jar and proves, on BOTH Scala 3 matrix
 * legs, that:
 *  1. `(Point(1, 1) + Point(2, 2)).x == 3` -- the symbolic extension-operator form 22-01 recorded as a
 *     MEASURED GAP and 22-02 (Tasks 1/2) closed -- executes via [ConsumerJarOracle.assertRoundTrips] (never
 *     `.compile(...).success` alone).
 *  2. The dependency jar's own real, kotlinc-compiled classes carrying the `plus`/`doubled` methods
 *     (`kettle/extctx/PointKt.class`, `kettle/extctx/WeighingKt.class`) are BYTE-IDENTICAL, by SHA-256,
 *     before and after assembly -- the operator alias landed ENTIRELY on the Kettle-authored
 *     `Point$package$` facade class (a genuinely NEW class entry, absent from the original jar), never a
 *     patched copy of the real ones. `kettle/extctx/Point.class`/`kettle/extctx/Logger.class` are the ONLY
 *     two real classes this fixture family ever gives a genuine TASTY-attribute patch (measured by 22-01's
 *     own `TastyAttributionPass.Report`: `patched=[Logger.class, Point.class]`) and are excluded from this
 *     specific check by name, exactly as this plan's own acceptance bar allows.
 *  3. `derived.skipped` is empty (DJAR-02's bar, extended to this construct).
 *
 * `ExtensionContextParamProofTest`'s own former negative control (`p1 + p2` expected to FAIL) is updated in
 * place, not superseded by a second test class -- see that file's own test 5.
 */
class ExtensionOperatorAliasProofTest {
    private val extContextFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.extContextFixture.jar")
                ?: error("kettle.extContextFixture.jar is not set -- the test task must inject the fixture jar"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /** Reused verbatim from `ExtensionContextParamProofTest` (22-01) -- see that file's own KDoc. */
    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = extContextFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("ext-context-operator-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun entryBytes(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { it.readBytes() }
    }

    private fun entryNames(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
        zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toSet()
    }

    @Test
    fun `p1 + p2 resolves and executes via the real derived jar -- empty skip list`(
        @TempDir tmp: Path,
    ) {
        val derivedResult = derived(tmp)
        assertTrue(
            derivedResult.skipped.isEmpty(),
            "expected zero runtime-backing skips, got: ${derivedResult.skipped}",
        )

        val src =
            """
            package kettle.consumer
            import kettle.extctx.Point
            import kettle.extctx.+
            object OperatorAliasPlusConsumer {
              def run(): Int = (Point(1, 1) + Point(2, 2)).x
            }
            """.trimIndent()
        val value =
            try {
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
        assertEquals(3, value, "expected (Point(1, 1) + Point(2, 2)).x == 3 on Scala ${ScalaOracle.scalaVersion}")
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
        val neverPatched = listOf("kettle/extctx/PointKt.class", "kettle/extctx/WeighingKt.class")
        val excludedByName = setOf("kettle/extctx/Point.class", "kettle/extctx/Logger.class")

        for (name in neverPatched) {
            val before =
                requireNotNull(entryBytes(extContextFixtureJar, name)) { "$name missing from the original fixture jar" }
            val after =
                requireNotNull(entryBytes(derivedResult.derivedJar, name)) { "$name missing from the derived jar" }
            val beforeDigest = sha256(before)
            val afterDigest = sha256(after)
            assertEquals(
                beforeDigest,
                afterDigest,
                "$name must be byte-unchanged (SHA-256) -- the operator alias must never mutate the real host class",
            )
            println(
                "[ExtensionOperatorAliasProofTest] leg=${ScalaOracle.scalaVersion} $name SHA-256 before=$beforeDigest after=$afterDigest",
            )
        }

        // The new alias landed on a genuinely NEW class entry, not present in the original jar at all.
        val originalNames = entryNames(extContextFixtureJar)
        assertTrue(
            "kettle/extctx/Point\$package\$.class" !in originalNames,
            "sanity: the facade class must be Kettle-authored, absent from the ORIGINAL jar",
        )
        assertTrue(
            "kettle/extctx/Point\$package\$.class" in entryNames(derivedResult.derivedJar),
            "the facade class carrying the new alias forwarder must exist in the DERIVED jar",
        )

        // Excluded-by-name classes are still present (never dropped), just not asserted byte-identical here.
        for (name in excludedByName) {
            assertTrue(
                entryBytes(derivedResult.derivedJar, name) != null,
                "$name unexpectedly missing from the derived jar",
            )
        }
    }
}
