---
gsd_state_version: 1.0
milestone: v2.5
milestone_name: Empty Skip Reason
status: defining-requirements
stopped_at: Milestone v2.5 started — defining requirements
last_updated: "2026-04-28T11:00:00.000Z"
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.5 Empty Skip Reason — drive avoidable skip floor 36 → 0

## Current Position

Phase: Not started (defining requirements)
Plan: —
Status: Defining requirements
Last activity: 2026-04-28 — Milestone v2.5 started

## Performance Metrics

| Metric | v2.3 Baseline | v2.4 Target |
|--------|---------------|-------------|
| Plugin tests | 261 | ≥ 261 |
| Example tests | 578 | ≥ 578 |
| Runtime tests | 147 | ≥ 147 |
| Total tests | 986 | ≥ 996 (+ TypeMapperCollectionRuleTest ~10) |
| Generated methods | 1950+ | ≥ 1950 (rule semantically equivalent) |
| Avoidable skips | 36 | ≤ 41 (threshold unchanged) |
| parallelExecution | true | true (must stay deterministic) |
| Compile errors | 0 | 0 |
| Phase 25-typemapper-classnamemap-rule P01 | 6 | 3 tasks | 2 files |
| Phase 28-v2.4-success-gate P28-01 | 10 | 4 tasks | 5 files |

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3 decisions.

**v2.4 scope decisions (locked at roadmap):**

- Phase 25 adds `deriveCollectionMapping` as a private fallback consulted after `classNameMap` — classNameMap entries that are handled by the rule are removed (~16 entries); ~25 language-primitive entries remain hardcoded
- Phase 25 rule covers: `kotlin/collections/X` → strip prefix, strip `Mutable`, prepend `java.util.` (with `Iterable` exception → `java.lang.Iterable`); `kotlin/{Throwable,Exception,Error}` → `java.lang.X`; `kotlin/RuntimeException` → `java.lang.RuntimeException`
- Phase 25 must NOT change behavior for any currently mapped entry — TypeMapperTest must pass byte-identical
- Phase 26: CLEAN-BOX-03 is a verification-only task — pre-v2.4 commit e23ffd0 already removed Integer.valueOf from SealedClassGenerator; plan must grep to confirm and not re-do work that is already done
- Phase 26: In ULongRangeSyntax.scala, replace `.asInstanceOf[java.lang.Long].longValue()` with `.asInstanceOf[Long]`, `.asInstanceOf[java.lang.Integer].intValue()` with `.asInstanceOf[Int]`, `.asInstanceOf[java.lang.Boolean].booleanValue()` with `.asInstanceOf[Boolean]` — Scala 3 auto-unboxes on cast
- Phase 26: COMPLETE — 18 boxed-unbox patterns removed from ULongRangeSyntax.scala (CLEAN-BOX-04); 4 Integer.valueOf sites removed from plugin (CLEAN-BOX-01/02, commit a47f775); scalafmt-only reformat of InlineDecompiler.scala committed alongside to satisfy ULongRangeRelayTest guard; 288+147+578 tests green
- Phase 26 depends on Phase 25 to avoid editing the same plugin files concurrently; cleaner conflict-free sequencing
- Phase 27 depends on Phase 25 + 26 so all three plugin cleanup passes touch each file in one sequence only
- Phase 27: `Using.resource` wraps the outermost resource in each try/finally block; nested resources (e.g., InputStream inside JarFile) may each need their own `Using.resource` or can be composed with nested calls — plan determines the exact shape per site
- Phase 27: COMPLETE — 12 try/finally close patterns replaced with Using.resource across 6 files; SealedClassGenerator single JarFile bracket wraps both iteration passes; .nn applied to getInputStream for null-safety; 288+147+578 tests green
- Phase 28: GATE-01 threshold is ≥ 996 not ≥ 986 because TypeMapperCollectionRuleTest adds ~10 new unit tests
- Phase 28: COMPLETE — all 5 GATE criteria satisfied; 1013 total tests (288+578+147), 0 failures; 3×288/288 parallel runs; generated methods >= 1950; avoidable skips <= 41; 0 compile errors

**Permanent hard constraints (carried from earlier milestones):**

- NEVER add `ULongProgression`/`UIntProgression`/`ULongRange`/`UIntRange` to `unsupportedReceiverTypes` — 194-test regression proven in v2.1 (ULR-02)
- `@volatile var` state eliminated in Phase 20 — no regression; all per-invocation state flows through `WrapperResult`/`GenerationResult`/`VerificationResult`
- `parallelExecution := true` enabled since v2.2 — must stay enabled and deterministic
- No new generator features in v2.4 — pure refactor milestone; capability increase blocked
- [Phase 25-typemapper-classnamemap-rule]: deriveCollectionMapping uses jvmCollectionNames allowlist to prevent false positives on unknown kotlin/collections/X types (e.g. Grouping has no java.util equivalent)
- [Phase 25-typemapper-classnamemap-rule]: Use line comments not scaladoc for deriveCollectionMapping — kotlin/collections/* in /** */ terminates the comment due to /* token
- [Phase 25-typemapper-classnamemap-rule]: kotlin/RuntimeException stays hardcoded in classNameMap; kotlin/Error covered by derive rule
- [Phase 28-v2.4-success-gate]: v2.4 pure refactor confirmed — generated method count >= 1950 unchanged (TypeMapper rule semantically equivalent, boxing cleanup, resource management)

### Pending Todos

None.

### Blockers/Concerns

None at roadmap time.

## Session Continuity

Last session: 2026-04-28T11:00:00.000Z
Stopped at: Milestone v2.5 started — defining requirements
Resume file: None
