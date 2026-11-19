# Performance census: measured results and ranked table

Source tree: origin/main at `e0ffe6e30` (2026-11-19). Local scratch probes only (uncommitted, deleted from the worktree; archived outside the repo in the scratchpad). Machine: Apple M2 Pro, 10 cores, OpenJDK 21.0.11, Gradle test JVM defaults (emitter test task `-Xmx3g`). Allocation = `ThreadMXBean.getThreadAllocatedBytes` around one call after 2 to 3 warm-ups (deep sweeps run on a 64 MiB or 256 MiB stack thread unless stated; the Deep-test stack of 256 KiB is stated where used). Wall-clock is supporting evidence only. Combined with `216-02-MEASUREMENTS.md` (first local pass); numbers there are kept, rows below add to them.

Growth classification from allocation ratio per doubling: about 2x linear, about 4x quadratic, about 8x cubic.

## How the ranking is scored

`score = recoverable share of a real-input run (stdlib 2.5.0-Beta2 warm, 1033 classes, about 2.1 s and 1.19 GB per derivation)`, and for rows with no real-input effect, `growth order x allocation at the largest depth the Deep tests exercise`. Real-input dimensions were taken from the jars: kotlin-stdlib max `$`-nesting 6, at most 30 files with top-level declarations in one package, at most 9 nested siblings; arrow-core-jvm 2.2.3 max `$`-nesting 5. Those are class-name `$` counts (anonymous classes included), an upper bound for member nesting; type-argument depth on real inputs was not measured.

## Per-stage split of one derivation (whole `DerivedJarAssembler` flow replayed stage by stage)

| Stage (stdlib, warm) | Wall ms | Share | Alloc | Pool-peak heap |
|---|---|---|---|---|
| metadata extraction | 386 | 18% | 370M | 180M |
| explode input jar to work dir (1981 files) | 191 | 9% | 25M | 115M |
| mapping | 388 | 18% | 147M | 183M |
| emission (293 units, sequential) | 351 | 17% | 381M | 195M |
| `RuntimeBackingSpec.allFor` count (second computation) | 80 | 4% | 154M | 259M |
| runtime backing pass (377 sidecars) | 426 | 20% | 116M | 173M |
| tasty attribution (293 `.tasty`) | 89 | 4% | 7M | 182M |
| deterministic jar write | 216 | 10% | 33M | 215M |
| total | about 2127 | | about 1.21G | |

Cold (first run in a fresh JVM): extract 542, explode 203, map 669, emit 607, allFor 80, backing 702, attribution 278, jar 247 ms (about 3.3 s). arrow-core-jvm 2.2.3 (164 classes, 43 units, classpath = stdlib + arrow-annotations + arrow-atomic), warm: extract 76, explode 39, map 27, emit 53, allFor 9, backing 58, attribution 11, jar 55 ms (about 330 ms, 215M alloc). Small jar (arrow-annotations, 4 classes) warm: about 10 ms total.
Peak heap is the sum of pool peaks (includes uncollected garbage). Retained after GC at the end: 21M stdlib, 11M arrow-core. Smallest passing `-Xmx` (ConsumerMain, subprocess): arrow-core 24m passes; stdlib fails at 24m, passes at 32m. Memory is not a limit on any real input measured.

## Ranked table

Class legend: SUPERLINEAR (growth ratio at 2x measured above 2.5), WASTEFUL (constant-factor repeated work), LINEAR, HARMLESS (bounded). "Real" = effect on the stdlib/arrow runs.

