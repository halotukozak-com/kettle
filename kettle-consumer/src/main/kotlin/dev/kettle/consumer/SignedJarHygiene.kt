package dev.kettle.consumer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.jar.Attributes
import java.util.jar.Manifest

/**
 * DJAR-04's signed-jar half: the pure logic for turning a genuinely signed dependency jar into an
 * assembler-safe one. Two responsibilities, both side-effect-free (no `Files`/`ZipFile` I/O lives here so
 * the functions stay directly unit-testable against in-memory byte arrays):
 *
 *  1. [isSignatureFile] -- identify the `META-INF/<ALIAS>.SF` signature file and its `.RSA`/`.DSA`/`.EC`
 *     signature block (any alias) so [DerivedJarAssembler]'s explode step can drop them before any pass
 *     runs. A jarsigner-signed jar carries exactly these three artifact kinds; deleting them is the
 *     established Shadow/Shade-plugin precedent (22-RESEARCH.md Finding 5).
 *
 *  2. [stripSignature] -- regenerate `META-INF/MANIFEST.MF` so the JVM's own jar verifier no longer sees a
 *     signed jar with its signature files removed (which it would reject at load time). The regenerated
 *     manifest keeps every non-signature attribute -- crucially `Multi-Release` (Pitfall 5: a fresh
 *     `Manifest()` that silently drops `Multi-Release: true` breaks a jar that is both signed and
 *     multi-release) -- and drops only the per-entry `*-Digest` attributes jarsigner added and any
 *     `Sealed:` attribute (main-section or per-package). A per-entry section left with zero attributes
 *     after stripping is removed entirely rather than emitted as a pointless `Name:`-only stanza.
 */
object SignedJarHygiene {
    /** Case-sensitive, matching jarsigner's own uppercased output: `.SF`, `.RSA`, `.DSA`, `.EC`. */
    private val SIGNATURE_EXTENSIONS = setOf("SF", "RSA", "DSA", "EC")

    private const val META_INF = "META-INF/"

    /**
     * True for a `META-INF/<ALIAS>.SF` / `.RSA` / `.DSA` / `.EC` signature file directly under `META-INF/`
     * (no nested path), any alias; false for everything else, including `META-INF/MANIFEST.MF` itself and
     * lowercase-extension look-alikes.
     */
    fun isSignatureFile(entryName: String): Boolean {
        if (!entryName.startsWith(META_INF)) return false
        val rest = entryName.substring(META_INF.length)
        if (rest.isEmpty() || rest.contains('/')) return false
        val dot = rest.lastIndexOf('.')
        if (dot < 0) return false
        return rest.substring(dot + 1) in SIGNATURE_EXTENSIONS
    }

    /**
     * Regenerate [manifestBytes] with every signature-related attribute removed. See the class KDoc for the
     * exact retain/drop rules.
     */
    fun stripSignature(manifestBytes: ByteArray): ByteArray {
        val original = Manifest(ByteArrayInputStream(manifestBytes))
        val regenerated = Manifest()

        copyKeeping(original.mainAttributes, regenerated.mainAttributes)
        if (regenerated.mainAttributes.getValue("Manifest-Version") == null) {
            regenerated.mainAttributes.putValue("Manifest-Version", "1.0")
        }
        // Pitfall 5 (22-RESEARCH.md): NEVER drop Multi-Release: true when regenerating. It is a plain
        // main-section attribute, so copyKeeping already carried it forward -- this line makes that
        // guarantee explicit and keeps the exact key spelling ("Multi-Release") stable.
        original.mainAttributes.getValue(Attributes.Name.MULTI_RELEASE)?.let {
            regenerated.mainAttributes.putValue("Multi-Release", it)
        }

        for ((entryName, attrs) in original.entries) {
            val kept = Attributes()
            copyKeeping(attrs, kept)
            if (kept.isNotEmpty()) {
                regenerated.entries[entryName] = kept
            }
        }

        val out = ByteArrayOutputStream()
        regenerated.write(out)
        return out.toByteArray()
    }

    private fun copyKeeping(
        from: Attributes,
        into: Attributes,
    ) {
        for ((key, value) in from) {
            if (isStrippable(key.toString())) continue
            into[key] = value
        }
    }

    private fun isStrippable(name: String): Boolean =
        name.equals("Sealed", ignoreCase = true) ||
            name.endsWith("-Digest", ignoreCase = true) ||
            name.contains("-Digest-", ignoreCase = true)
}
