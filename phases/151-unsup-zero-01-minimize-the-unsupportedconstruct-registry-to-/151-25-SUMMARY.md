# Phase 151 Plan 25: Remaining MEMBER_NAME_COLLISION causes Summary

Cross-file same-erasure top-level functions, a property beside a same-named zero-argument function, case-class synthesized companion members with distinct signatures, and context-parameter factories named like their class now derive and run; the other raise sites stay, with their class stated below.

## What was lifted

| Cause | Site | Mechanism | Verified |
|---|---|---|---|
| 14b cross-file same erased signature | ModuleMapping (merge) | the merge keeps both overloads with their own JVM owner; `VarargOverloadDisambiguation.targetNames` gives every one but the smallest-owner overload the `@targetName` `<name>$<OwnerFacade>`; forwarder and TASTY agree through `keyOf` (now owner-aware) | plugin fixture ran green locally |
| 14b top-level property beside same-named no-arg function | ModuleMapping (merge) | the property gets `targetName` = its real getter name (`kotlinGetterName` when the front end left `jvmGetterName` empty), facade value forwarders now use `targetName ?: name` | plugin fixture ran green locally |
| 14e synthesized case-class companion member vs declared one | CompanionSynthesis | collision narrowed to same name AND erased parameters; distinct overloads coexist | mapper test, plugin fixture and derived-jar twin green locally |
| 14c context-parameter factory named like its class | ModuleMapping (relocation) | re-homed as companion `apply` with its `using` clause like any plain factory | mapper test, plugin fixture and derived-jar twin green locally |

`kotlinGetterName` and `startsWithIsPrefix` moved from the emitter into `kettle-model` (`KotlinAccessorNames.kt`) so the mapper and emitter share one getter convention.

## Cause table (14a-14e) after this plan

| Cause | Final class | State |
|---|---|---|
| 14a receiver/context name vs parameter | (a) unreachable | removed by plan 24 |
| 14b cross-file same-erasure function | (b) | lifted here |
| 14b property vs zero-argument function | (b) | lifted here for a property with a getter; a getter-less `@JvmField` property keeps the old skip-and-report (liftable by naming the forwarder, not done: no real-library shape, report as a residual (b)) |
| 14b same property name in two files | (a) | kotlinc rejects the input (SPIKE-C); guard kept, unreachable |
| 14c companion `apply` re-homing: context parameters | (b) | lifted here |
| 14c extension receiver named like a companion | (c) | Scala "already defined"; control fixture `unsup151-25-control-extension-named-like-companion` pins the refusal on the pinned compiler (ran green locally; CI-confirm still required per rules section 5) |
| 14c suspend, value-class-mangled default, synthesized copy overload, operator alias | (b), UNVERIFIED | not lifted: no Kettle measurement of their forwarder wiring after the rename to `apply`; Rule 6 applies, an additional lift plan is needed |
| 14c re-homed `apply` signature already occupied; top-level property named like a companion | not measured | unchanged; need a measurement plan |
| 14d operator alias onto a second `apply` signature | (c) | SPIKE-C: ambiguous overload; control fixture from plan 24 |
| 14e encoded-name collision (`a b` vs `a$u0020b`) | (c) | Scala decodes `$u0020`, both names are one name; control `unsup151-15-control-encoded-name-collision` |
| value-class companion declared `apply` (CompanionSynthesis, second call site) | unchanged | name-only collision kept; `ValueClassMappingTest` (plan 26 lock) pins it and the construction entry point's runtime wiring was not measured with a second overload |

## Evidence

- RED (before the production change): `:kettle-mapper:test` on `CrossFileToplevelMergeTest`, `DataClassMappingTest`, `CompanionFactoryRelocationTest` failed with 6 failures, each a MEMBER_NAME_COLLISION refusal (`unsupported.shouldBeEmpty` at the flipped asserts) or the old wording.
- GREEN: same classes plus `ValueClassMappingTest`, `CompanionHandleMappingTest`, `ContextParameterMappingTest`, `OperatorAliasMappingTest`, `ExtensionMappingTest`, `*ModuleMapping*`: BUILD SUCCESSFUL.
- Emitter (offline, force36): `VarargOverloadDisambiguationTest` (2 new tests), `RuntimeBackingSpecTest` (91), `TargetNameAcceptanceTest`, `*Pickler*`, `*Accessor*`, `*RuntimeBacking*`, `*Vararg*`: BUILD SUCCESSFUL. `:kettle-compiler-plugin:compileTestKotlin`, `:kettle-metadata-frontend:compileTestKotlin`: BUILD SUCCESSFUL.
- Fixtures ran locally (offline, force36, only the `unsup151-25-*` folders left in the build resource copy): `crossfile-same-erasure`, `property-and-noarg-function`, `companion-declared-apply` (+ `-jar`), `context-factory-named-like-class` (+ `-jar`), `control-extension-named-like-companion`: all green. CI re-run of the full fixture suite remains the CI-confirm.
- Real-library: kotest-assertions-core and the Community2 collision tests were not re-run locally (CI-PENDING; expected: kotest name collision 9 to 0, no other category moves).

## Still fails after this lands

- Remaining `MEMBER_NAME_COLLISION` production references: ModuleMapping (value-value guard, getter-less property skip, relocation refusals for extension receiver / suspend / operator alias / mangled default / copy overload / occupied `apply` / property named like a companion), CompanionSynthesis (value-class call site and the same-signature case-class case), OverloadCollisionResolution (operator alias, encoded name). The constant is not deleted.
- Residual (b) shapes needing an extra lift plan (Rule 6): relocation of suspend, value-class-mangled default, copy-overload factories; getter-less `@JvmField` property beside a zero-argument function; value-class companion with a distinct-signature `apply`.

## Deviations from Plan

- [Rule 3 - blocking] The lift needs emitter and model edits outside `files_modified`: `VarargOverloadDisambiguation.kt` (owner-aware key and owner-based `@targetName` names), `RuntimeBackingSpecBuilders.kt` (value forwarder named `targetName ?: name`, shared getter helper moved out), `PlainAccessorRuntimeBacking.kt` (import), new `kettle-model` `KotlinAccessorNames.kt`. None is locked by plan 26.
- `OverloadCollisionResolution.kt` is unchanged: both remaining raises are (c) per SPIKE-C and the encoded-name case is a Scala name-decoding identity.
- Derived-jar twins exist only for single-file shapes: derived-jar-mode requires exactly one `.kt` file, so the two cross-file fixtures have a plugin-mode folder only.
- Diagnostic wording/location change: two facades contributing the same `Cfg()` factory are now both merged into the host facade, so the refused second one is reported under the host facade (`A$package.Cfg`) instead of the origin facade (`B$package.Cfg`); `CompanionFactoryRelocationTest` updated. The case-class collision reason now says "with the same erased signature".
- Tests also edited beyond the plan list: `CompanionFactoryRelocationTest` (new context-parameter test, wording and location update), `VarargOverloadDisambiguationTest` (new owner tests).
- RED and GREEN are one commit (single-commit instruction for this execution).

## Self-Check: PASSED
