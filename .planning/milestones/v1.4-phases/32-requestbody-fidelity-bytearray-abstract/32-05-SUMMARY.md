---
phase: 32-requestbody-fidelity-bytearray-abstract
plan: 05
subsystem: testing
tags: [kotlin, scala3, tasty, golden-byte-audit, abstract-flags, kettle-tasty-emitter, requestbody, okhttp]

requires:
  - phase: 32-requestbody-fidelity-bytearray-abstract
    plan: 02
    provides: "the 32-02-prefix-baseline.txt per-module pre-fix engine-suite counts this plan diffs its post-fix run against"
  - phase: 32-requestbody-fidelity-bytearray-abstract
    plan: 04
    provides: "the ABSTRACT-01 placeholder-rhs/explicit-ABSTRACT-flag fix and AbstractFlagGroundTruthTest's own pinned structural position -- the widened byte surface this plan audits"
provides:
  - "32-GOLDEN-MOVEMENT.md -- the complete, individually classified, individually explained audit of every golden-byte expectation ABSTRACT-01 moved: 9 entries, all PLACEHOLDER_RHS_INSERTED, 0 UNEXPECTED, all in kettle-tasty-emitter's Scala3TreePicklerTest"
  - "the two updated golden constants (GOLDEN_BOX_ASTS 86->88 bytes, SOLO_PRE_ENUM_ASTS 72->73 bytes) with dated KDoc notes explaining the movement and why no scalac-ground-truth relationship applies"
  - "a mechanical uniformity proof: both literal byte-array diffs decoded with AstDecoder and compared node-by-node; the emitter's own three UNITconst write sites (defDef/valDef/mutableSetterDefDef) confirmed exhaustive"
  - "investigated (not assumed) confirmation that MutablePropertyGroundTruthTest, AuxConstructorGroundTruthTest, ExtensionGroundTruthTest, IntersectionBoundGroundTruthTest, Scala3ShapeGroundTruthTest, ClassPickerTest, Scala3TastyEmitterTest and all of kettle-compiler-plugin's 451 tests are structurally immune to this movement (real-scalac-measuring, a different pickler, header-only, or behavior-only)"
  - "the full eight-module engine suite green on the default leg (219 classes / 1592 tests / 0 fail), with every non-zero delta vs 32-02's 177c/1338t/0f baseline individually explained"
  - "all four ROADMAP Phase 32 success criteria proven at rung 3 with literal executed values, both anti-vacuity guards, and four carry-forward findings for 32-06"
affects: [32-06]

tech-stack:
  added: []
  patterns:
    - "AstDecoder-based before/after node-tree comparison as the mechanical (not eyeballed) proof that a golden-byte diff is exactly the expected insertion"
    - "investigate-the-negative-space discipline: for every file a plan's own 'known-affected' list named but which did NOT move, read the file to confirm WHY it is structurally immune, rather than trusting a clean test run alone"

key-files:
  created:
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/32-GOLDEN-MOVEMENT.md
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-05-postfix-full-suite-scala-3.8.4.txt
    - .planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-05-rung3-all-sc-scala-3.8.4.txt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "Every one of the 9 movements is classified PLACEHOLDER_RHS_INSERTED, not BOTH or ABSTRACT_FLAG_ADDED -- neither BOX_UNIT nor SOLO (the two fixtures Scala3TreePicklerTest's golden constants cover) has any abstract member, so only the placeholder-rhs half of 32-04's fix is exercised by these two constants"
  - "The plan's own literal verify one-liner `grep -c 'TastyFormat.UNITconst()' == 3` measures 4, not 3, because a pre-existing (32-04, frozen) KDoc line at Scala3TreePickler.kt:627 happens to quote that exact substring in backticked prose. Documented as a measured quirk (the same class of issue as 32-01/32-02's own BSD wc-l finding) rather than silently reconciled or worked around by editing frozen src/main; the SEMANTIC claim (exactly three functions call writeByte(TastyFormat.UNITconst())) is verified true by reading all five matched lines individually."
  - "GOLDEN_BOX_ASTS/SOLO_PRE_ENUM_ASTS carry NO 'relationship to real scalac' line -- both are Kettle-self-measured regression goldens (frozen pickler output captured once), not real-scalac ground-truth constants, confirmed by reading their own KDoc/provenance before writing the audit entries"

