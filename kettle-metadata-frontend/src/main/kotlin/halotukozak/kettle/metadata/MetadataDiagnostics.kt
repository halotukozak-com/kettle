package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.NonEmptyString

/** One thing this front-end refused to read, and why — never a bare string (mirrors `UnsupportedFeature`). */
public class MetadataDiagnostic(
    public val subject: NonEmptyString,
    public val reason: String,
    public val location: KSourceLocation,
) {
    /** The line the build tools print for it. */
    override fun toString(): String = "$subject: $reason [at $location]"
}

/**
 * The front-end's "skip with warning, never abort" channel.
 *
 * Every located refusal in `kettle-metadata-frontend` — an unresolved classifier, a malformed per-class
 * metadata read ([MetadataReader]), a too-new metadata version — is recorded here instead of thrown.
 * Declaration order is preserved.
 */
internal class MetadataDiagnostics {
    private val items = mutableListOf<MetadataDiagnostic>()

    context(location: KSourceLocation)
    internal fun skip(subject: NonEmptyString, reason: String): Nothing? {
        items += MetadataDiagnostic(subject, reason, location)
        return null
    }

    public val all: List<MetadataDiagnostic> get() = items.toList()
}
