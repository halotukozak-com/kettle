---
phase: 04-data-classes-enums
plan: 13
subsystem: testing
tags: [scalac, jvm, real-compiler, real-execution, case-class, enum, requirements-closure]

requires:
  - phase: 04-data-classes-enums
    provides: RuntimeContract ground truth (04-09), shared JVM bytecode infrastructure (04-10),
      case-class runtime backing/Point (04-11), enum runtime backing/Color (04-12) -- all three
      needed to make RuntimeContract.missingFrom empty before a real Scala 3 consumer could ever
      succeed against Kettle's emitted output
provides:
  - RuntimeContractGroundTruthTest's gap-open assertions are permanently inverted, with a KDoc
    warning against silently re-inverting them without a matching STATE.md blocker
  - DataClassRuntimeRoundTripTest -- a real Scala 3 consumer of Point, compiled by real scalac
    against Kettle-emitted TASTY/bytecode, EXECUTED on a real JVM, with every individual
    operation's value independently asserted (copy, ==, accessor arithmetic, productArity/
    productElement, pattern-match destructuring, Mirror.ProductOf.fromProduct)
  - EnumRuntimeRoundTripTest -- the same for Color (values/valueOf/fromOrdinal/ordinal/exhaustive
    match), plus a dedicated -Werror compile proving real exhaustiveness checking
  - DATA-01 and DATA-02 marked [x] Complete in REQUIREMENTS.md, closing Phase 4's gap-closure round
affects: []