patterns-established: []

requirements-completed: []

duration: 62min
completed: 2026-09-10
---

# Phase 32 Plan 05: RequestBody Fidelity -- Golden-Byte-Movement Audit Summary

**Every one of the 9 test expectations 32-04's ABSTRACT-01 fix moved is individually read, classified (all 9: `PLACEHOLDER_RHS_INSERTED`, 0 `UNEXPECTED`), and explained in `32-GOLDEN-MOVEMENT.md`; both affected golden byte arrays are mechanically decoded and diffed (not eyeballed) to prove the only change is the expected one-byte `UNITconst` insertion at the one structural position `AbstractFlagGroundTruthTest` pins; the full eight-module engine suite is green (219 classes / 1592 tests / 0 fail) with every count delta explained; and all four ROADMAP Phase 32 success criteria are proven at rung 3 with literal executed values.**

## Performance

- **Duration:** ~62 min
- **Started:** 2026-09-10T04:54:20Z
- **Completed:** 2026-09-10T05:56Z
- **Tasks:** 3
- **Files modified:** 4 (3 created, 1 modified)

## Accomplishments

- Ran the full eight-module engine suite (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`/`kettle-consumer`/`kettle-consumer-support`/`kettle-testkit`/
  `kettle-compiler-plugin`, `--rerun-tasks`, default leg) twice: first RED (exit 1, `BUILD FAILED in
  20m 10s`) with exactly 9 failures, all in `kettle-tasty-emitter`'s `Scala3TreePicklerTest`, and zero
  failures anywhere else in the entire suite; then GREEN (exit 0, `BUILD SUCCESSFUL in 20m 9s`) after
  this plan's own updates.
- Wrote `32-GOLDEN-MOVEMENT.md` (407 lines): an opening paragraph on why Phase 31's zero-movement bar
  does not apply here, the four-value classification table, all 9 movement entries (each with
  `**Class:**`/`**What this test measures:**`/`**Before:**`/`**After:**`/`**Why:**`), a mechanical
  uniformity check (decoded before/after node trees for both affected golden arrays, the three-site
  `UNITconst` grep with an honestly-recorded shell-quirk caveat), summary counts (`UNEXPECTED: 0`), and
  a "Not moved" section covering both the five structurally-exempt pickler writers AND the plan's own
  "known-affected starting list" -- each of the seven named files investigated by reading its own code
  to confirm the mechanical reason it is immune (real-scalac-measuring, a different pickler class, or a
  header-only/behavior-only assertion), not merely observed to stay green.
- Updated exactly the two moved golden constants in `Scala3TreePicklerTest.kt`
  (`GOLDEN_BOX_ASTS`: 86 -> 88 bytes; `SOLO_PRE_ENUM_ASTS`: 72 -> 73 bytes) plus the one test-method
  name and two KDoc blocks that literally encoded the old byte counts -- no assertion weakened, no case
  deleted, no exclusion added.
- Confirmed all four ROADMAP Phase 32 success criteria at rung 3: `RequestBodyFixtureTest` 6/6 GREEN,
  `RequestBodyConsumerProofTest` 6/6 GREEN, with literal executed values and both anti-vacuity guards
  recorded in `evidence/32-05-rung3-all-sc-scala-3.8.4.txt`.
- Zero `src/main` changes (`git diff 8bd2c03 -- '*/src/main/*'` still lists exactly the same four files
  32-03/32-04 touched); zero changes to any frozen `kettle-testkit` Phase-32 file, `OkHttpConsumerProofTest.kt`,
  `DataObjectFixtureTest.kt`, `Http4kConsumerProofTest.kt`, `CorruptEvidence.kt`, `DataObjectEvidence.kt`, or
  any `build.gradle.kts`; no requirement ticked.

## Task Commits

1. **Task 1 + Task 2: audit, classify, mechanically verify, and fix the 9 golden-byte movements** -- `0e18095` (test)
2. **Task 3: confirm all four ROADMAP Phase 32 success criteria at rung 3** -- `dd04f1e` (test)

_Note: Tasks 1 and 2 produce ONE inseparable artifact (`32-GOLDEN-MOVEMENT.md`'s movement entries and its
mechanical uniformity proof are the same document, authored together) and are committed together; Task 3
touches no code and is a pure evidence-gathering commit._

## Files Created/Modified

- `.planning/phases/32-requestbody-fidelity-bytearray-abstract/32-GOLDEN-MOVEMENT.md` -- the complete
  movement audit: classification table, 9 entries, mechanical uniformity check, summary counts, "Not
  moved" section.
- `.planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-05-postfix-full-suite-scala-3.8.4.txt`
  -- both full-suite runs (RED then GREEN), per-module counts, and the delta-vs-baseline table with every
  non-zero delta explained.
- `.planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/32-05-rung3-all-sc-scala-3.8.4.txt`
  -- all four SC sections (ROADMAP wording quoted verbatim + real evidence), the twelve per-method
  verdicts, and the four carry-forward findings for 32-06.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` -- the two golden
  constants updated to their new, individually-explained values; one test-method name and two KDoc blocks
  updated to match.

---

## VERBATIM: the complete movement list (9 entries, `32-GOLDEN-MOVEMENT.md`)

All 9 are in `kettle-tasty-emitter` / `Scala3TreePicklerTest`, classification `PLACEHOLDER_RHS_INSERTED`:

1. `pickling the golden Box unit returns exactly the measured 88 ASTs bytes` (renamed from "86")
2. `an isCase false class with empty ctorParams still pickles the golden Box bytes byte-for-byte`
3. `a top-level class's own type-parameter self-reference is byte-identical to before this task`
4. `GOLDEN_BOX_ASTS is still byte-identical after extension support was added`
5. `GOLDEN_BOX_ASTS is still byte-identical after contextual-clause support was added`
6. `GOLDEN_BOX_ASTS is still byte-identical after enum-root support was added`
7. `SOLO_PRE_ENUM_ASTS is still byte-identical after extension support was added`
8. `SOLO_PRE_ENUM_ASTS is still byte-identical after contextual-clause support was added`
9. `an object with empty enumCases and empty typeAliases pickles byte-identically to before this task`

**Why (both shared explanations):**
- `GOLDEN_BOX_ASTS` (entries 1-6): `BOX_UNIT`'s concrete `get(): A` DEFDEF and `stored: A` VALDEF each
  gain one `UNITconst` byte immediately after their own type node -- 86 -> 88 bytes total. The class's
  own type-parameter, super-call, and primary constructor (`STABLE`-flagged) are byte-for-byte unchanged.
- `SOLO_PRE_ENUM_ASTS` (entries 7-9): `SOLO`'s concrete `greet(): String` DEFDEF gains one `UNITconst`
  byte -- 72 -> 73 bytes total. The module VALDEF (real `constructorApply` initializer) and the module
  class's own primary-constructor DEFDEF (`STABLE`-flagged) are both unchanged.

## VERBATIM: summary counts

```
Total moved assertions: 9
PLACEHOLDER_RHS_INSERTED: 9
ABSTRACT_FLAG_ADDED: 0
BOTH: 0
UNEXPECTED: 0
```

## VERBATIM: the three-site `UNITconst` grep (`Scala3TreePickler.kt`)

```
541:        // reads (name -> params -> tpt -> rhs (MAY be empty) -> modifiers). It is a single `UNITconst` byte
561:                    buffer { it.writeByte(TastyFormat.UNITconst()) }
627:     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
645:                    if (!value.isAbstract) it.writeByte(TastyFormat.UNITconst())
682:                buffer { it.writeByte(TastyFormat.UNITconst()) } +
```
Three call sites (561 `defDef()`, 645 `valDef()`, 682 `mutableSetterDefDef()`); two KDoc prose mentions
(541, 627) that write nothing. `defDef()`, `valDef()`, `mutableSetterDefDef()`, and NO other function in
this file, ever write a `UNITconst` byte.

## VERBATIM: decoded before/after node trees

**`GOLDEN_BOX_ASTS`** (86 -> 88 bytes) -- the only diff, decoded with `AstDecoder`:
```
  DEFDEF(130) len=11 -> len=12   <- get(): A     (+ trailing UNITconst(2))
  VALDEF(129) len=10 -> len=11   <- stored: A    (+ trailing UNITconst(2))
```
**`SOLO_PRE_ENUM_ASTS`** (72 -> 73 bytes) -- the only diff:
```
  DEFDEF(130) len=6 -> len=7     <- greet(): String   (+ trailing UNITconst(2))
```
(Full decoded node trees, both before and after, for both constants: `32-GOLDEN-MOVEMENT.md` §
"Uniformity check".)

## VERBATIM: per-module before/after suite counts (default leg)

| module | 32-02 baseline | this plan's post-fix run | delta | explained by |
|---|---|---|---|---|
| kettle-model | 7c/131t/0f | 7c/135t/0f | +4t | 32-04: `Scala3TreeTest` isAbstract-field pins |
| kettle-mapper | 19c/199t/0f | 19c/233t/0f | +34t | 32-03: `Scala3TypeMappingTest` table coverage; 32-04: `KotlinToScala3MapperTest` isAbstract-threading coverage |
| kettle-tasty-emitter | 52c/424t/0f | 53c/437t/9f->0f | +1c/+13t | 32-04: new `AbstractFlagGroundTruthTest` (13 tests); the 9 failures are THIS plan's 9 movement entries, resolved |
| kettle-metadata-frontend | 14c/81t/0f | 14c/81t/0f | 0 | untouched |
| kettle-consumer | 6c/33t/0f | 6c/33t/0f | 0 | untouched |
| kettle-consumer-support | 2c/19t/0f | 2c/19t/0f | 0 | untouched |
| kettle-compiler-plugin | 77c/451t/0f | 77c/451t/0f | 0 | zero `Scala3TreePickler(`/`byteArrayOf` refs anywhere in its test tree -- behavior-only assertions |
| **TOTAL (7)** | **177c/1338t/0f** | **178c/1398t/0f (post-audit)** | **+1c/+60t** | sum of the above |
| kettle-testkit (excluded from baseline) | n/a (deliberately RED) | 41c/203t/0f | n/a | the expected Wave-0 growth (12 new methods), now fully GREEN |

Post-audit re-run TOTAL (8 modules): **219 classes / 1592 tests / 0 failures / 0 errors / 0 skips.**

## VERBATIM: the twelve rung-3 per-method verdicts

```
RequestBodyFixtureTest:
  1. the requestBody fixture jar carries the measured primitive-array descriptors and abstract flags   PASSED
  2. all three ByteBody create overloads resolve and execute                                            PASSED
  3. the clean String overload alone is poisoned today and clean after the fix                          PASSED
  4. all eight primitive array types resolve and execute                                                PASSED
  5. a Scala subclass implements only the genuinely abstract members                                    PASSED
  6. a Scala subclass that omits a genuinely abstract member is still rejected                           PASSED

RequestBodyConsumerProofTest:
  1. the real okhttp RequestBody surface still has the measured 15 create overloads and 6-method abstractness split   PASSED
  2. the real okhttp-jvm jar derives and contains the RequestBody tasty entries                          PASSED
  3. every RequestBody create overload resolves and is callable                                          PASSED
  4. referencing RequestBody at all resolves                                                             PASSED
  5. a Scala subclass of the real RequestBody is blocked by the pre-existing okhttp3 MediaType APPLIEDtpt-162 crash   PASSED
  6. a bare subclass of the real RequestBody fails only on the MediaType blocker with no ByteArray conflation   PASSED
```

## VERBATIM: `## Verdict` (all four SC `PASS`)

```
SC1: PASS -- RequestBodyFixtureTest method `all three ByteBody create overloads resolve and execute`, executed value `s:hello|b:3|i:4`.
SC2: PASS -- RequestBodyFixtureTest method `the clean String overload alone is poisoned today and clean after the fix`, executed value `s:hello`.
SC3: PASS -- RequestBodyFixtureTest method `a Scala subclass implements only the genuinely abstract members`, executed value `text/plain|-1|false|false|sha256:t1|t1|label:t1|k`.
SC4: PASS -- RequestBodyConsumerProofTest method `every RequestBody create overload resolves and is callable`, executed value `5|5|5|5|5`.
```

## VERBATIM: four carry-forward findings for 32-06

1. `kotlin.Array<T>` (generic) v1.5 routing -- pinned, not fixed, by a named test in `Scala3TypeMappingTest.kt` (32-03).
2. `enumCaseValDef()` v1.5 routing -- deliberately untouched, no `isAbstract` fact, no measured symptom (32-04).
3. Open Question 2 verdict: **KEPT** -- the explicit `ABSTRACT` TASTY flag, confirmed byte-identical
   `-Ycheck:all` diagnostics with or without it (32-04).
4. Pre-existing out-of-scope defects, PRESENT/ABSENT this run: Phase 30 `okhttp3/Handshake` `162` --
   ABSENT; `okhttp3.MediaType` `162` (new A1 manifestation site) -- PRESENT, re-confirmed this run;
   Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` -- ABSENT.

## Decisions Made

- Every movement classified `PLACEHOLDER_RHS_INSERTED` (never `BOTH`/`ABSTRACT_FLAG_ADDED`) -- neither
  `BOX_UNIT` nor `SOLO` has an abstract member, so only the placeholder-rhs half of 32-04's fix is
  exercised by either constant.
- The plan's own literal `grep -c 'TastyFormat.UNITconst()' == 3` verify one-liner measures 4 in this
  repo state, because a pre-existing (32-04, frozen `src/main`) KDoc line quotes that exact substring in
  prose. Documented explicitly in `32-GOLDEN-MOVEMENT.md` as a measured shell-collision quirk (the same
  class of issue 32-01/32-02 already hit with BSD `wc -l`) rather than silently reconciled; the semantic
  claim (exactly three functions write the byte) is verified true by reading all five matched lines.
- `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` carry no "relationship to real scalac" line in their audit
  entries -- both are Kettle-self-measured regression goldens, not real-scalac-measured ground-truth
  constants (confirmed by reading their own provenance KDoc before writing).

## Deviations from Plan

None -- the plan's own `<interfaces>` "known-affected... starting list" was explicitly a non-exhaustive
starting point ("derive the real list from the actual run"); the real, measured list (9 entries, one file)
is narrower than that starting list, and every file named on the starting list that did NOT move was
individually investigated (not assumed) to confirm the mechanical reason it could not move. This is not a
deviation -- it is exactly what the plan's own instructions called for.

## Issues Encountered

None. Both full-suite runs (RED and GREEN) completed to exit code without hanging; all Gradle invocations
ran strictly sequentially. Transiently-regenerated evidence files belonging to Phases 30/31/32's own
record-before-assert consumer-proof tests (13 files across both full-suite runs plus the two rung-3 runs)
were `git checkout`-restored to their originally-committed content after each measurement was captured,
following the discipline 32-03/32-04 established; confirmed via `git status --porcelain` clean except this
plan's own intended files.

## User Setup Required

None.

## Next Phase Readiness

- The golden-byte-movement audit is complete and closed: 9/9 movements individually classified and
  explained, 0 `UNEXPECTED`, uniformity mechanically proven, full engine suite green (219c/1592t/0f).
- All four ROADMAP Phase 32 success criteria are proven at rung 3 with literal executed values and both
  anti-vacuity guards -- 32-06 can run its closing gate directly on this evidence.
- Exactly four `src/main` files changed across the whole phase (`Scala3TypeMapping.kt`,
  `KotlinToScala3Mapper.kt`, `Scala3Tree.kt`, `Scala3TreePickler.kt`); no new `src/main` file, no
  `kettle-metadata-frontend`/delivery-layer change.
- **Handoff for 32-06:** apply the MEASURED dependency-scoped gate split (32-02): BOTH LEGS =
  `kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-testkit`; DEFAULT LEG ONLY = the other five.
  Carry forward the four findings above (kotlin.Array<T> v1.5, enumCaseValDef() v1.5, OQ2 KEPT,
  Handshake/MediaType/ENCLOSING_CLASS_TYPE_PARAM_BOUND PRESENT/ABSENT table) into
  `post-v1.4-candidates.md`/`unsupported-construct-triage.md` and `32-GATE-EVIDENCE.md`. Tick
  BYTEARRAY-01/02 + ABSTRACT-01/02 -- 32-06 is the ONLY plan authorized to touch REQUIREMENTS.md.
- No blockers.

## Self-Check: PASSED

All 3 claimed created files exist on disk (`32-GOLDEN-MOVEMENT.md`, both evidence `.txt` files); the one
claimed modified file (`Scala3TreePicklerTest.kt`) diffs as described. Both task commits (`0e18095`,
`dd04f1e`) present in `git log`. `git status --porcelain` clean except this summary's own upcoming commit.

---
*Phase: 32-requestbody-fidelity-bytearray-abstract*
*Completed: 2026-09-10*

## Self-Check: PASSED (re-confirmed via tool)
