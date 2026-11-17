# Phase 151 follow-up candidates (2026-11-17)

Candidates for a new phase or milestone. None is Phase 151 work. Evidence sources are the plan SUMMARYs and
`151-REGISTRY-AUDIT.md`.

## Registry residuals (needed before UNSUP-ZERO-01 can be ticked)

1. **CLASS_LEVEL_APPLIED_FBOUND** (b): class-level several-interface applied bound; needs overloads on the host class (KDoc of the entry; plan 32 and 35 summaries).
2. **FBOUNDED_METHOD_TYPE_PARAMETER** (b): class-member method parameter with several bounds, one self-referencing; needs a forwarder reconciling kotlinc and dotc erasure (plan 33, 35).
3. **Generic value class residual positions** (b): constructor parameter, supertype, `var`, abstract or overriding property, suspend or abstract function, defaulted or `vararg` parameter, nullable over a non-null reference, context parameter (plan 64 summary).
4. **Sealed child with a foreign owner** (Arrow `Value`, `State`, `OpeningStrategy`, `Decision`) and a hidden child with an unrepresentable supertype: no committed (c) proof, not lifted (plan 45 controls, ARROW baseline count 1).
5. **DEFAULT_ARGUMENT**: overload erasure collision (probe stopped plan 34; local-compiler evidence only) and nested-class or value-class secondary constructors with defaults. Needs a pinned-compiler fixture proving (c), or a lift.
6. **INNER_CLASS** backstop: inner data class and inner class in an object or companion. Needs a pinned-compiler fixture asserting kotlinc's rejection on every Kotlin line, then retire the entry.
7. **Reified call-site-inlining limit**: measure on a CI compiler (plan 37 rows).

## Registry-adjacent items from the closing brief

8. **KType macro candidate**: macro-derived `KType[T]` given for reified functions and `typeOf`; spike first (user deferred 2026-11-12).
9. **Marker-bearing reified functions**: user-deferred to the KType-macro milestone; the marker-free lift shipped in plan 50, so only marker-bearing functions (and `typeOf`, member functions, `vararg`, `TypeReference<T>`-style generic superclasses, suspend lambdas, nullable is-checks, singleton lambdas reached by instantiation) remain. UNSUP-ZERO-01 stays PARTIAL for them.
10. **Array<T> type-parameter erasure gap**: `fun <T> f(b: Array<T>)` derives but throws `NoSuchMethodError` at run time (descriptor mismatch between the erased generic array and the host).
11. **Abstract or interface `suspend` over a value class**: unverified by any plan (plan 11 covers concrete members).
12. **`suspend` plus value class plus default argument**: plans 55, 59, 60 lifted the concrete shapes; abstract or interface variants and the controls of plans 07 and 11 are unverified.
13. **Orphan model field `KEnumEntry.hasBodyOverride`**: unused since plan 17 made enum-entry bodies non-lossy.
14. **`ExpectActualDefaultExtractionTest`**: its `fetch` case has been stale since plan 07 lifted suspend-with-default (found by plan 12, owned by no plan); plan CI-fix summary rewrote part of it, re-check.

## Out-of-registry refusals (metadata frontend, separate `MetadataDiagnostic`)

15. **Extension properties** (largest real-library blocker): ktor-server-core 31, clikt 7, okio 9, arrow-fx 1 (committed sweep).
16. **Unresolved supertype classifiers** (`MetadataClassExtractor`, classpath not resolvable).
17. **Annotation classes** (`out of scope: ANNOTATION_CLASS`); related work in PR #164 (pin of classfile-only use) and the annotation-class TASTy branch.

## Other residuals recorded by plans

18. **Class/interface/object member vararg extension encoding** (plan 40): bare-vararg companion extension passed scalac `-Werror` rows but needs a synthesized companion in `NestedClassRouting.kt`; Array encoding is the floor.
19. **Curried twin overload for the kotlinx-html `html` residual** and the context-function DSL mechanism (plan 38 spike, user decision `plan-38-context-dsl`).
20. **Real-library census re-runs** on CI (arrow, sqldelight, http4k): blocked by backlog 999.3 (`@Disabled` proofs).
21. **Open PRs**: #162 (K1 expect/actual, `DeepIrNestingTest` failing on Kotlin 1.9), #163 and #164 (lint failing), #137 (draft).
