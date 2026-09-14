package dev.kettle.consumer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.util.jar.Manifest

/**
 * DJAR-04 (signed-jar half): pure, in-memory unit tests for [SignedJarHygiene] -- no `ZipFile`/`Files` I/O,
 * so `isSignatureFile` and `stripSignature` are exercised directly against byte arrays. The real
 * jarsigner-produced fixture and its end-to-end assembly are proven separately
 * (`SignedFixtureHygieneTest` / `SignedJarAssemblerProofTest` in `kettle-testkit`).
 */
class SignedJarHygieneTest {
    @Test
    fun `isSignatureFile matches every META-INF signature file, any alias, case-sensitive extension`() {
        assertTrue(SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.SF"))
        assertTrue(SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.RSA"))
        assertTrue(SignedJarHygiene.isSignatureFile("META-INF/SOMEONE.DSA"))
        assertTrue(SignedJarHygiene.isSignatureFile("META-INF/OTHER.EC"))
        assertTrue(SignedJarHygiene.isSignatureFile("META-INF/a.b.c.SF"))
    }

    @Test
    fun `isSignatureFile rejects the manifest, non-META-INF entries, nested paths, and lowercase extensions`() {
        assertFalse(SignedJarHygiene.isSignatureFile("META-INF/MANIFEST.MF"))
        assertFalse(SignedJarHygiene.isSignatureFile("META-INF/kettle.kotlin_module"))
        assertFalse(SignedJarHygiene.isSignatureFile("kettle/signed/Ticket.SF"))
        assertFalse(SignedJarHygiene.isSignatureFile("META-INF/services/foo.RSA"))
        assertFalse(SignedJarHygiene.isSignatureFile("META-INF/kettle.sf"))
        assertFalse(SignedJarHygiene.isSignatureFile("META-INF/KETTLE-T.SFX"))
    }

    private fun manifest(text: String): ByteArray = text.trimIndent().replace("\n", "\r\n").toByteArray()

    @Test
    fun `stripSignature drops per-entry digests and Sealed, keeps Multi-Release and Manifest-Version`() {
        val input =
            manifest(
                """
                Manifest-Version: 1.0
                Multi-Release: true
                Sealed: true

                Name: kettle/signed/Ticket.class
                SHA-256-Digest: bm90LWEtcmVhbC1kaWdlc3Q=

                Name: kettle/signed/
                Sealed: true
                SHA-384-Digest: YW5vdGhlci1mYWtlLWRpZ2VzdA==

                """,
            )
        val out = SignedJarHygiene.stripSignature(input)
        val parsed = Manifest(ByteArrayInputStream(out))

        assertEquals("1.0", parsed.mainAttributes.getValue("Manifest-Version"))
        assertEquals("true", parsed.mainAttributes.getValue("Multi-Release"))
        assertFalse(parsed.mainAttributes.keys.any { it.toString().equals("Sealed", ignoreCase = true) })

        val text = String(out, Charsets.UTF_8)
        assertFalse(text.contains("Digest"), "regenerated manifest still carries a digest attribute:\n$text")
        assertFalse(text.contains("Sealed"), "regenerated manifest still carries a Sealed attribute:\n$text")

        // Both per-entry sections held ONLY strippable attributes -> both dropped entirely.
        assertTrue(
            parsed.entries.isEmpty(),
            "expected all now-empty per-entry sections dropped, got: ${parsed.entries.keys}",
        )
    }

    @Test
    fun `stripSignature keeps a per-entry section that still has a real attribute after stripping`() {
        val input =
            manifest(
                """
                Manifest-Version: 1.0

                Name: kettle/signed/Ticket.class
                SHA-256-Digest: bm90LWEtcmVhbC1kaWdlc3Q=
                Content-Type: application/x-kettle

                """,
            )
        val out = SignedJarHygiene.stripSignature(input)
        val parsed = Manifest(ByteArrayInputStream(out))

        val kept = parsed.entries["kettle/signed/Ticket.class"]
        assertTrue(kept != null, "expected the section to survive because Content-Type remains")
        assertEquals("application/x-kettle", kept!!.getValue("Content-Type"))
        assertFalse(kept.keys.any { it.toString().endsWith("-Digest") })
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
        val input =
            manifest(
                """
                Manifest-Version: 1.0
                Multi-Release: true

                """,
            )
        val once = SignedJarHygiene.stripSignature(input)
        val twice = SignedJarHygiene.stripSignature(once)
        assertTrue(once.contentEquals(twice), "stripSignature must be idempotent once the manifest is clean")
    }
}