| Rank | Row | Site | Dimension and real size | Measured | Class | Real-input effect | List |
|---|---|---|---|---|---|---|---|
| 1 | 6.1 | per-unit emission loop (`DerivedJarAssembler`) | 293 units (stdlib), 43 (arrow-core) | emit wall 316 / 181 / 126 / 109 ms at 1 / 2 / 4 / 8 workers (stdlib), 49 / 26 / 17 / 14 ms (arrow-core); `.tasty` bytes identical to 1 worker in every run (293 and 43 files) | WASTEFUL (idle cores) | up to about 200 ms of 2.1 s (about 10%) on stdlib with 8 workers; 2.5x at 4 workers | pipeline review |
| 2 | 4.2/6.3 | `RuntimeBackingPass.apply*` per spec | 377 sidecars for 268 distinct root classes (stdlib), 69 for 50 (arrow-core) | backing stage 426 ms = 20% wall, the largest single stage; a class with k specs is read, parsed, rewritten and written k times: 109 of 377 passes (29%) are repeats on an already rewritten class | WASTEFUL | up to about 29% of the 20% = about 6% wall by grouping specs per class (estimate from the repeat count, not isolated) | pipeline review |
| 3 | 4.4/5.x | explode + exploded-dir walks + jar write | 1981 files (stdlib), 331 (arrow-core) | explode 191 ms + jar 216 ms = 19% wall; 4 full `Files.walk` of the work dir (sidecar guard `anyMatch`, `findSidecars`, attribution, jar write; the MR-jar walk is only the `META-INF/versions` subtree), single walk 26 to 42 ms = about 100 to 170 ms total (5 to 8%) | WASTEFUL | up to about 8% wall from sharing one listing | pipeline review |
| 4 | 6.1b | `allFor` computed twice per unit (emit + `expectedSidecarCount`) | 293 units | second computation 80 ms, 154M alloc: 4% wall, 13% of all allocation | WASTEFUL (factor 2) | 80 ms and 154M per stdlib derivation, trivial change | fix |
| 5 | 1.1 | `Scala3TypePickler` `ByteArray +` per type-arg/wildcard level | type-argument depth d | 5.63M / 21.5M / 84.0M / 335.9M (previous pass); this pass, `Scala3TreePickler` value type: 130.5M (d=2500), 543.5M (5000), 2.27G (10000), 9.30G (20000), ratios 4.16 / 4.17 / 4.10; output only 157,685 bytes at d=20000 (59,000 B allocated per output byte) | SUPERLINEAR (quadratic, waste) | none at real depth (a few levels copy a few hundred bytes); the 20000-deep Deep test allocates 9.3 GB | fix |
| 6 | 1.6 | `RuntimeBackingSpec` nested builders / `JvmErasure` re-walk | object nesting depth d | 10.6M / 39.7M / 152M / 597M at d=500..4000, ratio 3.8 to 3.9; Deep-test spec budget proposed under 20 MB at d=4000 | SUPERLINEAR (waste; output name length is quadratic by format, the lists are not) | none at real depth (6) | fix |
| 7 | 1.7 | `Scala3TypeRef.toString` nested args | type-arg depth | 20.9M / 83.0M / 331M / 1.322G, ratio 4.0 | SUPERLINEAR | none at real depth; diagnostics/messages only | fix |
| 8 | 1.5 | `NameTableWriter.qualified` (`qualifiedFunction`) | dotted-name segments L | 7.70M (2500) / 27.8M (5000) / 105.4M (10000) / 411.0M (20000), ratio 3.61 / 3.79 / 3.90; table size linear (L+1 entries) | SUPERLINEAR (waste: prefix substrings per segment) | none at real name length (under 15 segments) | fix |
| 9 | 1.10 | `MetadataClassExtractor.extractClass` over nested depth | nested class depth d | 2.80M (500) / 8.61M (1000) / 29.2M (2000) / 104.9M (4000), ratio 3.07 / 3.39 / 3.59; about 6 chars per level name, 4000 x 24 KB consistent with per-level full-chain name strings | SUPERLINEAR (name-string bound, not isolated further) | none at real depth (6) | fix (or accept, see note) |
| 10 | 2.4 | `CaseClassSynthesis.copyOverloads` | data-class ctor params n (JVM max 255) | 0.64M (25) / 2.40M (50) / 9.25M (100) / 36.6M (200) / 57.9M (250), ratio 3.77 / 3.85 / 3.96 | SUPERLINEAR but bounded | worst single class 58 MB at the JVM limit; real data classes under 20 params | harmless, bound n <= 255 |
| 11 | 2.1 | `ModuleMapping.migrateMethods` (colliding facade names) | facades F x colliding names K in one package | F sweep (K=20): 16.0M (50) / 39.2M (100) / 110M (200) / 339M (400) / 1.173G (800), ratios 2.44 / 2.81 / 3.08 / 3.46; K sweep (F=50): 49.2M / 151M / 513M / 1.87G / 7.12G, ratios 3.07 / 3.40 / 3.65 / 3.80 (wall 6.7 s at K=800) | SUPERLINEAR on synthetic input (quadratic in each of F and K) | on real stdlib (30 facades max per package, 1073 distinct fn names over 5490 top-level fns) renaming every function unique saves only 9M of 137M map alloc (7% of mapping, under 1% of a derivation), no wall difference (338 to 347 ms colliding vs 384 to 401 ms unique) | accept, watch list |
| 12 | 4.1 | `ClasspathIndex.readBytes` reopens `ZipFile` per class read | classes read | per read about 18.5 KB regardless of jar size (previous pass); stdlib: 1033 resolves x 18.5 KB = about 19 MB = 5% of extraction allocation; `classpathClassBytes` callback (attribution/backing) called 0 times (stdlib) and 5 times (arrow-core) per derivation | WASTEFUL, small | about 5% of extraction allocation, wall not isolated | fix (optional) |
| 13 | 4.3 | `TastyAttributionPass`: `.tasty` read once, class read twice, `hasTastyAttribute` copies class bytes to a `String` | 293 tasty | whole stage 89 ms / 7M alloc (4% wall) | WASTEFUL, small | at most about 2% wall | accept |
| 14 | 1.8 | `JvmDescriptors.internalNameOf` owner chain | owner depth | 40.6K / 84.1K / 151K / 313K at 1000 / 2000 / 4000 / 8000, ratio 1.8 to 2.1 | LINEAR | none | closed |
| 15 | 1.12/1.9 | mapper over type-arg depth; `MetadataTypeMapperImpl.toKotlin` | type-arg depth | mapper 1.77M (2500) / 3.26M / 5.77M / 11.5M (20000), ratio 1.77 to 2.00; metadata mapper 3.90M (2500) / 7.74M / 14.0M / 21.8M (20000), ratio 1.55 to 1.98 | LINEAR | none | closed |
| 16 | 1.13/3.1 | mapper over nested class depth and sibling count | depth 250..4000; siblings 500..4000 | depth 1.42M / 2.84M / 5.68M / 11.35M / 22.7M, ratio exactly 2.00; siblings 2.19M / 4.35M / 8.72M / 17.3M, ratio 1.98 to 2.00 | LINEAR | none | closed |
| 17 | 2.3 | `defaultOverloadDroppedIndexSets` | defaulted non-trailing params d | d=1..6: 21.7K, 32.6K, 52.1K, 90.8K, 169K, 333K (ratio 1.5 to 2.0, overloads 2..7); d=7: cap triggers (74K, 2 methods), d=8..14 linear 86K..180K | GROWS 2x per d up to the cap, then LINEAR | cap holds at d=7; worst 333K per function | harmless, bound = candidate cap |
| 18 | 5.1/5.2 | retained model and classifier cache | classes | retained 21M after GC (stdlib); smallest passing heap 32m (stdlib) / 24m (arrow-core); classifier index about 24.4 MB for 4.69 MB class bytes (previous pass) | LINEAR | none | closed |
| 19 | 7.1/7.5 | one cold JVM per derived Kotlin jar | derived jars on a classpath | cold `ConsumerMain` process: 324 to 357 ms (arrow-annotations, 4 classes), 1076 to 1303 ms (arrow-core, no classpath roots passed), 3080 to 3527 ms (stdlib); bare `java -version` 28 ms; in-process warm derivation of the small jar 10 ms | WASTEFUL (fixed cost about 300 ms) | about 0.3 s per derived jar per process; cached by `DerivedJarCache` on hit | pipeline review |
| 20 | 7.3 | `kettleAttachTasty` always runs (`upToDateWhen { false }`) | compilations | `TastyAttributionMain` on an empty dir as a fresh JVM: 71 / 74 / 75 ms (JVM launch about 28 ms). Gradle-side task overhead (config, javaexec, classpath resolution) not measured | WASTEFUL, small | about 75 ms per compilation per build outside Gradle overhead | accept / pipeline review |
| 21 | 7.4 | `DerivedJarCache.contentHash` per jar per evaluation | jar bytes | SHA-256 + read: stdlib (1.9 MB) 20 ms first call, 1 ms second; arrow-core (0.75 MB) under 1 ms | HARMLESS | under 20 ms per jar | closed |
| 22 | 8.1 | `conversions.scala` Unit conversions | calls | 10^7 calls: `kotlinUnitToScala(kotlin.Unit)` 16 B and 3.89 ns, non-unit 32 B and 4.70 ns, `scalaUnitToKotlin(())` 16 B and 3.86 ns, non-unit 32 B and 4.57 ns, `scalaUnitValueToKotlin(())` 16 B and 4.17 ns; baseline loop (box one `Integer` per iteration) 32 B and 5.32 ns. The 16 B is loop boxing of the index; the conversions add no allocation | HARMLESS | none | closed |
| 23 | 8.2 | `Future.fromSuspend`, synchronous completion | suspend calls | 10^6 calls: 48 B and 16.3 ns per call, vs `Future.successful` 64 B and 5.6 ns (allocations include loop boxing; JIT escape analysis can remove the continuation, so the byte count is JIT-dependent); `suspend(block)` bridge 32 B and 5.0 ns. The Kotlin original `suspend` call was not compared | HARMLESS (about 11 ns over baseline) | none | closed |
| 24 | 1.2/1.3/1.4/1.13(pickler) | owner reference, self-referencing bound, labels/patches copy, companion `firstOrNull` | depth, siblings | previous pass: linear allocation; companion lookup quadratic compares but 15 to 115 ms up to 4000 siblings (real max 9) | LINEAR / HARMLESS | none | closed |
| 25 | 3.3 | `ClasspathIndex.internalNames(root)` | roots | called 2x per derivation on one jar | HARMLESS | none | closed |

