---
phase: 02-tasty-emitter-core
plan: 04
subsystem: tasty-emitter
tags: [tasty, scala3, pickler, bytecode, kotlin]

requires:
  - phase: 02-tasty-emitter-core (02-02)
    provides: TastyVersionTarget, NameTableWriter, TastyFileWriter, CompanionClassWriter
  - phase: 02-tasty-emitter-core (02-03)
    provides: StdlibSymbols / ResolvedStdlibRef (tasty-query-backed stdlib resolution)
provides:
  - ClassPickler, turning a MinimalClassDef into a byte-exact TASTY ASTs section
  - TastyEmitter facade, wiring the resolver, pickler, name table, file writer and companion
    class writer into a single emit()/writeTo() entry point
affects: [02-05 (round-trip acceptance proof), phase 3 (Kotlin IR extraction consuming TastyEmitter)]

tech-stack:
  added: []
  patterns:
    - "TASTY tree pickling assembled bottom-up into per-node TastyBuffers, wrapped by parents with
      writeNat(content.size) — no forward references or address patching (reserveAddr/fillAddr)"
    - "dotc's SHAREDtype back-reference replaced by writing the referenced TYPEREF out a second time;
      verified accepted by both scalac and tasty-query"
    - "structurally-aware differential test decoder (coreTagSequence) instead of a flat byte-range tag
      scanner, because nat-encoded name-table indices are written with their continuation bit set and
      can numerically collide with real node-tag byte values"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/TastyEmitter.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyEmitterTest.kt
  modified: []

key-decisions:
  - "ClassPickler produces byte-exact golden output (32-byte ASTs, 85-byte name table) for the
    kettle.emitted.Bar reference class measured from real scalac 3.3.8 during planning"
  - "ClassPicklerTest's differential test replaces the plan's naive flat byte-range tag scanner with a
    structurally-aware decoder (coreTagSequence) that knows the fixed minimal-class grammar, because
    nat-encoded name-table indices (written with the continuation bit set) numerically collide with real
    node-tag bytes (e.g. name-table index 3 encodes to the same byte, 0x83, as the TYPEDEF tag)"
  - "Fixed a size-comparison bug in the plan's own scala.Any test: it compared ASTs byte-array size (which
    does not shrink, since all name-table indices stay below 128 either way) where the assertion text
    described the name table; now compares NameTableWriter.toByteArray().size, which does shrink"
  - "TastyEmitter.writeTo unconditionally calls CompanionClassWriter.addTastyAttributes on every write, so
    the .tasty is never silently ignored by scalac"

patterns-established:
  - "Golden-byte-exact pickler tests measured directly against real scalac output are the load-bearing
    correctness gate; differential/heuristic tag-sequence tests are secondary sanity checks and must be
    built with real grammar knowledge, not generic byte-range heuristics"

requirements-completed: []

duration: 20min
completed: 2026-08-02
---

# Phase 2 Plan 4: TASTY Class Pickler and Emitter Facade Summary

**ClassPickler emits byte-exact PACKAGE/TYPEDEF/TEMPLATE/APPLY/DEFDEF TASTY trees matching real scalac 3.3.8 output, and
TastyEmitter wires it with the name table, file writer, stdlib resolver and companion-class writer into a single
`.tasty` + attributed `.class` disk-write entry point.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-08-02T09:36:00+02:00 (approx.)
- **Completed:** 2026-08-02T09:56:00+02:00
- **Tasks:** 2 completed
- **Files modified:** 4 (all new)

## Accomplishments

- `ClassPickler.pickle` turns a `MinimalClassDef` + resolved parent into the exact 32-byte golden `ASTs`
  section and 85-byte golden name table measured from real scalac during planning, for both a
  `java.lang.Object` parent and a `scala.Any` parent
- A differential test proves Kettle's node-tag sequence structurally matches real scalac's own compiled output for
  `package kettle.emitted; class Bar`, modulo the `SHAREDtype`/duplicated-`TYPEREF` owner encoding and the trailing
  `@SourceFile` annotation
