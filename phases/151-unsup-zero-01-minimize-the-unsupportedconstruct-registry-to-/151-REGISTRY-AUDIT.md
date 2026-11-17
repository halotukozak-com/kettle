# Phase 151 registry audit (2026-11-17)

Audited against `origin/main` at `0567968cd` (single Scala leg 3.9.0 for local checks; CI facts read with `gh`).

## Verdict

**UNSUP-ZERO-01 ends PARTIAL. The end state ("registry holds only proven (c) entries") does not hold.**

- 9 of the 18 original entries are retired. 9 remain in `UnsupportedConstruct.entries`.
- Of the 9 remaining, only part of the surface of 4 is a proven (c) with a committed measurement
  (NESTED_TYPE_REFERENCE non-identifier half, MEMBER_NAME_COLLISION controls, VALUE_CLASS vararg guard and private
  constructor, SEALED permitted-subclasses disagreement). 2 entries (CLASS_LEVEL_APPLIED_FBOUND,
  FBOUNDED_METHOD_TYPE_PARAMETER) are explicitly open (b) lifts by their own KDoc. REIFIED_TYPE_PARAMETER is deferred
  by user decision to the KType-macro milestone (marker-bearing functions). DEFAULT_ARGUMENT and INNER_CLASS carry
  shapes with no committed (c) proof. VALUE_CLASS also carries residual generic-value-class positions that are (b).
- Per RULES section 6 a (b) shape is never a (c): the requirement cannot be ticked while these exist.
- Split: DONE = 9 retired entries plus every lane lift listed below; OPEN = the residuals in the "Why PARTIAL" list.

## Live check

`kettle-model/.../intermediate/UnsupportedFeature.kt` on `origin/main` defines exactly 9 entries:
`NESTED_TYPE_REFERENCE`, `INNER_CLASS`, `REIFIED_TYPE_PARAMETER`, `VALUE_CLASS`, `DEFAULT_ARGUMENT`,
`SEALED_HIERARCHY_NOT_EMITTABLE`, `MEMBER_NAME_COLLISION`, `CLASS_LEVEL_APPLIED_FBOUND`,
`FBOUNDED_METHOD_TYPE_PARAMETER`.
`git grep -w <NAME> origin/main -- '**/src/main/**'` finds production hits for all 9 (the raise sites below) and none
for the 9 retired names. The audit table and the enum agree: 9 retired + 9 retained = 18.

## Table 1: the 18 original entries (151-CENSUS.md)

