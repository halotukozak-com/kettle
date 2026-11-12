---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 03
subsystem: derivation-spikes
tags: [spike, value-class, vararg, evidence-only]
requires: []
provides:
  - measured value-class and vararg descriptor tables with (a)/(b)/(c) verdicts
affects: [151-14, 151-16, 151-18, 151-26, 151-28, 151-29, 151-30]
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-SPIKE-B.md
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-spike-b/
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 03: Spike B Summary

Evidence-only value-class and vararg ground truth, measured on the pinned kotlinc 2.4.0 (run from the Gradle cache
embeddable jar) and scalac 3.9.0; every fact is still `CI-confirm` per the phase rules.

## Verdicts

| Shape | Verdict |
|---|---|
| 8c bare `<T>` return | (b): host descriptor is always `...)Ljava/lang/Object;`, callee always boxes; call site only adds checkcast. The refusal's stated reason is contradicted. JVM run passes for T=String, Int, Meters |
| 8c sub-case `<T : V>` | (b): `(D)D` unboxed in and out, needs an unbox/box forwarder |
| 8e private constructor | (c): `constructor-impl` is private static, `IllegalAccessException` measured |
| 8e internal constructor | (c) by design but technically liftable (public static `constructor-impl` returned a value from outside); orchestrator confirmation needed |
| 8a generic `Box<T>` | (b): erases to `Object` in `constructor-impl`/`box-impl`/`unbox-impl`; runs for String and Int |
| 8b mangled `$default` | (b): `<mangled>$default`, same hash, ACC_SYNTHETIC; read the name from the classfile |
| 8d vararg of value class | (a): kotlinc 2.4.0 rejects the source ("prohibited vararg parameter type"); the mapper refusal is unreachable |
| six member bridges (extension, default, vararg, suspend, direct Result, context) | all (b): only static `-impl` forms exist, descriptors tabulated |
| non-last vararg | (b): Array on the original position, descriptor equals host |
| primitive vararg | (b): Array encoding needs no forwarder; Seq plus copy forwarder also runs |
| interface vararg | (b): Array encoding descriptor equals host, no forwarder; Seq encoding mismatches |

## What the orchestrator must act on

- 8c is (b) and must be lifted (plan 26-30 range or an inserted plan); it must not be retained as a (c).
- 8d: the mapper's value-class-erased vararg refusal is dead code on current kotlinc; the closing plan should retire
  or document it as unreachable rather than lift it.
- 8e: confirm the by-design decision for `internal` before the lane closes.

## Deviations from Plan

- Plan said to read kotlinc `InlineClassAbi.mangleSignature` source: only compiled jars are available offline, so the
  `$default` naming was confirmed by javap and the plan guidance is to read the name from the host classfile.
- Plan assumed local kotlinc 2.0.21 only; the pinned 2.4.0 compiler jar was found in the Gradle cache and used for the
  committed javap files (2.0.21 gave identical results on a first pass).
- No Gradle was run and no worktree was needed.

## Known stubs

None. No `src/main` change (`git diff --stat` over `*/src/main/*` is empty).

## Self-Check: PASSED
