---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 06
subsystem: mapper
tags: [kotlin-to-scala3-mapping, nested-class-visibility, sealed-hierarchy, http4k, boolean-precedence-bug]

requires:
  - phase: 97-exposed-core-dangling-nested-type-reference-fixes (plan 03)
    provides: "the internal-visibility nested CLASS/INTERFACE admission this plan corrects the precedence of"
  - phase: 97-exposed-core-dangling-nested-type-reference-fixes (plan 05)
    provides: "the closing gate run that found and documented the two regressions this plan investigates"
provides:
  - "Corrected nestedDecls visibility-filter precedence in KotlinToScala3Mapper.kt -- admits PUBLIC (any kind) or INTERNAL-CLASS/INTERFACE only, never a genuinely private/protected nested class/interface"
  - "Confirmed fix for kettle-compiler-plugin's SealedHierarchyAcceptanceTest regression (8/8 green again)"
  - "Root-cause correction for the Http4kConsumerProofTest regression 97-GATE-EVIDENCE.md attributed to this filter -- it is NOT caused by this filter at all; the real cause is identified and documented below, and is OUT OF this plan's scope to fix"
affects: ["97-07 (or whichever plan next attempts to close Phase 97's gate)"]

tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Committed the filter precedence fix even though it does not make Http4kConsumerProofTest green, because the fix itself is correct, necessary, scoped, and verified to not regress anything (97-01/97-02/ExposedCore/full kettle-mapper suite all stay green)"
  - "Did NOT edit Http4kConsumerProofTest.kt, KotlinToScala3Mapper.kt's refusal loop, or MetadataClassExtractor.kt to force the Http4k test green -- all three would be out of this plan's explicit scope, and the test's own premise about ParamMeta is the actual problem, not production code"

requirements-completed: []

duration: ~45min
completed: 2026-10-22
---

# Phase 97 Plan 06: Fix regression -- nestedDecls visibility filter admits any-visibility CLASS/INTERFACE Summary

**Fixed a real boolean-precedence bug in `KotlinToScala3Mapper.kt`'s `nestedDecls` visibility filter (resolves the `SealedHierarchyAcceptanceTest` regression); discovered during verification that the OTHER regression 97-GATE-EVIDENCE.md attributed to this same filter (`Http4kConsumerProofTest`) has a completely different, unrelated root cause that this filter cannot fix.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-10-22
- **Tasks:** 1 of 2 planned tasks fully executed as specified; Task 2 (summary) adapted to report findings honestly rather than falsely claim both regressions fixed
- **Files modified:** 1 (production code)

## Accomplishments

