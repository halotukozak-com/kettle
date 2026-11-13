---
phase: 05-sealed-hierarchies
plan: 05
subsystem: testing
tags: [tasty, scalac, sealed-trait, nested-sealed-hierarchy, exhaustiveness, child-annotation, kotlin]

# Dependency graph
requires:
  - phase: 05-sealed-hierarchies
    provides: "05-03's Scala3TreePickler @Child argument shapes and SEALED-before-TRAIT flag order --
      this plan's hand-built fixtures reuse the pickler as-is, adding zero production code"
provides:
  - "NestedSealedExhaustivenessAcceptanceTest -- real-scalac, live-exhaustiveness proof that a Kettle-
     emitted multi-level sealed hierarchy is exhaustiveness-checked at EVERY level (root covering an
     intermediate node, root expanding the intermediate node into its own leaves, the intermediate node
     directly, and a three-level descent), each proven with a matched exhaustive/non-exhaustive pair"
affects: [05-06-sealed-verification]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "writeHierarchy()/writeDeepHierarchy(): one Scala3TastyEmitter().writeTo() call per named
       Scala3SourceUnit into one shared output directory, mirroring SealedShapeAcceptanceTest's own
       writeUnits() idiom -- reused verbatim for a multi-level (2-deep and 3-deep) hierarchy graph"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedSealedExhaustivenessAcceptanceTest.kt
  modified: []

