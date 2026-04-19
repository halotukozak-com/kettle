---
gsd_state_version: 1.0
milestone: v2.2
milestone_name: Operator Symbols and Arrow Parity
status: defining_requirements
stopped_at: Milestone v2.2 started — research phase
last_updated: "2026-04-19T14:20:00.000Z"
progress:
  total_phases: 0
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

Phase: Not started (research phase)
Plan: —
Status: Defining requirements
Last activity: 2026-04-19 — Milestone v2.2 started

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

### Pending Todos

None.

### Blockers/Concerns

- Operator symbol generation: Phase 14 spec promised +/-/*//%, actual output has named only. Root cause investigation needed — likely filter or emission path bug
- NonEmptyList / NonEmptySet wrappers fail compile-test with "Not found: type E" + "type ListIterator is not a member of kotlin.collections" — may indicate missing type alias fallback case
- ULongProgression: kotlin-stdlib classfile references unsigned inline class metadata that Scala 3 Dotty classfile reader cannot parse. Cannot simply add to unsupportedReceiverTypes (breaks Phase 14 UByte/UShort operators)
- Shared `@volatile var` state (lastSkippedMethods, lastAmbiguousSkips, conflictingClassProxyObjects) couples tests — refactor to per-invocation return values

## Session Continuity

Last session: 2026-04-19
Stopped at: Milestone v2.2 started — research phase
Resume file: None
