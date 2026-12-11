---
phase: 210-arrow-annot-01-annotation-classes
verified: 2026-12-11
status: passed
verdict: PASS
score: 3/3
requirements: [ARROW-06]
---

# Phase 210 (ARROW-ANNOT-01) Verification

History: 2026-12-09 verified PARTIAL (criteria not yet rewritten to the `no-tasty` decision, no real Arrow proof, no docs). Re-verified 2026-12-11 against `origin/main` a33728501 in a detached worktree (removed afterwards), against the CURRENT roadmap criteria.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | `no-tasty` decision; census records `annotation-class` as `works-from-classfile` | PASS | `~/gsd-dashboard/arrow-failures.json` (generated 2026-12-09 19:24): every `annotation-class` cause entry (7 lanes) has status `works-from-classfile`. The front-end skip diagnostic is unchanged. |
| 2 | A Scala file applies a real Arrow annotation and a synthetic `@RequiresOptIn` one under `-Werror`; the runtime attribute is unchanged | PASS | `./gradlew :kettle-testkit:test --tests '*ConsumerFixtureFactoryTest*' -Pkettle.fixtureFilter=annotation- --rerun`: BUILD SUCCESSFUL, 7 fixtures PASSED, among them `annotation-raise-dsl-applied-from-scala` (real `RaiseDSL` and `DelicateRaiseApi` from arrow-core-jvm-2.2.3, runtime attribute read back by reflection) and `annotation-requires-opt-in-applied-from-scala`. |
| 3 | Docs state the design and the enum-array limit; a fixture pins the failure | PASS | `docs/guide/unsupported-constructs.md`, section "Annotation classes" (read from the classfile, named arguments, `not a constant` for an explicit enum array and its cause); fixture `annotation-enum-array-explicit-constant-rejected` (`expect=compile-error`) PASSED. |

## Not shown

- The enum-array negative is pinned on a synthetic jar, not on a real Arrow annotation.
- The census numbers are from 2026-12-09, not regenerated.
