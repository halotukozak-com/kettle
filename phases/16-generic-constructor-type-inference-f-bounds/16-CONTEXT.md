# Phase 16: Generic-Constructor Type Inference & F-Bounds - Context

**Gathered:** 2026-09-03
**Status:** Ready for planning

<domain>
## Phase Boundary

The one Invariant-1-adjacent change of the milestone, isolated to a dedicated single-feature phase so any
regression is unambiguously attributable. Two requirements:

### GENINFER-02 — generic-constructor type-argument inference (row 27), verdict = GO

Phase 11's spike (`.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`) returned
**GO**, and — critically — **corrected the root-cause hypothesis**:

- Real scalac does NOT pickle a generic class's primary-constructor type-parameter clause as a `SHAREDtype`
  back-reference to the class-level `TYPEPARAM`. It writes a **fresh `TYPEPARAM` node** in the constructor
  `DEFDEF` (exactly as `Scala3TreePickler` already does for methods) and references it from the constructor's
  value-parameter types via `TYPEREFdirect` — a DEFDEF-local symbol address, the **same 08-06 machinery
  already shipped for method type parameters**.
- The fix = **make `primaryConstructor` pickle itself exactly like a generic method** (own
  `patchScopeCounter` scope, fresh labelled `TYPEPARAM`s, `selfAwareTpt` param types). Prototype measured:
  ~53-line change to one function + one call site, NO `Scala3TypeMapping.kt` change; all three PINNED
  `GenericConstructorInferenceAcceptanceTest` cases green on both legs; 0 regressions in the full gate on
  both legs; 0 golden-byte movement; `TastyQueryReadBackTest` + both showcases clean.
- The throwaway prototype branch `spike/row-27-shared-typeparam` was DELETED at the end of 11-02 — Phase 16
  re-implements from the verdict's "What Phase 16 must do" section, it does not resurrect a branch.

Acceptance: a Scala consumer writes `Box(Circle(1.0))` AND `new Box(Circle(1.0))` and both resolve
`T = Circle`, compile `-Werror`, `invokeObjectMethod` returns the asserted value. `new Box[Circle](...)`
(explicit type arg) still works. Generic data-class companion `apply` already infers on the unmodified
baseline (11-02 measured) — the defect is `primaryConstructor`-specific, no companion-apply work needed.

### BOUNDS-02 — f-bounded type parameters

- **Class-level f-bounds (`class Sorter<T : Comparable<T>>`) ship regardless of the GENINFER outcome.**
  Phase 15's ground truth (15-01 OQ3) found this THROWS UNCAUGHT today — `typeRef`'s `requireNotNull(owner)`
  at the ownerless `constructorLevelTypeParam` call site (`Scala3TreePickler.pickleClass` calls
  `primaryConstructor` with `owner = null`). GENINFER-02's "pickle the primary constructor like a generic
  method" change is exactly what gives that call site a real owner/label scope, so the two requirements
  share machinery and land together.
- **Method-level f-bounded self-reference** (`fun <T : Comparable<T>> f()`) ships ONLY if the shared-symbol
  mechanism resolves it cleanly; otherwise it stays refused with a located diagnostic. (`selfAwareConstructorLevelTypeParam`
  already resolves a method type-param `T` in bound position — proven by Arrow's `Atomic.update` — so this
  may already largely work; measure.)

### On a "no-go" (does not apply — verdict was GO, recorded here for completeness)

Would descope GENINFER-02 won't-fix, keep `new Box[Circle](...)` as the permanent form, still ship BOUNDS-02
class-level f-bounds. Not the path this phase takes.

