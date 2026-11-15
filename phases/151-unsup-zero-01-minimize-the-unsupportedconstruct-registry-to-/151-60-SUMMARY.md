---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 60
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-60 Summary: suspend value-class members with a default parameter

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- A suspend member of a `@JvmInline value class` with a defaulted parameter now derives and runs: static-only and name-mangled members, trailing and leading defaults, immediate and genuinely suspending paths, `Int` and `String` underlying types (PR #98, shared with plan 61).
- New fixtures `unsup151-60-suspend-default-vc-member` and its `-jar` twin, plus the control `unsup151-60-control-vc-member-default`; red commits preceded each green change.
- `ValueClassMappingTest` flipped to the positive shape.
- Merged to `main` as part of PR #98.

## Not covered

- The `kotlin.Result` arm of the same gap is plan 61 (same PR). `VALUE_CLASS_MEMBER_BRIDGE` itself stays in the enum; plan 64 deletes it.
