---
phase: 219-perf-guard-01-growth-guards-and-closure
plan: 01
subsystem: testing
tags: [growth-guards, allocation, revert-check]
requires: [218-02, 218-03, 218-04]
metrics:
  completed: 2026-11-19
---

# Phase 219 Plan 01: growth guards for the fixed sites (partial: docs plan still open)

PERF-04 stays OPEN (partial: PERF-04 needs the docs and closure plan). Requirements, roadmap and state files untouched.

- Every fixed site (#218, #219, #221, #234) has a guard in the normal suite; each guard was seen RED with its fix reverted (or old behavior reintroduced) and GREEN on main. See 219-01-GUARD-MAP.md.
- 218-03 (rejected, no code) and 218-04 (#238, proof tests only) added no fixed site.
- New guard: DefaultOverloadSubsetCapTest pins MAX_DEFAULT_SUBSET_CANDIDATES = 64 (at cap all subsets, above cap only size-1 subsets, count pinned).
- Shrunk: ModuleExtractionScansTest allocation case (9.2 s to 4.3 s), still red on the pre-fix extractor (ratio 3.05, 157 MB vs 45 MB).
- PR #239 (non-draft, head abce7fa4d, not merged). Local: detektTest (mapper, metadata-frontend), root ktlintCheck, version-literal lint snippet pass. PR CI: see the PR.
- Flags: ParallelEmissionTest.kt:76 latch fail-fast (300 ms, not an elapsed-time assertion); assertTimeoutPreemptively in DeepRuntimeBackingSpecTest.kt:71 and DeepTreePicklerTest.kt:107 are duration assertions beside ratio guards, left unedited for the owner.
- Not verified: second JDK (CI matrix has only 21); ParallelEmissionTest stdlib determinism case (5.8 s) not shrunk; PR CI result not yet available at time of writing.

Deviations: reverts of nested-spec, extract, spec-once and parallel conflicted with later commits; used parent-file restore or a one-line reintroduction instead (documented in the map).