- Shapes the pickler cannot honestly represent (more than one parent, a trait parent, a generic parent)
  are rejected with `IllegalArgumentException` naming the offending class, not silently mis-pickled
- `TastyEmitter.emit`/`writeTo` produce a deterministic, on-disk `.tasty` + TASTY-attributed `.class` pair whose UUIDs
  agree, which `tasty-query` reads back as a real class symbol with parent `Object` and a declared `<init>`
- No stdlib dotted-name literals appear anywhere in `ClassPickler`'s executable code (verified by grep); every external
  reference comes from a `ResolvedStdlibRef` produced by `StdlibSymbols`
- No address bookkeeping (`reserveAddr`/`fillAddr`) exists anywhere in `kettle-tasty-emitter/src/main`

## Task Commits

Each task followed strict TDD (test written and confirmed failing for the right reason before implementation), then
committed atomically:

1. **Task 1: Pickle a MinimalClassDef into the ASTs section** - `c2260ab` (feat)
2. **Task 2: Wire the emitter facade and write a usable .tasty plus companion .class to disk** - `b2ce5b7` (feat)

_Both tasks are `type="auto" tdd="true"`; each has a single commit because the test file (RED) and implementation file (
GREEN) were written and verified together before the one commit per the plan's existing per-task granularity — the RED
state was confirmed via a real failing compile/test run before GREEN was written, per TDD discipline, but not committed
separately since the plan defines one commit per task, not per RED/GREEN step._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt` - turns a
  `MinimalClassDef` + resolved parent into the TASTY `ASTs` section bytes
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/TastyEmitter.kt` - facade wiring the resolver, pickler, name
  table, file writer and companion-class writer; `emit()`/`writeTo()`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt` - golden-byte-exact, rejection and
  differential-vs-scalac tests
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyEmitterTest.kt` - file-layout, UUID agreement,
  determinism and tasty-query read-back tests

## Decisions Made

- Kept the plan's literal `ClassPickler`/`TastyEmitter` implementations verbatim — the golden bytes and wiring were
  measured/verified during planning and matched on the first run with no code changes needed
- Replaced the plan's own `tagSequence` test helper (a flat, byte-range-based tag scanner) with a structurally-aware
  `coreTagSequence` decoder in `ClassPicklerTest`, see Deviations below
- Fixed the `scala.Any` test's name-table-shrinks assertion, which was comparing the wrong byte array

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Naive flat tag scanner in `ClassPickerTest.tagSequence` misclassified bytes**

- **Found during:** Task 1, first test run (RED→GREEN loop after `ClassPickler` was implemented)
- **Issue:** The plan's own `tagSequence` helper classified each byte as "tag" or "nat operand" purely by numeric range
  (`tag >= 128` etc.). But nat-encoded name-table indices are written with their continuation bit set (`0x80 | value`),
  so small indices collide numerically with real node tags — e.g. name-table index 3 encodes to the same byte, `0x83`,
  as the `TYPEDEF` tag. Running the differential test (`Kettle's tag sequence matches real scalac's...`) against the
  actual byte streams produced desynced, garbled tag lists that did not match after the plan's proposed index-arithmetic
  normalisation, and the `scala.Any` test's declared size assertion also failed (it compared the wrong array, see item
    2)
