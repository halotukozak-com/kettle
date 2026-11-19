# Pin classification (refreshed against origin/main 91d5bf979)

Status: refreshed from the 45-row table of 2026-11-16 by re-measuring the tree. Rows keep their earlier status text
except where noted; "confirmed (pin test green on main, run 43890381718)" was recorded against an older main and is NOT
re-established for 91d5bf979 (unverified). Flip-test results from 2026-11-16 are unchanged and not repeated.

DECISION: locked 2026-11-14, re-confirmed 2026-11-19 (dashboard decision pins-181-27-gaps-document-or-fix = keep-2026-11-14):
pins that cannot reach zero by own work become documented intended negatives; upstream-blocked pins (scala/scala3#27176)
move to a separate `KNOWN-GAP-UPSTREAM:` counter that names the upstream URL; the own-work budget goes to 0 by
classifying and documenting, not by building. The remaining large gaps become documented limits and are listed below
for a next milestone.

Classes: `intended-negative` (documented limit, stops being a pin), `upstream-blocked` (`KNOWN-GAP-UPSTREAM:`),
`real-gap-large` (listed under "Next milestone" and converted to a documented limit), `not-a-pin`.

## Census at origin/main 91d5bf979

`git grep -nE 'KNOWN-GAP:|^knownGapReason=' -- '*.kt' '*.scala' '*setup.properties'` gives 42 lines
(18 source lines incl. the `FixtureKnownGap.kt:10` doc comment, 24 fixture keys); `.github/known-gaps-budget.txt` = 42.

Versus the 45-row version:
- Five rows vanished, all verified against the tree: `IrModuleExtractorTest.kt:178` and `:186` (the file now holds one
  star-projection pin, at :207; last touched by the "keep a wildcard argument for star projections" fix),
  `KotestAssertionsCoreRealLibraryConsumerProofTest.kt:456` (file exists, no marker left),
  `ktor-client-core-httpclient-engine-block-star-projection-gap` (fixture exists, `knownGapReason` removed, now
  `expect=success`), and `unsup151-30-control-alias-to-generic-value-class` (fixture folder no longer exists; the
  generic value class alias target now derives).
- Two rows are new: `reified-default-parameters-control-vararg` and `ktor-server-endpoint-suspend-helper-handler-mismatch`.
- Line numbers moved for 11 source rows (see the table); the three Deep rows were already resolved earlier.

## Rows (42)

| id / location | class | conversion | rule or reason | status |
|---|---|---|---|---|
| DifferentialEquivalenceTest.kt:124 | real-gap-large | documented limit | IR path vs metadata path disagree on multifile facade grouping (frozen IR path) | confirmed (pin test green on main, run 43890381718) |
| FBoundAcceptanceTest.kt:39 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| ClassLevelFBoundNarrowingTest.kt:155 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| FBoundedMethodTypeParamNarrowingTest.kt:93 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| JvmErasureBoundsTest.kt:136 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| unsup151-32-control-multi-bound-interfaces | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| unsup151-33-control-class-member | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| IrModuleExtractorTest.kt:207 | real-gap-large | documented limit | same, stdlib case | confirmed (pin test green on main, run 43890381718) |
| ktor-client-core-httpclient-block-only-overload-gap | real-gap-large | documented limit | invariant star projection | confirmed (pin test green on main, run 43890381718) |
| ReifiedTypeParameterAcceptanceTest.kt:46 | real-gap-large | documented limit | reified markers need call-site inlining; reified KType macro deferred by the user 2026-11-12 | confirmed (pin test green on main, run 43890381718) |
| gensig-a-reified-declaration-is-refused-with-a | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| reified-a-reified-function-is-genuinely-absent-from | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-17-control-enum-reified-member | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-19-control-nested-object-reified-member | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-delegation | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-type-of | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-type-of-jar | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| KoinCoreRealLibraryConsumerProofTest.kt:87 | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| copypartial-a-same-jvm-type-data-class-keeps-the-documented-b | intended-negative | documented limit | JVM collision: same-erasure copy overloads cannot coexist without a rename | confirmed (pin test green on main, run 43890381718) |
| unsup151-12-control-secondary-ctor-collision | intended-negative | documented limit | JVM collision: reduced ctor erasure equals the primary ctor | confirmed (pin test green on main, run 43890381718) |
| unsup151-12-secondary-ctor-no-default | real-gap-large | documented limit | secondary constructors are not derived | confirmed (pin test green on main, run 43890381718) |
| unsup151-25-control-extension-named-like-companion | real-gap-large | documented limit | extension factory cannot be re-homed as companion apply | confirmed (pin test green on main, run 43890381718) |
| DefaultArgumentMappingTest.kt:409 | real-gap-large | documented limit | class-member extension functions get no default-omission overloads | confirmed (pin test green on main, run 43890381718) |
| FidelityReachProofTest.kt:502 | real-gap-large | documented limit | arbitrary-subset default omission (leading plus trailing at once); recorded in 179-01 "Not covered" | confirmed (pin test green on main, run 43890381718) |
| FidelityReachProofTest.kt:626 | real-gap-large | documented limit | nested-class constructor omission: flip-tested 2026-11-16, `new DefaultsOuter.Nested(5)` fails with "missing argument for parameter w" (E171); not stale | flipped-test failed (stays a pin) |
| unsup151-15-control-nested-class-name | intended-negative | documented limit | nested class whose own name is not a Scala identifier | confirmed (pin test green on main, run 43890381718) |
| unsup151-52-nested-class-name-refused | intended-negative | documented limit | same rule as unsup151-15: nested class whose own name is not a Scala identifier (scalac flat-encodes it); the fixture asserts the refusal warning via expected.warnings, so the reason is not stale | confirmed by reading (fixture asserts refusal) |
| unsup151-52-nested-class-name-refused-jar | intended-negative | documented limit | same rule as unsup151-15: nested class whose own name is not a Scala identifier (scalac flat-encodes it); the fixture asserts the refusal warning via expected.warnings, so the reason is not stale | confirmed by reading (fixture asserts refusal) |
| Scala3TypeMappingTest.kt:489 | real-gap-large | documented limit | generic value class | confirmed (pin test green on main, run 43890381718) |
| Scala3TypeMappingTest.kt:609 | real-gap-large | documented limit | generic value class, narrow-scope guard | confirmed (pin test green on main, run 43890381718) |
| Scala3TypeMappingTest.kt:783 | real-gap-large | documented limit | generic value class, direct position | confirmed (pin test green on main, run 43890381718) |
| RuntimeBackingSpecTest.kt:2380 | intended-negative | documented limit | JVM collision: same-erasure vararg overloads | confirmed (pin test green on main, run 43890381718) |
| VarargOverloadDisambiguationTest.kt:305 | intended-negative | documented limit | JVM collision: vararg overloads decline disambiguation | confirmed (pin test green on main, run 43890381718) |
| intersect-known-limitation-a-scala-side-call-or-b | real-gap-large | documented limit | interface order vs dotc choice for an intersection bound | confirmed (pin test green on main, run 43890381718) |
| unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two | intended-negative | documented limit | "never": a Scala comparison of unsigned values cannot be made unsigned-aware | confirmed (pin test green on main, run 43890381718) |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:206 | real-gap-large | documented limit | class nested in a companion gets no companion apply: flip-tested 2026-11-16, compile fails with "value Value is not a member of object app.cash.sqldelight.db.QueryResult" (E008); not stale | flipped-test failed (stays a pin) |
| kotlinx-html-block-overload-gap | real-gap-large | documented limit | needs overload disambiguation for tag builders | confirmed (pin test green on main, run 43890381718) |
| kotlinx-html-lone-null-leading-default | real-gap-large | documented limit | `div(null)` ambiguity | confirmed (pin test green on main, run 43890381718) |
| kotlinx-html-nested-body-toplevel-collision | real-gap-large | documented limit | needs genuinely curried derivation | confirmed (pin test green on main, run 43890381718) |
| FixtureKnownGap.kt:10 | not-a-pin | reword the comment | the doc comment quoted the marker syntax and the guard counted it | reworded in the known-gap counter PR (no longer counted; own-work budget 42 to 41) |
| reified-default-parameters-control-vararg | real-gap-large | documented limit | reified function with a vararg parameter has no ClassTag variant; same reified family | new since the 45-row version; classified by reading the marker (not flip-tested) |
| ktor-server-endpoint-suspend-helper-handler-mismatch | real-gap-large | documented limit | the kettle-runtime suspend helper builds a wildcard Function2 that a derived invariant Function2 parameter does not accept (invariant star projection family, `expect=compile-error`) | new since the 45-row version; classified by reading the marker (not flip-tested) |

## Tally (42 rows)

- upstream-blocked: 6 (move to `KNOWN-GAP-UPSTREAM:`)
- intended-negative: 8
- real-gap-large: 27
- not-a-pin: 1 (reworded; already out of the count after the counter PR, so 41 counted lines remain)

## Next milestone (real-gap-large, grouped)

1. reified markers (10 rows, includes the new vararg control) and the reified KType macro candidate
2. invariant star projection (3 rows: IrModuleExtractorTest:207, ktor-client block-only overload, ktor-server suspend helper)
3. generic value classes (3 rows: the Scala3TypeMappingTest ones)
4. default omission, nested-class constructor omission, secondary constructors (5 rows)
5. kotlinx-html curried derivation and overload disambiguation (3 rows)
6. intersection-bound interface order, multifile facade grouping on the IR path (2 rows)
7. class nested in a companion gets no companion apply (1 row, Sqldelight QueryResult.Value)

(Group counts re-derived by hand; they sum to 27.)

## Docs page

Plan 181-02 names `docs/UNSUPPORTED_CONSTRUCTS.md`, which does not exist. The real page is
`docs/guide/unsupported-constructs.md` (it already links scala/scala3#27176 at line 131). Related: `docs/guide/feature-parity.md`
and `docs/contributing/test-pins.md` (marker rules; updated for the upstream marker in the counter PR).

## Open

- Unverified: the pin tests of the unchanged rows are green on 91d5bf979 (last proof was run 43890381718 on an older main).
- The two new rows were classified from their marker text only.
