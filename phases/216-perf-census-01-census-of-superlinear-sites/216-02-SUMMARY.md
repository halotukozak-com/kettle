---
phase: 216-perf-census-01-census-of-superlinear-sites
plan: 02
status: complete-local (CI-only rows recorded as not measured)
---
# 216-02 summary

Two local scratch passes (no push, no PR, no repository file changed; probe sources deleted from the worktree and archived in the scratchpad) measured every row that can be reached from a single-class probe, plus a stage-by-stage replay of the whole derivation on kotlin-stdlib 2.5.0-Beta2 (1033 classes), arrow-core-jvm 2.2.3 (164 classes) and a 4-class jar. The ranked table, both hand-off lists and the not-measured list are in `216-RANKED.md`; raw numbers of the first pass are in `216-02-MEASUREMENTS.md`.

Headline results:
- Real-input cost (stdlib warm, about 2.1 s): runtime backing 20%, extraction 18%, mapping 18%, emission 17%, explode 9%, jar write 10%, attribution 4%, a second `allFor` computation 4% (13% of allocation). Emission parallelism recovers about 10% of wall (316 ms to 109 ms at 8 workers, byte-identical `.tasty`).
- Quadratic re-copy confirmed on five sites (type-argument pickling, nested spec builders, `TypeRef.toString`, `NameTableWriter.qualified`, nested class extraction) plus `copyOverloads` (bounded by 255 params) and the facade-collision migration (quadratic in facades and in colliding names on synthetic input, under 1% of a real stdlib derivation). None has a measurable effect at real nesting depth (at most 6 in stdlib/arrow).
- Refuted or closed: zip reopen (about 5% of extraction allocation), default-overload subsets (capped), mapper and metadata type-depth, owner-chain erasure, mapper nested depth and sibling lookup (all linear), heap (stdlib derives in 32 MB), Unit conversions and suspend bridge (no allocation beyond loop boxing; 11 ns over baseline).

Not done: CI-only runs (not pushed), Gradle/sbt/Mill cold and warm runs, IR extractor depth, parallel extraction, forwarder cost, Kotlin-original suspend comparison. Details and reasons in `216-RANKED.md`. Requirement PERF-01 is not ticked here.

No requirement ticked, no repository file modified, no PR opened.

## Orchestrator note (2026-11-19)

Reported by the executing agent; the raw per-n lines are in `216-02-RESULTS/`. Not independently reproduced by the orchestrator. Allocation numbers come from scratch probes on one machine (M2 Pro, JDK 21), so use them for ranking and growth order, not as absolute budgets. CI-only rows (in-build javaexec count, `tocOf` count, Gradle/sbt/Mill cold and warm, cache hit rate) are not measured. Key reading for phase 217: the five quadratic re-copy sites scale about 4x per doubling but do not matter at real nesting depth (at most 6 on stdlib and arrow-core); the larger measured wins are serial per-unit emission, the runtime backing pass re-rewriting classes, explode/jar walks, and `allFor` computed twice per unit.
