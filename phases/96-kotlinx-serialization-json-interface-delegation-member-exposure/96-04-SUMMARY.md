---
phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure
plan: 04
subsystem: closing (gate evidence, docs/FEATURE_PARITY.md disclosure, hand-ticked bookkeeping)
tags: [kotlinx-serialization-json, interface-delegation, gate-evidence, closing-plan]

# Dependency graph
requires:
  - phase: 96-01
    provides: "RED-first bare SC4 acceptance fixture, MetadataMemberExtractionTest D1-D7 unit contracts, FidelityReachDifferentialTest IR-parity assertion"
  - phase: 96-02
    provides: "RED-first JsonObject/JsonArray value assertions, FidelityReachProofTest's tightened delegationMemberDiag.isEmpty() check"
  - phase: 96-03
    provides: "The three-part fix in MetadataMemberExtractor/MetadataClassExtractor/MetadataTypeMapper, and the disclosed IntCellDeleg residual this plan pins"
provides:
  - "96-GATE-EVIDENCE.md: PHASE96-GATE: PASS, with a fresh cache-cleared 8-module gate (2426 tests), full per-module counts, SC1-SC4 re-confirmation from JUnit XML, the three-part fix presence confirmed by grep, real-library generality proof suite outcomes, and base-worktree failure attribution"
  - "IntCellDeleg converted from a value-asserting test into a disclosed tripwire pin (InvocationTargetException wrapping the measured NoSuchMethodError)"
  - "SERFIX-02 ticked [x] in REQUIREMENTS.md; ROADMAP.md Phase 96 section (dated premise corrections, plan checkboxes, Progress row) and STATE.md status block hand-edited"
  - "docs/FEATURE_PARITY.md: old JsonObject Known-gap bullet removed, replaced with a fix row in the Engine fidelity table, plus 3 disclosed residual bullets (java.util.*/CharSequence/Function1 upcast scoped to Phase 99, the IntCellDeleg setter gap, the unmeasured declared-override generalization)"
affects:
  - "Phase 99 (kotlinx-collections-immutable supertype-classifier member visibility): owns the still-disclosed java.util.*/CharSequence/Function1 upcast residual named here"
  - "A future kettle-model change: the IntCellDeleg setter-boxing residual needs a KPropertyDecl field split to separate getter-box from setter-unbox"

tech-stack:
  added: []
  patterns:
    - "Closing-plan gate shape: fresh cache-cleared module gate with base-worktree attribution + a single PHASE{N}-GATE verdict line gating the requirement tick -- mirrors 93/94/95's own closing plans"

key-files:
  created:
    - .planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt
    - docs/FEATURE_PARITY.md
    - .planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "IntCellDeleg's tripwire asserts a java.lang.reflect.InvocationTargetException whose cause is NoSuchMethodError, not a bare NoSuchMethodError -- measured directly: ScalaOracle.invokeObjectMethod's own reflective Method.invoke call wraps the real linkage failure, and JUnit's own test-invocation boundary only unwraps that one level when the test method itself propagates the exception uncaught, not when assertThrows catches it one level earlier. First cut asserting a bare NoSuchMethodError via assertThrows failed with 'expected NoSuchMethodError but was InvocationTargetException', corrected after reading the JUnit XML."
  - "PHASE96-GATE: PASS despite 4 kettle-gradle-plugin test failures, because 3 reproduce byte-for-byte on the pre-phase base cdf1e233 (re-run in a fresh detached worktree, not cited from an earlier phase's own base) and the 4th (ScalaCliExportMillTest, a TimeoutException against repo.scala-lang.org) is the identical network-stall mechanism 95-GATE-EVIDENCE.md already root-caused directly, now additionally confirmed non-deterministic by its own sibling test (ScalaCliExportSbtTest) passing on this very run."
  - "Did not re-run ScalaCliExportMillTest a second time on the base worktree, given its 40-minute per-attempt cost and the fact that its failure mode (network TLS-handshake stall) carries zero code-path coupling to any of this phase's three touched files -- the same disclosure precedent 95-GATE-EVIDENCE.md established for the identical test/host pair."

requirements-completed: [SERFIX-02]

