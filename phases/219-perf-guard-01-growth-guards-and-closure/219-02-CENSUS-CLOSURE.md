# Census closure

Base: origin/main c47e428ce (2026-11-19). The census file 216-RANKED.md is left unchanged as the historical record.

Pull request state, from `gh pr view <n> --json state,mergeCommit` and `git merge-base --is-ancestor <merge> origin/main` (exit 0 for each):

| PR | state | merge commit | ancestor of origin/main |
|---|---|---|---|
| 218 | MERGED | 34959c51134ab1deb5cc19c12e72ba02d1c42391 | yes |
| 219 | MERGED | 380414222500097113ffa103fb73812143650f0c | yes |
| 221 | MERGED | 4683cc99f7f410fea00c562e3cb3b96a6aafcbfd | yes |
| 234 | MERGED | c28c97630ca2857ab1332be77ad1bddb61003bf1 | yes |
| 238 | MERGED | 195be5be7bc32434ff35389e66306faad791bc5f | yes |
| 239 | MERGED | c47e428cedcef6cdf2bc5621cd627148d661a425 | yes |

Guards are from 219-01-GUARD-MAP.md (each seen RED with the fix reverted and GREEN on main). 218-03 batching was rejected (no code merged) and 218-04 (#238) is proof tests only, so neither added a fixed site.

## Ranked rows

| Row | Site | Status | Evidence |
|---|---|---|---|
| 1 (6.1) | per-unit emission loop | fixed | PR 219 (parallel emission on a bounded dispatcher, results awaited in unit order); guard ParallelEmissionTest (concurrency >= 2 with 4 workers, byte-identical jars at 1, 2, 4, 8 workers); 218-02-ACCEPTED: workers balanced, 55.9 to 56.4 ms busy of 56.8 ms wall at 4 workers |
| 2 (4.2/6.3) | `RuntimeBackingPass` per-spec read and rewrite | fixed | PR 219 (class bytes held in memory, one read and one write per class file); guard RuntimeBackingPassClassIoTest (diskReads <= 1, diskWrites <= 1 for three specs on one root) |
| 3 (4.4/5.x) | explode, directory walks, jar write | accepted | 217-03-MEASUREMENTS: DROP, recoverable 32.5 ms = 2.88 percent of the 1127.2 ms warm stdlib derivation, allocation ratio 2.00 per doubling (linear); 218-02-ACCEPTED walk-listing: 2.75 to 2.88 percent over three readings. Bound: under 3 percent; reopen at 3 percent or more |
| 4 (6.1b) | `allFor` computed twice per unit | fixed | PR 219 (spec list computed once per unit); guard SpecComputationCountTest (each unit's spec function called exactly once) |
| 5 (1.1) | `Scala3TypePickler` per-level `ByteArray +` | fixed | PR 218 (ByteRope); guard TypeRefPickleAllocationTest (ratio <= 2.2, 20000-deep chain < 100 MB). 9.30 GB to 31.8 MB at 20000 levels |
| 6 (1.6) | nested runtime backing spec builders | fixed | PR 218 (one shared list, name derived from the parent); guard NestedSpecAllocationTest (ratio <= 2.2, allocation <= 2x name floor). Floor ratio 5.31 to 1.06 at depth 4000 |
| 7 (1.7) | `Scala3TypeRef.toString` | fixed | PR 218 (one shared StringBuilder); guard Scala3TypeRefAllocationTest (ratio <= 2.2). Ratio 3.91 to 2.00 |
| 8 (1.5) | `NameTableWriter.qualified` | fixed | PR 221 (interning by segment, keyed by qualifier and selector refs); guard NameTableQualifiedAllocationTest (ratio < 2.2, 20000 segments < 40 MB), pinned by NameTableQualifiedPinTest. 411 MB to 8.69 MB at 20000 segments |
| 9 (1.10) | `MetadataClassExtractor.extractClass` over nested depth | accepted | 217-03-MEASUREMENTS: DROP, allocation divided by the input name length floor gives 0.85 and 0.90 per doubling (threshold 1.3), about 6.5 bytes per floor character. Bound: linear in the input name length |
| 10 (2.4) | `CaseClassSynthesis.copyOverloads` | closed | Superlinear but bounded: worst single class 58 MB at the JVM limit of 255 constructor parameters; real data classes have under 20 |
| 11 (2.1) | `ModuleMapping` colliding facade names | fixed | PR 221 (plan every colliding name first, rebuild each touched facade once); guard FacadeCollisionMergeTest (ratio < 2.3 for facades and names, pinned output hashes). A measurement showed the merge alone at a median 276.4 ms over the real stdlib module, so the census claim of under 1 percent was wrong. 110 MB to 4.01 MB at 50 facades with 100 names |
| 12 (4.1) | `ClasspathIndex.readBytes` reopens the zip per read | accepted | 217-03-MEASUREMENTS: DROP, per-read allocation flat in jar size (ratios 1.00, 0.99), recoverable 8.65 ms = 0.77 percent of the derivation; 218-02-ACCEPTED read-twice-zip-open: 20.5 ms = 2.3 percent, about half the reads after PR 234. Reopen above 3 percent |
| 13 (4.3) | `TastyAttributionPass` class read twice | accepted | 218-02-ACCEPTED stage attribution: linear in units (1.97 to 2.04); re-read of 201 patched classes 8.4 ms = 0.95 percent of the warm stdlib derivation. Reopen above 3 percent |
| 14 (1.8) | `JvmDescriptors.internalNameOf` owner chain | closed | Linear, allocation ratio 1.8 to 2.1 per doubling |
| 15 (1.12/1.9) | mapper and `toKotlin` over type-argument depth | closed | Linear, ratios 1.77 to 2.00 and 1.55 to 1.98 |
| 16 (1.13/3.1) | mapper over nested depth and sibling count | closed | Linear, ratio 2.00 (depth) and 1.98 to 2.00 (siblings) |
| 17 (2.3) | `defaultOverloadDroppedIndexSets` | closed | Harmless with a bound: `KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES` = 64; above it only size-1 subsets are generated; worst 333K per function. Pinned by DefaultOverloadSubsetCapTest (PR 239) |
| 18 (5.1/5.2) | retained model and classifier cache | closed | Linear; 21M retained after GC on stdlib, smallest passing heap 32m (stdlib) and 24m (arrow-core) |
| 19 (7.1/7.5) | one cold JVM per derived Kotlin jar | accepted | 218-03-ACCEPTED and 218-03-MEASUREMENTS: batching rejected by the gate (saving 0.708 s, 43 percent, on three cold Arrow jars; required 0.82 s within a 0.062 s spread). Bound: about 0.35 s per process on a cache miss only, once per jar per Kettle and Scala version. Reopen if the owner accepts the relative saving |
| 20 (7.3) | `kettleAttachTasty` always runs (`upToDateWhen { false }`) | accepted | Owner decision 2026-11-19: accept about 75 ms per compilation (Gradle-side overhead not measured). Earlier state: no accept or fix decision was recorded in 218-02-ACCEPTED.md or any other 218 file. Evidence that exists: a fresh JVM running `TastyAttributionMain` on an empty directory takes 71 to 75 ms (JVM launch about 28 ms); Gradle-side task overhead was never measured; 218-04 shows the Gradle transform, sbt and Mill cache paths, not this task. `upToDateWhen { false }` is still at `kettle-gradle-plugin/src/main/kotlin/halotukozak/kettle/gradle/KettleGradlePlugin.kt:114`. Accepted as decided |
| 21 (7.4) | `DerivedJarCache.contentHash` | closed | Harmless: 20 ms first call on stdlib, 1 ms second; 218-02-ACCEPTED cache-lost-work: 0.4 to 1.0 ms per hash, about 0.1 percent |
| 22 (8.1) | `conversions.scala` Unit conversions | closed | Harmless: no allocation beyond loop boxing, 3.9 to 4.7 ns per call |
| 23 (8.2) | `Future.fromSuspend` synchronous completion | closed | Harmless: about 11 ns over the `Future.successful` baseline |
| 24 (1.2/1.3/1.4/1.13) | owner reference, self-referencing bound, label copy, companion `firstOrNull` | closed | Linear allocation; companion lookup 15 to 115 ms up to 4000 siblings (real maximum 9) |
| 25 (3.3) | `ClasspathIndex.internalNames(root)` | closed | Harmless: called twice per derivation on one jar |

## Fix list

| Item | Site | Status | Evidence |
|---|---|---|---|
| F1 | `allFor` twice per unit | fixed | row 4: PR 219, SpecComputationCountTest |
| F2 | type-argument pickling | fixed | row 5: PR 218, TypeRefPickleAllocationTest |
| F3 | nested spec builders and owner-chain walk | fixed | row 6: PR 218, NestedSpecAllocationTest |
| F4 | `Scala3TypeRef.toString` | fixed | row 7: PR 218, Scala3TypeRefAllocationTest |
| F5 | `NameTableWriter.qualified` | fixed | row 8: PR 221, NameTableQualifiedAllocationTest |
| F6 | `ClasspathIndex.readBytes` reopen per read | accepted | row 12: DROP at 0.77 percent; the per-class double read of the extractor was fixed separately in PR 234 (read-twice-extract-parse), guard ModuleExtractionScansTest (reads per class == 1) |
| F7 | nested extraction names | accepted | row 9: DROP, normalised ratio 0.85 and 0.90 |

## Pipeline review list

| Item | Site | Status | Evidence |
|---|---|---|---|
| P1 | per-unit emission | fixed | row 1: PR 219, ParallelEmissionTest |
| P2 | backing pass per-spec rewrite | fixed | row 2: PR 219, RuntimeBackingPassClassIoTest |
| P3 | explode, walks, jar | accepted | row 3: 2.75 to 2.88 percent, under the 3 percent line |
| P4 | parallel extraction and mapping | closed | Owner decision, not a gap: parallel extraction and per-file mapping dropped (218-03-ACCEPTED). Measured upper bound 9.1 to 11.8 percent of the warm stdlib derivation at 4 to 8 workers, unmerged; shared mutable state (`MetadataDiagnostics.items`, `groups`, `tooNewMvWarned`, mapper `unsupported` and `refusedNestedTypeNames`) would need restructuring first. Reopen only if the owner reopens it |
| P5 | one cold JVM per derived jar | accepted | row 19: batching rejected by the gate, see 218-03-ACCEPTED |

## Pipeline stage and candidate rows from the pipeline review

| Row | Site | Status | Evidence |
|---|---|---|---|
| read-twice-extract-parse | alias pre-pass and main loop each read and parsed every class | fixed | PR 234; guard ModuleExtractionScansTest (reads per class 2 to 1) |
| extract-entries-list-drop | `drop(1)` copy of the remaining entry list per entry | fixed | PR 234; guard ModuleExtractionScansTest (ratio < 2.2, 8000 classes < 45 MB). 46.5 / 157.0 / 570.0 MB to 7.4 / 14.9 / 30.0 MB at 4000 / 8000 / 16000 classes |
| stages explode, map, backing-spec-count, emission, runtime-backing, attribution, jar-write | each stage over its input size | closed | Linear, 1.9 to 2.1 per doubling (218-02-ACCEPTED); isolated single steps above 2.5 follow the package mix, not two doublings in a row |
| cache-lost-work, index-built-twice, emission-idle-workers | repeated hashing, repeated index build, idle workers | accepted | 218-02-ACCEPTED: about 0.1 percent, 0.02 to 0.13 percent (1.5 percent for a 120-jar classpath), 0.01 to 0.42 percent |
| concurrent Compile and Runtime cache miss | `DerivedJarCache.store` | closed | PR 238, proof tests only: 8 writers and 4 readers saw 0 partial reads, two simultaneous derivations byte-identical |
| local cold Gradle, sbt, Mill runs | build-tool paths | closed | 218-04: external-tools run 44620303145, 113 passed, 0 failed, 0 skipped; not run locally (HTTP 429 from the Maven mirrors) |

## Rows closed by reading

Class H of the static census: bounded or linear by reading, no number of their own.

| Rows | Status | Evidence |
|---|---|---|
| 1.2, 2.2, 2.5 to 2.13, 3.4 to 3.8, 4.5, 4.7, 4.9, 5.3 to 5.5 | closed | Closed by reading with a stated bound in the census (linear or bounded by a declared count) |
| 1.11 (`IrModuleExtractor`) | closed | Closed by reading; not measured because the IR path needs a compiler run |
| 3.2 (`ClasspathIndex.resolve` memo) | closed | Closed by reading; hit rate not measured, resolve is memoised per name |

## Counts

By distinct census row (ranks 1 to 25): fixed 8, accepted 6, closed 11, OPEN 0.