Notes on ranks 5 to 9: all four are quadratic re-copy with no effect on real inputs (real nesting at most 6, names short). They are ranked below the three real-input items because the gain exists only on the deep-input shapes the Deep tests already cover. They are the right first fix items if the goal is a clean growth order, because each has a concrete cheaper shape (build children first and concatenate once through the existing `ByteRope`, or an appendable builder; memoize the owner-chain internal name per level; one `StringBuilder` per `toString`; one pass over the segments in `qualifiedFunction`).
Rank 9 is probably not worth a fix on its own: the allocation matches the full-chain name strings every level materializes (per-level name length is quadratic in depth by construction); the open question is whether a level could share its parent's string (not verified).

Rows closed by reading with a stated bound and no number of their own, unchanged from the static census (class H): 1.2, 1.11 (see not measured), 2.2, 2.5 to 2.13, 3.2 (hit rate not measured), 3.4 to 3.8, 4.5, 4.7, 4.9, 5.3 to 5.5.

## Fix list (for the fix phase; assert test-first)

| Item | Site | Before (measured) | Target |
|---|---|---|---|
| F1 | `allFor` twice per unit | 80 ms, 154M alloc, 377 specs built twice (stdlib) | each unit's specs computed once; call-count assertion of 1 per unit |
| F2 | 1.1 `Scala3TypePickler` per-level `ByteArray +` | 9.30G alloc at d=20000 (ratio 4.1 per doubling), 130.5M at d=2500 | ratio per doubling under 2.2; under 100 MB at d=20000 |
| F3 | 1.6 nested spec builders and per-level `internalNameOf` | 597M at d=4000 (ratio 3.8 to 3.9) | ratio under 2.2; under 20 MB at d=4000 |
| F4 | 1.7 `Scala3TypeRef.toString` | 1.322G at depth 4000 (ratio 4.0) | ratio under 2.2 |
| F5 | 1.5 `NameTableWriter.qualified` | 411M at 20000 segments (ratio 3.9) | ratio under 2.2; under 40 MB at 20000 |
| F6 | 4.1 `ClasspathIndex.readBytes` reopen per read | about 18.5 KB per read, 1033 reads, 5% of extract alloc | one open `ZipFile` per root; allocation per read independent of jar size (already true) and reduced by the central-directory read |
| F7 (optional) | 1.10 nested extraction | 104.9M at depth 4000 (ratio 3.6) | ratio under 2.5 if per-level names can share parent strings |

