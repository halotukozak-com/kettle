package dev.kettle.consumer

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.util.jar.Manifest

/**
 * Pure, in-memory unit tests for [SignedJarHygiene] -- no `ZipFile`/`Files` I/O, so `isSignatureFile` and
 * `stripSignature` are exercised directly against byte arrays. The real jarsigner-produced fixture and its
 * end-to-end assembly are proven separately (`SignedFixtureHygieneTest` / `SignedJarAssemblerProofTest` in
 * `kettle-testkit`).
 */
class SignedJarHygieneTest {
    @Test
    fun `isSignatureFile matches every META-INF signature file, any alias, case-sensitive extension`() {
        SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.SF").shouldBeTrue()
        SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.RSA").shouldBeTrue()
        SignedJarHygiene.isSignatureFile("META-INF/SOMEONE.DSA").shouldBeTrue()
        SignedJarHygiene.isSignatureFile("META-INF/OTHER.EC").shouldBeTrue()
        SignedJarHygiene.isSignatureFile("META-INF/a.b.c.SF").shouldBeTrue()
    }

    @Test
    fun `isSignatureFile rejects the manifest, non-META-INF entries, nested paths, and lowercase extensions`() {
        SignedJarHygiene.isSignatureFile("META-INF/MANIFEST.MF").shouldBeFalse()
        SignedJarHygiene.isSignatureFile("META-INF/kettle.kotlin_module").shouldBeFalse()
        SignedJarHygiene.isSignatureFile("kettle/signed/Ticket.SF").shouldBeFalse()
        SignedJarHygiene.isSignatureFile("META-INF/services/foo.RSA").shouldBeFalse()
        SignedJarHygiene.isSignatureFile("META-INF/kettle.sf").shouldBeFalse()
        SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.SFX").shouldBeFalse()
    }

    private fun manifest(text: String): ByteArray = text.trimIndent().replace("\n", "\r\n").toByteArray()

    @Test
    fun `stripSignature drops per-entry digests and Sealed, keeps Multi-Release and Manifest-Version`() {
        val input = manifest(
            """
            Manifest-Version: 1.0
            Multi-Release: true
            Sealed: true

            Name: kettle/signed/Ticket.class
            SHA-256-Digest: bm90LWEtcmVhbC1kaWdlc3Q=

            Name: kettle/signed/
            Sealed: true
            SHA-384-Digest: YW5vdGhlci1mYWtlLWRpZ2VzdA== """,
        )
        val out = SignedJarHygiene.stripSignature(input)
        val parsed = Manifest(ByteArrayInputStream(out))

        assertEquals("1.0", parsed.mainAttributes.getValue("Manifest-Version"))
        assertEquals("true", parsed.mainAttributes.getValue("Multi-Release"))
        parsed.mainAttributes.keys
            .filter { it.toString().equals("Sealed", ignoreCase = true) }
            .shouldBeEmpty()

        val text = out.toString(Charsets.UTF_8)
        withClue("regenerated manifest still carries a digest attribute") { text shouldNotContain "Digest" }
        withClue("regenerated manifest still carries a Sealed attribute") { text shouldNotContain "Sealed" }

        // Both per-entry sections held ONLY strippable attributes -> both dropped entirely.
        withClue("expected all now-empty per-entry sections dropped") { parsed.entries.shouldBeEmpty() }
    }

    @Test
    fun `stripSignature keeps a per-entry section that still has a real attribute after stripping`() {
        val input = manifest(
            """
            Manifest-Version: 1.0

            Name: kettle/signed/Ticket.class
            SHA-256-Digest: bm90LWEtcmVhbC1kaWdlc3Q=
            Content-Type: application/x-kettle

            """,
        )
        val out = SignedJarHygiene.stripSignature(input)
        val parsed = Manifest(ByteArrayInputStream(out))

        val kept = withClue("expected the section to survive because Content-Type remains") {
            parsed.entries["kettle/signed/Ticket.class"].shouldNotBeNull()
        }
        assertEquals("application/x-kettle", kept.getValue("Content-Type"))
        kept.keys.filter { it.toString().endsWith("-Digest") }.shouldBeEmpty()
    }

    @Test
    fun `stripSignature synthesizes Manifest-Version when the input somehow lacks it`() {
        val input = manifest(
            """
            Some-Header: value

            """,
        )
        val out = SignedJarHygiene.stripSignature(input)
        val parsed = Manifest(ByteArrayInputStream(out))
        assertEquals("1.0", parsed.mainAttributes.getValue("Manifest-Version"))
    }

    @Test
    fun `stripSignature is idempotent on an already-clean manifest`() {
        val input = manifest(
            """
            Manifest-Version: 1.0
            Multi-Release: true

            """,
        )
        val once = SignedJarHygiene.stripSignature(input)
        val twice = SignedJarHygiene.stripSignature(once)
        withClue("stripSignature must be idempotent once the manifest is clean") { once shouldBe twice }
    }
}
