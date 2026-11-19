# Accepted entries for plan 03

## parallel-extract-map: dropped by the owner

Decision: the owner dropped parallel extraction and per-file mapping inside one derivation; it is not planned and no extraction-worker knob is added.

Reasons recorded in 218-01-MEASUREMENTS.md:
- Measured upper bound 9.1 to 11.8 percent of the warm stdlib derivation at 4 to 8 workers, unmerged, and ignoring the 43 to 61 ms serial alias pre-pass that stays serial.
- The 9 percent in 218-01 is an allocation noise floor, so a wall gain of this size would sit near the measurement noise.
- Shared state that would need restructuring first: MetadataDiagnostics.items (plain mutableListOf), the extract-local groups and tooNewMvWarned, KotlinToScala3Mapper unsupported / refusedNestedTypeNames / topLevelDeclsByFullName, ClasspathIndex.cache; whole-module mapping passes (mergeCrossFileToplevelCollisions, relocateCompanionNamedFactories) stay serial.

Reopen condition: only if the owner reopens it; a new wall measurement with a recorded noise spread would be required first.

(The executor appends entries here for batching or the Gradle per-artifact decision if either is rejected.)
