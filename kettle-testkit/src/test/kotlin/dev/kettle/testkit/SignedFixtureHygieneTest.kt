package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 22 / DJAR-04: grep-hard proof that the signed-jar fixture is a GENUINE before/after pair --
 * `signedFixtureJar` (UNSIGNED base, plain-kotlinc) carries no signature artifact whatsoever, and
 * `signedFixtureSignedJar` (produced by the JDK's own `keytool` + `jarsigner`, never a hand-constructed
 * signature -- 22-RESEARCH.md "Don't Hand-Roll") genuinely, mechanically carries a `META-INF` signature
 * file (`.SF`), a signature block (`.RSA`/`.DSA`/`.EC`), and per-entry `SHA-256-Digest` attributes in its
 * regenerated `META-INF/MANIFEST.MF`.
 *
 * ROUTE: the signed jar is produced by a Gradle task chain (`generateSigningKeystore` ->
 * `signedFixtureSignedJar`) invoking `${java.home}/bin/keytool` + `${java.home}/bin/jarsigner` via Gradle's
 * `Exec` task -- external-process spawning from the build worked without issue, so the `@BeforeAll`
 * fallback route the plan permits was not needed. The real signature-file alias name `jarsigner` produced
 * is measured and printed by [signed jar genuinely carries a SF file and a signature block], not assumed.
 *
 * PERMANENT -- ships in CI as a regression guard, like `DataEnumSealedFixtureHygieneTest`. Ticks no
 * requirement ID.
 */
class SignedFixtureHygieneTest {
    private val unsignedJar: Path by lazy {
        Path.of(
            System.getProperty("kettle.signedFixture.jar")
                ?: error("kettle.signedFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )
    }

    private val signedJar: Path by lazy {
        Path.of(
            System.getProperty("kettle.signedFixture.signedJar.jar")
                ?: error(
                    "kettle.signedFixture.signedJar.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
                ),
        )
    }

    private val sfRegex = Regex("""^META-INF/[^/]+\.SF$""")
    private val blockRegex = Regex("""^META-INF/[^/]+\.(RSA|DSA|EC)$""")
    private val digestRegex = Regex("""[A-Za-z0-9-]+-Digest:""")

    private fun entryNames(jar: Path): List<String> =
        ZipFile(jar.toFile()).use { zip -> zip.entries().asSequence().map { it.name }.toList() }

    private fun manifestText(jar: Path): String = ZipFile(jar.toFile()).use { zip ->
        val e = zip.getEntry("META-INF/MANIFEST.MF") ?: error("$jar has no META-INF/MANIFEST.MF")
        zip.getInputStream(e).use { String(it.readBytes(), StandardCharsets.UTF_8) }
    }

    @Test
    fun `both fixture jars exist and carry no dev-kettle or TASTY bytes`() {
        assertNotNull(System.getProperty("kettle.signedFixture.jar"))
        assertNotNull(System.getProperty("kettle.signedFixture.signedJar.jar"))
        assertTrue(Files.exists(unsignedJar), "unsigned signed-fixture jar does not exist: $unsignedJar")
        assertTrue(Files.exists(signedJar), "signed signed-fixture jar does not exist: $signedJar")
        for (jar in listOf(unsignedJar, signedJar)) {
            ZipFile(jar.toFile()).use { zip ->
                zip.entries().asSequence().filter { it.name.endsWith(".class") }.forEach { entry ->
                    val text = zip.getInputStream(entry).use { String(it.readBytes(), StandardCharsets.ISO_8859_1) }
                    assertFalse(text.contains("TASTY"), "${entry.name} in $jar unexpectedly contains 'TASTY'")
                    assertFalse(text.contains("dev/kettle"), "${entry.name} in $jar unexpectedly contains 'dev/kettle'")
                }
                assertTrue(
                    zip.getEntry("kettle/signed/Ticket.class") != null,
                    "expected kettle/signed/Ticket.class in $jar",
                )
            }
        }
    }

    @Test
    fun `the UNSIGNED base jar carries no signature file, no signature block, and no digest attributes`() {
        val names = entryNames(unsignedJar)
        assertTrue(names.none { sfRegex.matches(it) }, "unsigned jar unexpectedly has a .SF entry: $names")
        assertTrue(names.none { blockRegex.matches(it) }, "unsigned jar unexpectedly has a signature block: $names")
        assertFalse(
            digestRegex.containsMatchIn(manifestText(unsignedJar)),
            "unsigned jar's MANIFEST.MF unexpectedly carries a per-entry digest attribute",
        )
    }

    @Test
    fun `the SIGNED jar genuinely carries a SF file, a signature block, and per-entry SHA-256-Digest attributes`() {
        val names = entryNames(signedJar)
        val sfEntries = names.filter { sfRegex.matches(it) }
        val blockEntries = names.filter { blockRegex.matches(it) }
        assertTrue(sfEntries.size == 1, "expected exactly one META-INF/<ALIAS>.SF entry, got: $names")
        assertTrue(blockEntries.size == 1, "expected exactly one META-INF/<ALIAS>.(RSA|DSA|EC) entry, got: $names")

        val manifest = manifestText(signedJar)
        val digestKind = digestRegex.find(manifest)?.value ?: "<none>"

        // MEASURED, not assumed -- recorded for the SUMMARY.
        println("[SignedFixtureHygieneTest] jarsigner produced signature file:  ${sfEntries.single()}")
        println("[SignedFixtureHygieneTest] jarsigner produced signature block: ${blockEntries.single()}")
        println("[SignedFixtureHygieneTest] jarsigner per-entry digest attribute: $digestKind")

        assertTrue(
            digestRegex.containsMatchIn(manifest),
            "expected the signed jar's MANIFEST.MF to carry per-entry <hash>-Digest attributes:\n$manifest",
        )
    }
}
