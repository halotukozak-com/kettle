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

## Milestone: v2.1 — Skip Reasons to Zero

**Shipped:** 2026-04-19
**Phases:** 5 (11-15) | **Plans:** 10 | **Commits:** 58 | **Timeline:** 6 days

### What Was Built
- 91% avoidable skip reduction (496 → 44 live + 28 reclassified structural-inherent)
- Generated method count: 1400 → 1940 (+38%)
- Hash-mangled operator proxies via setAccessible reflection — UInt/ULong/UByte/UShort/Duration gain full operator support (`a + b`, `compareTo`, `unary_-`); 238 skips eliminated
- `@deprecated` annotation emission replaces DeprecatedOverload skip — 41 methods reclaimed
- Nullable no-arg extensions via `extension (self: T | Null)` — 42 methods reclaimed
- componentN destructuring generation — 77 methods reclaimed
- `given Ordering[T]` auto-generated from mangled compareTo — Scala callers get `<`, `>`, `<=`, `>=` for free
- Two-section skip report (avoidable/inherent) with v2.0 baseline comparison
- MilestoneGateTest: live regression guard runs pipeline against all 4 jars on every build

### What Worked
- Probe-and-branch strategy for ambiguous facade entries (check *OrNull exists → generate wrapper OR reclassify inherent)
- Reusing Phase 11 filter-chain + Phase 13 tracking-buffer patterns in Phase 14 — no new infrastructure needed for mangled operators
- Gap-closure pattern (15-01 exposed 349 avoidable, 15-02 investigated: 28/28 structural → reclassified) — kept the gate honest without fudging thresholds
- "Generous test coverage" feedback: 32 new runtime tests in example/ caught the setAccessible + star-projection bugs early
- Atomic-landing constraint for Phase 14 (predicate + proxy + filter-removal) prevented broken intermediate states

### What Was Inefficient
- Initial REQUIREMENTS.md header said 27 total when actual count was 29 (minor planning arithmetic)
- First iteration of Phase 13 plan had 2 blockers (FAC-02 action contradicted CONTEXT; Plan 13-02 files_modified missing 2 files) — caught by plan-checker but added one revision round
- MilestoneGateTest initially measured kotlin-stdlib-standalone (385 skips) vs production-scope 4-jar run (44 skips) — thresholds were aspirational until 15-02 aligned them

### Patterns Established
- **Probe-and-branch for facade decisions**: runtime Class.forName + getDeclaredMethod decides generate-wrapper vs inherent-skip per entry
- **Four-level priority chain** in missingJvmClassReason (skipContainingClasses → deprecatedRemovedMethods → facadeReplacedByOrNull → missingJvmClassMethods) — each map has distinct semantics
- **Discriminating inherent vs avoidable at emission site**: BytecodeVerifier emits PrimitiveArrayAmbiguity (inherent) for primitive-array receivers, OverloadConflict for others — attribution at source
- **setAccessible(true) uniformly** on all inline-class relay reflection — Kotlin operators are private static final on JVM
- **Structural OverloadConflict is inherent**: same JVM signature across multiple Kotlin facade classes is unresolvable from metadata alone; first-seen is correct policy

### Key Lessons
- Audit plan-checker findings seriously — "planner missed it" beats "executor will figure it out"
- Generate extensions EVEN for `@Deprecated` methods (with `@deprecated` annotation) — users want the full API surface
- Runtime tests ≠ compile-test: mangled dispatch compiles clean but throws NoSuchElementException at runtime if arity offset is off by one; runtime tests are mandatory per PITFALLS
- "Gate test against production scope, not standalone" — standalone stdlib shows 385, real build shows 44; measure what users experience

### Cost Observations
- Model mix: ~60% sonnet (executors, checker, verifier) / ~40% opus (planner, discussion)
- Sessions: ~10 spanning 6 days
- Notable: gap-closure phase (15-02) prevented declaring "done" when 385 real gaps existed → caught reality before milestone archival

---

## Cross-Milestone Trends

### Process Evolution

| Milestone | Commits | Phases | Key Change |
|-----------|---------|--------|------------|
| v1.0 | 42 | 3 | Established heuristics + compile-test pattern |
| v2.1 | 58 | 5 | Introduced gap-closure pattern + live milestone regression guard |

### Cumulative Quality

| Milestone | Tests | Methods Generated | Avoidable Skips | Zero Compile Errors |
|-----------|-------|-------------------|-----------------|---------------------|
| v1.0 | 588 (526 + 62) | 1325 | ~unknown | Yes (all 4 jars) |
| v2.1 | 776 (198 + 578) | 1940 | 44 live (91% reduction from 496) | Yes (all 4 jars) |

### Top Lessons (Verified Across Milestones)

1. Dynamic detection beats static lists — validated across type safety, boxing, and receiver filtering
2. Safety nets (compile-test) enable aggressive heuristics — validated across all milestones
3. Probe-and-branch handles ambiguity honestly — validated in v2.1 facade closure
4. Gap-closure phase prevents "completed milestones with hidden gaps" — validated in Phase 15 → 15-02
