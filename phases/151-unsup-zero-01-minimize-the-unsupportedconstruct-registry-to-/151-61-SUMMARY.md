---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 61
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-61 Summary: suspend value-class members with kotlin.Result

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- A suspend value-class member that takes or returns `kotlin.Result` directly now derives and runs: success and failure values, with and without a default, two same-name overloads (PR #98, shared with plan 60).
- The default forwarder models a direct `kotlin.Result` position of the real `$default` as bare `Object` (unbox the supplied parameter, box the return). `Scala3DefaultForward` gains an optional `droppedDirectResultIndices`; the sidecar format is unchanged because the bridging is derived from the forwarder's own descriptor versus the host descriptor.
- `valueClassMemberBridgeGap` and both call sites are deleted (`FunctionMapping.kt`, `OverloadCollisionResolution.kt`). On `main`, `VALUE_CLASS_MEMBER_BRIDGE` has no raise site in production code; the enum entry and the runtime-backing kind remain.
- New fixtures `unsup151-61-suspend-result-vc-member` and `-jar`; new `DefaultForwarderRuntimeBackingTest` case for the Result unbox/box body.
- The unsupported-constructs guide no longer lists a refused value-class member shape.
- Merged to `main` as part of PR #98.

## Not covered

- Deleting the `VALUE_CLASS_MEMBER_BRIDGE` enum entry (plan 64). Scala 3.10.1 legs were confirmed by CI only, not locally.