| # | Entry | Final state | Closing commit or proof | CI-confirm |
|---|-------|-------------|-------------------------|------------|
| 1 | `APPLIED_GENERIC_TYPE` | retired | `ac4e3e7c1` (plan 44); lift: `f878243a4` plan 08 (`Array<*>`); plan 10 superseded by 44 | not applicable (no behaviour left); plan 08 fixtures ran in the CI run below |
| 2 | `NESTED_CLASS` | retired | `6036cb6b9` (plan 23, PR #43); lifts: plans 19, 46, 53, 54 | fixtures `unsup151-53-*`, `-46-*` in CI run 43284635595; plan 54 fixtures: see plan 54 row |
| 3 | `NESTED_TYPE_REFERENCE` | retained, partial (c) | non-identifier nested class name: `151-52-MEASUREMENTS.md`, fixtures `unsup151-52-real-class-unreachable` (+jar), commit `d3b982446`. Cascade half shrinks with each refused nested type. Raise sites: `KotlinToScala3Mapper.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt` | resolved for the 4 `unsup151-52-*` folders (CI run 43284635595, 14 jobs green, all six Kotlin lines) |
| 4 | `INNER_CLASS` | retained, NOT a proven (c) | raise site `NestedClassRouting.kt`. Shapes: inner data class, inner class in an object or companion. The guide says kotlinc rejects both (measured on kotlinc 2.0.21 only); the KDoc says "No committed (c) proof exists for the remaining shapes". Lifted: single-level, generic outer, multi-level (plan 21 `1de02f408`) | UNRESOLVED: no pinned-compiler fixture asserts the rejection on the CI compilers |
| 5 | `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` | retired | `ac4e3e7c1` (plan 44); lift `6455073ea` plan 07; docs plan 13 (PR #69) | plan 07 fixtures green in PR #40 and CI run 43284635595 |
| 6 | `SUSPEND_VALUE_CLASS_COMPOUNDING` | retired | `1f25515ae` (removal); lifts: plans 11 (`50e440993`), 49 (`bb3d85f60`), 55 (`50a93e237`), 59 (PR #40) | fixtures `unsup151-49-*` green in run 43284635595; 55 and 59 via merged PR #40 |
| 7 | `REIFIED_TYPE_PARAMETER` | retained, deferred by user decision | marker-free, `using ClassTag` variants (plans 36, 50, 65-69) ship. Still refused: `typeOf`, member functions, `vararg`, superclass generic in a type variable, suspend lambdas, nullable is-check, singleton lambdas reached by instantiation. Call-site-inlining limit measured on a local kotlinc only | UNRESOLVED: KDoc says "not yet confirmed on the CI compiler"; plan 37 rows stay UNRESOLVED |
| 8 | `VALUE_CLASS` | retained, partial | (c): value-class `vararg` (kotlinc rejects, `ValueClassVarargKotlincRejectionTest`, `8d58e1857`, ran on testKt19 in the CI-fix run), `private` constructor (`constructor-impl` is private static, measured `IllegalAccessException`). (b) residuals: plan 64 list (generic value class in constructor parameter, supertype, `var`, abstract or overriding property, suspend or abstract function, defaulted or `vararg` parameter, nullable over a non-null reference, context parameter, `@Jv...`). Lifted: plans 26, 29, 30, 48, 55, 62, 63 | (c) halves resolved; residuals are (b), not confirmable |
| 9 | `VALUE_CLASS_MEMBER_BRIDGE` | retired | `efb1568c5` (PR #120); lifts plans 29 (`9cf739cad`), 60, 61 (PR #98) | merged with green CI (plan 64 summary) |
| 10 | `DEFAULT_ARGUMENT` | retained, NOT a proven (c) | raise sites `ClassDefMapping.kt` (secondary constructor with a default in a nested class or with a value-class or unrepresentable parameter), `OverloadCollisionResolution.kt` (non-trailing default overload whose JVM erasure collides). Plan 34 stopped at its probe: a Scala default getter cannot read earlier parameters or reproduce `name$default`, and `(using DummyImplicit)` leaves the call ambiguous (`151-34-SUMMARY.md`); measured on local scalac and kotlinc only, no committed pinned-compiler fixture | UNRESOLVED |
| 11 | `TYPE_ALIAS` | retired | `ac4e3e7c1` (plan 44); lift `bc508c422` plan 06 (generic aliases) | `unsup151-06` control refreshed in `bc8d9c363`; ran in run 43284635595 |
| 12 | `UNNAMED_PACKAGE` | retired | `3888af5b7` (plan 58); pickler half `c8b3a13a8` (47), model `af1ea7bf5` (57) | plan 58 SUMMARY says "CI-PENDING (no push)"; the `unsup151-47-*` and `-58-*` fixtures are on main and the main runs since then are green (see CI) but no document maps them one to one |
| 13 | `NON_IDENTIFIER_NAME` | retired | `2980abcae` (plan 20, PR #41); lifts plans 15 (`11b75d838`), 51 (`b87a52d5d`) | plan 51 fixtures green in run 43284635595 |
| 14 | `SEALED_HIERARCHY_NOT_EMITTABLE` | retained, partial (c) | (c): `@Metadata` versus `PermittedSubclasses` disagreement (`PermittedSubclassesDisagreementTest`, SPIKE-C). Lifted: non-public class children (plan 22 `331fa740a`), object, data object, enum and sealed-node children (plan 45 `e5da27022`). Open (b)/unproven: hidden child with an unrepresentable supertype; a sealed child owned by a foreign class (Arrow `Value`, `State`, `OpeningStrategy`, `Decision`); raise site `ClassDefMapping.kt` | disagreement: CI-confirm is the plan 22 / SPIKE-C measurement, not re-measured; foreign owner: UNRESOLVED, no committed proof |
| 15 | `MEMBER_NAME_COLLISION` | retained, (c) with controls | controls: `unsup151-56-control-occupied-apply`, `unsup151-56-control-value-class-same-apply`, `unsup151-25-control-extension-named-like-companion`, `unsup151-24-control-operator-alias-collision`, `unsup151-15-control-encoded-name-collision`; unreachable guards argued from kotlinc rejection (`151-56-MEASUREMENTS.md`). Raise sites `CompanionSynthesis.kt`, `ModuleMapping.kt`, `OverloadCollisionResolution.kt`. Lifts: plans 24, 25, 56 | plan 56 (8 folders) and plan 15 resolved in run 43284635595; plan 24/25 controls are on main and green in later runs |
| 16 | `CLASS_LEVEL_APPLIED_FBOUND` | retained, OPEN (b) | KDoc: "Not a (c): reconciling it needs overloads on the host class, so it stays open as a (b) lift". Class-level several-interface applied bound; plan 32 lifted sibling-parameter and class-led multi-bounds (`314042663`) | not applicable: no (c) claim |
| 17 | `FBOUNDED_METHOD_TYPE_PARAMETER` | retained, OPEN (b) | class-member method type parameter with several bounds, one self-referencing; plan 33 lifted top-level and object functions (`3b48365d6`) | not applicable: no (c) claim |
| 18 | `OTHER` | retired | `2980abcae` (plan 20, PR #41); lifts plans 16 (`6e9605c41`), 17 (`a99c90d1a`), 18 (`8bd58f30b`), 40 (`add6516cf`) | `unsup151-16-*` etc. green in run 43284635595; plan 40 not in that run list (see its row) |

## Table 2: lift and evidence plans the audit must carry

| Plan | Subject | Outcome | Commit | SUMMARY | CI-confirm |
|------|---------|---------|--------|---------|------------|
| 28 | value-class `vararg` lift | VACUOUS: kotlinc rejects the source (`Prohibited vararg parameter type`); the mapper guard is unreachable for kotlinc input; nothing was lifted, the proof is a test | `8d58e1857` | 151-28 | ran on testKt19 in the CI-fix run (the 2.0.x wording was fixed there) |
| 40 | last `vararg` on class, interface and object members; case-class companion member with any vararg | Encoding per host kind, from `151-40-MEASUREMENTS.md`: class, object and interface members all fell back to the plain `Array[T]` encoding (`array-only`); no companion-extension encoding was adopted (needs a synthesized companion in `NestedClassRouting.kt`, locked to another plan; recorded as follow-up). Case-class companion vararg members now get a forwarder | `add6516cf` | 151-40 | not named in the CI confirmation table; plan 42/43 testkit runs were local; unconfirmed on CI by a document |
| 41 | parameterised enum property accessors | lifted for top-level and class-nested enums; 4 shapes x 2 modes | `7c3572bc1` | 151-41 | fixtures not named in the CI confirmation table; unconfirmed by a document |
| 42 | testkit expectations | closed 6 of the 13 failures (5 Sqldelight, 1 Vararg); the 7 VersionSkew cases were reported, then fixed by plan 43 | `f2f65dcb1` | 151-42, 151-43 | plan 43: CI-PENDING for full testkit and mapper suites; later CI-fix run covers other pins |
| 45 | non-public object, data object, enum, sealed-node children of a sealed type | lifted (b), all shapes; two (c) controls kept | `e5da27022` | 151-45 | `unsup151-45-*` not in the confirmation table rows; on main with green runs, no one-to-one mapping |
| 46 | object/enum/static class inside a hosted nested class | PARTIAL: classes and enums lifted, objects deferred (file lock) | `8d01e3ad3` | 151-46 | see plan 53 |
| 47 | UNNAMED_PACKAGE | PARTIAL (pickler half), finished by plans 57 and 58 | `c8b3a13a8` | 151-47 | see plan 58 |
| 48 | value class with bare type-parameter return | lifted (b) | `5404e59f6` | 151-48 | not in the confirmation table |
| 49 | suspend returning a value class | PARTIAL (primitive-underlying lifted), finished by plan 59; entry deleted | `bb3d85f60` | 151-49, 151-59 | 7 fixtures green in run 43284635595 |
| 50 | marker-free reified | lifted; marker-bearing stays user-deferred | PR #37 (`c483fe20a`) | 151-50 | merged; per-library counts not re-measured |
| 51 | non-identifier names with vararg, value class, Result | lifted | `b87a52d5d` | 151-51 | 9 folders green in run 43284635595 |
| 52 | non-identifier nested class | measured (c) | `d3b982446` | 151-52 | 4 folders green in run 43284635595 |
| 53 | objects inside hosted nested classes | lifted, finishes 46 | `45b1e7a32` | 151-53 | 10 folders green in run 43284635595 |
| 54 | enums and static classes nested in an object | lifted | `2d76eba4b` | 151-54 | not in the confirmation table (the run predates it or it is unnamed); unconfirmed by a document |
| 55 | suspend + value class + default | lifted | `50a93e237` | 151-55 | merged via PR #40; no named fixture confirmation |
| 56 | residual companion-apply, getter-less property, value-class companion cells | lifted, remainder measured (c) | `d7e2466cb` | 151-56 | 8 folders green in run 43284635595 |
| 57, 58 | empty package in both models; lift | lifted, entry deleted | `af1ea7bf5`, `3888af5b7` | 151-57, 151-58 | 151-58 says CI-PENDING; on main since |
| 60, 61 | suspend value-class member with a default, with `Result` | lifted | PR #98 | 151-60, 151-61 | merged with green CI |
| 62, 63 | generic value class in direct position; `internal` constructor | lifted | PR #101 (`fff46e536`) | 151-62, 151-63 | merged |
| 64 | value-class lane close | PARTIAL: precondition not met, no code | none | 151-64 | not applicable |
| 65-69 | reified variants: facade, bounds, try/catch, anonymous classes, defaults | lifted | PRs #86, #99, #102, #149 | 151-65 .. 151-69 | merged with green CI; 151-69 per-library counts not re-measured |
| 36 | reified `using ClassTag` variants | lifted | PR #42 (`a2d2bf3d2`) | 151-36 | merged; CI-confirm of inlining limit still open |
| 37 | reified lane close | PARTIAL: KDoc and guide only; rows UNRESOLVED | PR #150 | 151-37 | UNRESOLVED (no CI compiler measurement of the inlining limit) |
| 38 | receiver lambdas as context functions | closed with NO code; measured stop (`151-38-SPIKE.md`); moved out of this phase | none | 151-38 | not applicable |

## Mandatory rows

| Row | State |
|-----|-------|
| CI-PENDING resolved | NO. Open: plan 37 rows, plan 43 full-suite note, plan 58 note, plan 69/66/67/68 per-library counts not re-measured, real-library re-runs (plans 30, 32, 49, 51, 53, 56) never re-run on CI (arrow, sqldelight, http4k testkit proofs are `@Disabled`, backlog 999.3) |
| CI-confirm resolved | NO for entries 4, 7, 10, 14 (foreign owner and hidden-supertype shapes). YES for the fixture-level proofs listed in `151-CI-CONFIRMATION.md` (run 43284635595) |
| (b) lift pending | YES: CLASS_LEVEL_APPLIED_FBOUND, FBOUNDED_METHOD_TYPE_PARAMETER, VALUE_CLASS generic residuals, SEALED foreign owner and hidden-supertype shapes |
| User-deferred shape | YES: marker-bearing reified functions (KType-macro milestone) |

## CI and open PRs (read with `gh` on 2026-11-17)

- Last completed main run: 44112178629 on `96d9eb1d6` (PR #160): success, all jobs green on Scala 3.3.9, 3.9.0, 3.10.1 and Kotlin 1.9 to 2.4.
  The run for the current head `0567968cd` (PR #161, `.gitignore` only) was queued, not complete, when read.
  Earlier main runs: 44112121738, 44100598334, 44100485116 cancelled; 44096768229 failed.
- PR #137 (runtime additions, draft): all checks skipped.
- PR #162 (K1 expect/actual extraction): lint, build, test-rest green; `plugin on Kotlin 1.9` and `test-plugin` FAILED
  (the `DeepIrNestingTest` failure the orchestrator named; not read from the job log here), Kotlin 2.0 to 2.4 legs cancelled.
- PR #163 (multifile-facade extension backing): `lint` FAILED, `build` queued.
- PR #164 (annotation-class pin): `lint` FAILED, `build` green, tests skipped.
- Plan 37 CI rows: unconfirmed on a CI compiler (see its SUMMARY).
- Plan 38: closed with no code.

## Why PARTIAL (the split)

OPEN, not Phase 151 end state:
1. CLASS_LEVEL_APPLIED_FBOUND and FBOUNDED_METHOD_TYPE_PARAMETER: (b) lifts never planned.
2. VALUE_CLASS: generic value class in constructor parameter, supertype, `var`, abstract or overriding property, suspend or abstract function, defaulted or `vararg` parameter, nullable over a non-null reference, context parameter.
3. SEALED_HIERARCHY_NOT_EMITTABLE: foreign-owner child (Arrow `Value`, `State`, `OpeningStrategy`, `Decision`), hidden child with an unrepresentable supertype.
4. DEFAULT_ARGUMENT: overload-collision and nested/value-class secondary-constructor shapes have no pinned-compiler (c) proof.
5. INNER_CLASS: backstop with no pinned-compiler proof that kotlinc rejects the shapes.
6. REIFIED_TYPE_PARAMETER: marker-bearing functions user-deferred; call-site-inlining limit UNCONFIRMED on a CI compiler.
7. Unconfirmed CI evidence: real-library census movements, plans 40, 41, 45, 48, 54, 55 fixtures not mapped to a green run in a document.
8. Open PRs that carry related work: #162 (failing), #163 and #164 (lint failing), #137 (draft).

DONE: the 9 retired entries, all lanes listed in Table 2, the docs reconciliation (PR #166), the reified ClassTag family.
