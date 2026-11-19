# Accepted entries for plan 03

## parallel-extract-map: dropped by the owner

Decision: the owner dropped parallel extraction and per-file mapping inside one derivation; it is not planned and no extraction-worker knob is added.

Reasons recorded in 218-01-MEASUREMENTS.md:
- Measured upper bound 9.1 to 11.8 percent of the warm stdlib derivation at 4 to 8 workers, unmerged, and ignoring the 43 to 61 ms serial alias pre-pass that stays serial.
- The 9 percent in 218-01 is an allocation noise floor, so a wall gain of this size would sit near the measurement noise.
- Shared state that would need restructuring first: MetadataDiagnostics.items (plain mutableListOf), the extract-local groups and tooNewMvWarned, KotlinToScala3Mapper unsupported / refusedNestedTypeNames / topLevelDeclsByFullName, ClasspathIndex.cache; whole-module mapping passes (mergeCrossFileToplevelCollisions, relocateCompanionNamedFactories) stay serial.

Reopen condition: only if the owner reopens it; a new wall measurement with a recorded noise spread would be required first.

(The executor appends entries here for batching or the Gradle per-artifact decision if either is rejected.)

## batch-jars-per-process: rejected by the gate (append to 218-03-ACCEPTED.md)

Measured on 3 cold Arrow jars (arrow-annotations, arrow-atomic, arrow-core), `java -cp`, cold JVM, load average 4.5 to 5.0: three processes median 1.642 s (medians of three sets 1.642, 1.580, 1.642; spread 0.062 s), one batch process median 0.934 s (0.934, 0.923, 0.937). Saving 0.708 s, byte-identical outputs. Gate was at least 0.82 s within the spread: 0.708 + 0.062 = 0.770 s, not met. The 0.82 s figure from the first measurement was taken at load 40 to 110; the relative saving (43 percent against 45 percent) holds at low load, the absolute number does not.

Decision: reverted, not shipped; Gradle stays per-artifact (one transform per jar, nothing measured because the batch was rejected).

Reopen condition: the owner accepts the 0.7 s (about 43 percent, cache-miss only) saving on its relative value and overrides the absolute gate; the implementation (stub and red tests e89053008, implementation e214c4017, local only) is ready to cherry-pick, and the sbt and Mill callers plus the real launcher tests would still be to do.