Out of scope: anything in Phases 17-18; multi-type-parameter inference beyond the single-type-parameter
`Box[T]` case named in the requirement (`Pair[A,B]` etc. — the verdict's ground truth covered `Box[T]`;
`Pair` was dumped as a reference but GENINFER-02's own text says "single-type-parameter generic class").
</domain>

<decisions>
## Implementation Decisions

### Ground-truth / prototype first
- Re-dump the row-27 shape from `Row27GroundTruthTest` (permanent, already in the tree, MEASUREMENT ONLY)
  and re-confirm on both legs before touching production — the verdict is ~1 month old.
- A ground-truth/prototype plan carries NO requirement ID (11-01/12-01/13-01/14-01/15-01 precedent).
- Re-measure the class-level f-bound throw (15-01 OQ3) directly at the Kettle level (not just native Scala)
  so the fix target is precise.

### GENINFER-02 — the pickler change
- **Follow the verdict's "What Phase 16 must do" section exactly.** Pickle `primaryConstructor` with the
  same generic-method machinery (`patchScopeCounter` scope, fresh labelled `TYPEPARAM`s via the 08-06
  `Picked`/`Patch`/`resolvePatches` mechanism, `selfAwareTpt` param types).
- **NO `Scala3TypeMapping.kt` change** (verdict measured this).
- **NO cross-`TEMPLATE`/`DEFDEF` address bookkeeping** and **no departure from Invariant 1** beyond the one
  08-06 already established (a same-DEFDEF method-type-parameter self-reference). If the implementation
  starts to require genuine cross-scope symbol sharing, STOP — that contradicts the verdict and needs
  re-measurement.
- `Row27GroundTruthTest` stays MEASUREMENT-ONLY and unedited; it is the regression pin.

### BOUNDS-02
- Class-level f-bounds: give `constructorLevelTypeParam` / the ownerless path a real owner/label scope as a
  side effect of the GENINFER-02 change; the `requireNotNull(owner)` throw becomes a resolved
  `TYPEREFdirect` / label reference.
- Method-level f-bounded self-reference: measure whether `selfAwareConstructorLevelTypeParam` already
  handles it; ship if clean, refuse-with-located-diagnostic if not (the phase's own success criterion 3
  allows either).
- The intersection-bound work from Phase 15 (`ANDtype` / slot-aware `&[A,B]`) is DONE and must not regress —
  an f-bound can also be a multi-bound (`where T : Comparable<T>, T : Serializable`), so BOUNDS-02's tests
  should include a multi-bound-with-f-bound-component case and confirm Phase 15's encoding still holds.

### The regression surface (this is the risky phase)
- MANDATORY guard, re-run every time: `TastyQueryReadBackTest` (identical trees for unchanged generic
  classes), `MirrorAcceptanceTest` (generic + nested sealed), the nested-sealed tests,
  `Scala3TreePicklerTest` + all `*GroundTruthTest` golden bytes, the full Arrow acceptance suite,
  `Row27GroundTruthTest`, `IntersectionBoundGroundTruthTest` (Phase 15).
- The closing plan proves 0 golden-byte movement for every generic class that is NOT a
  type-argument-inference target — the verdict already showed the prototype achieved this.

### Verification policy (per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution")
- Ground-truth/prototype test classes run BOTH legs (the row-27 shape is leg-compared by design; cheap
  targeted runs).
- Full `./gradlew build` gates + showcase rebuilds run FAST LEG (3.8.4) ONLY. GENINFER-02 / BOUNDS-02 ticks
  in the closing plan are provisional ("Validated (fast leg)") until Phase 18 confirms on 3.3.8.
- **Caveat for the planner to weigh:** GENINFER-02 is the milestone's ONE Invariant-1-adjacent /
  pickler-symbol change, and the whole reason it's a dedicated phase is unambiguous regression attribution.
  The fast-leg-only policy still applies (user's explicit decision), but the planner should make the
  closing plan's regression guard especially thorough on the fast leg, and flag in the Phase 18 handoff
  that this phase's both-legs confirmation is the highest-priority item in the Phase 18 batch.

### Structure
Ground-truth/prototype plan (no req ID) → GENINFER-02 implementation → BOUNDS-02 implementation (may merge
with GENINFER-02 if they truly share one pickler change) → closing plan (only one with
`requirements: [GENINFER-02, BOUNDS-02]`; fast-leg gate + showcases; ticks both; updates FEATURE-PARITY.md
row 27 + the f-bounds row + dated footer).
</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `Scala3TreePickler.kt` — the method-type-parameter generic pickling path (08-06 `Picked` / `Patch` /
  `resolvePatches` / `patchScopeCounter` / `selfAwareTpt` / `selfAwareConstructorLevelTypeParam`), which
  GENINFER-02 extends to `primaryConstructor`. Phase 15 just added `ANDtype` / slot-aware bound writers here
  — read the FINAL post-Phase-15 state.
- `Row27GroundTruthTest.kt` (kettle-tasty-emitter) — permanent measurement pin, both legs.
- `GenericConstructorInferenceAcceptanceTest.kt` — has 3 PINNED cases that go green on the fix (currently
  documented as the deferred gap; a red there = the feature landing).
- `IntersectionBoundGroundTruthTest.kt` + Phase 15's `ANDtype`/`&[A,B]` writers — the f-bound multi-bound
  case rides these.
- `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md` § "What Phase 16 must
  do" — the implementation spec.

### Established Patterns
- Ground-truth-first, closing-plan-only requirement ticks.
- 08-06 Invariant-1 exception: address bookkeeping is allowed ONLY for a same-DEFDEF self-reference —
  GENINFER-02 stays within this.
- Dual-channel acceptance assertions + `-Werror` (fast-leg-only for 14-17 per STATE.md).

### Integration Points
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `primaryConstructor`
  writer + the three type-param writers + `typeRef`'s `requireNotNull(owner)`.
- `kettle-model` — check whether any Scala3 tree model change is needed for the constructor to carry a
  type-param scope (the verdict implied not, but confirm).
- No `kettle-mapper` / `Scala3TypeMapping` change expected (verdict).

</code_context>

<specifics>
## Specific Ideas

- `class Box<out T>(val value: T)` — the exact fixture from `examples/feature-showcase`; `Box(Circle(1.0))`
  and `new Box(Circle(1.0))` must both infer `T = Circle`. This is the headline.
- `class Sorter<T : Comparable<T>>` — the class-level f-bound headline for BOUNDS-02.
- The verdict's measured `Box[T]` `<init>` tag tree (`DEFDEF > TYPEPARAM(133) > TYPEBOUNDStpt > PARAM >
  IDENTtpt > TYPEREFdirect(63)`) is the shape to reproduce.

</specifics>

<deferred>
## Deferred Ideas

- Multi-type-parameter inference (`Pair[A,B]`) beyond the single-type-parameter case the requirement names.
- Method-level f-bounded self-reference IF the shared-symbol mechanism doesn't resolve it cleanly — refused
  with a located diagnostic, deferred to v2.
- Any genuine cross-`TEMPLATE`/`DEFDEF` symbol-sharing architecture (the pre-spike hypothesis, now known
  wrong — if it somehow becomes necessary, that's a re-scoping conversation, not this phase).

</deferred>
