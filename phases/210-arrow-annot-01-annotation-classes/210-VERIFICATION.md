---
phase: 210-arrow-annot-01-annotation-classes
verified: 2026-12-09
status: gaps_found
verdict: PARTIAL (goal met in substance by a decision; roadmap wording not updated, one criterion unproven, docs missing)
score: 1/3 PASS, 1 superseded by decision (not ticked), 1 NOT PROVEN
requirements: [ARROW-06]
---

# Phase 210 (ARROW-ANNOT-01) Verification

Verified against `origin/main` bf01e61b7 in a detached worktree (removed afterwards). Phase 210 has no plans, only `210-CONTEXT.md`.

## Decisions (read-only, `~/gsd-dashboard/decisions.json`)

| Decision id | Answer | Text |
|---|---|---|
| `arrow-annotation-design` (2026-11-15) | `stub` (archived 2026-11-17 as an older duplicate) | emit a full Scala annotation class with parameters |
| `annotation-classes-measure` (2026-11-17 16:40) | other: "we try to generate TASTY for annotation classes and support them normally (measure first as a baseline)" | superseded two minutes later by the next row |
| `annotation-tasty-redesign` (2026-11-17 16:38 in file) | `no-tasty` | "Do not do TASTY: mark the annotations as working from the classfile, take them off the open list in the Arrow tab, pin for the enum array." Context: PR #164 measured that marker, defaulted parameters and KClass work in Scala without `.tasty`, like Java annotations (arguments must be named); only an explicit array of a Kettle-derived enum fails ("not a constant"); a StaticAnnotation representation is dropped. |
| `arrow-annotation-representation` (2026-11-16) | `reference-jvm` | "Do not emit a declaration; the consumer uses the annotation from the classfile, Kettle only maps references correctly" |

Dashboard `arrow-failures.json`: cause `annotation-class`, status `works-from-classfile`, plan "decision: no TASTY (measured in PR #164); an explicit enum array does not compile", still counted in 5 lanes (3 + 1 + 5 + 4 + 2 = 15 rows).

