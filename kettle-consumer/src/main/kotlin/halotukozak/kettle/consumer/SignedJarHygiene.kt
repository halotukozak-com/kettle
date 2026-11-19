package halotukozak.kettle.consumer

import halotukozak.kettle.util.assume
import halotukozak.kettle.util.holds
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.jar.Attributes
import java.util.jar.Manifest

/**
 * Turns a genuinely signed dependency jar into one the assembler can safely rewrite: dropping a signed
 * jar's signature files without regenerating its manifest leaves an inconsistent signature the JVM's jar
 * verifier rejects at load time, so [isSignatureFile] identifies what to drop and [stripSignature]
 * regenerates a manifest the verifier accepts.
 *
 * [stripSignature] keeps every non-signature manifest attribute -- notably `Multi-Release`, since a fresh
 * `Manifest()` silently drops it, which would break a jar that is both signed and multi-release -- and
 * drops only the per-entry `*-Digest` attributes jarsigner added and any `Sealed:` attribute. A per-entry
 * section left with zero attributes after stripping is removed entirely rather than emitted as a pointless
 * `Name:`-only stanza.
 */
internal object SignedJarHygiene {
    /** Case-sensitive, matching jarsigner's own uppercased output: `.SF`, `.RSA`, `.DSA`, `.EC`. */
    private val SIGNATURE_EXTENSIONS = ["SF", "RSA", "DSA", "EC"]

    private const val META_INF = "META-INF/"

    /**
     * True for a `META-INF/<ALIAS>.SF` / `.RSA` / `.DSA` / `.EC` signature file directly under `META-INF/`
     * (no nested path), any alias; false for everything else, including `META-INF/MANIFEST.MF` itself and
     * lowercase-extension look-alikes.
     */
    internal fun isSignatureFile(entryName: String): Boolean = holds {
        assume(entryName.startsWith(META_INF))
        val rest = entryName.substring(META_INF.length)
        assume(rest.isNotEmpty() && '/' !in rest)
        val dot = rest.lastIndexOf('.')
        assume(dot >= 0)
        rest.substring(dot + 1) in SIGNATURE_EXTENSIONS
    }

    /**
     * Regenerate [manifestBytes] with every signature-related attribute removed. See the class KDoc for the
     * exact retain/drop rules.
     */
    internal fun stripSignature(manifestBytes: ByteArray): ByteArray {
        val original = Manifest(ByteArrayInputStream(manifestBytes))
        val regenerated = Manifest()

        copyKeeping(original.mainAttributes, regenerated.mainAttributes)
        if (regenerated.mainAttributes.getValue("Manifest-Version") == null) {
            regenerated.mainAttributes.putValue("Manifest-Version", "1.0")
        }
        // copyKeeping already carries Multi-Release forward as a plain main-section attribute; this makes
        // that guarantee explicit and pins the exact key spelling.
        original.mainAttributes.getValue(Attributes.Name.MULTI_RELEASE)?.let {
            regenerated.mainAttributes.putValue("Multi-Release", it)
        }

        for ([entryName, attrs] in original.entries) {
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

    private fun copyKeeping(from: Attributes, into: Attributes) {
        for ((key, value) in from) {
            if (!isStrippable(key.toString())) {
                into[key] = value
            }
        }
    }

    private fun isStrippable(name: String): Boolean = name.equals("Sealed", ignoreCase = true) ||
        name.endsWith("-Digest", ignoreCase = true) ||
        name.contains("-Digest-", ignoreCase = true)
}
