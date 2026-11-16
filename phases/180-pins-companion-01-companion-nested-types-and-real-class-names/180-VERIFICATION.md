---
phase: 180-pins-companion-01-companion-nested-types-and-real-class-names
verified: 2026-11-16
status: passed
requirements: [PINS-05]
basis: origin/main 27f487d3d
---

# Phase 180 verification: companion-nested types and real-class names

**Goal:** Types declared inside a Kotlin companion are members of the Scala companion object (`unsup151-54-*`), and a real class with a non-identifier name no longer compiles-then-fails-at-run-time (`unsup151-52-real-class-unreachable`).

**Verdict: passed**, with minor caveats listed under Gaps. Both plans landed together in PR #95.

## Evidence

- PR #95 "Host companion-nested types on the Scala companion; refuse non-identifier nested classes", merged 2026-11-15T19:23:12Z, merge commit `7e68f3638` (ancestor of origin/main). Commits: `f9c7eb5bf` (fixtures flipped/red first), `ffdb05171` (implementation), plus ktlint/baseline cleanups.
- PR #95 check rollup (all SUCCESS): lint, build, plugin on Kotlin 1.9 to 2.4, test-plugin, test-rest, test-gradle-plugin, showcase, collect-reports (Scala 3.9.0).
- Main push runs on the merge commit were cancelled by concurrency; green evidence is the PR head run.
- Budget: `.github/known-gaps-budget.txt` 61 -> 53 relative to the main at merge time (8 pins; the SUMMARY says 62 -> 54, a bookkeeping offset from merge ordering, same delta of 8).

## Success criteria

| # | Criterion | Status | Evidence |
|---|---|---|---|
| 1 | Each fixture and its `-jar` twin flipped first, fails with recorded symptom, then passes | VERIFIED (order from history) | `f9c7eb5bf` ("Expect companion-nested types to be usable and a non-identifier real class to be refused") precedes `ffdb05171`. On main, `unsup151-54-{class,enum,enum-in-interface}-in-companion` and their `-jar` twins have no `knownGapReason`; e.g. `unsup151-54-class-in-companion/setup.properties` is `expect=success`, `entryPoint=kettle.consumer.Use.run`. New `CompanionNestedTypeMappingTest` (10 tests). Red CI run ids for the pre-implementation commit are not recorded in the SUMMARY; I could not confirm a red run. |
| 2 | Emitted JVM names of supported nested shapes unchanged; name-table and sealed-hierarchy tests green in CI | VERIFIED (PR CI only) | Companion types are hosted under the flat name `Companion$Row` so the JVM name is unchanged (SUMMARY; implementation `NestedClassRouting.kt`, class `CompanionHosted`). All PR #95 legs SUCCESS. I did not run tests. |
| 3a | `Weird name` refused early with a diagnostic, not emitted under another name | VERIFIED | `NestedClassRouting.kt` partitions nested classes with `Scala3TypeMapping.PLAIN_IDENTIFIER` and calls `mapper.refuse(UnsupportedConstruct.NESTED_TYPE_REFERENCE, "nested class", ..., "its name ... is not a plain identifier ...")`. `unsup151-52-real-class-unreachable/setup.properties` on main: `expect=compile-error`, `-Werror`, description states the refusal; no `knownGapReason`. |
| 3b | Documented as an intended negative | VERIFIED | `docs/guide/unsupported-constructs.md` row for `NESTED_TYPE_REFERENCE` states a nested class whose own name is not a plain identifier is refused with a diagnostic and never emitted under another name; `UnsupportedFeature.kt` KDoc says the same. |
| 3c | Sqldelight `QueryResult.Value` pin flips if it becomes constructible | N/A / NOT FLIPPED | Still pinned on main (`SqldelightRuntimeRealLibraryConsumerProofTest.kt:206`, "no companion apply for class nested in companion"). The SUMMARY says the fix does not change it and leaves it to Phase 181. The criterion is conditional, so not a failure. |

## PINS-05

SATISFIED for the class/enum/interface-enum-in-companion shapes and the non-identifier refusal.

## Gaps

1. `unsup151-52-nested-class-name-refused` and its `-jar` twin still carry `knownGapReason` (message: "flips when nested classes with non-identifier names are reachable from Scala"). Given the refuse-forever decision this is a stale pin for Phase 181 to convert to an intended negative; budget accounting therefore still counts them.
2. Objects nested in a companion are hosted under the prefixed name but get no bare alias (SUMMARY "Not covered"); `unsup151-54-*` fixtures for objects not examined by me.
3. Red-first evidence is ordering in git history only; no CI run id for a red state.
4. SUMMARY budget numbers (62 -> 54) differ from the diff against the actual first parent (61 -> 53); delta matches.
5. No green push-run on `7e68f3638` (cancelled by concurrency).
