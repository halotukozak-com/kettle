# Reified route (a) go/no-go decision record (plan 09)

route-a: GO

Status: flipped to GO on 2026-11-13 (user-directed: plan 36 builds the rewrite). The earlier NO-GO was an autonomous default of 2026-11-12. The user instructed autonomous continuation and was told the NO-GO recommendation would be adopted unless they object. If the user objects, flip the line above to `route-a: GO` and plan 36 builds the rewrite; nothing else in this record needs to change except the amendments marked "undo on GO".

## Basis (copied from the committed census, `151-REIFIED-CENSUS.md`)

| Population | Marker-bearing functions | SIMPLE | Percent |
|---|---|---|---|
| All 8 jars | 413 | 162 | 39.2 |
| Target libraries (kotest-assertions-core, ktor x3, arrow-core), strict | 102 | 43 | 42.2 |
| Target libraries, lenient (ignore the crossinline-lambda flag) | 102 | 85 | 83.3 |

Threshold for funding route (a): 90 percent. Every figure is below it, including the lenient one. ktor-server-core, the largest blocker (25 of 69 `mapperUnsupported`), is 0 of 25 simple: 13 functions use `typeOf` (needs a generic `KType`, which a `Class`-taking variant cannot carry) and 12 spawn marker-bearing crossinline classes (the body and a state-machine class would have to be regenerated). Per library strict-simple share: ktor-server-core 0/25, kotest-assertions-core 29/56, arrow-core 7/9, ktor-utils 6/11, ktor-http 1/1.

## What route (a) would have been

A derivation-time classfile rewrite replacing `Intrinsics.reifiedOperationMarker` sequences to produce a `Class`-taking variant of each reified host function, coupled to the Kotlin compiler's marker ABI, with a three-function prototype then gated rollout (plan 36 build, plan 37 closing). Cost: two plans plus a verifier-clean rewriter in `kettle-tasty-emitter`, for a population that excludes the dominant blocker.

## Reified proofs available (from `151-SPIKE-C.md` section 6)

- Reified call-site inlining (7a): class (c) with proof. A non-inlined host throws `UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined at compilation time, not called directly` (measured on kotlinc 2.4.0 and 2.0.21); a Scala `inline` cannot carry a Kotlin body because scalac stores the body as Scala trees. CI-confirm line stays open until a pinned-compiler fixture is green (151-RULES section 5).
- Reified type parameter unused by the body: class (b). No marker is emitted, the host is directly callable (`plainInline`: only `areturn`). SPIKE-C records its owning plan as NONE. Under 151-RULES section 6 a (b) shape may never be retained as a (c) constant, so this decision creates the missing owning plan below.

## Consequence of NO-GO

- Route (a) is recorded as rejected on census evidence (not as a proven (c)); the census is its proof, with the explicit caveat that it is an autonomous default and revisable.
- `REIFIED_TYPE_PARAMETER` stays as a documented entry narrowed to: (1) call-site inlining, labelled proven (c) once CI-confirmed; (2) all marker-bearing functions the Class-variant route would have covered, labelled user-deferred (route (a) rejected by default, not proven impossible). The requirement ends PARTIAL for (2).
- Plan 36 makes no source change (it already states this for NO-GO) and records so in its SUMMARY.

## Required new lift plan: marker-scan lift (new plan number 40)

Shape: a `reified` type parameter that the host body never uses reifiedly (no `reifiedOperationMarker` in the host method) is directly callable and must be lifted, not refused. The lift scans the host method bytecode for `Intrinsics.reifiedOperationMarker`; with none present the function maps as an ordinary generic function (the type parameter becomes a normal Scala type parameter, no inlining needed); with any marker present the refusal stays.

Plan 40 outline (to be written by the orchestrator, following 151-RULES section 2 lift discipline):
- RED: `unsup151-40-*` plugin-derive and derived-jar-mode fixtures for a marker-free reified function, plus a negative-control sibling with a marker (is-check) that still refuses with the existing REIFIED_TYPE_PARAMETER label; both front ends (compiler plugin IR and `kettle-metadata-frontend`, the latter via the classfile scan).
- GREEN: smallest change at the reified refuse branch in `FunctionMapping.kt` (and its classfile scan input) so the refusal fires only when the host holds a marker.
- Evidence: CI-confirm of the SPIKE-C side finding as a pinned-compiler fixture.
- Does not edit `UnsupportedFeature.kt` or docs (lane closing plan 37 does).
- File-lock note: plan 36 also lists `FunctionMapping.kt` in `files_modified`; as plan 36 is a no-op under NO-GO there is no practical conflict, but plan 40 must still depend on 36 (or 36 must drop the file) to keep the lock list honest.

## Downstream amendments needed (not applied; the plan text for 09 does not authorise editing other plans)

Plans 36 and 37 are route-a only for their build work and need no gating-text change for NO-GO: plan 36's truths already say a NO-GO makes no source change, and plan 37's truths already label every shape user-deferred when route (a) was NO-GO. The amendments are:

1. Add plan 151-40-PLAN.md (marker-scan lift, outline above): `type: execute`, wave 18 or earlier than 37's wave, `depends_on: [36, 09, 04]`, `requirements: [UNSUP-ZERO-01]`, `files_modified`: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`, the classfile-scan helper used by the metadata frontend, a mapper test, `pluginDeriveFixtures/unsup151-40-*/`, and `151-40-SUMMARY.md`.
2. Plan 37 (reified lane closing): change `depends_on: [36]` to `[36, 40]` and move it to a wave after plan 40; its grep table and KDoc rewrite must additionally state that the marker-free shape was lifted by plan 40, and that REIFIED_TYPE_PARAMETER now covers only (1) call-site inlining (proven (c), CI-confirm resolved) and (2) marker-bearing functions (user-deferred, requirement PARTIAL). Plan 37's `must_haves` wording "nothing remains refused" retirement branch is unreachable and may be ignored.
3. Plan 38 (`depends_on: [36, 34]`): no change needed unless it consumes 36's output; confirm it does not assume a rewritten variant exists.
4. Plan 39 (audit; `depends_on` currently lists 37 and 38 but not 40): add 40 to `depends_on` and to the registry audit table; the reified non-simple markers row stays "user-deferred, PARTIAL".
5. Undo on GO: if the user objects and flips to GO, plan 36 builds as written, plan 40 is folded into the same lane (still required, the marker-free shape is not served by the rewrite), and amendment 2's user-deferred classification narrows to the shapes the rewrite does not cover (typeOf with generics, crossinline bodies).

## Superseded 2026-11-12 (user decision): no marker-scan plan

The user deferred the marker-scan lift for a `reified` type parameter that the body never uses to the later KType-macro milestone. The section "Required new lift plan: marker-scan lift (new plan number 40)" and amendments 1, 2 (the `[36, 40]` dependency) and 4 above are void: plan number 40 is now the class-member vararg plan, no marker-scan plan exists, plan 37 keeps `depends_on: [36]` and never retires REIFIED_TYPE_PARAMETER, and the deferral is listed in plan 39's follow-ups (151-FOLLOWUPS.md). The route-a NO-GO line above stands.