Note: the timestamps of `annotation-classes-measure` (16:40) and `annotation-tasty-redesign` (16:38) are in the opposite order of their content. The measured result (PR #164) and `no-tasty` are the later-in-substance and the only ones the dashboard status and the shipped code follow. Worth the owner confirming that `annotation-classes-measure` ("try TASTY") is dead.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | `annotation-class` census count is 0 in every lane; the front end no longer reports `out of scope: ANNOTATION_CLASS` | FALSE at HEAD, SUPERSEDED by `annotation-tasty-redesign` / `arrow-annotation-representation` (no declaration emitted) | `MetadataClassExtractor.kt:122-123` still does `diagnostics.skip(..., "out of scope: ANNOTATION_CLASS/ENUM_ENTRY")` for every annotation class; `IrModuleExtractor` also skips `ClassKind.ANNOTATION_CLASS`; `ArrowFxCoroutinesRealLibraryConsumerProofTest` asserts the remaining diagnostics are `errorOrNull` or contain `ANNOTATION_CLASS`. The dashboard census still counts 15 rows. By the decision the skip is the intended mechanism, so the criterion as worded cannot become true without reversing the decision. The roadmap wording (and the census, which reports the skip as a cause rather than "works") should be rewritten. |
| 2 | A Scala file applies each derived Arrow annotation (including one with `@RequiresOptIn` meaning) and `scalac -Werror` compiles it; the runtime-visible attribute is unchanged | PARTIAL: holds for the four annotation shapes, NOT PROVEN for real Arrow annotations | Fresh run (below): four `annotation-*-applied-from-scala` consumer fixtures pass: marker, defaulted parameters (omitted and explicit named arguments), KClass parameter, `Array<Enum>` parameter with its empty default. They use a synthetic jar (`kettle-testkit/src/annotationFixture/.../Annotations.kt`: `Marker`, `Defaults`, `Levels`, `Typed`), the Scala file reads the annotation reflectively, so the attribute is visible at runtime. Nothing applies a real Arrow annotation (`DelicateRaiseApi`, `RaiseDSL`, `ExperimentalRaiseAccumulateApi`, `optics`) from Scala, and no fixture or test has `@RequiresOptIn` meaning (a grep for `RequiresOptIn`/`DelicateRaiseApi` over the repo finds no Scala consumer). I did not verify that every `-Werror` compile is warning-free against an opt-in marker. |
| 3 | The design choice and what it does not model are written in `docs/UNSUPPORTED_CONSTRUCTS.md` or removed from it | FAILED / NOT DONE | `docs/UNSUPPORTED_CONSTRUCTS.md` does not exist at HEAD (the page is `docs/guide/unsupported-constructs.md`). Neither it, `docs/guide/features.md` nor `docs/COMPATIBILITY.md` documents the behaviour. The only mention is one table row in `docs/guide/features.md:107`: "`actual annotation class` - no `.tasty`, as for a plain JVM annotation" (KMP section). Not documented anywhere: Kotlin annotation classes are used from the classfile like Java annotations; arguments must be named (positional fails); an explicit `Array<Enum>` argument naming a Kettle-derived enum does not compile ("not a constant"); the front-end skip diagnostic is expected, not a bug. |

## Fresh proof run

`./gradlew :kettle-testkit:test --tests '*ConsumerFixtureFactoryTest*' -Pkettle.fixtureFilter=annotation- --no-daemon` (Scala 3.9.0 default, no `-PscalaTestVersion`; filter is a Gradle `-P` property): BUILD SUCCESSFUL, 4 tests PASSED:
`annotation-defaulted-parameters-applied-from-scala`, `annotation-enum-array-parameter-applied-from-scala`, `annotation-kclass-parameter-applied-from-scala`, `annotation-marker-applied-from-scala`.

Gap in the proof: the `enum-array` fixture passes only with the empty default. The decision says an explicit array of a Kettle-derived enum does not compile, yet no pin (known-gap fixture or test) for that failure was found; `ConsumerFixtureKnownGapTest` was not checked for it and the decision text says "pin for the enum array" which is not evidenced in the fixture folders (`annotation-*` folders are only the four above).

## Is "works from classfile" true and complete?

True for: marker, defaulted parameters (named arguments), KClass parameters, empty-default enum array, reflective visibility, on a synthetic jar. Not shown for: any real Arrow annotation, `@RequiresOptIn`-style use under `-Werror`, repeatable/targeted annotations, an explicit enum array (fails, undocumented, unpinned).

## Remaining work

1. Rewrite the Phase 210 goal and success criteria in the roadmap to match the decision (annotation classes are intentionally not derived and are used from the classfile; census reports them as `works-from-classfile`, not as refusals). Needs the owner; I did not edit it.
2. Write the section in `docs/guide/unsupported-constructs.md` (criterion 3): design choice, named-argument requirement, explicit enum-array limitation and its cause, expected `ANNOTATION_CLASS` skip. Fix the roadmap path (`docs/UNSUPPORTED_CONSTRUCTS.md` does not exist).
3. Add one real-Arrow consumer proof (for example `DelicateRaiseApi` or `RaiseDSL` applied from Scala on the real arrow-core jar, `-Werror`) and an `@RequiresOptIn`-meaning fixture on the synthetic jar.
4. Pin the explicit enum-array failure with a known-gap fixture (expected failure text "not a constant") so it is a recorded negative; needs the owner's approval entry as an intended negative if kept.
5. Optionally make the front end stop counting the skip as a diagnostic (a distinct "not emitted by design" note) if criterion 1 is to be kept in a reworded form.

## Requirements

ARROW-06: not satisfiable as worded ("derived and usable"); usable-from-classfile is evidenced for the four shapes only. Leave unticked until items 1-4 are done.

## Not done by me

No ROADMAP, REQUIREMENTS or STATE edits, no commit.
