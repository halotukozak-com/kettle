package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **The signed-jar half's rung-3 evidence, both legs.** Drives the REAL `kettle-consumer` production
 * [DerivedJarAssembler] over a real, `jarsigner`-produced self-signed dependency jar (with
 * `META-INF/KETTLE-T.SF` + `META-INF/KETTLE-T.RSA` + `SHA-384-Digest` manifest attrs) and proves:
 *  - the assembly succeeds with zero front-end diagnostics and zero runtime-backing skips;
 *  - a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES `Ticket(1, "gold").label.length`
 *    to `4`, both matrix legs (3.3.8 and 3.8.4), run strictly sequentially;
 *  - every signature artifact (`.SF`/`.RSA`/`.DSA`/`.EC`) is stripped from the FINAL re-jarred derived jar,
 *    not merely from the work dir.
 *
 * Lives in `kettle-testkit/src/test` (package `halotukozak.kettle.testkit.consumer`), like every other Phase
 * 20/21/22 rung-3 proof -- `ConsumerJarOracle` + the `-PscalaTestVersion` Scala-matrix wiring live only
 * here, and `kettle-consumer` must not depend on `kettle-testkit`.
 */
class SignedJarAssemblerProofTest {
    private val signedFixtureJar: Path = Path.of(
        withClue(
            "kettle.signedFixture.signedJar.jar is not set -- the test task must inject the signed fixture jar",
        ) {
            System.getProperty("kettle.signedFixture.signedJar.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    private val signatureEntry = Regex("""^META-INF/[^/]+\.(SF|RSA|DSA|EC)$""")

    private fun derived(tmp: Path): DerivedJarResult {
        val d = DerivedJarAssembler.assemble(
            plainJar = signedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("signed-derived.jar"),
        )
        withClue({ "front-end diagnostics: ${d.frontEndDiagnostics}" }) { d.frontEndDiagnostics.shouldBeEmpty() }
        return DerivedJarResult(d.jar, d.skipped)
    }

    @Test
    fun `a real signed dependency jar assembles with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = signedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        d.frontEndDiagnostics.shouldBeEmpty()
        d.skipped.shouldBeEmpty()

        println("[SignedJarAssemblerProofTest] TastyAttributionPass.Report for the signed fixture:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }

    @Test
    fun `the signed jar resolves and executes on a real Scala 3 consumer -- Ticket`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer
            import kettle.signed.Ticket
            object TicketConsumer {
              def run(): Int = {
                val t = Ticket(1, "gold")
                val u = t.copy(label = "silver")
                t.label.length
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("TicketConsumer.scala" to src),
                tmp.resolve("out-ticket"),
                derived,
                "kettle.consumer.TicketConsumer",
                "run",
                4,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "SignedJarAssemblerProofTest Ticket round-trip FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue("expected Ticket(1, \"gold\").label.length == 4 on Scala ${ScalaOracle.scalaVersion}") {
            value shouldBe 4
        }
    }

    @Test
    fun `no signature file survives into the final re-jarred derived jar`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val entries = ZipFile(derived.derivedJar.toFile()).use { zip ->
            zip.names
        }
        val survivors = entries.filter { signatureEntry.matches(it) }
        // Recorded verbatim for the SUMMARY, per leg.
        println("[SignedJarAssemblerProofTest] derived jar entries on Scala ${ScalaOracle.scalaVersion}: $entries")
        survivors.shouldBeEmpty()
    }
}
