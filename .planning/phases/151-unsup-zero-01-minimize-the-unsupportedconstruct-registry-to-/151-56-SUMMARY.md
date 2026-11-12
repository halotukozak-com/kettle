# Phase 151 Plan 56: Residual MEMBER_NAME_COLLISION cells Summary

Suspend and value-class-mangled-default factories now re-home as companion `apply`, a getter-less `@JvmField` property keeps its Scala name beside a same-named zero-argument function, and a value-class companion with a distinct-signature `apply` keeps it next to the synthesized construction entry point; the remaining cells are measured (c) or (a).

## Per-cell final verdict

Full measurements: `151-56-MEASUREMENTS.md`.

| cell | final verdict | state |
|---|---|---|
| suspend factory re-homed as `apply` | lifted | fixture `unsup151-56-suspend-factory` (red then green), `-jar` twin (green before and after, regression guard) |
| value-class-mangled default factory | lifted | `unsup151-56-mangled-default-factory` + `-jar` (red then green); needed a new optional model field `Scala3DefDef.hostSourceName` so the forwarder scans `Foo-<hash>` rather than `apply-<hash>` |
| synthesized-copy-overload factory | (a) unreachable, dead refusal branch removed | `Scala3DefDef` requires `name == copy` for that synthesis and only `CaseClassSynthesis` creates it, on class methods |
| getter-less `@JvmField` property beside a zero-argument function | lifted | mapper and emitter unit tests; no fixture possible (see "still fails"), real two-facade run CI-PENDING |
| value-class companion with distinct-signature `apply` | lifted | `unsup151-56-value-class-companion-apply` + `-jar`; control `unsup151-56-control-value-class-same-apply` keeps the refusal for equal erased parameters |
| re-homed `apply` whose erased signature is occupied | (c) | control `unsup151-56-control-occupied-apply` (pinned compiler: refusal kept, companion's `apply` reachable) |
| top-level property named like a class with a companion | (a) unreachable, guard kept | the pinned kotlinc rejects the source (`Conflicting declarations`), so no fixture can exist |

## Evidence

- RED (old production, new fixtures; offline force36, Scala 3.9.0): `unsup151-56-suspend-factory`, `-mangled-default-factory`, `-mangled-default-factory-jar`, `-value-class-companion-apply`, `-value-class-companion-apply-jar`, `-control-value-class-same-apply` failed on the refusal or the mangled-host skip; `unsup151-56-suspend-factory-jar` and `-control-occupied-apply` passed (guard and control).
- RED (mapper, model field present, old logic): 5 failures, namely the 3 flipped or added `ValueClassMappingTest`, `CrossFileToplevelMergeTest` cases and the 2 new `CompanionFactoryRelocationTest` cases.
- GREEN: all 8 `unsup151-56-*` fixtures PASSED in `PluginDeriveFixtureFactoryTest` (only those folders left in the build resource copy). `:kettle-mapper:test` full: 536 tests, 0 failures. `:kettle-tasty-emitter:test` `RuntimeBackingSpecTest`, `VarargOverloadDisambiguation*`: 93 and 18 cases green; `TargetNameAcceptanceTest` was started but did not finish within the session (killed, not claimed).
- Kotlin-direct check with the local kotlinc (spike only): `2.0-1|2.0-3` and `u5|x` equal the committed `expected.check`.

## Parity (kettle-mapper, base worktree at 2e09ac56 versus working tree)

| | tests | failures |
|---|---|---|
| before | 533 | 0 |
| after | 536 | 0 |

`test-counts.py compare` exits 1 only because the changed cases live inside existing classes (no `--allow-added-class` fits): the diff is exactly 2 removed (the old getter-less skip pin, the old value-class name-only pin) and 5 added (their flips, one new distinct-signature case, 2 new relocation cases). No other case moved.

## MEMBER_NAME_COLLISION raise sites after this plan (for plan 27)

`git grep -nw MEMBER_NAME_COLLISION -- '*/src/main/*'`: `ModuleMapping.kt` (value-value guard: (a) kotlinc rejects; extension receiver: (c) control 25; occupied `apply`: (c) control 56; property named like a companion: (a)), `CompanionSynthesis.kt` (same erased signature for case class and value class: (c) controls), `OverloadCollisionResolution.kt` (operator alias, encoded name: (c) controls 24 and 15). No entry deleted; `UnsupportedFeature.kt`, docs and `expected.warnings` of other plans untouched.

## Still fails after this lands

- Extension receiver named like a companion: (c), control `unsup151-25-control-extension-named-like-companion`.
- Re-homed `apply` with an occupied erased signature: (c), control `unsup151-56-control-occupied-apply`.
- Same-erased-signature `apply` in a case-class or value-class companion: (c), controls `unsup151-56-control-value-class-same-apply` and plan 25's.
- Operator alias onto a second `apply`, encoded-name collision: (c), controls from plans 24 and 15.
- Not a collision cell, found here: the compiler-plugin front end does not model `@JvmField` (`IrModuleExtractor.extractProperty` sets `jvmGetterName`, never `jvmFieldName`). A top-level `@JvmField val` derived through the plugin gets a forwarder for a nonexistent `getX`: `kettle: kettle/sample/Alpha$package$.getTag expected kettle/sample/AlphaKt.getTag()I, but that host declares under 'getTag': []`. That is why cell 4 has no plugin fixture and, needing two `.kt` files, no derived-jar fixture. A follow-up lift (a (b) shape) belongs to a plan that owns `IrModuleExtractor.kt` (plans 50 and 57 name it); once it lands, add `unsup151-56-jvmfield-and-noarg-function` (`Alpha.kt` `@JvmField val tag = 1`, `Beta.kt` `fun tag(): Int = 2`, client `List(kettle.sample.tag, kettle.sample.tag()).mkString("|")`, expect `1|2`).

## CI-PENDING

- Run of the full `PluginDeriveFixtureFactoryTest` and the per-Kotlin-line legs for the 8 new folders; the cells 6 and 7 (c)/(a) facts become CI-confirmed only from a green CI run (RULES section 5).
- Real-library re-run (not done locally): prediction only, no other category should move.
- Cell 4 real two-facade metadata run.

## Deviations from Plan

**1. [Rule 3 - blocking] Edits outside `files_modified`.** `kettle-model/.../Scala3Tree.kt` (new optional `hostSourceName`), `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt` (mangled host prefix uses `hostSourceName ?: name` at three forwarder sites; field forwarder named `targetName ?: name`), `RuntimeBackingSpec.kt` (KDoc), `RuntimeBackingSpecTest.kt` (two tests), `CrossFileToplevelMergeTest.kt` (flip). No same-wave plan (31, 32) lists any of them.
**2. [Rule 4 avoided] Cell 4 has no fixture** and cell 3 and 7 none (unreachable); see above.
**3.** Fixture folders number 8, not one per cell: unreachable cells 3 and 7 have none, cell 4 is blocked by the plugin front-end gap.
**4.** RED and GREEN are one commit (single-commit instruction); RED evidence was taken by reverting production in the worktree and recorded above.
**5.** `:kettle-tasty-emitter:test` was run with narrow filters only (`*Pickler*` was started once and killed by the shell timeout without a failure line, so it is not claimed).

## Known Stubs

None.

## Self-Check

PASSED: all 8 fixture folders present, MEASUREMENTS.md has 7 `| cell` rows, mapper and emitter edits compiled and ran green; commit hash is in the final report.
