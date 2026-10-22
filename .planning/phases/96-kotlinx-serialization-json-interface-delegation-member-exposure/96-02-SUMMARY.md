---
phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure
plan: 02
subsystem: testing
tags: [kotlinx-serialization-json, interface-delegation, kettle-testkit, scala3, red-first]

# Dependency graph
requires:
  - phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
    provides: "Json.Default name-collision fix (relocateCompanionNamedFactories), shared-file edits to KotlinxSerializationJsonRealLibraryConsumerProofTest.kt that this plan had to work around"
provides:
  - "Real-JVM value assertions for JsonObject (get/containsKey/size/isEmpty/keys) and JsonArray (get/size/contains) interface-delegation members, RED against the unmodified production code"
  - "A project-wide no-DELEGATION-drop regression guard in FidelityReachProofTest (delegationMemberDiag.isEmpty()), RED against the unmodified production code"
  - "Stale 'benign DELEGATION drop' comments rewritten in three test files"
affects: [96-03, 96-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "RED-first value assertions replace tripwire-style 'still fails for the documented reason' assertions once a fix is scoped for the same milestone"

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/FidelityReachProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt

key-decisions:
  - "Kept the ListIterator-diagnostic guard (SC per research Pitfall) inside the JsonObject test only, not duplicated into the JsonArray test, matching the plan's own action-item 3 wording"
  - "Left Shapes.json/DefaultProbe's Json((jb) => Unit) construction untouched since Phase 95 already landed its own section without switching to Json.Default; this plan's edits are independent of that choice"

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-10-22
---

# Phase 96 Plan 02: kotlinx-serialization-json Interface-Delegation RED-First Test Evidence Summary

**Flipped the JsonObject real-library tripwire into real Map/List-style value assertions (JsonObject + new JsonArray probe) and tightened FidelityReachProofTest's DELEGATION diagnostic slack to a strict isEmpty() check -- both RED on the unmodified production code, proving SC1/SC2 ahead of the 96-03 fix.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-10-22T08:48:27Z
- **Tasks:** 2 completed
- **Files modified:** 3

## Accomplishments
- Replaced the `JSON_OBJECT_GET_SCALA` "unreachable from Scala" tripwire with `JSON_OBJECT_MAP_ACCESS_SCALA` (`get`/`containsKey`/`size`/`isEmpty()`/`keys.size`) and a new `JSON_ARRAY_LIST_ACCESS_SCALA` (`get`/`size`/`contains`) probe, each compiled in its own unit against the real `kotlinx-serialization-json-jvm:1.11.0` jar
- Added 6 new `forbiddenDeclarations` entries (`JsonObject.containsKey`/`.getSize`/`.isEmpty`/`.getKeys`, `JsonArray.get`/`.getSize`) so the existing smoke test keeps asserting these are never silently skipped
- Rewrote the stale `DefaultProbe` comment that claimed the delegated access was "not emitted as a declared member" — SC3's own probe (`JsonPrimitive.content`, `parts[1] == "3"`) stays byte-identical
- Tightened `FidelityReachProofTest`'s CachingRepo DELEGATION check from "all located" slack to `delegationMemberDiag.isEmpty()`, with the comment restated to describe the current (soon-to-be-fixed) extraction behavior rather than the old "recovered through supertype" belief
- Fixed the matching stale comment in `KotlinLoggingRealLibraryConsumerProofTest` (assertion code byte-identical, confirmed via diff)
- Confirmed RED on the unmodified tree for all three new/tightened assertions, with JUnit XML evidence quoted below
- Confirmed Phase 95's `Json.Default` section of the shared file is untouched (`git diff` shows zero lines inside that constant/test)

## Task Commits

Each task was committed atomically:

1. **Task 1: Replace the JsonObject tripwire with real value assertions (JsonObject + JsonArray), RED-first** - `19ccecef` (test)
2. **Task 2: Tighten FidelityReachProofTest's DELEGATION slack and fix the stale benign-drop comments** - `9ae6a36b` (test)

_No plan-metadata commit was made in this worktree: per the orchestrator's instructions, STATE.md/ROADMAP.md are explicitly out of scope for this plan and are left to the closing plan 96-04._

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` - JsonObject/JsonArray value-assertion probes + forbiddenDeclarations + DefaultProbe comment rewrite
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/FidelityReachProofTest.kt` - CachingRepo DELEGATION slack tightened to `isEmpty()`, comment rewritten
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` - comment-only rewrite (code byte-identical)

## RED Baseline

Phase 95 had already landed and committed its own section of the shared file (`Json.Default` qualified/import/member-access probes, `JsonDefaultQualifiedProbe`/`JsonDefaultImportProbe`/`JsonDefaultMemberProbe`) before this plan ran. This plan located every edit by content (per the shared-file guard), never by the line numbers in the plan or 96-RESEARCH.md, and confirmed via `git diff` that Phase 95's `Json.Default`-named constants/tests are byte-identical before and after this plan's commits.

Single Scala leg confirmed (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in `gradle.properties`); only the default leg was run, no `-PscalaTestVersion` override.

| Test | Outcome | Quoted message / evidence |
| --- | --- | --- |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest > JsonObject's Map-style element access reached through interface delegation returns real values` | RED (FAILED) | `-- [E008] Not Found Error: .../JsonObjectMapAccessProbe.scala:8:8` / `value get is not a member of kotlinx.serialization.json.JsonObject` |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest > JsonArray's List-style element access reached through interface delegation returns real values` | RED (FAILED) | `-- [E008] Not Found Error: .../JsonArrayListAccessProbe.scala:8:8` / `value get is not a member of kotlinx.serialization.json.JsonArray` |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest > Json Default round-trips built-in serializers` (DefaultProbe, SC3) | PASSED (unchanged) | n/a -- `parts[1] == "3"` and `JsonPrimitive.content` kept GREEN, as required |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` -- all 7 remaining pre-existing tests (smoke, 3x Json.Default probes, sealed-hierarchy polymorphic, both-arities builder, JsonPrimitive serializer/factory) | PASSED (unchanged outcome) | JUnit XML: `tests="11" skipped="0" failures="2" errors="0"` (the 2 failures are exactly the two new tests above) |
| `FidelityReachProofTest > interface delegation is zero front-end code and executes -- CachingRepo by backing` | RED (FAILED) | `kotlinc's interface-delegation forwarders must be extracted as declared members, not dropped: [MetadataDiagnostic(subject=get, reason=MemberKind.DELEGATION function, not a declared member, location=ReachSurface.kt), MetadataDiagnostic(subject=of, reason=MemberKind.DELEGATION function, not a declared member, location=ReachSurface.kt)]` |
| `FidelityReachProofTest` -- all other 14 tests (including the `IntRepo`/`GRepo` generic-supertype delegation case) | PASSED (unchanged outcome) | JUnit XML: `tests="15" skipped="0" failures="1" errors="0"` (the 1 failure is exactly the CachingRepo test above) |
| `KotlinLoggingRealLibraryConsumerProofTest` -- all 4 tests | PASSED (unchanged outcome, comment-only edit) | n/a -- byte-identical assertion code confirmed via `git diff -U0` |

Note: for the JsonObject/JsonArray tests, the compile-failure assertion (`assertTrue(result.success, ...)`) fires before the in-same-test DELEGATION/`ListIterator` diagnostic assertions are ever reached, exactly as the plan anticipated ("the compile assertion fires first, so quote the printed diagnostics list as evidence"). The printed `d.frontEndDiagnostics` report (captured in the test's stdout via `derive(tmp)`) is the evidence for that would-also-fail DELEGATION assertion; it was not re-quoted in the JUnit XML because the test never reaches that line on this RED run.

Both gate runs used `--rerun` on a single module per invocation (`:kettle-testkit:test`), confirmed from JUnit XML test counts, not console output alone.

## Decisions Made
- Kept the `ListIterator`-mentioning-diagnostic guard only inside the JsonObject test (per the plan's own action-item wording: "In the same test, also assert ... each with the full diagnostic list in the message"), not duplicated into the JsonArray test.
- Left `Shapes.json`/`DefaultProbe`'s `Json((jb) => kotlin.Unit.INSTANCE)` construction untouched -- Phase 95 had already landed its own section without switching this call to `Json.Default`, and this plan's scope does not depend on that choice either way.

## Deviations from Plan

None - plan executed exactly as written. The shared-file guard (re-reading the file fresh, locating sections by content rather than by the plan's stated line numbers) was followed; Phase 95's `JSON_DEFAULT_*`-named constants and tests were found pre-landed and left untouched, confirmed via `git diff`.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The two new value-assertion tests (JsonObject, JsonArray) and the tightened CachingRepo `isEmpty()` check are now committed, RED, and ready for 96-03's production fix to flip them GREEN with zero test edits.
- 96-03 should confirm after the fix: both new tests pass with `"3|true|false|2|false|2"` / `"8|2|true"`, the JsonObject test's DELEGATION and ListIterator diagnostic assertions pass, and `FidelityReachProofTest`'s CachingRepo test passes with `delegationMemberDiag.isEmpty()` while its execution assertion (`== 5`) stays unaffected.
- No blockers identified for 96-03.

## Self-Check

Verification commands actually run in this session, from inside `/private/tmp/kettle-wt-96-02`:

```
git diff --stat cdf1e233..HEAD -- '*/src/main/*'                                   # empty
git diff --stat cdf1e233..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md   # empty
git diff --stat cdf1e233..HEAD                                                     # exactly the 3 intended test files
git status --short                                                                 # clean (no untracked evidence files)
grep -c "JSON_OBJECT_GET_SCALA" .../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt   # 0
grep -F -c '"3|true|false|2|false|2"' .../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt   # 1
grep -F -c '"8|2|true"' .../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt   # 1
grep -F -c "encoded + \"|\" + nPrim.content + \"|\" + defaultJson.configuration.classDiscriminator" ...   # 1
grep -F -c 'assertEquals("3", parts[1]' ...   # 1
grep -E "java\.util\.(Map|List|Set|Collection)\[|: *(java\.lang\.)?CharSequence *=|: *Int *=> *Int *=|Function1\[" ...   # 0 lines (regex re-confirmed against a known-present line first)
grep -F -c "does not emit as a declared member" ...   # 0
grep -F -c "delegationMemberDiag.isEmpty()" FidelityReachProofTest.kt   # 1
grep -F -c "delegationMemberDiag.all" FidelityReachProofTest.kt   # 0
grep -F -c "benign, located" FidelityReachProofTest.kt   # 0
grep -F -c "DELEGATION-member diagnostic on Slf4jMarker" KotlinLoggingRealLibraryConsumerProofTest.kt   # 0
git diff -U0 -- KotlinLoggingRealLibraryConsumerProofTest.kt | grep -E '^[-+]' | grep -vE '^(\+\+\+|---)' | grep -vE '^[-+]\s*(//|\*|/\*)'   # 0 lines
./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun --console=plain   # BUILD FAILED, 11 tests completed, 2 failed (the two new tests, both with the expected "is not a member" message)
./gradlew :kettle-testkit:test --tests "*FidelityReachProofTest*" --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun --console=plain   # BUILD FAILED, 19 tests completed, 1 failed (CachingRepo, with the expected DELEGATION diagnostic list)
```

All of the above were run in this session and produced the results quoted.

## Self-Check: PASSED

---
*Phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure*
*Completed: 2026-10-22*
