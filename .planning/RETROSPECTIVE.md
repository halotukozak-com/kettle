# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v1.0 — Universal Generator

**Shipped:** 2026-04-10
**Phases:** 3 | **Plans:** 6 | **Commits:** 42

### What Was Built
- Universal Kotlin→Scala extension generator: any jar in, correct code out, zero manual config
- Dynamic type safety heuristics replacing 50+ manual entries
- Compile-test safety net via Scala 3 Driver API with auto-removal of failing defs
- 1325 generated methods across 4 jars (kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io)
- SkipReason categorized tracking with stderr reporting

### What Worked
- Heuristics-first + compile-test-as-safety-net layering: heuristics caught ~95% of issues, compile-test caught the rest
- 2-plan-per-phase structure kept each plan focused and atomic
- Phase ordering (type safety → validation → coverage) avoided cascading failures
- Dynamic detection (hasUnboundTypeParams) proved far more maintainable than static type lists

### What Was Inefficient
- Phase 1 ROADMAP.md checkbox not updated (shows unchecked despite completion) — minor bookkeeping gap
- Some SUMMARY.md one_liner fields not populated, requiring manual extraction

### Patterns Established
- "Skip instead of error" as core invariant — never break the build, always skip gracefully
- Compile-test harness as universal safety net for any generated code
- SkipReason enum pattern for categorized skip tracking

### Key Lessons
1. Dynamic detection at runtime beats static lists every time — hasUnboundTypeParams replaced 50+ manual entries and catches new cases automatically
2. Compile-test safety net changes the game: you can be aggressive with heuristics knowing compile-test catches anything you miss
3. Boxing edge cases are recursive (nested generics like Iterable<IndexedValue<Char>>) — always check full depth

### Cost Observations
- Model mix: ~30% opus (planning), ~70% sonnet (execution)
- Sessions: ~6 (planning + execution across 2 days)
- Notable: 2-day turnaround from project init to milestone complete

---

## Cross-Milestone Trends

### Process Evolution

| Milestone | Commits | Phases | Key Change |
|-----------|---------|--------|------------|
| v1.0 | 42 | 3 | Established heuristics + compile-test pattern |

### Cumulative Quality

| Milestone | Tests | Methods Generated | Zero Compile Errors |
|-----------|-------|-------------------|---------------------|
| v1.0 | 588 (526 + 62) | 1325 | Yes (all 4 jars) |

### Top Lessons (Verified Across Milestones)

1. Dynamic detection beats static lists — validated across type safety, boxing, and receiver filtering
2. Safety nets (compile-test) enable aggressive heuristics — validated across all 3 phases
