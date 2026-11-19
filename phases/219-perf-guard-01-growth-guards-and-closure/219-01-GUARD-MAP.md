# 219-01 guard map

Base: origin/main 195be5be7 (after 218-04 / #238). JDK 21.0.11, macOS, local. Branch test/growth-guards, PR #239 (non-draft), head abce7fa4d.
218-03 (batch jars) rejected, no code merged; 218-04 (#238) added no fixed site and no growth guard (only concurrency proof tests). So the fixed sites are those of #218, #219, #221, #234.

Revert method: scratch worktree detached at origin/main, fix commit(s) reverted with `git revert`, guard class run alone (one module, `--rerun`), then the worktree reset to main. Where the revert conflicted with later commits, the single source file was restored from the commit parent (nested-spec, extract) or the old behavior was reintroduced by a one-line edit (speccount, parallel). Logs: scratchpad rev-*.log.

| site (file / function) | guard test class | bound asserted | module task | revert check |
|---|---|---|---|---|
| Scala3TypeRef.toString (kettle-model Scala3Tree.kt), fix 0233cf90e | Scala3TypeRefAllocationTest | allocation ratio per doubling <= 2.2 (MAX_GROWTH) + equality with a naive rendering | :kettle-model:test | revert check: RED (ratio 3.91 > 2.2, 1/3 failed); main GREEN 3/3 |
| Scala3TypePickler type arguments (kettle-tasty-emitter), fix 13d7a9c8b | TypeRefPickleAllocationTest | ratio <= 2.2 (3 shapes), 20000-deep chain < 100 MB, pinned digests | :kettle-tasty-emitter:test | revert check: RED (ratios 3.97 and 3.88, 9.3 GB > 104 MB, 4/5 failed); main GREEN 5/5 |
| RuntimeBackingSpecBuildersNested (nested spec building), fixes 430adc5fe + a9023ef47 | NestedSpecAllocationTest | ratio <= 2.2 per doubling, allocation <= 2x name floor, pre-order name oracle | :kettle-tasty-emitter:test | revert check: RED (file restored from 430adc5fe^; ratio 3.65 > 2.2; 595 MB > 224 MB floor bound; 2/4 failed); main GREEN 4/4 |
| DerivedJarAssembler spec list once per unit, fix cf5b3e45d | SpecComputationCountTest | each unit's spec function called exactly once (`calls.values == {1}`) | :kettle-consumer:test | revert check: RED (calls per unit {2}; old double computation reintroduced by hand because the revert conflicts with the parallel-emission commit; 1/2 failed); main GREEN 2/2 |
| RuntimeBackingPass/ClassFileStore class-file I/O, fix a3791ce7d | RuntimeBackingPassClassIoTest | diskReads <= 1 and diskWrites <= 1 per class file for three specs on one root | :kettle-tasty-emitter:test | revert check: RED (3 should be <= 1, 1/4 failed); main GREEN 4/4 |
| DerivedJarAssembler.emitUnits parallel emission, fix f7cbf9c46 | ParallelEmissionTest | observed concurrency >= 2 with 4 workers (count, via latch); byte-identical jars for 1, 2, 4, 8 workers | :kettle-consumer:test | revert check: RED (`limitedParallelism(1)`: observed concurrency 1 should be >= 2, 1/6 failed; direct revert conflicts with the spec-once commit); main GREEN 6/6 |
| NameTableWriter dotted-name interning, fix 0804833d8 | NameTableQualifiedAllocationTest (+ NameTableQualifiedPinTest) | ratio per doubling < 2.2; 20000-segment name < 40 MB; pinned bytes/indices | :kettle-tasty-emitter:test | revert check: RED (ratio 3.65; 410 MB > 40 MB; 2/2 allocation tests failed; pin test stays green as intended); main GREEN 3/3 |
| ModuleMapping facade collision merge, fix f63811970 | FacadeCollisionMergeTest | ratio per doubling < 2.3 (facades, names) + pinned output hashes | :kettle-mapper:test | revert check: RED (ratios 3.02 and 3.66 > 2.3, 2/3 failed); main GREEN 3/3 |
| MetadataModuleExtractor parse once + no list copies, fix 8e15850ba (and ecdf32926 refactor) | ModuleExtractionScansTest | reads per class == 1; ratio per doubling < 2.2; largest size < 45 MB (shrunk in this plan) | :kettle-metadata-frontend:test | revert check: RED (file restored from 8e15850ba^; reads {2=50}; ratio 3.05 at 2000/4000/8000: 15.2, 46.5, 157.0 MB; 2/3 failed), also RED at the former 4000/8000/16000 (ratio 3.37); main GREEN 3/3 |
| KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES = 64 / defaultOverloadDroppedIndexSets (accepted cap) | DefaultOverloadSubsetCapTest (NEW, this plan) | at 64 candidates all 64 subsets; at 65 only size-1 subsets (count 1); 63 all, 127 only the 7 size-1 sets; suffix multiplication 63 vs 70 | :kettle-mapper:test | revert check: RED (cap check replaced by `false ->`: 3/7 failed; `>=` instead of `>`: at-cap test failed 1/7); main GREEN 7/7 |

Table lines `revert check: RED` = 10 of 10 guard rows.

## Check 1: duration in guards
`git grep -nE 'nanoTime|currentTimeMillis|measureTime|Duration|timeout|assertTimeout|Thread.sleep|await\(|TimeUnit'` over the guard files:
- ParallelEmissionTest.kt:19,76 `twoArrived.await(300, TimeUnit.MILLISECONDS)`: recorded as a latch fail-fast. The 300 ms is the time the first unit waits for a second one to arrive so that concurrency can be observed; the assertion is on `maxActive >= 2`, not on elapsed time. A theoretical flake exists only if a worker needs more than 300 ms to be scheduled; flagged, not seen flaky (ran 3 times green, 6/6 each).
- FLAG (outside the fix guards, in the two Deep tests): DeepRuntimeBackingSpecTest.kt:71 `assertTimeoutPreemptively(Duration.ofSeconds(2))` and DeepTreePicklerTest.kt:107 `assertTimeoutPreemptively(Duration.ofSeconds(5))` are duration assertions ("... within a time bound"). Each is next to a growth-ratio test of the same chain (`grows quadratically with depth`), which carries the actual guard. Left unedited (plan: existing tests are read, not edited); main runs 0.05 s and 1.1 s against 2 s and 5 s. Candidate to remove or convert for the owner.

## Check 2: tags, disabled, filters
`git grep -E '@Disabled|@Tag|excludeTags|includeTags|exclude\('` over every guard file and kettle-*/build.gradle.kts: no hit in a guard file or in the build files of kettle-model, kettle-tasty-emitter, kettle-mapper, kettle-consumer, kettle-metadata-frontend. Only kettle-gradle-plugin excludes tags (kotlin-native, external-launcher), none of the guards live there. Every class ran with skipped="0" (table below).

## Check 3 and 4: executed, skipped, class time (main, local)
| class | tests | skipped | time |
|---|---|---|---|
| Scala3TypeRefAllocationTest | 3 | 0 | 0.07 s |
| TypeRefPickleAllocationTest | 5 | 0 | 0.27 s |
| NestedSpecAllocationTest | 4 | 0 | 0.48 s (1.7 s for the floor test on a red run) |
| RuntimeBackingPassClassIoTest | 4 | 0 | 0.20 s |
| NameTableQualifiedAllocationTest / PinTest | 2 / 1 | 0 | 0.04 s / 0.004 s |
| DeepTreePicklerTest | 8 | 0 | 6.57 s first run (cold JIT), 2.3 s on rerun; slowest case `decodes and traverses ... 20000 deep` 4.1 s; all cases < 5 s on rerun |
| DeepRuntimeBackingSpecTest | 4 | 0 | 0.21 s |
| FacadeCollisionMergeTest | 3 | 0 | 0.34 s |
| ModuleExtractionScansTest | 3 | 0 | 9.2 s before shrink; 4.3 s after (sizes 2000/4000/8000) |
| SpecComputationCountTest | 2 | 0 | 0.04 s |
| ParallelEmissionTest | 6 | 0 | 7.0 s; 5.8 s of it is `stdlib derivation is identical for 1, 2, 4 and 8 workers` (determinism test over the real stdlib jar, not a growth guard; cannot shrink without losing the real-input pin; listed, left) |

Both Deep tests are enabled at depth 4000 (DEPTH = 4_000 spec; NESTED_OBJECT_DEPTH = 4_000 pickler, 20_000 for type-argument chains).

## Check 5: JDK and slack
Local JDK 21.0.11; CI uses java-version '21' in every job (ci.yml), no second JDK in the matrix, so JDK dependence of the allocation figures is not exercised elsewhere. Slack of the ratio bounds (main observed ratio about 2.0 per doubling against 2.2/2.3; reverted code 3.0 to 3.97). Absolute bounds: main values from the fix summaries (name table 20000 segments well under 40 MB, reverted 410 MB; pickle 20000 deep under 100 MB, reverted 9.3 GB; extraction at 8000 classes about 15 MB vs 45 MB limit, reverted 157 MB).

## Gaps found and handled
1. KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES had no test: added DefaultOverloadSubsetCapTest first (red on the mutated cap, green on main).
2. ModuleExtractionScansTest allocation case over 5 s: shrunk, still red on the reverted extractor.
3. No fixed site without a guard; no guard that stayed green on the reverted fix.