## Pipeline review list (for the algorithm phase)

| Item | Site | Before (measured) | Target |
|---|---|---|---|
| P1 | per-unit emission (6.1) | 316 ms sequential, 126 ms at 4 workers, 109 ms at 8 (stdlib); byte-identical `.tasty` output | emission wall at 4 workers under 0.45x sequential, output byte-identical to sequential on stdlib and arrow-core; audit `AnonymousClassCloner`/ASM visitor state first (not audited) |
| P2 | `RuntimeBackingPass` per-spec rewrite (4.2/6.3) | 426 ms (20% wall), 377 passes over 268 classes | one read-parse-rewrite-write per root class; backing stage under 0.8x of today's |
| P3 | explode / walk / jar (4.4) | explode 191 + jar 216 ms, 4 full walks of 1981 files (26 to 42 ms each) | one file listing shared by the passes; or stream through the zip without exploding; measure again against 407 ms |
| P4 | extraction (31% of allocation) and mapping | extract 386 ms / 370M; map 388 ms / 147M | candidate for the same parallel treatment (6.4 not measured: needs a thread-safe diagnostics sink) |
| P5 | one cold JVM per derived jar (7.1) | about 300 ms fixed per derivation | batch several jars per process, or keep a daemon; compare against 28 ms JVM launch |

