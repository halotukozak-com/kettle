package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * **DJAR-04 (MRJAR half) rung-3 evidence, both legs.** Drives the REAL `kettle-consumer` production
 * [DerivedJarAssembler] over the toy multi-release fixture jar (this plan's Task 1: `kettle.mrjar.Coupon`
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
 * Lives in `kettle-testkit/src/test` (package `dev.kettle.testkit.consumer`), like every other Phase
 * 20/21/22 rung-3 proof -- `ConsumerJarOracle` + the `-PscalaTestVersion` Scala-matrix wiring live only
 * here, and `kettle-consumer` must not depend on `kettle-testkit`.
 */
class MultiReleaseJarAssemblerProofTest {
    private val mrjarFixtureJar: Path =
        Path.of(
            System.getProperty("kettle.mrjarFixture.jar")
                ?: error("kettle.mrjarFixture.jar is not set -- the test task must inject the MRJAR fixture jar"),
        )

    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    private val baseEntry = "kettle/mrjar/Coupon.class"
    private val versionedEntry = "META-INF/versions/9/kettle/mrjar/Coupon.class"

    private fun derived(tmp: Path): DerivedJarResult {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = mrjarFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("mrjar-derived.jar"),
            )
        check(d.frontEndDiagnostics.isEmpty()) { "front-end diagnostics: ${d.frontEndDiagnostics}" }
        return DerivedJarResult(d.jar, d.skipped)
    }

    private fun entryBytes(jar: Path, name: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: error("$name not found in $jar")
        zip.getInputStream(entry).use { it.readBytes() }
    }

    private fun uuidIn(haystack: ByteArray, needle: List<Byte>): Boolean =
        (0..haystack.size - needle.size).any { s -> haystack.toList().subList(s, s + needle.size) == needle }

    @Test
    fun `the derived MRJAR assembles with zero front-end diagnostics and zero runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = mrjarFixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp,
                outJar = tmp.resolve("derived.jar"),
            )
        assertTrue(
            d.frontEndDiagnostics.isEmpty(),
            "expected zero front-end diagnostics, got: ${d.frontEndDiagnostics}",
        )
        assertTrue(d.skipped.isEmpty(), "expected zero runtime-backing skips, got: ${d.skipped}")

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
        val src =
            """
            package kettle.consumer
            import kettle.mrjar.Coupon
            object CouponConsumer {
              def run(): Int = Coupon("SAVE10").codeLength()
            }
            """.trimIndent()
        val value =
            try {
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
        assertEquals(6, value, "expected Coupon(\"SAVE10\").codeLength() == 6 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `both Coupon copies in the final derived jar carry the same TASTY UUID and Multi-Release survives`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val jar = derived.derivedJar

        val names = ZipFile(jar.toFile()).use { zip -> zip.entries().asSequence().map { it.name }.toSet() }
        assertTrue(baseEntry in names, "missing $baseEntry in the derived jar: $names")
        assertTrue(versionedEntry in names, "missing $versionedEntry in the derived jar: $names")

        val baseTastyBytes = entryBytes(jar, "kettle/mrjar/Coupon.tasty")
        val wantUuid = TastyAttributionPass.uuidOf(baseTastyBytes).toList()

        val baseClass = entryBytes(jar, baseEntry)
        val versionedClass = entryBytes(jar, versionedEntry)
        assertTrue(
            String(baseClass, Charsets.ISO_8859_1).contains("TASTY"),
            "base Coupon.class carries no TASTY attribute",
        )
        assertTrue(
            String(versionedClass, Charsets.ISO_8859_1).contains("TASTY"),
            "versioned Coupon.class carries no TASTY attribute",
        )
        assertTrue(uuidIn(baseClass, wantUuid), "base Coupon.class does not carry the .tasty UUID bytes")
        assertTrue(uuidIn(versionedClass, wantUuid), "versioned Coupon.class does not carry the SAME .tasty UUID bytes")

        val manifest =
            ZipFile(jar.toFile()).use { zip ->
                zip.getInputStream(zip.getEntry("META-INF/MANIFEST.MF")).use { String(it.readBytes(), Charsets.UTF_8) }
            }
        assertTrue(
            Regex("""(?im)^Multi-Release:\s*true\s*$""").containsMatchIn(manifest),
            "expected Multi-Release: true to survive assembly:\n$manifest",
        )

        // Recorded verbatim for the SUMMARY, per leg.
        println(
            "[MultiReleaseJarAssemblerProofTest] Scala ${ScalaOracle.scalaVersion} -- base/versioned TASTY UUID bytes = $wantUuid",
        )
    }
}
