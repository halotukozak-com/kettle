# Proposed ROADMAP edits for phases 218 and 219

Replace the `**Plans:**` blocks under Phase 218 and Phase 219 in `.planning/ROADMAP.md` with the following. Nothing else changes (checkboxes stay unticked).

## Phase 218

```
**Plans:** 2 plans

Plans:
- [ ] 218-01-PLAN.md — per-stage measurement of the derivation pipeline at three input sizes plus stdlib subsets, growth per stage, named causes, lost-work and shared-state check of the cache and the parallel emission, KEEP/DROP decision per candidate (no source change)
- [ ] 218-02-PLAN.md — fixes for the KEEP candidates test first with bytes unchanged, accepted entries for every other stage; parallel extraction and per-jar batching gated by dashboard decisions (default accept)
```

## Phase 219

```
**Plans:** 2 plans

Plans:
- [ ] 219-01-PLAN.md — guard map: every fixed site has a guard in the normal suite, proven by reverting its fix; missing guards added test first; no wall-clock assertion
- [ ] 219-02-PLAN.md — contributor page docs/contributing/performance.md with rules, evidence and guard links, docs index line, census closed row by row
```

Wave and dependency notes: 218-01 wave 1, 218-02 wave 2 (depends on 218-01); 219-01 wave 1 (reads 218-02 summary, so execute after Phase 218 as the roadmap says), 219-02 wave 2 (depends on 219-01). Phase 219 header already says `Depends on: Phases 217-218`.

Dashboard decisions added (default answer applied when unanswered): `pipeline-parallel-extract-map` (default accept) and `pipeline-batch-jars-per-process` (default accept).

Note for the tick of PERF-01/PERF-02 (read-only finding): see the report; 217-04 is a planned no-op (all three of its items were decided DROP in 217-03).