tech-stack:
  added: []
  patterns: ["assertion-friendly consumer sources (';'-joined, 'key=value'-shaped results) instead
    of RuntimeContract.CONSUMER_SOURCE's opaque concatenated string, so each real-scalac-executed
    operation's return value is independently checkable rather than only reference-scanned",
    "kotlin-stdlib jar located via Class.forName(...).protectionDomain.codeSource.location and
    added explicitly to ScalaOracle.invokeObjectMethod's classpath list whenever a Kettle-emitted
    Kotlin enum's <clinit> calls kotlin.enums.EnumEntriesKt for its synthesized 'entries' val --
    same fix 04-12 already established, now reused a second time"]

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeRoundTripTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeRoundTripTest.kt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Task 1's substantive work (inverting the 04-09 'gap exists today' assertions to assert
    emptiness, and extending the empty-carrier check to Color$) had already landed as 04-11/04-12
    deviations, ahead of this plan's own execution -- confirmed by grep for the literal text
    'INVERTED by 04-13' (absent) and by re-reading the file's current assertions before touching
    anything. Only the plan-mandated plain-prose KDoc + 'do not silently re-invert without a
    STATE.md blocker entry' warning remained to be added."
  - "RuntimeContract.CONSUMER_SOURCE (04-09) stays untouched and owned by
    RuntimeContractGroundTruthTest, exactly as the plan requires -- both new round-trip test files
    write their own separate, assertion-friendly consumer sources rather than parsing
    CONSUMER_SOURCE's single opaque interpolated string."
  - "Color's inherited java.lang.Enum#toString() rendering was read back directly from a second,
    tiny real-scalac-compiled-and-executed consumer (Color.valueOf(\"GREEN\").toString) rather than
    assumed to be the literal string \"GREEN\", per the plan's own instruction not to guess."

requirements-completed: [DATA-01, DATA-02]

duration: ~35min
completed: 2026-08-24
---

# Phase 4 Plan 13: Real-scalac compile-and-execute round trip; close DATA-01/DATA-02 Summary

**A real Scala 3 consumer of Kettle-emitted `Point` and `Color`, compiled by real `scalac` and EXECUTED on a real JVM via `ScalaOracle.invokeObjectMethod`, returns every individually-checked value correctly on both matrix legs -- the third and final evidence rung, closing DATA-01/DATA-02 in `REQUIREMENTS.md` for the first time.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-08-24 (fresh start, no prior work to resume -- five earlier attempts had all failed before any file changes)
- **Completed:** 2026-08-24
- **Tasks:** 3/3 completed
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments

- `RuntimeContractGroundTruthTest`'s KDoc now states, in plain prose, that runtime backing (04-11
  for case classes, 04-12 for enums) provides every contract entry, and warns against silently
  re-inverting the assertion back to expecting a non-empty gap without a matching STATE.md
  blocker entry first. (The assertion inversion itself had already landed as a 04-11/04-12
  deviation; this plan's Task 1 finalized the required KDoc language and re-verified both matrix
  legs green.)
- `DataClassRuntimeRoundTripTest` compiles a real, assertion-friendly Scala 3 consumer of
  `Point` with real `scalac` against Kettle's real emitted output, then EXECUTES it via
  `ScalaOracle.invokeObjectMethod` on a real JVM. Every operation's individual return value is
  checked (not just that the whole call succeeded): `copy(3, 4)` -> `r=3,4`; `==` -> `eq=true`;
  `p.x + p.y` -> `a=3`; `productArity` -> `arity=2`; `productElement(0)` -> `pe=1`; the
  pattern-matched `x + y` -> `d=3`; `Mirror.ProductOf[Point].fromProduct(Tuple2(7, 8))` -> `fp=7,8`.
  A second test proves the round trip is deterministic (byte-identical compiled consumer class
  files across two independent fresh-temp-dir runs). A third test re-asserts
  `RuntimeContract.missingFrom` is empty for Point-owned members, independent of Task 1's
  whole-file assertion.
- `EnumRuntimeRoundTripTest` mirrors the above for `Color`: `Color.values.length` -> `vs=3`;
  `Color.valueOf("GREEN")` -> `v=GREEN` (confirmed by reading back `Color.valueOf("GREEN").toString`
  from a second real-scalac-executed consumer rather than assuming the rendering); `Color.
  fromOrdinal(2)` -> `f=BLUE`; `Color.RED.ordinal` -> `o=0`; the exhaustive match on `Color.RED` ->
  `m=r`. A dedicated second test recompiles the same consumer with `-Werror` and asserts success,
  proving the exhaustive match is genuinely exhaustivity-checked, not merely that it happens to
  compile. A third test re-asserts `RuntimeContract.missingFrom` is empty for Color-owned members.
  A Rule 3 (blocking) fix was needed: `ScalaOracle.invokeObjectMethod`'s classpath needed the
  currently-running test JVM's own `kotlin-stdlib` jar added explicitly, because `Color.<clinit>`
  calls `kotlin.enums.EnumEntriesKt` for Kotlin's synthesized `entries` val -- the identical
  classpath gap 04-12's `EnumRuntimeBackingTest` already found and fixed for the reflection-only
  proof; this plan reuses the same fix for the real-scalac-execution proof.
- `.planning/REQUIREMENTS.md`: `DATA-01` and `DATA-02` flipped from `[ ]` Pending to `[x]`
  Complete, and the traceability table's two rows flipped from `Pending` to `Complete` -- only
  after every task's automated verification passed on both matrix legs, plus the whole downstream
  gate (`:kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test`) on both
  legs, plus `:kettle-gradle-plugin:test`. `grep -c '\[x\]'` confirmed exactly +2 relative to the
  prior commit -- no other requirement was touched.

## Task Commits

1. **Task 1: Invert 04-09's "gap exists today" assertions** - `7fd5248` (test)
2. **Task 2: DataClassRuntimeRoundTripTest -- compile AND execute a real Scala 3 consumer of Point** - `b9eee70` (test)
3. **Task 3: EnumRuntimeRoundTripTest -- compile AND execute a real Scala 3 consumer of Color, then close out the requirements** - `6de3810` (test)

_All three tasks passed their own `<verify>` block on the first or second real test run (Task 3's
first run failed with the anticipated `kotlin.enums.EnumEntriesKt` classpath gap, fixed inline as
a Rule 3 blocking issue, then passed on the immediate re-run); no `@Disabled`/skipped tests
remain._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt` -
  KDoc finalized on the already-inverted "case-class and enum runtime backing together close the
  whole contract" test: plain-prose statement of fact plus the "do not silently re-invert without
  a STATE.md blocker" warning the plan requires
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeRoundTripTest.kt` -
  3 tests: real-scalac-compile-and-execute correctness proof for Point, determinism across fresh
  temp dirs, targeted `RuntimeContract.missingFrom` re-check
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeRoundTripTest.kt` - 3
  tests: real-scalac-compile-and-execute correctness proof for Color (including a second,
  toString-reading consumer to avoid guessing the rendering), `-Werror` exhaustiveness proof,
  targeted `RuntimeContract.missingFrom` re-check
- `.planning/REQUIREMENTS.md` - DATA-01/DATA-02 checkbox and traceability-table status flipped to
  Complete; a 4-line diff, nothing else touched (confirmed by `git diff`)

## Measured Facts (recorded per this plan's `<output>` directive)

### (a) `DataClassRuntimeRoundTripTest` parsed field values (both matrix legs, identical)

```
r=3,4       (p.copy(3, 4) -> Point(3, 4))
eq=true     (p == Point(1, 2))
a=3         (p.x + p.y == 1 + 2)
arity=2     (productArity)
pe=1        (productElement(0) == x == 1)
d=3         (pattern-matched x + y)
fp=7,8      (Mirror.ProductOf[Point].fromProduct(Tuple2(7, 8)) -> Point(7, 8))
```

### (b) `EnumRuntimeRoundTripTest` parsed field values (both matrix legs, identical)

```
vs=3        (Color.values.length)
v=GREEN     (Color.valueOf("GREEN"), confirmed against a direct .toString() read-back
             from a second real-scalac-compiled-and-executed consumer -- java.lang.Enum's
             inherited toString() renders the case name, as expected but not assumed)
f=BLUE      (Color.fromOrdinal(2))
o=0         (Color.RED.ordinal)
m=r         (exhaustive match on Color.RED)
```

The `-Werror` recompile of the identical exhaustive match (`case Color.RED => "r"; case Color.
GREEN => "g"; case Color.BLUE => "b"`) succeeded with zero errors on both matrix legs, proving
real dotc exhaustivity checking accepted the match as complete over Kettle-emitted `Color`.

### (c) `RuntimeContract.missingFrom` after this plan, both matrix legs

Empty for Point-owned members, empty for Color-owned members, and (via
`RuntimeContractGroundTruthTest`'s whole-file check) empty for the combined Point+Color contract
-- unchanged from 04-12's already-empty result, now additionally proven under real-scalac
compile-and-execute rather than only reflection.

### (d) Exact `.planning/REQUIREMENTS.md` diff

```diff
-- [ ] **DATA-01**: Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/
++ [x] **DATA-01**: Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/
   `equals`/`hashCode`/`unapply` shape, not a copy of Kotlin's synthetic methods)
-- [ ] **DATA-02**: Generated TASTY represents Kotlin enum classes as Scala 3 enums
++ [x] **DATA-02**: Generated TASTY represents Kotlin enum classes as Scala 3 enums
...
-| DATA-01     | Phase 4 | Pending  |
-| DATA-02     | Phase 4 | Pending  |
+| DATA-01     | Phase 4 | Complete |
+| DATA-02     | Phase 4 | Complete |
```

`grep -c "\[x\]" .planning/REQUIREMENTS.md` went from 12 (prior commit) to 14 (this commit) --
exactly +2, DATA-01/DATA-02 only.

## Decisions Made

See `key-decisions` in frontmatter: Task 1's substantive inversion work having already landed as
a prior-plan deviation (verified, not assumed, before touching the file); `CONSUMER_SOURCE`
staying untouched and owned by 04-09; and reading back `Color`'s real `toString()` rendering
rather than assuming it.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `EnumRuntimeRoundTripTest`'s `ScalaOracle.invokeObjectMethod` calls needed the running test JVM's own kotlin-stdlib jar**
- **Found during:** Task 3, first test run
- **Issue:** `kettle.sample.Color.<clinit>` calls `kotlin.enums.EnumEntriesKt.enumEntries(...)`
  (Kotlin's synthesized `entries` val for every enum class), which is absent from
  `ScalaOracle`'s own Scala-only classpath -- `NoClassDefFoundError: kotlin/enums/EnumEntriesKt`
  on every invocation that touches `Color`'s class-loading, both the main round-trip consumer and
  the `toString()`-reading consumer.
- **Fix:** Located the already-running test JVM's own `kotlin-stdlib` jar via
  `Class.forName("kotlin.enums.EnumEntriesKt").protectionDomain.codeSource.location` and added it
  explicitly to both `ScalaOracle.invokeObjectMethod` classpath lists -- the identical fix 04-12's
  `EnumRuntimeBackingTest` already established for the reflection-only proof, reused verbatim here.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeRoundTripTest.kt`
- **Verification:** All 3 tests in the file passed on the immediate re-run, both matrix legs.
- **Committed in:** `6de3810` (Task 3 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking classpath gap, a repeat of an already-documented
04-12 finding, not a new production bug)
**Impact on plan:** In scope, no architectural changes, no scope creep, zero production bytecode
touched by this plan (test-only, as the plan's own `<files>` lists specify).

## Issues Encountered

None beyond the deviation documented above.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Phase 4's 5-plan gap-closure round (04-09..04-13) is now complete. `DATA-01` and `DATA-02` are
  `[x]` Complete in `REQUIREMENTS.md`, backed by three rungs of evidence: hand-built-fixture
  typechecking (04-04/04-06), real-Kotlin-through-real-pipeline typechecking (04-07/04-08), and
  now real-Kotlin-through-real-pipeline-through-real-scalac EXECUTION on a real JVM (this plan).
- **Recommended next step: re-run `/gsd:verify-work` (or a fresh phase-goal verifier) against
  `04-VERIFICATION.md`'s original two success criteria before formally closing Phase 4.**
  `04-VERIFICATION.md` was written before the gap-closure round existed and its two success
  criteria should be re-checked against the now-complete state, not assumed satisfied purely
  because DATA-01/DATA-02 are ticked.
- Parameterized-enum runtime execution remains explicitly, honestly out of scope for the whole
  gap-closure round (04-12's Measured Facts (d), unchanged by this plan) -- `Scala3EnumCase`
  carries no per-case accessor data as of 04-02/04-10. A future plan, not part of this round,
  would need to extend `RuntimeBackingSpec`'s `ENUM` variant before that gap can be closed.
- Phase 5 (Sealed Hierarchies) can now build on a fully-proven case-class runtime foundation --
  most real sealed subtypes (including Arrow's) are data classes, per the roadmap's own ordering
  rationale.

---

*Phase: 04-data-classes-enums*
*Completed: 2026-08-24*

## Self-Check: PASSED

All 3 modified/created source files plus `.planning/REQUIREMENTS.md` plus this SUMMARY.md confirmed
present on disk; all 3 task commit hashes (`7fd5248`, `b9eee70`, `6de3810`) confirmed present in
`git log`.
