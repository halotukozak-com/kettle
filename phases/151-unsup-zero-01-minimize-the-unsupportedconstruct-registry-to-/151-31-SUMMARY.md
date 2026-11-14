---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 31
subsystem: mapper
tags: [value-class, unsupported-construct, closing, partial]
requires: [151-48]
---

# 151-31 Summary: value-class lane PARTIAL, not closed

Merged through PR #48. VALUE_CLASS and VALUE_CLASS_MEMBER_BRIDGE still have raise sites: a generic value class in direct position, the vararg value-class guard, a non-public constructor, and suspend+default or suspend+Result on a value-class member (a test in `ValueClassMappingTest` still pins the last one). Plan 48 lifted the bare type-parameter return.

Resolved by measurement (scalac 3.3.9 and 3.9.0, kotlinc 2.4.0; 3.10.1 to confirm on CI), see plans 151-60 to 151-64: an `internal` constructor is (b) through `private[pkg] def apply` (package, not module, needs a user decision and a model change: plan 63; `private` stays (c) because `constructor-impl` is private static); a generic value class in direct position is (b) via the erasure bridge and a candidate scan on the hashed name (plan 62); the vararg value-class branch is (a), kotlinc rejects the source, so it stays as a guard (`ValueClassVarargKotlincRejectionTest`); suspend+default and suspend+Result on a value-class member are (b) (plans 60 and 61). Plan 64 retires VALUE_CLASS_MEMBER_BRIDGE and narrows VALUE_CLASS. No registry change was made by plan 31 itself.

Does not tick UNSUP-ZERO-01.
