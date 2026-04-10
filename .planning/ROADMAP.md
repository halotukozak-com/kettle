# Roadmap: Kettle

## Overview

The generator pipeline already works for whitelisted receivers. This milestone removes that constraint — any Kotlin jar
in, correct Scala extensions out. The path: fix the type-safety root causes that cause compilation failures (Phase 1),
add compile-test validation and remove the whitelist (Phase 2), then verify zero compilation errors across all four
target jars (Phase 3).

## Phases

**Phase Numbering:**

- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [ ] **Phase 1: Type Safety** - Fix root causes of compilation failures (raw generics, boxing, overloads, broken
  decompiler patterns)
- [x] **Phase 2: Validation + Architecture** - Add compile-test safety net and remove allowedReceivers whitelist (completed 2026-04-09)
- [x] **Phase 3: Universal Coverage** - Verify zero compilation errors across kotlin-stdlib, arrow-core, (completed 2026-04-10)
  kotlinx-datetime, kotlinx-io

## Phase Details

### Phase 1: Type Safety

**Goal**: All known type-safety failure categories are handled — the generator produces correct code or cleanly skips
for raw generics, boxed primitives, overloaded arrays, and broken decompiler patterns
**Depends on**: Nothing (first phase)
**Requirements**: TYPE-01, TYPE-02, TYPE-03, TYPE-04, OVER-01, OVER-02, OVER-03
**Success Criteria** (what must be TRUE):

1. Generator dynamically detects raw generic receivers (AtomicReference without [T]) and skips them instead of
   generating uncompilable code
2. Generator dynamically detects unbound type parameters in methods and skips or skips them cleanly
3. Kotlin lambda/inner classes ($-named types) are never decompiled as constructors
4. Array methods with per-primitive-type overloads produce no ambiguity errors
5. Comparator parameter methods either generate correctly or are cleanly skipped with a logged reason
**Plans**: 2 plans

Plans:

- [x] 01-01-PLAN.md — Dynamic generic detection, SkipReason infrastructure, deprecated overload skip (TYPE-01, TYPE-02, TYPE-04, OVER-03)
- [ ] 01-02-PLAN.md — Boxed type mapping expansion, Comparator handling, primitive array overload resolution (TYPE-03, OVER-01, OVER-02)

### Phase 2: Validation + Architecture

**Goal**: A compile-test safety net validates generated output and catches anything heuristics miss; the
allowedReceivers whitelist is removed so any receiver type is accepted if safe
**Depends on**: Phase 1
**Requirements**: VALID-01, VALID-02, VALID-03, ARCH-01, ARCH-02, ARCH-03
**Success Criteria** (what must be TRUE):

1. Post-generation compile-test runs automatically and methods that fail are removed from final output
2. Generator reports a count of skipped methods with their skip reasons after each run
3. No allowedReceivers whitelist exists — unknown receiver types pass through to heuristic checks
4. A minimal problematicReceivers list handles only genuinely conflicting types (unsigned arrays, boxed Array[T])
5. All existing 526 tests continue to pass after whitelist removal
**Plans**: 2 plans

Plans:

- [x] 02-01-PLAN.md — Post-generation compile-test harness with Scala 3 compiler API, skip report, CompileTestFailure tracking (VALID-01, VALID-02, VALID-03)
- [x] 02-02-PLAN.md — Remove allowedReceivers whitelist, re-investigate problematicReceivers via compile-test, receiver count log (ARCH-01, ARCH-02, ARCH-03)

### Phase 3: Universal Coverage

**Goal**: The universal generator runs against all four target jars and produces zero compilation errors while
generating more methods than the whitelisted baseline
**Depends on**: Phase 2
**Requirements**: COV-01, COV-02, COV-03, COV-04, COV-05
**Success Criteria** (what must be TRUE):

1. kotlin-stdlib generates zero compilation errors when processed by the universal generator
2. arrow-core generates zero compilation errors when processed by the universal generator
3. kotlinx-datetime generates zero compilation errors when processed by the universal generator
4. kotlinx-io generates zero compilation errors when processed by the universal generator
5. Total generated method count across modules reaches 900+ (up from 779 baseline)
**Plans**: 2 plans

Plans:

- [ ] 03-01-PLAN.md — Baseline run + 3-round heuristic triage loop to fix compile-test failure categories (COV-01, COV-02, COV-03, COV-04)
- [ ] 03-02-PLAN.md — Final validation gate: clean build, method count assertion (850+), full test suite (COV-01, COV-02, COV-03, COV-04, COV-05)

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3

| Phase                        | Plans Complete | Status      | Completed  |
|------------------------------|----------------|-------------|------------|
| 1. Type Safety               | 1/2            | In progress | -          |
| 2. Validation + Architecture | 2/2 | Complete   | 2026-04-09 |
| 3. Universal Coverage        | 2/2 | Complete   | 2026-04-10 |