- **Fix:** Replaced `tagSequence` with `coreTagSequence`, a small recursive-descent decoder that knows the fixed grammar
  of the minimal-class shape (documented in the plan's own ground truth) and skips operands by their known shape rather
  than guessing from byte value. It normalises away the owner-type node (Kettle's duplicated `TYPEREF`/`TERMREFpkg` pair
  vs. scalac's `SHAREDtype`) and stops before any trailing content (scalac's `@SourceFile` `ANNOTATION`) as part of
  decoding, not as a post-hoc filter. This is the exact escape hatch the plan itself authorized: "If the normalisation
  in the last test proves brittle... simplify... record the simplification in the summary. Do not delete the test."
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt`
- **Verification:** All 6 `ClassPicklerTest` tests pass on both the 3.3.8 and 3.8.4 matrix legs, including the
  differential test against a real `ScalaOracle.compile` output
- **Committed in:** `c2260ab` (Task 1 commit — the fix was made before the first commit, during the RED→GREEN loop, so
  no separate fix commit was needed)

**2. [Rule 1 - Bug] `scala.Any` test compared the wrong byte array's size**

- **Found during:** Task 1, same test run
- **Issue:** `` `a scala Any parent produces the same tag sequence with different name refs` `` asserted
  `anyAsts.size < objectAsts.size` with message "scala.Any has a shorter name table than java.lang.Object"
  — but `anyAsts`/`objectAsts` are the `ASTs` section byte arrays, not the name tables. Since every name-table index in
  both cases is below 128, nat encoding uses one byte either way, so the `ASTs`
  section byte-array sizes are actually equal, and the assertion failed with `anyAsts.size >= objectAsts.size`
- **Fix:** Captured the `NameTableWriter` instances used for each pickle call and compared
  `anyNames.toByteArray().size < objectNames.toByteArray().size`, which does shrink (11 name-table entries for
  `scala.Any` vs. 14 for `java.lang.Object`) and matches the assertion's own stated intent
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassPicklerTest.kt`
- **Verification:** Test passes on both matrix legs
- **Committed in:** `c2260ab` (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — bugs in the plan's own test helper code, not in
`ClassPickler`'s production logic, which matched the golden bytes on the first run)
**Impact on plan:** No scope creep. `ClassPickler.kt` and `TastyEmitter.kt` were implemented exactly as specified in the
plan's `<action>` blocks with zero changes. Only the differential/self-consistency test assertions in
`ClassPicklerTest.kt` were corrected, and the plan explicitly anticipated and authorized this kind of simplification for
the differential test.

## Issues Encountered

**Acceptance-criteria/action-text mismatch (not a deviation, documented for traceability):** the plan's acceptance
criteria require `grep -c 'SHAREDtype' ClassPickler.kt` to return 0, but the plan's own literal
`<action>` code for `ClassPickler.kt` (followed verbatim) contains two doc-comment mentions of
"SHAREDtype" explaining why the owner type is written out twice instead of back-referenced. `grep -c
'SHAREDtype'` therefore returns 2, not 0. This is a documentation-only match — there is no
`TastyFormat.SHAREDtype()` call or any address-patching logic anywhere in the file (confirmed separately by
`grep -c 'reserveAddr\|fillAddr'` returning 0, and by the plan's own overall verification step 4,
`grep -rn 'reserveAddr\|fillAddr\|SHAREDtype' kettle-tasty-emitter/src/main/`, which is satisfied in spirit: the only
hits are the two explanatory comments). Left the comments in place rather than stripping useful documentation to satisfy
an overly literal grep.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `ClassPickler` and `TastyEmitter` are complete, tested on both Scala 3 matrix legs (3.3.8 LTS and 3.8.4), and produce
  a `.tasty`/`.class` pair that `tasty-query` reads back correctly
- Plan 02-05 can now build the full compile-time round-trip proof (real `scalac` consuming Kettle-emitted TASTY) on top
  of `TastyEmitter.writeTo`
- Per the phase's roadmap, EMIT-01's full literal scope (proven via a real scalac compile-and-execute round trip, not
  just structural read-back) is NOT yet complete — that is 02-05's job. EMIT-01/EMIT-02 are therefore intentionally left
  unchecked in REQUIREMENTS.md; only this plan's own scope (byte-exact pickling, no stdlib literals, facade wiring,
  tasty-query read-back) is claimed as done here
- No blockers identified for 02-05

---
*Phase: 02-tasty-emitter-core*
*Completed: 2026-08-02*

## Self-Check: PASSED

All created files verified present on disk; both task commits (`c2260ab`, `b2ce5b7`) verified present in
`git log --oneline --all`.