## Not measured (reason)

- CI-only runs: no pushes were made, so arrow-core and stdlib numbers are local only. Cold and warm Gradle, sbt and Mill fixture runs (7.1 in-build javaexec count, 7.2 `tocOf` calls on a 30-jar classpath, 7.3 warm no-op Gradle task time, 7.4 hash recomputation per classpath evaluation, 4.8 cache hit and miss across two runs) need those builds and were not run. Only the JVM-process pieces (cold `ConsumerMain`, cold `TastyAttributionMain`, SHA-256) were measured locally.
- 1.11 `IrModuleExtractor` (nested depth, parameters): the IR path needs a compiler run, not reachable from a single-class probe.
- 6.4 parallel extraction: not probed (shared `MetadataDiagnostics` list).
- 6.2 shared-state audit: only the empirical result (outputs byte-identical across 1, 2, 4, 8 workers on stdlib and arrow-core) exists; `AnonymousClassCloner` and ASM visitor per-instance state were not read.
- 8.3 derived forwarders: no emitted bytecode inspected and no loop comparison against the Kotlin member; needs a compiled consumer.
- 8.2 against the Kotlin original `suspend` call: not compared.
- 3.2 `ClasspathIndex.resolve` hit rate; 4.6 non-Kotlin jar scan time; 4.9 versioned-copy re-reads; type-argument depth distribution on real jars; heap peak by `-Xmx` bisect at coarse steps only (24, 32 MB stdlib boundary).
- The CLI `ConsumerMain` passes only `plainJar` and `outJar` to `DerivedJarAssembler` (no classpath roots), so the cold-process arrow-core number is for a derivation without extra classpath; the in-process stage numbers used an explicit classpath.
- Mapper nested class depth 500 overflowed a 256 KiB stack in `KotlinToScala3Mapper` (kotlin-side classes nested 500 deep; passes on a large stack). This is a stack-safety fact, not a growth fact; it was not investigated further (the 4000-deep Deep tests cover the pickler and emitter, not the mapper's class mapping).

## Raw logs

Per-probe raw lines (every n, allocation, wall, ratio): `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/results/` (`mapper.txt`, `emit.txt`, `meta.txt`, `pipeline.txt`, `process.txt`, `heap.txt`, `collision.txt`, `area8.txt`). Probe sources (not committed): `.../scratchpad/probes-archive/`.
