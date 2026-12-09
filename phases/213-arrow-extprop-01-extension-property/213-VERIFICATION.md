---
phase: 213-arrow-extprop-01-extension-property
verified: 2026-12-09
status: partial
verdict: PARTIAL (the mechanism is delivered and proven; roadmap criterion 1 is met only in its first half, because errorOrNull is internal API and no Scala call of it exists)
score: 1.5/2 criteria
requirements: [ARROW-09]
---

# Phase 213 (ARROW-EXTPROP-01) Verification

Verified against `origin/main` bf01e61b7 in a detached worktree (removed afterwards). Scala 3.9.0 only, no `-PscalaTestVersion`, `--no-daemon`. No bogus-failure wipe of `buildSrc/build` was needed.

## Cited commits

PR #167 is merged (merge commit bbe2dfbc4). All ten commits named in the summaries (812d43386, 4a0c31fa3, 3d154e178, d9d28f19f, 1a9185539, 4a790740b, a474866a2, bbc25686e, c2b7d08f1, 103b0803a) are ancestors of origin/main (`git merge-base --is-ancestor`). The RED/GREEN split the summaries describe is visible in the log (test commits 4a0c31fa3, 1a9185539 precede the feature commits 3d154e178, 4a790740b).

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1a | The `fe-other` entry for `errorOrNull` is gone from the arrow-fx-coroutines lane | PASS | `~/gsd-dashboard/arrow-failures.json` (generated 2026-11-26): the string `errorOrNull` appears nowhere; `extension property` and `has a receiver type` count 0; lane `consumer-arrow-fx` has `frontend_diagnostics: 8` and its only cause is `annotation-class` (4). Lanes `consumer-arrow-atomic` (0 diagnostics, causes empty) and `consumer-arrow-fx-stm` (0) are clean. |
| 1b | A Scala call `x.errorOrNull` compiles and runs | NOT MET, by design | `javap` on the published arrow-fx-coroutines-jvm-2.3.0 shows `getErrorOrNull$annotations` carrying `kotlin.PublishedApi`: the property is `@PublishedApi internal`, so it is not public API and the derived facade omits it. The fixture `extprop-exitcase-error-or-null-refused` (expect=compile-error, `value errorOrNull is not a member of arrow.fx.coroutines.ExitCase`) pins that. The entry vanished because the declaration is silently omitted (no diagnostic), not because a call now works. The roadmap wording ("or the chosen Scala spelling") assumed a public member. This is a roadmap premise error, not an implementation defect; the owner should accept it explicitly (suggested override below). |
| 2 | Extension properties in the other modules are all derived or listed | PASS | Census: `extension property (has a receiver type)` went 47 to 0 (per 213-05; the current file has 0). Atomic: generic `var <T> Atomic<T>.value`, getter and setter, derived and run (fixture `extprop-atomic-value-getter-setter`, prints `1\|7`). STM: member extension `STM.value` (getter-only `val`, so no setter exists to derive) derived and run (`extprop-stm-member-value`, prints `5`). Remaining refusal that does not appear in Arrow: context-parameter extension properties, listed in `docs/guide/unsupported-constructs.md` line 98 with a control fixture. |

## Fresh test runs on origin/main (Scala 3.9.0)

| Command | Result |
|---|---|
| `./gradlew :kettle-testkit:test --tests '*ConsumerFixtureFactoryTest*' -Pkettle.fixtureFilter=extprop --no-daemon` | BUILD SUCCESSFUL; JUnit XML `tests="3" skipped="0" failures="0"`: atomic value getter/setter, stm member value, exitcase refused |
| `./gradlew :kettle-compiler-plugin:test --tests '*PluginDeriveFixtureFactoryTest*' -Pkettle.fixtureFilter=extprop --no-daemon` | BUILD SUCCESSFUL; XML `tests="22" skipped="0" failures="0" errors="0"` |
| `./gradlew :kettle-mapper:test --tests '*ExtensionPropertyMappingTest*' :kettle-metadata-frontend:test --tests '*ExtensionProperty*'` | BUILD SUCCESSFUL; XML counts 4 and 13, 0 failures (the IR extraction test `IrExtensionPropertyExtractionTest` exists but was not run separately) |

Counts match the summaries (22 plugin-derive fixtures in plan 03, 3 consumer fixtures in plan 04, 13 jar extraction tests in plan 02). The Self-Check lines in the 05 summary are therefore backed for the commits and counts; the 213-05 claim of a census regenerated from a real run could not be re-executed here (the dashboard file is outside the repo and predates my run), only its content was checked.

## Shapes in 213-SHAPES.md

| Shape | Fixture or documented limit |
|---|---|
| generic var receiver (`Atomic<T>.value`) | `extprop-generic-var`, `-jar`; real jar fixture atomic |
| non-generic val / var (primitive value) | `extprop-nongeneric-val`, `-var` (+ `-jar`) |
| nullable receiver | `extprop-nullable-receiver` (+ `-jar`) |
| bounded type parameter | `extprop-bounded-type-parameter` (+ `-jar`) |
| primitive receiver | `extprop-primitive-receiver` (+ `-jar`) |
| member extension in class / interface | `extprop-member-in-class`, `extprop-member-in-interface` (+ `-jar`); real stm jar fixture |
| `@JvmName` accessor | `extprop-renamed-accessor` (+ `-jar`): jar mode derives, IR mode skips; documented limit |
| contextual property | `extprop-refused-contextual` (+ `-jar`), docs row |
| annotation holder `$annotations` | `extprop-annotated-property` (+ `-jar`): no extra member, no diagnostic |
| typealias receiver (`Atomic[T]`) | documented limit: receiver is spelled with the expanded `AtomicReference[T]`; the alias is not derived here. No fixture for the alias spelling. |

## Docs

`docs/guide/features.md` line 26: "Extension properties: an `extension` getter `def value` and, for a `var`, a setter `def value_=`", linked to the limits section; `unsupported-constructs.md` names only the context-parameter case. The Scala spelling is documented. I did not find the supported.md or feature-parity.md rows the 05 summary lists (grep for "extension propert" under `docs` returns only the two lines above); the docs may have been reorganised since, and the requirement is still met by features.md. The expanded-receiver and IR `@JvmName` limits are not in the two grep hits; a reader of the guide would not see them there (minor).

## Gaps

1. Criterion 1b (a Scala `errorOrNull` call) cannot be satisfied: the member is `@PublishedApi internal`. Not a defect; needs an owner decision. Suggested override:

```yaml
overrides:
  - must_have: "a Scala call x.errorOrNull compiles and runs"
    reason: "errorOrNull is @PublishedApi internal in arrow-fx-coroutines 2.3.0, so it is not public API and is deliberately not derived; absence pinned by fixture extprop-exitcase-error-or-null-refused"
    accepted_by: "owner"
    accepted_at: "<date>"
```

2. Minor: the typealias receiver spelling (`Atomic[T]`) has no fixture, only a documented narrowing; the IR `@JvmName` and expanded-receiver limits may not be stated in the current docs.

## Requirements

ARROW-09: the extension-property mechanism is delivered and proven on real Arrow jars. Tickable if the owner accepts the internal-API reading of `errorOrNull`; otherwise PARTIAL. Nothing was ticked here.
