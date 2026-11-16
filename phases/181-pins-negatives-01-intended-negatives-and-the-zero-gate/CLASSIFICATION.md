# Pin classification (2026-11-16, census re-run at origin/main 93cf09490)

Status: classified by reading the marker or `setup.properties` text and the census symptom. No row has been flip-tested
on CI yet, so every row carries `pending-ci`. Plan 181-01 stays open until (a) 182-02 lands on main, (b) the census is
re-run against that main, and (c) each `pending-ci` row is confirmed by a CI leg. Rows marked `stale?` are the ones
most likely to flip and must be checked first.

DECISION: locked 2026-11-14: pins that cannot reach zero by own work ("never" cases) become documented intended
negatives; their marker or `knownGapReason` is removed and the page gets an entry.
DECISION: locked 2026-11-14: upstream-blocked pins (scala/scala3#27176) move to a separate `KNOWN-GAP-UPSTREAM:` counter;
the own-work budget is 0 and is met by classifying, not by building. No new fix phases.

Classes: `stale` (delete), `intended-negative` (documented limit, stops being a pin), `upstream-blocked`
(`KNOWN-GAP-UPSTREAM:`), `real-gap-small` (one mapper site; none proposed, the small ones were Phases 178-180),
`real-gap-large` (listed under "Next milestone" and converted to a documented limit now).

## Rows (47 real pins + the doc-comment row)

| id / location | class | conversion | rule or reason | status |
|---|---|---|---|---|
| DifferentialEquivalenceTest.kt:125 | real-gap-large | documented limit | IR path vs metadata path disagree on multifile facade grouping (frozen IR path) | confirmed (pin test green on main, run 43890381718) |
| FBoundAcceptanceTest.kt:39 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| ClassLevelFBoundNarrowingTest.kt:155 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| FBoundedMethodTypeParamNarrowingTest.kt:93 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| JvmErasureBoundsTest.kt:133 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| unsup151-32-control-multi-bound-interfaces | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| unsup151-33-control-class-member | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | confirmed (pin test green on main, run 43890381718) |
| IrModuleExtractorTest.kt:178 | real-gap-large | documented limit | invariant star projection has no sound single substitution | confirmed (pin test green on main, run 43890381718) |
| IrModuleExtractorTest.kt:186 | real-gap-large | documented limit | same, bounded covariant case | confirmed (pin test green on main, run 43890381718) |
| IrModuleExtractorTest.kt:194 | real-gap-large | documented limit | same, stdlib case | confirmed (pin test green on main, run 43890381718) |
| ktor-client-core-httpclient-block-only-overload-gap | real-gap-large | documented limit | invariant star projection | confirmed (pin test green on main, run 43890381718) |
| ktor-client-core-httpclient-engine-block-star-projection-gap | real-gap-large | documented limit | invariant star projection | confirmed (pin test green on main, run 43890381718) |
| ReifiedTypeParameterAcceptanceTest.kt:46 | real-gap-large | documented limit | reified markers need call-site inlining; reified KType macro deferred by the user 2026-11-12 | confirmed (pin test green on main, run 43890381718) |
| gensig-a-reified-declaration-is-refused-with-a | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| reified-a-reified-function-is-genuinely-absent-from | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-17-control-enum-reified-member | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-19-control-nested-object-reified-member | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-delegation | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-type-of | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| unsup151-50-control-type-of-jar | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| KoinCoreRealLibraryConsumerProofTest.kt:87 | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| KotestAssertionsCoreRealLibraryConsumerProofTest.kt:456 | real-gap-large | documented limit | reified markers | confirmed (pin test green on main, run 43890381718) |
| copypartial-a-same-jvm-type-data-class-keeps-the-documented-b | intended-negative | documented limit | JVM collision: same-erasure copy overloads cannot coexist without a rename | confirmed (pin test green on main, run 43890381718) |
| unsup151-12-control-secondary-ctor-collision | intended-negative | documented limit | JVM collision: reduced ctor erasure equals the primary ctor | confirmed (pin test green on main, run 43890381718) |
| unsup151-12-secondary-ctor-no-default | real-gap-large | documented limit | secondary constructors are not derived | confirmed (pin test green on main, run 43890381718) |
| unsup151-25-control-extension-named-like-companion | real-gap-large | documented limit | extension factory cannot be re-homed as companion apply | confirmed (pin test green on main, run 43890381718) |
| DefaultArgumentMappingTest.kt:404 | real-gap-large | documented limit | class-member extension functions get no default-omission overloads | confirmed (pin test green on main, run 43890381718) |
| FidelityReachProofTest.kt:501 | real-gap-large | documented limit | arbitrary-subset default omission (leading plus trailing at once); recorded in 179-01 "Not covered" | confirmed (pin test green on main, run 43890381718) |
| FidelityReachProofTest.kt:625 | real-gap-large | documented limit | nested-class constructor omission: flip-tested 2026-11-16, `new DefaultsOuter.Nested(5)` fails with "missing argument for parameter w" (E171); not stale | flipped-test failed (stays a pin) |
| unsup151-15-control-nested-class-name | intended-negative | documented limit | nested class whose own name is not a Scala identifier | confirmed (pin test green on main, run 43890381718) |
| unsup151-52-nested-class-name-refused | intended-negative | documented limit | same rule as unsup151-15: nested class whose own name is not a Scala identifier (scalac flat-encodes it); the fixture asserts the refusal warning via expected.warnings, so the reason is not stale | confirmed by reading (fixture asserts refusal) |
| unsup151-52-nested-class-name-refused-jar | intended-negative | documented limit | same rule as unsup151-15: nested class whose own name is not a Scala identifier (scalac flat-encodes it); the fixture asserts the refusal warning via expected.warnings, so the reason is not stale | confirmed by reading (fixture asserts refusal) |
| unsup151-30-control-alias-to-generic-value-class | real-gap-large | documented limit | generic value classes | confirmed (pin test green on main, run 43890381718) |
| Scala3TypeMappingTest.kt:487 | real-gap-large | documented limit | generic value class | confirmed (pin test green on main, run 43890381718) |
| Scala3TypeMappingTest.kt:607 | real-gap-large | documented limit | generic value class, narrow-scope guard | confirmed (pin test green on main, run 43890381718) |
| Scala3TypeMappingTest.kt:764 | real-gap-large | documented limit | generic value class, direct position | confirmed (pin test green on main, run 43890381718) |
| RuntimeBackingSpecTest.kt:2367 | intended-negative | documented limit | JVM collision: same-erasure vararg overloads | confirmed (pin test green on main, run 43890381718) |
| VarargOverloadDisambiguationTest.kt:302 | intended-negative | documented limit | JVM collision: vararg overloads decline disambiguation | confirmed (pin test green on main, run 43890381718) |
| intersect-known-limitation-a-scala-side-call-or-b | real-gap-large | documented limit | interface order vs dotc choice for an intersection bound | confirmed (pin test green on main, run 43890381718) |
| unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two | intended-negative | documented limit | "never": a Scala comparison of unsigned values cannot be made unsigned-aware | confirmed (pin test green on main, run 43890381718) |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:206 | real-gap-large | documented limit | class nested in a companion gets no companion apply: flip-tested 2026-11-16, compile fails with "value Value is not a member of object app.cash.sqldelight.db.QueryResult" (E008); not stale | flipped-test failed (stays a pin) |
| kotlinx-html-block-overload-gap | real-gap-large | documented limit | needs overload disambiguation for tag builders | confirmed (pin test green on main, run 43890381718) |
| kotlinx-html-lone-null-leading-default | real-gap-large | documented limit | `div(null)` ambiguity | confirmed (pin test green on main, run 43890381718) |
| kotlinx-html-nested-body-toplevel-collision | real-gap-large | documented limit | needs genuinely curried derivation | confirmed (pin test green on main, run 43890381718) |
| DeepRuntimeBackingSpecTest.kt:49 | resolved | enabled (182-02) | owned by 182-02, goes away when the test is re-enabled | resolved (182-02 merged, PRs #123/#132, run 43890381718) |
| DeepRuntimeBackingSpecTest.kt:62 | resolved | enabled (182-02) | same | resolved (182-02 merged, PRs #123/#132, run 43890381718) |
| DeepTreePicklerTest.kt:86 | resolved | enabled (182-02) | pickler walk made linear in the tail-recursive rewrite; blocked on CI of that change | resolved (182-02 merged, PRs #123/#132, run 43890381718) |
| FixtureKnownGap.kt:10 | not-a-pin | reword the comment | the doc comment quotes the marker syntax and the guard counts it | confirmed (doc comment, reword in 181-02) |

## Census delta (re-run at origin/main 93cf09490)

Guard budget `.github/known-gaps-budget.txt` = 45; `git grep -nE 'KNOWN-GAP:|^knownGapReason='` gives 45 lines
(21 source lines incl. the `FixtureKnownGap.kt:10` doc comment, 24 fixture keys). Versus the 48-row preliminary table:
the three Deep rows (`DeepRuntimeBackingSpecTest.kt:49`, `:62`, `DeepTreePicklerTest.kt:86`) are gone (Phase 182, PRs #123
and #132; main run 43890381718 had test-rest green on all three Scala legs). No new rows. Rows below are 45.

## Flip-test results for the four `stale?` rows (targeted local runs, `:kettle-testkit:test --rerun`, 2026-11-16)

- FidelityReachProofTest.kt:625: marker removed and assertion flipped to expect success; FAILED, `new DefaultsOuter.Nested(5)`
  -> E171 "missing argument for parameter w of constructor Nested". Not stale; real-gap-large.
- SqldelightRuntimeRealLibraryConsumerProofTest.kt:206: flipped to expect success; FAILED, E008 "value Value is not a
  member of object app.cash.sqldelight.db.QueryResult". Not stale; real-gap-large.
- unsup151-52-nested-class-name-refused and `-jar`: not a flippable pin. The fixture asserts the refusal warning in
  `expected.warnings` and passes with it; removing the marker changes nothing and the refusal is the documented behaviour.
  Reclassified intended-negative (same rule as unsup151-15).
- No stale pin was found, so no code PR was opened and the budget file is unchanged (45).

## Tally (45 rows)

- upstream-blocked: 6 (move to `KNOWN-GAP-UPSTREAM:`)
- intended-negative: 8 (6 earlier + the two unsup151-52 fixtures)
- stale: 0
- real-gap-large: 30 (28 + the two former `stale?` rows)
- not-a-pin: 1

## Next milestone (real-gap-large, grouped)

1. reified markers (10 rows) and the reified KType macro candidate
2. invariant star projection (5 rows)
3. generic value classes (4 rows)
4. default omission, nested-class constructor omission, secondary constructors (5 rows)
5. kotlinx-html curried derivation and overload disambiguation (3 rows)
6. intersection-bound interface order, multifile facade grouping on the IR path (2 rows)
7. class nested in a companion gets no companion apply (1 row, Sqldelight QueryResult.Value)

## Open before this file can be final

- The page that documents each intended negative; 181-02 or the v0.24 not-working register owns it (not checked here).
- `confirmed` rows rest on the pin test being green on main run 43890381718; no per-row flip was run for them.
