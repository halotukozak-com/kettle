# Deferred Items -- Phase 62.2

## 62.2-01: `ValueClassAcceptanceTest.kt`'s "kotlin.Result stays refused" test now fails (expected, out of this plan's scope)

**Found during:** Task 2 due-diligence run of `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*"`
(broader than this plan's own declared verify scope of `:kettle-mapper:test`, run as extra ground-truthing).

**File:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`
**Test:** `kotlin Result stays refused with an explicit named kotlin_Result diagnostic and is absent from TASTY`

**Why it fails now:** the test's `RESULT_VC_FIXTURE` (`fun resultOf(): Result<Int> = Result.success(1)`)
asserts a located `FUTURE-05`/`kotlin.Result` refuse diagnostic and that `resultOf` is absent from emitted
TASTY. 62.2-01 makes `Result<Int>` representable at exactly this direct-return position (that is this plan's
own, intended, must_haves-required behavior) -- so `resultOf` is no longer refused and no longer absent from
TASTY. The test's own assumption is now the OLD, pre-62.2 behavior.

**Why not fixed here:** `kettle-compiler-plugin` is not in 62.2-01-PLAN.md's own declared `files_modified`
list, and this plan's own verification section only names `:kettle-mapper:test`. 62.2-02-PLAN.md's own
objective builds the real direct-position box/unbox bridge and introduces a NEW real round-trip test
(`ResultValueClassRuntimeRoundTripTest.kt`) for exactly this fixture shape -- the natural place to update or
retire this now-stale assertion is 62.2-02 (or the phase-closing 62.2-04), once the bridge exists and
`resultOf()` can be proven to genuinely WORK from Scala, not merely typecheck.

**Action needed later:** update or remove
`ValueClassAcceptanceTest.kt`'s "kotlin Result stays refused..." test once 62.2-02's bridge ships (it should
either assert successful round-trip, matching the new `ResultValueClassRuntimeRoundTripTest.kt`, or be
deleted as superseded).

**Commits:** not fixed; kettle-mapper changes are in `79beb8dd` and `980aa4bb`.

**RESOLVED in 62.2-02** (`afa7ce87`): the stale test method was removed from `ValueClassAcceptanceTest.kt`
(its own class-level doc comment updated to match) -- superseded by the new, real end-to-end
`ResultValueClassRuntimeRoundTripTest.kt`, which proves the round-trip on a real JVM rather than merely
asserting non-refusal.
