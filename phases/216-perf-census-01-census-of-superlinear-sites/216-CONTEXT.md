# Phase 216: PERF-CENSUS-01 - Census of Superlinear and Wasteful Sites - Context

**Gathered:** 2026-11-18 (planning only)
**Status:** Planned, not executed. Milestone v0.33 scope is drafted and not yet user-approved (see ROADMAP v0.33 bullet); execution waits for that approval. Phases 217-219 stay unplanned until the census table exists.

## Phase Boundary

Produce one ranked table (`CENSUS.md` in this directory) of every place where cost can grow faster than the input or where work is repeated or wasted, each row with its input dimension, a class (linear / superlinear / wasteful / harmless with a stated bound) and a measurement. The table is the work list for Phases 217 (fixes) and 218 (pipeline review). Read-only against the repository: no source edits, no PRs, no committed timing tool.

## Reference case (what a "proven" row looks like)

Backlog 999.2, closed by an earlier phase: re-copying the owner chain per nested object made pickle output cubic in depth (`concatPicked`, `lengthFramedPicked`, `ownerReference` -> `ownerModuleTypeRefFunction`, and `RuntimeBackingSpec.allFor`); the fix plus the depth sweep (500/1000/2000/4000) and the enabled Deep tests at depth 4000 are the template. Names stay Theta(depth^2) by the TASTy/classfile format, so the census must separate "format-bound" growth (accept, state the bound) from "re-copy" growth (fix).

## Where the code is (origin/main, 2026-11-18; re-resolve at execution)

- `Scala3TreePickler` is now four files in `kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/`: `Scala3TreePickler.kt` (trees), `Scala3TypePickler.kt` (types, the largest recursion cluster), `Scala3MemberPickler.kt`, `PickledFragments.kt`; plus `ByteRope.kt`, `NameTableWriter.kt`, `ClassPickler.kt`, `TastyFileWriter.kt`. Any 999.2-era reference to a single `Scala3TreePickler.kt` is stale.
- `DeepRecursiveFunction` mentions in `src/main`: 80 over 14 files (compiler-plugin `IrModuleExtractor`, mapper `FunctionMappingProperty`/`NestedClassRouting`/`Scala3TypeMapping`, metadata-frontend `MetadataClassExtractor`/`MetadataTypeMapperImpl`, model `KotlinDecls`/`JvmErasure`/`Scala3Tree`, emitter `RuntimeBackingSpecBuildersNested`/`NameTableWriter`/`Scala3TreePickler`/`Scala3TypePickler`, util `DeepRecursive`). The roadmap's "about 190 uses over 13 files" counts call sites (`callRecursive`) and is not reproduced by that grep; plan 01 records the real counts of both.
- Other suspects named in the milestone bullet: `RuntimeBackingSpecBuilders*.kt` nested specs, type-parameter qualifier and wildcard bounds in the pickler, `Scala3Tree.kt`, `JvmErasure.internalNameOf`.
- Pipeline and tooling for areas 4-8: `kettle-consumer/.../DerivedJarAssembler.kt` (per-unit emission, parallelism), `kettle-consumer-support/.../DerivedJarCache.kt`, `kettle-gradle-plugin`, `kettle-sbt-plugin`, `kettle-mill-plugin`, `kettle-runtime` (emitted-code cost counterpart).
- Existing census tooling: `.planning/tools/kotlin_census.py` (per-module lens counts over `src/main`, comment/string-stripping `strip()`, regex table `LENS_PATTERNS`, tests in `test_kotlin_census.py`). Reuse its `strip()` and module walk; do not fork its lens table.
- Real inputs: arrow-core (see `.github/scripts/arrow_modules.py` and the `Arrow*AcceptanceTest` classes in `kettle-compiler-plugin`), a stdlib-sized jar (kotlin-stdlib from the Gradle cache), generated 20000-deep chains (as in `DeepTreePicklerTest`, `DeepRuntimeBackingSpecTest`, `DeepNameTableTest`).

## Decisions (from the milestone bullet and roadmap criteria; treated as locked)

- D-01 Measure first: every suspect gets a number from a test (cost at n and 2n, allocation count, heap peak or call count); never from reading code alone.
- D-02 No committed timing tool and no wall-clock thresholds (Phase 159 stays dropped). Probes are scratch tests in a throwaway worktree, deleted after the numbers are recorded in CENSUS.md.
- D-03 Eight areas: recursive sites; collection and string loops; lookups and data structures; I/O and metadata reads; memory; parallelism; tool overhead; emitted-code runtime cost.
- D-04 Each row: area, site (file:symbol), input dimension, class, measurement (method, n values, result), bound if harmless, ranking score.
- D-05 Rank by gain (growth order or waste) against how large the dimension gets on real inputs; top rows become the 217/218 list.
- D-06 Read-only against the repo; planning files only; no GSD identifiers (phase, plan, requirement IDs) in anything that reaches the repo, including scratch branch names, probe test names and commit messages.
- D-07 CI and targeted runs only: no full local suites. Local runs are single-class `--tests` filters in the scratch worktree; whole-pipeline runs on arrow-core and the stdlib jar go through a throwaway CI-only branch that is never opened as a PR.

## Out of scope

Fixing anything (Phase 217), pipeline stage review beyond what is needed to rank suspects (Phase 218), guard tests and docs (Phase 219), resurrecting a timing tool, the Deferred ideas of the milestone.

## Claude's discretion

Probe harness shape (plain JUnit with `ThreadMXBean.getThreadAllocatedBytes` for allocation, counters via a test-local wrapper or a debugger-free instrumented copy in the scratch worktree), the ranking formula (documented in CENSUS.md), row granularity (one row per function group when sites share a shape).
