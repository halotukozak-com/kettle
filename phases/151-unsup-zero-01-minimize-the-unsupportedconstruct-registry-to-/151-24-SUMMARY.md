# Phase 151 Plan 24: FunctionMapping collision causes Summary

Both MEMBER_NAME_COLLISION raises in FunctionMapping were unreachable guards; they are removed, and CI-pending fixtures pin that the shapes derive and run.

## Measurement (no RED possible)

The two FunctionMapping raises (receiver name vs value parameter; context parameter name vs value parameter or receiver) cannot fire:

- `KFunctionDecl.init` rejects both collisions at construction, so no KModule can reach the mapper in that state.
- Both front ends already rename a clashing receiver deterministically (`receiverName`: `receiver`, `receiver_`, ...), taking context and value parameter names into account.
- kotlinc 2.4.0 (pinned compiler jar) rejects a context parameter named like a value parameter (`conflicting declarations`, `context(x: String) fun f(x: Int)`), so that input does not exist.

There is therefore no refusal to turn RED; the plan's GREEN step is deleting the dead guards. Fixtures are regression and CI-confirm evidence.

## What changed

- `FunctionMapping.kt`: removed the receiver-name and context-parameter-name refusals (no behaviour change).
- `ExtensionMappingTest.kt`: KDoc updated to match (outside the plan's file list; no other plan touches it).
- Fixtures (CI-PENDING, not run locally; plugin test sources compile offline): `unsup151-24-receiver-named-like-parameter` and `-jar` (receiver named like parameters, context parameter named `receiver` beside an extension receiver; expected `321|c45`); `unsup151-24-control-operator-alias-collision` (get plus invoke on one class, plain names stay callable, alias skip warning kept; expected `g1|i2`).

## Cause table (14a-14e)

| Cause | Raised in | Owner | Status |
|---|---|---|---|
| 14a receiver/context name vs parameter | FunctionMapping (2 sites) | 24 | dead guards removed; derives already (rename in front ends) |
| 14b cross-file same-erasure / property vs function | ModuleMapping | 25 | still fails after this lands |
| 14c companion apply re-homing | CompanionSynthesis | 25 (not FunctionMapping) | still fails after this lands; extension-receiver form is (c) per SPIKE-C |
| 14d operator alias collision (get(Int) plus invoke(Int)) | OverloadCollisionResolution (not FunctionMapping) | 25 | still fails after this lands; SPIKE-C verdict (c): second `apply` alias is ambiguous in Scala, plain-named members stay callable (control fixture) |
| 14e encoded-name collision | OverloadCollisionResolution | 25 | still fails after this lands |

Plan 25 owns the raise sites for 14b-14e; the plan text listing 14c and 14d here was wrong about their location.

## Still fails after this lands

All remaining MEMBER_NAME_COLLISION raises (ModuleMapping x6, CompanionSynthesis x1, OverloadCollisionResolution x2). The `MEMBER_NAME_COLLISION` constant keeps production references, so it is not deleted. Kotest name collision 9: none belong to this plan's causes (CI-PENDING re-run of the library not performed locally).

## Evidence

- `:kettle-mapper:test --tests '*OperatorAliasMappingTest*' '*ExtensionMappingTest*' '*ExtensionOperatorAliasMapperTest*' '*ContextParam*'`: BUILD SUCCESSFUL.
- `:kettle-compiler-plugin:compileTestKotlin` (offline, force36): BUILD SUCCESSFUL.

## Deviations

- [Rule 4-free scope finding] No RED commit and no deterministic rename implementation: the sites are unreachable, so removal replaced the plan's rename. One commit instead of RED plus GREEN.
- 14c/14d raise sites live in plan 25's files; not edited.
- Fixture `expected.warnings` for the operator-alias control is a best guess at the warning text (CI-PENDING).

## Self-Check: PASSED
