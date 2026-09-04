---
phase: 15
slug: complex-type-parameter-bounds
status: passed_with_descope
verified: 2026-09-03
verifier: orchestrator (inline)
---

# Phase 15 — Verification

Goal-backward check against `.planning/ROADMAP.md` § Phase 15 Success Criteria. **BOUNDS-01 was deferred to
v2 by user decision** (2026-09-03) after 15-02 surfaced a Kotlin↔Scala JVM erasure divergence that blocks
the rung-3 runtime round-trip for the requirement's own all-interface headline case. The `ANDtype`
intersection-bound *emission* shipped and stays in the tree. No requirement ID ticked.

## Success Criteria

### 1. Ground-truth dump confirms scalac accepts `ANDtype` in `TYPEBOUNDStpt` hi-position, both legs — PASS

`IntersectionBoundGroundTruthTest` (8 tests) green on 3.8.4 AND 3.3.8. Verdict `15-ANDTYPE-VERDICT.md`:
`andtype hi-position: other`, `andtype nesting: left-associative`. A later readback experiment in 15-02
established that a bare `ANDtype` node IS accepted by scalac in the `TYPEBOUNDStpt` slot too (not only the
native `TYPEBOUNDS` slot), so one shared writer suffices.

### 2. Scala consumer instantiates a Kotlin multi-bound class, executes, `invokeObjectMethod` returns the value on both legs; one-bound arg rejected — PARTIAL → DEFERRED

Works end-to-end (executes to `14`, dual-channel, `-Werror`) for: a multi-bound with ≥1 **class** bound via
`new`; an all-interface multi-bound consumed via **parameter/factory position**. The one-bound-only negative
control is rejected by scalac naming the unsatisfied bound. **Does NOT work**: an all-interface multi-bound
via a Scala-side `new` — Kotlin erases to the first bound, Scala's `erasedGlb` erases commutatively with a
lexicographic tie-break, so a typechecked `new Pick[Person](p,p)` throws `NoSuchMethodError` at runtime.
This is BOUNDS-01's own headline case (`Comparable<T> & Serializable`), hence the descope. Fast-leg only
(3.8.4) — the both-legs run for the working subset was not pursued given the descope.

### 3. Single-bound path byte-identical; unrepresentable-bound refusal inherited — PASS

`Scala3TreePicklerTest`, every `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`,
`NestedClassShapeAcceptanceTest`, `ArrowShapeGroundTruthTest` — all green AND byte-unmoved on disk (the
`additionalUpperBounds.isEmpty()` fork returns the exact pre-change byte sequence). A multi-bound where one
bound is unrepresentable (e.g. a value-class-typed bound) is refused with a located diagnostic, sibling
declarations still emit — `IntersectionBoundShapeAcceptanceTest` + the flipped mapper unit test.

### 4. Both showcases rebuild on both legs; full gate green on both legs — PARTIAL (fast leg)

Full fast-leg gate `./gradlew build --continue -PscalaTestVersion=3.8.4` green, 0 failures. Both-legs gate +
showcase rebuilds batched to Phase 18 per the STATE.md fast-leg-only policy — and moot for a deferred
requirement.

## Regression Guard

All golden-byte / read-back / Arrow / `Row27GroundTruthTest` / `IntersectionBoundGroundTruthTest` guards
green and unmoved on the fast leg. `git stash list` empty. Three production files changed
(`Scala3Tree.kt`, `KotlinToScala3Mapper.kt`, `Scala3TreePickler.kt` +64), the four stale
`MULTIPLE_UPPER_BOUNDS` refusal test sites flipped (not deleted).

## Verdict

**PASSED (with descope).** The phase's technical work (intersection-bound emission) is complete, verified,
and regression-free. BOUNDS-01 as a rung-3 requirement is deferred to v2 by user decision — the residual
(all-interface `new` erasure divergence + Kettle's bounded-method-param forwarder erasure) is recorded in
`REQUIREMENTS.md` § v2+. Phase 15 is closed.