duration: ~3h10m (dominated by the ~2h43m background gate run, itself dominated by kettle-gradle-plugin's long-running KMP/Mill/sbt/scala-cli spike tests)
completed: 2026-10-22
---

# Phase 96 Plan 04: Closing -- gate evidence, disclosure, and hand-ticked bookkeeping Summary

**Proved the three-part interface-delegation member-exposure fix end to end on a fresh, cache-cleared 8-module
gate (2426 tests, only 4 failures, all attributed), pinned the disclosed `IntCellDeleg` setter-boxing residual
as a tripwire, disclosed the fix and its three residuals in `docs/FEATURE_PARITY.md`, and hand-ticked
SERFIX-02 behind a `PHASE96-GATE: PASS` verdict. Phase 96 is closed.**

## Performance

- **Duration:** ~3h10m (the gate itself ran ~2h43m in the background; everything else -- the tripwire fix, docs
  disclosure, gate-evidence writing, bookkeeping -- took well under 30 minutes of active work)
- **Completed:** 2026-10-22
- **Tasks:** 3 completed
- **Files modified:** 7 (1 new gate-evidence file, 6 modified)

## Accomplishments
- Converted `InterfaceDelegationMetadataPathAcceptanceTest`'s `IntCellDeleg` test from a value assertion into
  a disclosed tripwire: it now asserts the exact measured failure
  (`InvocationTargetException` wrapping `NoSuchMethodError: 'void kettle.deleg.IntCell.value_$eq(java.lang.Integer)'`)
  with a KDoc naming the value assertion to restore when the gap closes, per this project's standing
  "never `@Disabled`, pin the measured failure" convention for known engine gaps.
- Ran a fresh, cache-cleared, `--rerun-tasks --continue` gate across all 8 named modules (2426 tests total):
  every module this fix touches directly or through its regression surface (`kettle-metadata-frontend`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-compiler-plugin`, `kettle-testkit`,
  `kettle-coroutines-runtime`) is 100% green, 2342/2342 tests, zero failures, zero errors.
- Reproduced all 3 non-network `kettle-gradle-plugin` failures byte-for-byte on a fresh detached worktree at
  the phase's own pre-phase base (`cdf1e233`), confirming the standing baseline cluster rather than citing an
  earlier phase's reproduction taken on a different base commit.
- Confirmed the 4th failure (`ScalaCliExportMillTest`, a 40-minute `TimeoutException` against
  `repo.scala-lang.org`) is the identical environment-level network stall `95-GATE-EVIDENCE.md` already
  root-caused directly, and additionally confirmed it is non-deterministic rather than a deterministic
  regression: its sibling test exercising the same external host through the sbt plugin
  (`ScalaCliExportSbtTest`) passed cleanly on this very gate run.
- Re-confirmed SC1-SC4 fresh from JUnit XML against the real published `kotlinx-serialization-json-jvm:1.11.0`
  jar and the bare 12-shape generality fixture, including the three-part fix's presence in the shipped
  production code via direct grep, and every real-library proof suite whose derived surface grows under this
  fix staying green.
- Disclosed the fix and its three residuals in `docs/FEATURE_PARITY.md`: removed the stale `JsonObject`
  Known-gap bullet, added a fix row to the Engine fidelity table, extended the existing
  kotlinx-collections-immutable bullet with the still-dropped-upcast residual (explicitly scoped to Phase 99),
  and added two new short bullets for the `IntCellDeleg` setter gap and the unmeasured declared-override
  generalization.
- Finalized `96-VALIDATION.md` (status complete, all rows green, Scope Decision section), corrected
  `ROADMAP.md`'s Phase 96 SC1/SC3 wording with dated premise-correction lines, ticked all phase/plan
  checkboxes and the Progress row, ticked SERFIX-02 in `REQUIREMENTS.md` behind a confirmed
  not-already-ticked precondition check, and hand-updated `STATE.md`'s status block and Current Position.

## Task Commits

Each task was committed atomically:

1. **Task 1a: Pin IntCellDeleg as a disclosed setter-boxing residual tripwire** - `d366e9a2` (test)
2. **Task 1b: Record gate evidence for the interface-delegation member-exposure fix** - `61a64eeb` (docs)
3. **Task 2: Disclose the interface-delegation member-exposure fix and residuals in FEATURE_PARITY.md** - `ff8d5c04` (docs)
4. **Task 3: Close phase -- finalize VALIDATION, correct ROADMAP wording, tick SERFIX-02** - `dbdf580e` (docs)

(Task 2's docs commit landed chronologically before the gate finished and before Task 1's gate-evidence
commit, since the gate ran as a long background job while docs work proceeded in parallel; all four commits
are independent, atomic, and in the plan's intended scope.)

**Plan metadata:** (this commit, made after this SUMMARY is written)

## Files Created/Modified
- `.planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-GATE-EVIDENCE.md` -
  new: gate command/base/HEAD hashes, per-module counts table, SC1-SC4 re-confirmation, the SC4 bare-fixture
  shape table with IntCell's tripwire outcome, the three-part fix presence greps, the real-library generality
  proof-suite table, the failure attribution table (with base-worktree reproduction), the known residuals, and
  the final `PHASE96-GATE: PASS` verdict
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt` -
  `IntCellDeleg`'s test converted from a value assertion to a disclosed tripwire pin (KDoc + `assertThrows`)
- `docs/FEATURE_PARITY.md` - removed the stale `JsonObject` Known-gap bullet; added a fix row to the Engine
  fidelity table; cited the new metadata-path test from the existing Interface delegation row; extended the
  kotlinx-collections-immutable bullet with the still-dropped-upcast residual; added two new residual bullets
  (`IntCellDeleg`, declared-override generalization)
- `.planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-VALIDATION.md` -
  finalized: `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`, every Per-Task
  Verification Map row green, Wave 0 items ticked, a new `## Scope Decision` section, Sign-Off ticked,
  `Approval: approved 2026-10-22`
- `.planning/REQUIREMENTS.md` - SERFIX-02 ticked `[x]`, traceability row set to `Complete`
- `.planning/ROADMAP.md` - Phase 96 summary checkbox and all 4 plan checkboxes ticked; SC1/SC3 dated premise
  corrections added; Progress row set to `4/4 | Complete | 2026-10-22`
- `.planning/STATE.md` - status block replaced with a PHASE 96 COMPLETE paragraph (prior status preserved as
  a nested "Previously:" paragraph, following the file's existing convention), `## Current Position` updated,
  next step `/gsd:plan-phase 97`

## IntCellDeleg tripwire -- measured exception shape (a mid-task correction)

The plan's own instruction named the measured RED message from `96-03-SUMMARY.md`
(`NoSuchMethodError: 'void kettle.deleg.IntCell.value_$eq(java.lang.Integer)'`), but did not specify whether
`ScalaOracle.invokeObjectMethod`'s own reflective dispatch wraps it. First attempt used
`assertThrows(NoSuchMethodError::class.java) { ... }` directly, which failed with `AssertionFailedError:
Unexpected exception type thrown, expected: <NoSuchMethodError> but was:
<java.lang.reflect.InvocationTargetException>` -- confirmed from the JUnit XML, not guessed. Measured directly:
`Method.invoke` (used inside `ScalaOracle.invokeObjectMethod`) does wrap the real linkage failure in
`InvocationTargetException`; it only appears unwrapped when the exception propagates *uncaught* through a
test method body, because JUnit Jupiter's own reflective test-method invocation unwraps exactly one level of
`InvocationTargetException` at that outer boundary -- a level `assertThrows` itself never reaches, since it
calls the lambda directly rather than reflectively. Corrected to the exact pattern already used by
`KotlinLoggingRealLibraryConsumerProofTest`'s own `SetterGapProbe` tripwire
(`assertThrows(Throwable::class.java)`, then assert `thrown.javaClass`/`thrown.cause?.javaClass`/
`thrown.cause?.message`), then re-ran and confirmed GREEN (12/12 `InterfaceDelegationMetadataPathAcceptanceTest`
tests PASSED).

## Decisions Made
- See `key-decisions` in the frontmatter: the `InvocationTargetException`-wrapping shape for the `IntCellDeleg`
  tripwire (measured, not predicted), the `PHASE96-GATE: PASS` verdict despite 4 `kettle-gradle-plugin`
  failures (3 reproduced fresh on this phase's own base, 1 an already-root-caused and now-confirmed
  non-deterministic network stall), and not re-running the network-stall test a second time on base given its
  40-minute cost and zero code-path coupling to this phase's files.

## Deviations from Plan

None beyond the IntCellDeleg exception-shape correction documented above, which the plan itself anticipated
("assert the measured failure") without specifying the exact wrapping -- resolved by direct measurement in
this session, matching the project's own established tripwire pattern (`KotlinLoggingRealLibraryConsumerProofTest`).
Every production-code boundary held: `git diff --stat cdf1e233..HEAD -- '*/src/main/*'` lists exactly the
three files 96-03 was scoped to (`MetadataMemberExtractor.kt`, `MetadataClassExtractor.kt`,
`MetadataTypeMapper.kt`) -- this plan touched zero additional production code, as required (its own scope
guard forbids production-code fixes; any real regression found by the gate would have required a STOP, and
none was found).

## Issues Encountered

None beyond the IntCellDeleg assertion-shape correction above, caught from the JUnit XML on the first targeted
run and fixed before the gate launched.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 96 is fully closed: SERFIX-02 ticked against a `PHASE96-GATE: PASS` verdict, `docs/FEATURE_PARITY.md`
  discloses the fix and its three residuals, `96-VALIDATION.md` is finalized, and `ROADMAP.md`/`STATE.md`
  reflect the close.
- Next unexecuted phase per `ROADMAP.md`: **Phase 97 (exposed-core -- Dangling Nested-Type Reference Fixes,
  EXPOSED-01/02)**. Depends on Phase 94 only (already complete); independent of Phases 95/96/98-102.
- No blockers for Phase 97. The `java.util.*`/`CharSequence`/`Function1` upcast residual this phase disclosed
  is explicitly Phase 99's own mechanism (COLL-01), not Phase 97's.

## Self-Check

Commands actually run in this session, confirming every claim above:

```
git cat-file -e d366e9a2 && git cat-file -e ff8d5c04 && git cat-file -e 61a64eeb && git cat-file -e dbdf580e
=> all 4 commits resolve (confirmed individually, each printed FOUND)

[ -f kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt ]
[ -f docs/FEATURE_PARITY.md ]
[ -f .planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-GATE-EVIDENCE.md ]
[ -f .planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-VALIDATION.md ]
[ -f .planning/REQUIREMENTS.md ] [ -f .planning/ROADMAP.md ] [ -f .planning/STATE.md ]
=> all FOUND

git diff --stat cdf1e233..HEAD -- '*/src/main/*'
=> MetadataClassExtractor.kt | 17 ++++++---
   MetadataMemberExtractor.kt | 43 +++++++++++++++++++---
   MetadataTypeMapper.kt      |  4 ++
   3 files changed, 53 insertions(+), 11 deletions(-)
   (exactly the three files 96-03 was scoped to; this plan added zero production-code changes)

./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPathAcceptanceTest*" --rerun --console=plain
=> BUILD SUCCESSFUL in 1m; 12/12 PASSED, including the IntCellDeleg tripwire

Fresh 8-module gate (rm -rf ~/.kettle/consumer-cache; ./gradlew :kettle-metadata-frontend:test
  :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test
  :kettle-testkit:test :kettle-coroutines-runtime:test :kettle-gradle-plugin:test --rerun-tasks --continue):
=> BUILD FAILED in 2h 42m 37s (only kettle-gradle-plugin failed; computed per-module JUnit-XML counts below)

Per-module JUnit-XML sums (tests/failures/errors/skipped):
  kettle-metadata-frontend  134/0/0/0
  kettle-mapper             398/0/0/0
  kettle-tasty-emitter      746/0/0/0
  kettle-consumer            40/0/0/0
  kettle-compiler-plugin    661/0/0/0
  kettle-testkit            348/0/0/1
  kettle-coroutines-runtime  15/0/0/0
  kettle-gradle-plugin       84/4/0/3
  TOTAL                    2426/4/0/4
=> every module this phase's fix touches is 100% green

grep -F "3|true|false|2|false|2" KotlinxSerializationJsonRealLibraryConsumerProofTest's fresh XML-backed println
grep -F "8|2|true" same
=> both match (SC1/SC2 values)

git worktree add --detach <scratch>/p96-base cdf1e233 && ./gradlew :kettle-gradle-plugin:test
  --tests "*KettleKmpGroundTruthDualTargetTest*" --tests "*MillPluginArrowValidationTest*"
  --tests "*SbtPluginArrowValidationTest*" --rerun --console=plain
=> BUILD FAILED in 10m 14s; 3/3 failures reproduce byte-for-byte (identical exception text, identical
   sha256 pair 2226de46.../ccb14ff8...)
git worktree remove <scratch>/p96-base && git worktree list
=> clean, only the primary tree remains

grep -F "MemberKind.FAKE_OVERRIDE, MemberKind.DELEGATION" MetadataMemberExtractor.kt | wc -l   # 0
grep -F "isOverride = property.kind == MemberKind.DELEGATION" MetadataMemberExtractor.kt | wc -l   # 1
grep -c "internal val PRIMITIVE_BOX_DESCRIPTORS" MetadataClassExtractor.kt   # 1
grep -c '"kotlin/collections/ListIterator"' MetadataTypeMapper.kt   # 2
=> all matched exactly as shown (three-part fix confirmed present at HEAD)

grep -nE "^PHASE96-GATE: (PASS|FAIL)" 96-GATE-EVIDENCE.md   # one match, PHASE96-GATE: PASS
grep -F "own Map-style element access is unreachable from Scala" docs/FEATURE_PARITY.md | wc -l   # 0
grep -c "InterfaceDelegationMetadataPathAcceptanceTest" docs/FEATURE_PARITY.md   # 3
grep -F "[x] **SERFIX-02**" .planning/REQUIREMENTS.md   # matches
grep -E "^(status: complete|nyquist_compliant: true|wave_0_complete: true)" 96-VALIDATION.md | wc -l   # 3
grep -F "2026-10-21 premise correction" .planning/ROADMAP.md | wc -l   # 2
grep -E "^\| 96\. .*\| 4/4 \| Complete" .planning/ROADMAP.md   # matches

git status --short
=> only the 5 pre-existing untracked phase directories (38-, 39-, 40-, 40.1-, 57-); no scratch files,
   no unexpected modifications
```

All checks above were executed in this session and passed/matched as shown.

## Self-Check: PASSED

---
*Phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure*
*Completed: 2026-10-22*
