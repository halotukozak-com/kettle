# 216-02 measurements (partial, local probes only)

Source: executor hand-back, 2026-11-18. Not independently reproduced by the orchestrator. Probes were scratch code and are deleted; nothing was committed or pushed.
Environment: Apple M2 Pro, 10 cores, OpenJDK 21.0.11, default Gradle test JVM flags. Allocation = `ThreadMXBean.getThreadAllocatedBytes` around one call after 3 warm-ups, 1 MiB-stack thread. Wall-clock is supporting only.

## Confirmed quadratic with linear output (real re-copy waste)

| Site | Probe | Allocation by depth | Ratio per doubling |
|---|---|---|---|
| 1.6 RuntimeBackingSpec nested builders / JvmErasure re-walk | `allFor` on object chain | 10.6M, 39.7M, 152M, 597M (n=500..4000) | 3.8-3.9x |
| 1.1 Scala3TypePickler ByteArray `+` per type-arg/wildcard level | List nested n deep | 5.63M, 21.5M, 84.0M, 335.9M; at n=20000 9.3G | 3.8-4.2x |
| 1.7 Scala3TypeRef.toString nested args | toString | 20.9M, 83.0M, 331M, 1.322G | 4.0x |

Targets proposed: ratio under ~2.2x per doubling; under ~20 MB at depth 4000 for 1.6.

## Refuted, downgraded or format-bound

- 1.2/1.3 owner chain, self-referencing bound; 1.4 labels and `picked.copy`; 1.13/3.1 sibling pickle and `allFor`: linear allocation.
- 1.4 standalone object chain: allocation ~30x output, output itself quadratic by format. Accept.
- 1.13/3.1 `firstOrNull` companion lookup: quadratic compares, allocates nothing, time roughly linear (15-115 ms for s up to 4000). Bound s to a few thousand.
- 4.1 zip reopen: 100 `bytesOf` reads allocate 1,856,016 bytes each regardless of jar size (1000..16000 entries), ~18.5 KB per read. Static premise refuted. Wall time non-linear and noisy (16, 31, 649, 1073 ms), unexplained, not ranked. fd count flat (77 -> 78 over 2000 reads).
- 3.3 `internalNames(root)`: called twice per derivation from MetadataModuleExtractor (lines 239, 312), both on the single target jar. Harmless.
- 5.2 classifier index: ~24.4 MB retained for 4.69 MB class bytes (~5x) after resolving 1033 stdlib classes. Linear, small.

## Pipeline (kotlin-stdlib 2.5.0-Beta2, 1033 classes, DerivedJarAssembler.assemble)

| Run | Stage | Wall | Alloc | Heap peak |
|---|---|---|---|---|
| cold | extract only | 1387 ms | 398M | 83 MB |
| cold | whole assemble | 4788 ms | 1.245G | 194 MB |
| warm | extract only | 256 ms | 365M | 102 MB |
| warm | whole assemble | 1641 ms | 1.194G | 290 MB |

Extraction is ~16% of warm wall-clock and ~30% of allocation. Output: 2846 skipped entries, 349 diagnostics (partial derivation), jar 2,379,938 bytes. Small fixture assemble: 18-19 ms, 5.9M.

## Not done (rows stay at preliminary class)

CI-only runs (arrow-core, cold/warm Gradle/sbt/Mill), per-stage split beyond extract vs total, 20000-deep chain beyond type-arg pickle, Area 8 emitted-code cost, I/O call counts 4.2/4.3/4.4, probes 1.9-1.12, 2.x, 1.5, tool overhead 7.1/7.3, parallel emission 6.1.
