package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation

/** One thing this front-end refused to read, and why — never a bare string (mirrors `UnsupportedFeature`). */
data class MetadataDiagnostic(
    val subject: String,
    val reason: String,
    val location: KSourceLocation,
)

/**
 * The front-end's "skip with warning, never abort" channel (project-wide discipline, ARCHITECTURE.md).
 *
 * Every located refusal in `kettle-metadata-frontend` — an unresolved classifier (EXTRACT-03), a malformed
 * per-class metadata read ([MetadataReader]), a too-new metadata version (EXTRACT-04, Phase 22) — is
 * recorded here instead of thrown. Declaration order is preserved.
 */
class MetadataDiagnostics {
    private val items = mutableListOf<MetadataDiagnostic>()

    fun skip(
        subject: String,
        reason: String,
        location: KSourceLocation = KSourceLocation.UNKNOWN,
    ) {
        items += MetadataDiagnostic(subject, reason, location)
    }

    val all: List<MetadataDiagnostic> get() = items.toList()
}