key-decisions:
  - "Confirmed live (real scalac, both matrix legs): a root-level match that only names an intermediate
     sealed node's own case-class leaves (never mentioning the intermediate node's type at all) is
     genuinely exhaustive -- proving scalac descends into NestedChild's own @Child list while checking a
     match typed over Nested, the root TWO levels up. Nothing in Nested's own annotations mentions
     LeafA/LeafB; the only path from Nested to {LeafA, LeafB} runs through NestedChild's own sealed
     metadata. This is the load-bearing assertion of the whole plan."
  - "Confirmed live three levels deep (kettle.emitted.deep: L1/L2/L3 sealed traits, XLeaf/YLeaf/ZLeaf
     leaves): a match typed over L1 naming only the three leaves is exhaustive, and removing the deepest
     leaf (ZLeaf) is genuinely diagnosed -- direct verification of PITFALLS.md Pitfall 4's warning that
     Scala's sealed is NOT transitive and each level must be checked, not inferred from a two-level result"
  - "Diagnostic TEXT differs measurably between the two matrix legs for the identical non-exhaustive
     fixture: scalac 3.3.8 reports '[E029] Pattern Match Exhaustivity Error' with a single '1 error found'
     line (the warning is promoted straight to an error under -Werror with no separate warning-count line);
     scalac 3.8.4 reports '[E029] Pattern Match Exhaustivity Warning' plus an explicit 'No warnings can be
     incurred under -Werror' line, followed by BOTH '1 warning found' and '1 error found'. Both legs use the
     identical underlying diagnostic code (E029) and message body ('match may not be exhaustive... It would
     fail on pattern case: _: kettle.emitted.LeafB'); only the severity-label wording and warning/error
     line bookkeeping differ. Neither test asserts on this exact wording (both only check for
     'exhaustiv'/'match', case-insensitive, per the plan's own never-weaken-this-assertion rule), so this
     difference is informational, not a test-fragility risk."

patterns-established: []

requirements-completed: []  # Deliberate -- SEALED-01/02/03 stay [ ] Pending; hand-built fixtures only, no Kotlin source involved. Only 05-06 may close them.

# Metrics
duration: 30min
completed: 2026-08-25
---

# Phase 5 Plan 5: Nested Sealed Hierarchy Exhaustiveness Summary

**`NestedSealedExhaustivenessAcceptanceTest` (8 tests, both matrix legs) proves real scalac descends into an intermediate sealed node's own `@Child` list at every level of a hand-built multi-level Kettle-emitted hierarchy, two and three levels deep, each proven by a matched exhaustive/non-exhaustive pair.**

## Performance

- **Duration:** ~30 min
- **Completed:** 2026-08-25
- **Tasks:** 2 completed
- **Files modified:** 1 (new test file only)

## Accomplishments

- Built a two-level hierarchy (`Nested` sealed-trait root / `NestedChild` intermediate node, itself sealed
  with its own two-entry `@Child` list / `OtherChild`, `LeafA`, `LeafB` leaves) entirely from hand-built
  `Scala3SourceUnit`s, each its own `.tasty` file in one shared output directory
- Proved, through real scalac on both matrix legs: a root match covering only the intermediate node is
  exhaustive; a root match that EXPANDS the intermediate node into its own leaves (never mentioning the
  intermediate node's type) is exhaustive -- the load-bearing proof that scalac reads `NestedChild`'s OWN
  `@Child` list while checking a match typed over `Nested`, two levels up; the same expanded match omitting
  one leaf is genuinely diagnosed; and a leaf the TASTY never declared fails to resolve
- Proved the intermediate node (`NestedChild`) is exhaustiveness-checked in its own right, independent of
  the root, with its own matched exhaustive/non-exhaustive pair
- Built a THIRD level (`kettle.emitted.deep`: `L1`/`L2`/`L3` sealed traits, `XLeaf`/`YLeaf`/`ZLeaf` leaves)
  and proved the same descent holds three levels deep -- direct verification of PITFALLS.md Pitfall 4's
  warning that `sealed` is not transitive and must be checked recursively, not assumed from a two-level
  result
- Measured a real, informational difference in scalac's diagnostic wording between 3.3.8 and 3.8.4 for the
  identical non-exhaustive fixture (see `key-decisions`) -- both report the same `E029` code and message
  body, differing only in severity-label wording and warning/error line bookkeeping

## Task Commits

Each task was committed atomically:

1. **Task 1: Two-level hierarchy -- exhaustiveness at the root, including descent into the intermediate node** - `638364d` (test)
2. **Task 2: The intermediate node in its own right, and a third level** - `de7aa44` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedSealedExhaustivenessAcceptanceTest.kt` -
  new: 8 tests, two hand-built hierarchies (`kettle.emitted` two-level, `kettle.emitted.deep` three-level),
  `writeHierarchy()`/`writeDeepHierarchy()` helpers mirroring `SealedShapeAcceptanceTest`'s `writeUnits()`
  idiom

## Decisions Made

See `key-decisions` in frontmatter above. All three are direct real-compiler measurements made while
executing this plan, not assumptions:
1. Root-level descent into an intermediate node's own `@Child` list is real and live, not vacuous.
2. The same descent holds three levels deep, not only two.
3. scalac 3.3.8 and 3.8.4 word the same `E029` diagnostic differently (Error vs Warning label, differing
   warning/error line bookkeeping) for byte-identical input -- both are accepted by this plan's
   case-insensitive `exhaustiv`/`match` assertions, so no test needed adjustment.

## Matched Pairs -- Diagnostic Detail (per this plan's own `<output>` directive)

Four matched exhaustive/non-exhaustive pairs exist. For each, the negative leg's exact diagnostic on both
matrix legs:

**1. Root covering only the intermediate node** -- positive only (no negative leg specified by the plan;
the intermediate-node-direct pair below is what supplies the negative case for `NestedChild`).

**2. Root expanding the intermediate node into its own leaves** (`LeafA`, `LeafB`, `OtherChild` vs. the same
minus `LeafB`):
- **3.3.8:** `[E029] Pattern Match Exhaustivity Error ... match may not be exhaustive. ... It would fail on
  pattern case: _: kettle.emitted.LeafB ... 1 error found`
- **3.8.4:** `[E029] Pattern Match Exhaustivity Warning ... match may not be exhaustive. ... It would fail on
  pattern case: _: kettle.emitted.LeafB ... No warnings can be incurred under -Werror ... 1 warning found
  ... 1 error found`
- Identical message body and pattern-case identification on both legs; only the severity label and
  warning/error line bookkeeping differ.

**3. The intermediate node (`NestedChild`) directly** (`LeafA`, `LeafB` vs. `LeafA` only):
- **3.3.8:** `[E029] Pattern Match Exhaustivity Error ... It would fail on pattern case: _: kettle.emitted.LeafB ... 1 error found`
- **3.8.4:** `[E029] Pattern Match Exhaustivity Warning ... It would fail on pattern case: _: kettle.emitted.LeafB ... No warnings can be incurred under -Werror ... 1 warning found ... 1 error found`
- Same shape as pair 2, same leaf name (both fixtures independently omit `LeafB`).

**4. Three levels deep** (`XLeaf`, `YLeaf`, `ZLeaf` vs. the same minus `ZLeaf`):
- **3.3.8:** `[E029] Pattern Match Exhaustivity Error ... It would fail on pattern case: _: kettle.emitted.deep.ZLeaf ... 1 error found`
- **3.8.4:** `[E029] Pattern Match Exhaustivity Warning ... It would fail on pattern case: _: kettle.emitted.deep.ZLeaf ... No warnings can be incurred under -Werror ... 1 warning found ... 1 error found`

**The "TASTY is really read" discriminator** (a leaf the TASTY never declared, compiled WITHOUT `-Werror`
since an error rather than a warning is expected) is identical on both legs:
`[E008] Not Found Error ... type NeverDeclaredLeaf is not a member of kettle.emitted`, `errorCount >= 1`.

All four diagnostic texts above were captured by a transient, non-committed local run (temporarily flipping
the relevant `assertFalse`→`assertTrue` to force JUnit to print the embedded diagnostic text into the XML
failure report, then reverting via `git checkout HEAD --` -- confirmed zero diff against the committed file
afterward). No test assertion in the committed file depends on the exact wording measured here; every
negative assertion checks only for `exhaustiv`/`match` case-insensitively, per the plan's own
never-weaken-this-assertion rule.

## Deviations from Plan

None - plan executed exactly as written. All 8 tests, both hierarchies, and both matrix legs passed on the
first implementation attempt with no auto-fixes required.

## Issues Encountered

A concurrent process (05-04, running in parallel per this plan's own `depends_on`/wave design) modified
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` and added new files under
`kettle-mapper/` in the same working tree during this plan's execution. These were left completely
untouched and unstaged -- both task commits for this plan (`638364d`, `de7aa44`) contain ONLY the one file
this plan owns (`NestedSealedExhaustivenessAcceptanceTest.kt`), confirmed via `git status --short` before
each commit.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `SEALED-03`'s hand-built-fixture rung is now proven at every level of nesting Kettle's pickler can
  produce: root-over-intermediate, root-expanded-into-leaves (the load-bearing proof), intermediate-direct,
  and three-level descent -- all four as matched exhaustive/non-exhaustive pairs, not single-sided
  assertions
- `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending in `.planning/REQUIREMENTS.md` per
  this plan's own scope (hand-built fixtures only, no Kotlin source involved) -- confirmed unchanged after
  this plan's execution
- Zero production code touched anywhere in the repository by this plan
- 05-06 (real Kotlin source driving the mapper/pickler end to end) can now target this exact multi-level
  shape with confidence that the underlying TASTY mechanism, once emitted, genuinely supports
  every-level exhaustiveness -- no blockers

---
*Phase: 05-sealed-hierarchies*
*Completed: 2026-08-25*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedSealedExhaustivenessAcceptanceTest.kt
- FOUND: 638364d (test(05-05): two-level sealed hierarchy root exhaustiveness, proving descent into an intermediate node's own @Child list)
- FOUND: de7aa44 (test(05-05): intermediate-node-direct and three-level-deep sealed exhaustiveness)
