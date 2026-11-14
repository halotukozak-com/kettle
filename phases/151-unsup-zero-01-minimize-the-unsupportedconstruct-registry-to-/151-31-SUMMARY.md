---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 31
subsystem: mapper
tags: [value-class, unsupported-construct, closing, partial]
requires: [151-48]
---

# 151-31 Summary: value-class lane PARTIAL, not closed

Merged through PR #48. VALUE_CLASS and VALUE_CLASS_MEMBER_BRIDGE still have raise sites: a generic value class in direct position, the vararg value-class guard, a non-public constructor, and suspend+default or suspend+Result on a value-class member (a test in `ValueClassMappingTest` still pins the last one). Plan 48 lifted the bare type-parameter return.

Unresolved before the lane can close: `docs/UNSUPPORTED_CONSTRUCTS.md` says an `internal` constructor is liftable through `private[pkg]` (a gap, not a limit), while the SPIKE-B verdict says (c) by design pending confirmation. The plan's Task 0 measurement (`private[pkg]` under scalac 3.9.0 with the `unsup151-31-*` fixtures) was not executed. A (b) verdict needs a new lift plan. No registry change was made.

Does not tick UNSUP-ZERO-01.
