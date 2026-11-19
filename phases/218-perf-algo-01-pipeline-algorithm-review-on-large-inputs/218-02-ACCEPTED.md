# 218-02 accepted entries

Source of numbers: 218-01-MEASUREMENTS.md (origin/main fe2b457). Dashboard answers: pipeline-parallel-extract-map = accept, pipeline-batch-jars-per-process = accept, extract-entries-list-drop-hygiene = fix, extract-parse-once-shape = retain.

## Stage extract
Fixed in PR 234: double read and parse in `MetadataModuleExtractor` (alias pre-pass plus main loop) removed, `drop(1)` per entry replaced by a for loop. Allocation 46.5/157.0/570.0 MB to 7.4/14.9/30.0 MB at 4000/8000/16000 empty classes. Linear afterwards (2.00 per doubling). Reopen if: extraction allocation per doubling exceeds 2.2 on a real jar.

## Stage explode
Linear (1.93 to 2.01 per doubling on the class axis, 2.00 on the entries sweep). No change. Reopen if a doubling exceeds 2.5 twice in a row.

## Stage map
Linear (isolated dimensions 1.9 to 2.1; 2.61 once on the last member step). Cause of the earlier superlinearity (collision merge) is gone. No change.

## Stage backing-spec-count
Linear (isolated dimensions 1.9 to 2.1; 2.74 once). Per-member cost follows the package mix. No change.

## Stage emission
Linear (1.9 to 2.1; 2.60 once). Workers balanced: busy 55.9 to 56.4 ms of 56.8 ms wall at 4 workers, jar and all .tasty identical at 1, 2, 4, 8 workers. No change.

## Stage runtime-backing
Linear (isolated 1.9 to 2.1; real series 2.90, 2.27, 2.43, never above 2.5 twice in a row). No change.

## Stage attribution
Linear in units (1.97 to 2.04). The class re-read of 201 patched classes costs 8.4 ms = 0.95 percent of the warm stdlib derivation: accepted (below 3 percent). Reopen if it exceeds 3 percent.

## Stage jar-write
Linear in files (2.00 on the entries sweep, 2.0 to 2.2 on the class axis). No change.

## Candidate walk-listing
Accepted. One listing instead of four work-directory walks recovers 2.75 to 2.88 percent of the warm stdlib derivation (three readings, all below 3). Reopen if a fourth reading or a larger input shows 3 percent or more; a reuse is only allowed inside one module for a file category the intervening step does not change.

## Candidate cache-lost-work
Accepted. Derivations: 1 per distinct jar, 0 afterwards and from a second process. `contentHash` runs twice per jar per evaluation (Compile and Runtime), 0.4 to 1.0 ms each, about 0.1 percent. Reopen if hashing a large jar costs over 3 percent of a derivation. Unproven: concurrent Compile/Runtime cache miss in sbt and Mill.

## Candidate read-twice-zip-open
Accepted. One `ZipFile` open per class read (2401 reads before the fix) costs 20.5 ms = 2.3 percent; after the fix the read count is about half. Reopen if above 3 percent.

## Candidate index-built-twice
Accepted. `ClasspathIndex.of` twice per derivation: 0.2 to 0.3 ms (0.02 to 0.13 percent); 12.8 ms for a synthetic 120-jar classpath (about 1.5 percent). Reopen if classpaths of hundreds of jars are common.

## Candidate emission-idle-workers
Accepted. Recoverable 0.01 to 0.42 percent (8 workers, longest-first). No change.

## Candidate parallel-extract-map
Accepted per the dashboard decision (accept). Upper bound 9.1 to 11.2 percent of the warm stdlib derivation at 4 workers. Shared mutable state that would have to change first: `MetadataDiagnostics.items` (order is part of the output), `groups`, `tooNewMvWarned`, mapper `unsupported` and `refusedNestedTypeNames` (read across files). Reopen if the user changes the decision.

## Candidate batch-jars-per-process
Accepted per the dashboard decision (accept); would need its own plan (changes the ConsumerMain contract and the three delivery layers). Measured 3 Kotlin jars 1.81 s to 0.99 s, about 0.35 s fixed cost per process, cache misses only. Reopen if the user changes the decision.
