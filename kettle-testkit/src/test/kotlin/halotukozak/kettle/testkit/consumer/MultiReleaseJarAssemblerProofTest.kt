package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCarryTastyAttribute
import halotukozak.kettle.testkit.testing.shouldCarryTastyUuid
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * **The multi-release-jar half's rung-3 evidence, both legs.** Drives the REAL `kettle-consumer` production
 * [DerivedJarAssembler] over the toy multi-release fixture jar (`kettle.mrjar.Coupon`
 * base + a byte-for-byte API-identical `META-INF/versions/9/kettle/mrjar/Coupon.class`, `Multi-Release: true`)
 * and proves:
 *  - the derived MRJAR assembles with zero front-end diagnostics and zero runtime-backing skips;
 *  - a real Scala 3 consumer compiles `-Werror` and a real JVM EXECUTES `Coupon("SAVE10").codeLength()` to
 *    `6`, both matrix legs, run strictly sequentially -- on this project's JDK 21 toolchain the
 *    `META-INF/versions/9/` copy (NOT the base) is the one a real JVM resolves (JEP 238), so this execution
 *    naturally exercises the versioned copy and proves it is correctly TASTY-attributed;
 *  - reading the FINAL derived jar's real ZIP bytes (not the work dir), BOTH `kettle/mrjar/Coupon.class`
 *    and `META-INF/versions/9/kettle/mrjar/Coupon.class` carry a TASTY attribute with the IDENTICAL 16-byte
 *    UUID, and the manifest still carries `Multi-Release: true`.
 *
 * Lives in `kettle-testkit/src/test` (package `halotukozak.kettle.testkit.consumer`), like every other Phase
 * 20/21/22 rung-3 proof -- `ConsumerJarOracle` + the `-PscalaTestVersion` Scala-matrix wiring live only
 * here, and `kettle-consumer` must not depend on `kettle-testkit`.
 */
class MultiReleaseJarAssemblerProofTest {
    private val mrjarFixtureJar: Path = Path.of(
        withClue("kettle.mrjarFixture.jar is not set -- the test task must inject the MRJAR fixture jar") {
            System.getProperty("kettle.mrjarFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    private val baseEntry = "kettle/mrjar/Coupon.class"
    private val versionedEntry = "META-INF/versions/9/kettle/mrjar/Coupon.class"

    private fun derived(tmp: Path): DerivedJarResult {
        val d = DerivedJarAssembler.assemble(
            plainJar = mrjarFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("mrjar-derived.jar"),
        )
        withClue({ "front-end diagnostics: ${d.frontEndDiagnostics}" }) { d.frontEndDiagnostics.shouldBeEmpty() }
        return DerivedJarResult(d.jar, d.skipped)
    }

    private fun entryBytes(jar: Path, name: String): ByteArray =
        withClue({ "$name not found in $jar" }) { ZipFile(jar.toFile()).getBytes(name).shouldNotBeNull() }

    @Test
    fun `the derived MRJAR assembles with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = mrjarFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        d.frontEndDiagnostics.shouldBeEmpty()
        d.skipped.shouldBeEmpty()

        println("[MultiReleaseJarAssemblerProofTest] Scala ${ScalaOracle.scalaVersion}")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
        println("  multiReleaseVersionedCopies=${d.multiReleaseVersionedCopies}")
    }

    @Test
    fun `the versioned Coupon copy resolves and executes on a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer
            import kettle.mrjar.Coupon
            object CouponConsumer {
              def run(): Int = Coupon("SAVE10").codeLength()
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("CouponConsumer.scala" to src),
                tmp.resolve("out-coupon"),
                derived,
                "kettle.consumer.CouponConsumer",
                "run",
                6,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "MultiReleaseJarAssemblerProofTest Coupon round-trip FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue("expected Coupon(\"SAVE10\").codeLength() == 6 on Scala ${ScalaOracle.scalaVersion}") {
            value shouldBe 6
        }
    }

    @Test
    fun `both Coupon copies in the final derived jar carry the same TASTY UUID and Multi-Release survives`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val jar = derived.derivedJar

        val names = ZipFile(jar.toFile()).names
        names shouldContain baseEntry
        names shouldContain versionedEntry

        val baseTastyBytes = entryBytes(jar, "kettle/mrjar/Coupon.tasty")
        val wantUuid = TastyAttributionPass.uuidOf(baseTastyBytes).toList()

        val baseClass = entryBytes(jar, baseEntry)
        val versionedClass = entryBytes(jar, versionedEntry)
        baseClass shouldCarryTastyAttribute baseEntry
        versionedClass shouldCarryTastyAttribute versionedEntry
        baseClass.shouldCarryTastyUuid(wantUuid, baseEntry)
        versionedClass.shouldCarryTastyUuid(wantUuid, versionedEntry)

        val manifest = ZipFile(jar.toFile()).getBytes("META-INF/MANIFEST.MF").shouldNotBeNull().toString(Charsets.UTF_8)
        manifest shouldContain Regex("""(?im)^Multi-Release:\s*true\s*$""")

        // Recorded verbatim for the SUMMARY, per leg.
        println(
            "[MultiReleaseJarAssemblerProofTest] Scala ${ScalaOracle.scalaVersion} -- base/versioned TASTY UUID bytes = $wantUuid",
        )
    }
}
