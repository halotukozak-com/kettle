---
gsd_state_version: 1.0
milestone: v2.2
milestone_name: Operator Symbols + Arrow Parity
status: planning
stopped_at: Phase 16 context gathered
last_updated: "2026-04-19T12:49:19.447Z"
last_activity: 2026-04-19 — Roadmap written
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-19)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.2 — close v2.1 gaps discovered during Ktor+Arrow validation (operator symbols, Arrow NEL, ULongProgression, test parallelization, Duration UX)

## Current Position

Phase: 16 — Operator Symbol Verification (not started)
Plan: —
Status: Roadmap created; ready to plan Phase 16
Last activity: 2026-04-19 — Roadmap written

```
Progress: [░░░░░] 0/5 phases complete
```

## Performance Metrics

| Metric | v2.1 Baseline | v2.2 Target |
|--------|---------------|-------------|
| Plugin tests | 198 | ≥ 198 |
| Example tests | 578 | ≥ 578 |
| Total tests | 776 | ≥ 776 |
| Generated methods | 1940 | ≥ 1950 |
| Avoidable skips | 44 | ≤ 44 |
| WrapperCompileFailed | 2 (NEL, NSet) | 0 |
| parallelExecution | false | true |

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1 decisions.

v2.2 scoping decisions (locked in questioning):

- Target 4 categories ALL in scope: (1) operator symbols, (2) Arrow NEL/NonEmptySet wrapper fix, (3) ULongProgression receivers, (4) test parallelization + Duration UX
- Success metric: all 4 categories resolved (ambitious)
- Research first: investigate Phase 14 spec vs reality gap for operator symbols, NEL wrapper compile failure, ULongProgression classfile issue
- Post-v2.1 validation findings: KtorArrowDemo (c6c4dcc) ran end-to-end with 44 avoidable skips, 96% reduction, 1940 methods, 200 HTTP response

Hotfix applied between v2.1 and v2.2:

- @deprecated escape regression: `escapeForScalaStringLiteral` helper handles `\`, `"`, `\n`, `\r`, `\t` — Ktor transitive deps triggered multi-line deprecation messages
- Plugin test parallelization disabled (`Test / parallelExecution := false`) — tech debt tracked as v2.2 scope item

v2.2 roadmap decisions:

- Phase ordering: SYM investigation first (16) → Duration UX (17, lowest risk) → NEL (18) → ULR (19) → STATE refactor + gate (20, must be last)
- Phase 20 must follow 16-19: state refactor touches all components; doing it last avoids rebasing functional fixes
- NEVER add ULong progression types to `unsupportedReceiverTypes` — proven 194-test regression (ULR-02)
- Duration UX implemented as hand-written runtime module additions, zero generator changes (DUR-04)

### Pending Todos

None.

### Blockers/Concerns

- Operator symbol generation: Phase 14 spec promised +/-/*//%, actual output has named only. Root cause investigation needed — likely filter or emission path bug
- NonEmptyList / NonEmptySet wrappers fail compile-test with "Not found: type E" + "type ListIterator is not a member of kotlin.collections" — may indicate missing type alias fallback case
- ULongProgression: kotlin-stdlib classfile references unsigned inline class metadata that Scala 3 Dotty classfile reader cannot parse. Cannot simply add to unsupportedReceiverTypes (breaks Phase 14 UByte/UShort operators)
- Shared `@volatile var` state (lastSkippedMethods, lastAmbiguousSkips, conflictingClassProxyObjects) couples tests — refactor to per-invocation return values

## Session Continuity

Last session: 2026-04-19T12:49:19.441Z
Stopped at: Phase 16 context gathered
Resume file: .planning/phases/16-operator-symbol-verification/16-CONTEXT.md