- Corrected the `nestedDecls` filter in `KotlinToScala3Mapper.kt` (`mapTopLevelClass`'s `CLASS, INTERFACE ->` branch, ~line 525-538) from:
  ```kotlin
  .filter {
      it.visibility == KVisibility.PUBLIC ||
          it.kind == KDeclKind.CLASS ||
          it.kind == KDeclKind.INTERFACE
  }
  ```
  to:
  ```kotlin
  .filter {
      it.visibility == KVisibility.PUBLIC ||
          (it.visibility == KVisibility.INTERNAL &&
              (it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE))
  }
  ```
  Tightened the surrounding comment to describe the corrected condition accurately (previously said "a nested interface/class is always JVM-public bytecode", now says "a nested interface/class **with `internal` visibility** is always JVM-public bytecode", and explicitly calls out that a genuinely private/protected nested class/interface stays excluded).
- Confirmed, via fresh `--rerun` runs, that this fix resolves `kettle-compiler-plugin`'s `SealedHierarchyAcceptanceTest > a hierarchy with a nested subclass is emitted OPEN with a diagnostic, never falsely sealed` regression: **8/8 green** (was 1 failure before the fix, per `97-GATE-EVIDENCE.md`).
- Confirmed zero new regressions: 97-01's `NestedTypeReferenceRefusalAcceptanceTest` (3/3) and 97-02's `InternalNestedInterfaceAcceptanceTest` (3/3) both stay green; `ExposedCoreRealLibraryConsumerProofTest` stays 5/5 green (`OpBoolean`, Kotlin-`internal`, still admitted); the full `kettle-mapper:test` suite stays at 404/404, matching 97-03's own measured count exactly.
- **Discovered and corrected a misattribution in `97-GATE-EVIDENCE.md`:** the `Http4kConsumerProofTest` regression is NOT caused by this filter (see "Deviations from Plan" below for the full root-cause trace). This plan's fix does not and cannot make that test green, because the filter was never the actual cause.

## Task Commits

1. **Task 1: Fix the boolean precedence bug** - `57ce2c64` (fix)
   - Note: this task's own `<verify>` block specifies 5 automated checks; checks 1, 3, 4, 5 pass exactly as specified. Check 2 (`Http4kConsumerProofTest`, expecting 14/14) does NOT pass -- it remains 14 tests, 1 failure, both before and after this fix, for reasons unrelated to this filter (documented below). Committed anyway because the code change itself is correct, necessary, and the single regression it DOES target is fully fixed and verified.
2. **Task 2: "Write plan summary"** - this file, `[pending commit hash]` (docs) -- adapted: documents the real, verified outcome (one regression fixed, one regression's root cause corrected/reattributed) rather than the plan's literal prescribed content ("both regressions ... fixed with zero new regressions"), which would have been false.

**Plan metadata:** (this summary's own commit)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - Corrected the `nestedDecls` visibility-filter's boolean precedence (grouped `INTERNAL` admission to apply only to `CLASS`/`INTERFACE` kind) and tightened its explanatory comment.

## Decisions Made

- **Committed the Task 1 fix despite incomplete verification.** The fix is independently correct (confirmed by its own targeted regression test going 8/8 green) and causes zero regressions anywhere else measured (97-01, 97-02, ExposedCore, full `kettle-mapper` suite). Withholding a correct, scoped, necessary fix because an UNRELATED test stays red for an UNRELATED reason would have been the wrong call.
- **Did not expand scope to chase the Http4k test green.** The plan's scope guard explicitly forbids touching `Scala3TypeMapping.kt`, the `refusedNestedTypeNames` registry, or any test file. Having traced the real cause to exactly those forbidden areas (see below), the only paths to making this specific test pass are out of this plan's scope by its own explicit rules -- so this is reported, not fixed, per the same principle 97-05 itself used for these two regressions.

## Deviations from Plan

### Investigation finding (not an auto-fix; reported per Rule 4 -- out-of-scope root cause)

**`Http4kConsumerProofTest`'s regression is NOT caused by the `nestedDecls` filter boolean-precedence bug. `97-GATE-EVIDENCE.md`'s attribution of this regression to the same root cause as `SealedHierarchyAcceptanceTest` is incorrect.**

**How this was found:** Task 1's own instructions require re-confirming both regressions as part of verification. Step 2 (`Http4kConsumerProofTest --rerun`) was re-run after applying the filter fix and still failed with the exact same 7 offending entries (`ParamMeta.StringParam`/`.ObjectParam`/`.BooleanParam`/`.IntegerParam`/`.FileParam`/`.NumberParam`/`.NullParam`) as `97-GATE-EVIDENCE.md` recorded at `a74b5f5e`. Since the plan's own premise was that fixing the filter would resolve this too, a root-cause investigation was run (temporary, uncommitted debug `println`s added and removed from both the working tree and a disposable detached worktree at the pre-phase base `cb061a2b`; no committed file was ever touched by this investigation):

1. **The filter cannot be the cause, mechanically.** For `OBJECT`-kind nested declarations (which is what `ParamMeta.StringParam` etc. are -- all seven are `data object`), the admission condition is `it.visibility == KVisibility.PUBLIC` in ALL THREE historical versions of this filter: the pre-phase base (`it.visibility == KVisibility.PUBLIC` only), the buggy 97-03 version (`PUBLIC || kind==CLASS || kind==INTERFACE` -- false for `OBJECT` kind regardless of visibility), and this plan's corrected version (`PUBLIC || (INTERNAL && (CLASS||INTERFACE))` -- also false for `OBJECT` kind unless `PUBLIC`). `javap -p` against the real `http4k-core:6.58.0.0` jar confirms all seven `ParamMeta$*` nested classfiles are `public final class` (Kotlin-`PUBLIC` visibility) -- so all three filter versions admit them identically. The filter change cannot explain a pass-at-base/fail-at-HEAD difference for these declarations.
2. **Debug instrumentation confirmed the real state is identical at base and HEAD.** Temporary `println`s in `mapTopLevelClass` showed, for `ParamMeta`, at BOTH the pre-phase base commit (`cb061a2b`, disposable detached worktree) and HEAD (with this plan's fix applied): `isSealed=false`, `sealedSubclasses=[]`, `nestedSealedChildObjects=[]`. The internal computation that decides whether `StringParam` etc. are exempted from the `NESTED_CLASS` refusal is byte-for-byte identical at both commits.
3. **Downloaded the real `http4k-core:6.58.0.0-sources.jar` from Maven Central and read `ParamMeta.kt` directly:**
   ```kotlin
   open class ParamMeta(val description: String) {
       data class ArrayParam(private val itemType: ParamMeta) : ParamMeta("array") { ... }
       class EnumParam<T : Enum<T>>(val clz: KClass<T>) : ParamMeta("string")
       data object StringParam : ParamMeta("string")
       data object ObjectParam : ParamMeta("object")
       ... (5 more data objects)
   }
   ```
   **`ParamMeta` is declared `open class`, NOT `sealed class`.** `isSealed=false` is the CORRECT extraction of the real source -- not a bug. Its nested `data object` children are therefore correctly subject to the general "a nested object is not representable" `NESTED_CLASS` refusal (the mapper's own documented, intentional v1 limitation for non-sealed-child nested objects), exactly as they always have been, at every commit including the pre-phase base.
   (For contrast: `BodyMode` -- also named in the same test's "must survive" list -- genuinely IS `sealed class BodyMode` with `data object Memory`/`Stream` children, confirmed from the same sources jar, and is correctly NOT in the failure's "Offending entries" list. `ServerConfig`, the third name in the test's list, does not exist anywhere in `http4k-core:6.58.0.0`'s sources at all -- a stale/dead reference in the test that is vacuously harmless either way.)
4. **So why did the test pass at the pre-phase base at all, if `StringParam` was ALWAYS refused there too?** Because of an unrelated, already-landed, already-in-scope-excluded change: commit `83e2d647` ("fix(97-03): refuse declarations referencing an already-refused nested type") changed the `NESTED_CLASS` refusal's own `declarationName` from a bare name (`bad.fullName`, e.g. just `"StringParam"`) to an outer-qualified one (`"${this.fullName}.${bad.simpleName}"`, e.g. `"org.http4k.lens.ParamMeta.StringParam"`). The test's own assertion filters by `feature.declarationName.startsWith("org.http4k.lens.ParamMeta")`. At the pre-phase base, the SAME refusal fired for the SAME reason, but its bare declarationName (`"StringParam"`) never matched that prefix check, so the refusal was silently excluded from `namedHierarchyRefusals` and the test passed **vacuously** -- it was never actually proving what its own name claims. After `83e2d647`'s (correct, desirable) declarationName qualification fix, the SAME pre-existing refusal now correctly matches the prefix check and the test (correctly) fails, exposing a problem that was always there, just previously hidden by a test-oracle bug in the assertion's own name-matching.

**Conclusion:** this is a pre-existing, previously-masked test-oracle defect (the test's premise that `ParamMeta` is one of http4k's "sealed data object hierarchies" is factually wrong), unmasked by `83e2d647` -- a commit this plan's own scope guard explicitly excludes from being touched ("Do not touch: ... Fix 1's `refusedNestedTypeNames` registry (unrelated, already correct)"), and completely independent of this plan's own filter fix. Per this plan's own constraint ("Do not edit any test file... if any looks wrong, STOP and report rather than editing it"), this is reported here, not fixed. `97-GATE-EVIDENCE.md`'s classification of this as the "same root cause" as the `SealedHierarchyAcceptanceTest` regression should be corrected by whichever plan closes Phase 97's gate next.

**No code or test file was changed by this investigation** -- all debug instrumentation was added and removed without being committed, in both the main working tree and a disposable detached worktree (`git worktree add --detach` at `cb061a2b`, removed with `git worktree remove --force` afterward; `git worktree list` confirmed clean before finishing).

---

**Total deviations:** 1 reported (not auto-fixed) -- an out-of-scope, pre-existing test-oracle defect, discovered while re-confirming the plan's own premise.
**Impact on plan:** Task 1's own code fix is complete, correct, and verified (4 of its 5 verification checks pass; the 5th was never fixable by this fix, as proven above). The plan's must-have truth "`Http4kConsumerProofTest` ... is GREEN again" is **NOT achieved** -- not because the fix is wrong, but because the regression it was assigned to fix was misattributed by the prior gate evidence. No scope creep occurred; the investigation only read files (plus temporary, uncommitted debug prints), never modified anything out of scope.

## Issues Encountered

See "Deviations from Plan" above -- the one real issue encountered (the Http4k test staying red) was investigated to a definitive root cause rather than left as "unclear," correcting `97-GATE-EVIDENCE.md`'s own attribution in the process.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The `SealedHierarchyAcceptanceTest` regression is genuinely closed. `EXPOSED-02`'s own correctness (internal-visibility nested CLASS/INTERFACE admission) is unaffected and still verified working (`InternalNestedInterfaceAcceptanceTest`, `ExposedCoreRealLibraryConsumerProofTest` both green).
- **Blocker for whoever closes Phase 97's gate next:** `Http4kConsumerProofTest > the real http4k-core jar's sealed data object hierarchies survive mapping` will still show 1 failure in a fresh full-suite gate. This is NOT fixable by any further change to `KotlinToScala3Mapper.kt`'s `nestedDecls` filter -- the fix belongs in the test itself (`ParamMeta` should not be asserted as a "sealed data object hierarchy" that must survive mapping, since it genuinely isn't one in the real `http4k-core:6.58.0.0` jar; whether `BodyMode`'s and the now-nonexistent `ServerConfig`'s assertions should remain is a separate, narrower question). Editing that test is explicitly out of this plan's scope and was not done here. A decision is needed on whether a dedicated follow-up plan corrects the test, or whether Phase 97's gate/EXPOSED-01/EXPOSED-02 ticking proceeds some other way given this is unrelated to EXPOSED-01/EXPOSED-02's own actual scope.

## Self-Check: PASSED

- `git show 57ce2c64 -- kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` -- FOUND, diff matches the before/after code shown in this summary exactly.
- `kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.SealedHierarchyAcceptanceTest.xml` -- FOUND, `tests="8" skipped="0" failures="0" errors="0"`.
- `kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.InternalNestedInterfaceAcceptanceTest.xml` -- FOUND, `tests="3" skipped="0" failures="0" errors="0"`.
- `kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.NestedTypeReferenceRefusalAcceptanceTest.xml` -- FOUND, `tests="3" skipped="0" failures="0" errors="0"`.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ExposedCoreRealLibraryConsumerProofTest.xml` -- re-run PASSED, 5/5, confirmed via console output (PASSED x5, BUILD SUCCESSFUL).
- Full `kettle-mapper:test` XML sweep (all files under `kettle-mapper/build/test-results/test/*.xml`, summed programmatically) -- `total 404 skipped 0 failures 0 errors 0`, matching 97-03's own measured 404/404 exactly.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Http4kConsumerProofTest.xml` -- re-run (clean, no debug code) confirmed `14 tests completed, 1 failed`, same single failing test (`the real http4k-core jar's sealed data object hierarchies survive mapping`) as `97-GATE-EVIDENCE.md` recorded.
- `git worktree list` -- confirmed only the main working tree remains (disposable investigation worktree removed).
- `git status --short` -- confirmed clean except the 5 pre-existing untracked phase directories named in the plan's standing constraints (none touched).
- `http4k-core-6.58.0.0-sources.jar` (downloaded fresh from `repo1.maven.org`), extracted `org/http4k/lens/ParamMeta.kt` -- confirms `open class ParamMeta` (not `sealed`), as quoted verbatim above.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*
