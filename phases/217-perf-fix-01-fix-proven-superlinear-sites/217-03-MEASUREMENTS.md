# 217-03 measurements and decisions for the remaining census items

Measured tree: origin/main at `380414222500097113ffa103fb73812143650f0c` (pull request 219 state: MERGED, so the single-read backing pass and parallel emission are already in the measured tree; no merge applied). Scratch worktree `$SCRATCH/meas-tree` (detached, never pushed), drivers are untracked scratch test classes placed in the module test source sets of that worktree only (plus one `testImplementation(project(":kettle-metadata-frontend"))` line in that worktree's kettle-mapper build file so the mapper driver can load the real stdlib; not part of any branch).

Hardware and runtime: Apple M2 Pro (10 cores), OpenJDK 21.0.11, Gradle test JVM heap: kettle-tasty-emitter 3g, kettle-consumer 4g, kettle-mapper and kettle-metadata-frontend Gradle defaults. SCRATCH = `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad`; raw driver output in `$SCRATCH/raw/` (`name-table.txt`, `migrate.txt`, `frontend.txt`, `frontend.txt.nested`, `pipeline.txt` and the Gradle logs). Real inputs: kotlin-stdlib 2.5.0-Beta2 (classpath = itself) and arrow-core-jvm 2.2.3 (classpath = stdlib + arrow-annotations-jvm 2.2.3 + arrow-atomic-jvm 2.2.3), all resolved from the offline Gradle cache.

Decision rule (fixed in the plan before any number existed): KEEP if (S) thread-allocated-bytes ratio per doubling, normalised as stated per item, exceeds 2.5 on two consecutive doublings, or (W) the recoverable share of the warm stdlib derivation wall (median of 5 warm runs) is at least 3 percent, measured by an in-process variant. Otherwise DROP. The rule was not changed after seeing data.

Warm stdlib derivation wall on this tree (median of 5 warm `DerivedJarAssembler.assemble` runs after 3 warm-ups, same JVM): 1127.2 ms (1608 files in the work dir). Arrow-core: 205.5 ms (267 files).

## name-table-qualified

Question: does `NameTableWriter.qualified` grow superlinearly in the number of dotted segments L?
Driver: `NameTableWriter().qualified(NES("a.a....a"))` with L segments on a 256 KiB stack thread, `allocatedBytes` (3 warm-ups, minimum of 3).

| L | allocation | ratio per doubling |
|---|---|---|
| 2500 | 7,779,760 | - |
| 5000 | 28,069,216 | 3.61 |
| 10000 | 105,038,544 | 3.74 |
| 20000 | 410,473,960 | 3.91 |

Output is linear (L+1 entries), so no normalisation. Rule S: 3.74 and 3.91 on the last two consecutive doublings (and 3.61 before), all above 2.5. Real-input effect: the longest chain of nested QUALIFIED entries in any `.tasty` name table of the derived stdlib jar and of the derived arrow-core jar is 5 segments, so there is no real-input effect; the decision follows the rule.
Rule branch: S.
DECISION name-table-qualified: KEEP

## migrate-methods

Question: does `mergeCrossFileToplevelCollisions` grow superlinearly in facades F and colliding names K of one package?
Driver: F facade files of one package, each with K top-level functions `fn0..fnK-1` (one `Int` parameter each; the same shape as the census probe), mapped with `toScala3()`, then `mergeCrossFileToplevelCollisions` measured with `allocatedBytes` on a 64 MiB stack thread.

| F | K | allocation | ratio per doubling |
|---|---|---|---|
| 50 | 20 | 6,119,832 | - |
| 100 | 20 | 18,444,224 | 3.01 |
| 200 | 20 | 68,874,984 | 3.73 |
| 400 | 20 | 264,668,032 | 3.84 |
| 50 | 25 | 7,628,448 | - |
| 50 | 50 | 28,423,232 | 3.73 |
| 50 | 100 | 109,787,104 | 3.86 |
| 50 | 200 | 431,243,992 | 3.93 |

Rule S: F sweep 3.73 and 3.84 on the last two doublings, K sweep 3.86 and 3.93 on the last two (3.73 before), all above 2.5, on either dimension.
Real stdlib: `mergeCrossFileToplevelCollisions` alone over the 260-file stdlib module (extracted with the metadata front end, mapped per file, then merged): 8 runs in one JVM (first 3 warm-up), times in ms 653.3, 286.3, 283.7, 282.6, 276.4, 276.4, 273.1, 275.7; median of the 5 warm = 276.4 ms. The derivation wall above is a separate run of the whole assembler (1127.2 ms), so the share of about 24 percent is a ratio of two separately measured medians, not a same-run split. The recoverable part was not isolated by an in-process variant (rule S already decides); the number is recorded because the census had reported under 1 percent real effect and this run does not support that reading for the merge alone.
Rule branch: S (W not needed).
DECISION migrate-methods: KEEP

## classpath-read-bytes

Question: does `ClasspathIndex.bytesOf` (reopens the jar per read) cost grow with the entry count N of the jar, and is the reopen worth fixing on the real stdlib?
Driver: tiny jars with N class entries of 64 bytes, `ClasspathIndex.of(listOf(jar))`, `bytesOf` of the same 500 distinct names; wall = median of 5 warm runs of the 500 reads, allocation = `allocatedBytes` / 500.

| N | total wall (ms) | per read (us) | allocation per read (bytes) | wall ratio for 4x N | allocation ratio |
|---|---|---|---|---|---|
| 1000 | 7.67 | 15.3 | 18,240 | - | - |
| 4000 | 6.36 | 12.7 | 18,240 | 0.83 | 1.00 |
| 16000 | 5.29 | 10.6 | 18,144 | 0.83 | 0.99 |

Per-read cost does not grow with N (wall ratios 0.83, allocation ratios 1.00 and 0.99), so rule S is not met.
Rule W, real stdlib: 1033 distinct class reads from the stdlib jar through `bytesOf` (one reopen per read): median of 5 warm = 22.30 ms, 28,526,712 bytes; the same 1033 reads through one open `ZipFile`: median 13.65 ms, 27,304,672 bytes; recoverable 8.65 ms = 0.77 percent of the 1127.2 ms derivation wall, under the 3 percent threshold.
Rule branch: neither S nor W.
DECISION classpath-read-bytes: DROP

## nested-extraction

Question: does `MetadataClassExtractor.extractClass` grow superlinearly in nested class depth d beyond the input-name floor?
Driver: the chain-jar construction of `DeepNestedClassExtractionTest` with depth d, extraction on a 64 MiB stack thread, `allocatedBytes` around the `extractClass` call. floor(d) = sum over levels 0..d of the internal-name length of that level (`deep/Level` plus `$N` per level, 10 + 2 l characters).

| d | allocation | floor(d) | allocation ratio | floor ratio | normalised ratio |
|---|---|---|---|---|---|
| 500 | 2,804,344 | 255,510 | - | - | - |
| 1000 | 8,606,344 | 1,011,010 | 3.07 | 3.96 | 0.78 |
| 2000 | 29,130,304 | 4,022,010 | 3.38 | 3.98 | 0.85 |
| 4000 | 104,850,032 | 16,044,010 | 3.60 | 3.99 | 0.90 |

Normalised ratio per doubling (allocation ratio divided by floor ratio): 0.85 and 0.90 on the last two doublings (0.78 before), all below the 1.3 threshold. The allocation is a constant multiple (about 6.5 bytes per floor character) of the input name length, which is linear in the input. No JFR profile taken since the decision is DROP.
Rule branch: S not met.
DECISION nested-extraction: DROP

## explode-walks-jar

Question: do explode, the exploded-directory walks and the jar write scale superlinearly in the number of files, and is the repeated listing and per-file directory creation worth at least 3 percent of the warm stdlib derivation?
Call sites of `Files.walk` over the work directory (read from source): sidecar guard `checkRuntimeBackingSidecarExpectation` in `DerivedJarAssembler.kt` (lazy `anyMatch`, early exit), `RuntimeBackingPass.findSidecars` (full), `TastyAttributionPass` `.tasty` walk (full), `writeJarDeterministically` (full); the multi-release walk in `MultiReleaseJarSupport` covers only the `META-INF/versions` subtree. That is four walks of the work directory per derivation (three full, one lazy); the explode loop uses no walk. The driver replays the steps with its own copies of the `Files` operations (the production code is not instrumented), median of 5 warm runs in one JVM.

Stage replay, stdlib (1608 files in the work dir after derivation) and arrow-core (267 files), ms:

| Stage | stdlib | arrow-core |
|---|---|---|
| explode (copy of the loop) | 169.0 | 32.0 |
| explode, each directory created once | 155.7 | 31.7 |
| sidecar guard walk (`anyMatch`) | 6.4 | 1.0 |
| `findSidecars` walk | 6.6 | 1.0 |
| attribution `.tasty` walk | 7.0 | 1.0 |
| jar listing (walk + relativize + sort) | 12.2 | 1.9 |
| jar write total | 158.3 | 56.4 |
| single full walk | 6.3 | 1.0 |
| four walk sites summed | 32.3 | 4.8 |
| one shared listing + in-memory filters for the four | 13.0 | 2.0 |

Recoverable by in-process variant: (a) one listing instead of four = 32.3 - 13.0 = 19.2 ms (stdlib), 2.8 ms (arrow-core); (b) directory created once per directory = 169.0 - 155.7 = 13.2 ms (stdlib), 0.3 ms (arrow-core). Sum 32.5 ms of the 1127.2 ms stdlib derivation wall = 2.88 percent (arrow-core 3.1 of 205.5 = 1.51 percent). Rule W: 2.88 percent is under the fixed 3 percent threshold (close to it; one measurement of the specified kind, no repeat taken to move it).
Scaling on synthetic jars of N tiny entries in 200 directories (explode and jar write of the exploded directory):

| N | explode ms (ratio) | explode alloc (ratio) | jar write ms (ratio) | jar write alloc (ratio) |
|---|---|---|---|---|
| 2000 | 264.2 | 43,134,904 | 57.3 | 39,160,304 |
| 4000 | 547.7 (2.07) | 86,468,200 (2.00) | 121.5 (2.12) | 78,324,464 (2.00) |
| 8000 | 1100.7 (2.01) | 172,558,680 (2.00) | 244.8 (2.01) | 156,103,360 (1.99) |
| 16000 | 2246.9 (2.04) | 345,171,640 (2.00) | 623.2 (2.55) | 312,187,560 (2.00) |

Rule S (allocation): 2.00, 2.00, 1.99, 2.00, linear; the single wall reading of 2.55 for the jar write at 16000 is not repeated on a second doubling and is not an allocation ratio.
Rule branch: neither S nor W.
DECISION explode-walks-jar: DROP

## Decisions

DECISION name-table-qualified: KEEP
DECISION migrate-methods: KEEP
DECISION classpath-read-bytes: DROP
DECISION nested-extraction: DROP
DECISION explode-walks-jar: DROP
