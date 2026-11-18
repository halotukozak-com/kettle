---
phase: 203-idiom-05-value-class-batches
plan: 02
subsystem: planning-spike
tags: [value-class, JvmInternalName, spike, javap]
requires: []
provides: [203-02-SPIKE.md]
affects: [203-03, 203-04]
key-files:
  created:
    - .planning/phases/203-idiom-05-value-class-batches/203-02-SPIKE.md
decisions:
  - JvmInternalName wraps String directly, lives in kettle-util
  - V3 needs five slices (A-E), not two
metrics:
  completed: 2026-11-18
---

# Phase 203 Plan 02: JvmInternalName spike Summary

Verdict GO with changes: `JvmInternalName` over `String` in `kettle-util` stays unboxed when nullable, the sidecar converts only at `RuntimeBackingSpecCodecParse`, and V3 (about 2,100-2,200 sites) is cut into five PRs.

- Boxing: `javap -p -c` shows nullable fields, parameters and returns of both `String`-wrapping and `NonEmptyString`-wrapping value classes erased to `java.lang.String`, zero `box-impl`; `List<...>` elements unbox per element (`unbox-impl`).
- Invariant: not blank, no `.`, no `(`/`)`, `;`/`[` only in array form; whitespace deliberately not checked; `toString()` must return the raw value so sidecar bytes stay identical.
- P1 prediction (hash method validated by reproducing `--Z83QFw`): `getJvmOwnerInternalName-CPufsO0()` x4, `getJvmFacadeInternalName-CPufsO0()` x2, valid only for `halotukozak.kettle.util.JvmInternalName`.
- Slices: A 403, B 582 (+60-100 bridge), C 368, D 412, E about 350-450.

## Deviations from Plan

The plan expected a two-PR cut; the measurement says five (the ASM wrapper and pass read points widen the compile closure of the spec fields). No repo source edited, no PR, scratch worktree removed.

## Self-Check: PASSED
