# Pin classification (PRELIMINARY, 2026-11-16, from CENSUS.md at origin/main aa97aaf33)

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
| DifferentialEquivalenceTest.kt:125 | real-gap-large | documented limit | IR path vs metadata path disagree on multifile facade grouping (frozen IR path) | pending-ci |
| FBoundAcceptanceTest.kt:39 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| ClassLevelFBoundNarrowingTest.kt:155 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| FBoundedMethodTypeParamNarrowingTest.kt:93 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| JvmErasureBoundsTest.kt:133 | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| unsup151-32-control-multi-bound-interfaces | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| unsup151-33-control-class-member | upstream-blocked | KNOWN-GAP-UPSTREAM | scala/scala3#27176 | pending-ci |
| IrModuleExtractorTest.kt:178 | real-gap-large | documented limit | invariant star projection has no sound single substitution | pending-ci |
| IrModuleExtractorTest.kt:186 | real-gap-large | documented limit | same, bounded covariant case | pending-ci |
| IrModuleExtractorTest.kt:194 | real-gap-large | documented limit | same, stdlib case | pending-ci |
| ktor-client-core-httpclient-block-only-overload-gap | real-gap-large | documented limit | invariant star projection | pending-ci |
| ktor-client-core-httpclient-engine-block-star-projection-gap | real-gap-large | documented limit | invariant star projection | pending-ci |
| ReifiedTypeParameterAcceptanceTest.kt:46 | real-gap-large | documented limit | reified markers need call-site inlining; reified KType macro deferred by the user 2026-11-12 | pending-ci |
| gensig-a-reified-declaration-is-refused-with-a | real-gap-large | documented limit | reified markers | pending-ci |
| reified-a-reified-function-is-genuinely-absent-from | real-gap-large | documented limit | reified markers | pending-ci |
| unsup151-17-control-enum-reified-member | real-gap-large | documented limit | reified markers | pending-ci |
| unsup151-19-control-nested-object-reified-member | real-gap-large | documented limit | reified markers | pending-ci |
| unsup151-50-control-delegation | real-gap-large | documented limit | reified markers | pending-ci |
| unsup151-50-control-type-of | real-gap-large | documented limit | reified markers | pending-ci |
| unsup151-50-control-type-of-jar | real-gap-large | documented limit | reified markers | pending-ci |
| KoinCoreRealLibraryConsumerProofTest.kt:87 | real-gap-large | documented limit | reified markers | pending-ci |
| KotestAssertionsCoreRealLibraryConsumerProofTest.kt:456 | real-gap-large | documented limit | reified markers | pending-ci |
| copypartial-a-same-jvm-type-data-class-keeps-the-documented-b | intended-negative | documented limit | JVM collision: same-erasure copy overloads cannot coexist without a rename | pending-ci |
| unsup151-12-control-secondary-ctor-collision | intended-negative | documented limit | JVM collision: reduced ctor erasure equals the primary ctor | pending-ci |
| unsup151-12-secondary-ctor-no-default | real-gap-large | documented limit | secondary constructors are not derived | pending-ci |
| unsup151-25-control-extension-named-like-companion | real-gap-large | documented limit | extension factory cannot be re-homed as companion apply | pending-ci |
| DefaultArgumentMappingTest.kt:404 | real-gap-large | documented limit | class-member extension functions get no default-omission overloads | pending-ci |
| FidelityReachProofTest.kt:501 | real-gap-large | documented limit | arbitrary-subset default omission (leading plus trailing at once); recorded in 179-01 "Not covered" | pending-ci |
| FidelityReachProofTest.kt:625 | stale? | check first | nested-class constructor omission; Phase 179 touched nested constructors, so the flip may already pass | pending-ci |
| unsup151-15-control-nested-class-name | intended-negative | documented limit | nested class whose own name is not a Scala identifier | pending-ci |
| unsup151-52-nested-class-name-refused | stale? | check first | survived Phase 180; may be only a stale reason | pending-ci |
| unsup151-52-nested-class-name-refused-jar | stale? | check first | same as above, jar variant | pending-ci |
| unsup151-30-control-alias-to-generic-value-class | real-gap-large | documented limit | generic value classes | pending-ci |
| Scala3TypeMappingTest.kt:487 | real-gap-large | documented limit | generic value class | pending-ci |
| Scala3TypeMappingTest.kt:607 | real-gap-large | documented limit | generic value class, narrow-scope guard | pending-ci |
| Scala3TypeMappingTest.kt:764 | real-gap-large | documented limit | generic value class, direct position | pending-ci |
| RuntimeBackingSpecTest.kt:2367 | intended-negative | documented limit | JVM collision: same-erasure vararg overloads | pending-ci |
| VarargOverloadDisambiguationTest.kt:302 | intended-negative | documented limit | JVM collision: vararg overloads decline disambiguation | pending-ci |
| intersect-known-limitation-a-scala-side-call-or-b | real-gap-large | documented limit | interface order vs dotc choice for an intersection bound | pending-ci |
| unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two | intended-negative | documented limit | "never": a Scala comparison of unsigned values cannot be made unsigned-aware | pending-ci |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:206 | stale? | check first | survived Phase 180; companion-nested apply may already work | pending-ci |
| kotlinx-html-block-overload-gap | real-gap-large | documented limit | needs overload disambiguation for tag builders | pending-ci |
| kotlinx-html-lone-null-leading-default | real-gap-large | documented limit | `div(null)` ambiguity | pending-ci |
| kotlinx-html-nested-body-toplevel-collision | real-gap-large | documented limit | needs genuinely curried derivation | pending-ci |
| DeepRuntimeBackingSpecTest.kt:49 | stale | enable (182-02) | owned by 182-02, goes away when the test is re-enabled | pending-182-02 |
| DeepRuntimeBackingSpecTest.kt:62 | stale | enable (182-02) | same | pending-182-02 |
| DeepTreePicklerTest.kt:86 | stale | enable (182-02) | pickler walk made linear in the tail-recursive rewrite; blocked on CI of that change | pending-182-02 |
| FixtureKnownGap.kt:10 | not-a-pin | reword the comment | the doc comment quotes the marker syntax and the guard counts it | pending-ci |

## Tally (preliminary)

- upstream-blocked: 6 (move to `KNOWN-GAP-UPSTREAM:`)
- intended-negative: 6
- stale: 3 Deep rows (182-02); likely stale (`stale?`): 4
- real-gap-large: 28 (listed below, converted to documented limits)
- not-a-pin: 1

## Next milestone (real-gap-large, grouped)

1. reified markers (10 rows) and the reified KType macro candidate
2. invariant star projection (5 rows)
3. generic value classes (4 rows)
4. default omission and secondary constructors (4 rows)
5. kotlinx-html curried derivation and overload disambiguation (3 rows)
6. intersection-bound interface order, multifile facade grouping on the IR path (2 rows)

## Open before this file can be final

- 182-02 on main (the three Deep rows) and a census re-run against that main.
- CI flip-tests for every `pending-ci` row, the four `stale?` rows first.
- The page that documents each intended negative; 181-02 or the v0.24 not-working register owns it (not checked here).
