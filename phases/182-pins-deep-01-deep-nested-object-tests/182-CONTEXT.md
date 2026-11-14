# Phase 182: PINS-DEEP-01 - Deep Nested-Object Tests - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed. Design (plan 01) can run now; implementation (plan 02) is BLOCKED on Phase 151 because it touches `RuntimeBackingSpec` / `RuntimeBackingSpecBuilders` and `Scala3TreePickler`. Backlog 999.4 (spike tests) is excluded: it belongs to v0.29 Phase 163.

## Phase Boundary

Backlog 999.2: `DeepRuntimeBackingSpecTest` (kettle-tasty-emitter, `.../emitter/classfile/`) and `DeepTreePicklerTest` (`.../emitter/pickle/`) are `@Disabled` at 20000 nested objects. The 2026-11-13 partial work showed the output itself is Theta(depth^2): every nested object spells its full owner chain (about 6*d^2 bytes of pickle, about 2.4 GB at 20000, past the 2 GiB `ByteArray` limit) and `allFor` keeps two depth-long internal names per object. `ownerReference` was not the hot spot. Pickle at 2000 deep is still cubic (`concatPicked` / `lengthFramedPicked` re-copy the subtree per level; about 8x per doubling).

So "re-enable at 20000 deep" cannot be met by a constant-factor fix. The design decision is between:
(a) make the algorithms linear/quadratic-with-small-constant where the format allows (stop re-copying subtrees in the pickler: that removes the cubic term; names stay quadratic by the TASTy/classfile format),
(b) re-scope the Deep tests to a depth that finishes in seconds (for example 1000 to 2000) plus a growth-rate assertion (time or byte-size at d and 2d), and delete the 20000 claim, which is then documented as a format limit.
Decided by the user 2026-11-14: BOTH (a) for the cubic term and (b) a reduced depth with a growth-rate assertion; no checkpoint remains.

## Where the code is

- `kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` (`allFor`), `NameTableWriter.kt` (`qualified`, already changed 2026-11-13).
- `Scala3TreePickler` (module kettle-tasty-emitter, pickle package; `concatPicked`, `lengthFramedPicked`, `ownerReference`).
- Tests: `DeepRuntimeBackingSpecTest.kt`, `DeepTreePicklerTest.kt`; a comment `// KNOWN-GAP:` is added to both by Phase 177 plan 02.

## Overlaps and blockers

- Phase 151 added object-in-object kinds to RuntimeBackingSpec; take the files after it lands.
- v0.21/v0.22 test-split work already moved CI so the Deep tests are not run; re-enabling must be confirmed against the CI selector (`.github/scripts/select_tests.py`) so a re-enabled Deep test does not dominate `test-rest` again (time-box assertion or a separate tagged leg).
