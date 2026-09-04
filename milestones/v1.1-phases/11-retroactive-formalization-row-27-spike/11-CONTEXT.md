# Phase 11: Retroactive Formalization & Row 27 Spike - Context

**Gathered:** 2026-08-30
**Status:** Ready for planning

<domain>
## Phase Boundary

This phase delivers **no new product behavior**. It does three things:

1. **Retroactive formalization** — the 37 ad-hoc post-v1.0 commits (2026-08-29), currently tracked only in
   `FEATURE-PARITY.md`, become tracked v1.1 requirements (FIDELITY-01a, FIDELITY-02, FIDELITY-03, FIDELITY-04,
   FIDELITY-05, FIDELITY-06, FIDELITY-14, FUTURE-07, FUTURE-10, FUTURE-11). Each construct is re-verified
   rung-3 on both matrix legs and its acceptance test is hardened before the requirement ID is ticked.
2. **Acceptance-test hardening** — every formalized construct's acceptance test asserts real JVM execution
   (`ScalaOracle.invokeObjectMethod` returning a concrete value), `out.attribution.runtimeBacking.skipped.isEmpty()`,
   and `out.kettleWarnings.isEmpty()` — never `.compile(...).success` alone. Gaps in the 2026-08-29 tests
   (typecheck-only assertions, missing both-legs coverage) are closed.
3. **Row 27 spike (GENINFER-01)** — a measurement-only investigation producing a written go/no-go verdict on
   generic-constructor type inference, with the evidence Phase 16 needs to scope the fix.

Out of this phase: any production change to `Scala3TreePickler.kt` or `Scala3TypeMapping.kt` (the spike is a
throwaway branch, not a merge); implementing GENINFER-02; anything in Phases 12-18.
</domain>

<decisions>
## Implementation Decisions

### Retroactive formalization
- One requirement ID per FEATURE-PARITY construct, reusing the existing IDs (FIDELITY-0x / FUTURE-0x) for
  1:1 traceability with `FEATURE-PARITY.md`. FIDELITY-14 is the new ID for mutable class-body `var`
  properties (FEATURE-PARITY "row 26", previously unnumbered).
- For each construct: locate its existing `*AcceptanceTest`, confirm it runs real kotlinc → real plugin →
  real scalac → **real JVM execution** on **both** legs (3.3.8 and 3.8.4), and harden it if it does not.
  Only after the hardened test is green on both legs does the closing plan tick that requirement ID.
- `internal` visibility (FIDELITY-06): the acceptance test must positively confirm a Scala consumer
  **cannot resolve** an `internal` member (it is absent from emitted TASTY), not merely that public members
  still work.

### Row 27 spike (GENINFER-01) — measurement only, NO production code
- **Deliverables** (all four required for the verdict):
  1. Ground-truth cross-scope `SHAREDtype` byte dumps for `class Box[T]` and `class Pair[A, B]` as real
     scalac pickles them, on **both** 3.3.8 and 3.8.4 (inference behavior genuinely differs across the line).
  2. A throwaway-branch prototype of the pickler change (class `TYPEPARAM` shared by address into the
     primary-constructor `DEFDEF` type clause), validated by `TastyQueryReadBackTest` + a real
     `new Box(Circle(1.0))` inference test.
  3. The full acceptance suite run against the prototype branch on **both** legs — a measured regression list
     (every generic class Kettle emits is in the blast radius: all of Arrow, `Mirror` derivation, nested
     sealed hierarchies).
  4. A written go/no-go document with a recommendation and the regression list.
- **"No-go" is an acceptable outcome.** On no-go: `new Box[T](x)` is documented as the permanent form,
  `FEATURE-PARITY.md` row 27 is marked won't-fix, GENINFER-02 is descoped (not failed). Phase 16 then ships
  intersection bounds + class-level f-bounds only.
- Open question the spike should answer if cheap: does a Kettle-emitted generic **data** class already infer
  through its companion `apply`, or does `apply` carry the same fresh-symbol defect?

### Bookkeeping discipline (a tracked past bug)
- The spike plan (GENINFER-01 measurement) **must not** carry any other requirement ID.
- Only the phase's **designated closing plan** ticks FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, and
  GENINFER-01 in `REQUIREMENTS.md` — and only after each construct's hardened test is green on both legs.
- Diff `REQUIREMENTS.md` after each plan finalizes.

### Claude's Discretion
- Plan decomposition (how many plans, how the formalization work is grouped vs. the spike).
- Exact wording of the go/no-go document and where it lives (suggest
  `.planning/phases/11-retroactive-formalization-row-27-spike/`).
- Which of the 2026-08-29 tests are already rung-3-solid (skip hardening) vs. need work — determined by
  reading each test, not assumed.
</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit` `ScalaOracle` — the tier-3 harness. `compile(...)` vs `invokeObjectMethod(...)`;
  the matrix-leg property (`-PscalaTestVersion=3.3.8` / `3.8.4`).
- Existing `*AcceptanceTest` files from the 2026-08-29 work: `OperatorOverloadAcceptanceTest`,
  `NullableTypeAcceptanceTest`, `DelegatedPropertyAcceptanceTest`, `MutablePropertyAcceptanceTest`,
  `CompanionFactoryAcceptanceTest`, `InternalVisibilityAcceptanceTest`, `FunctionLiteralWithReceiverAcceptanceTest`,
  `CallableReferenceAcceptanceTest`, `FunInterfaceAcceptanceTest`, `NamedArgumentAcceptanceTest`,
  `DefaultArgumentAcceptanceTest` — the hardening targets.
- `GenericConstructorInferenceAcceptanceTest` — already PINS row 27's broken behavior with a "if this now
  succeeds, update this row" note; its KDoc has the measured root cause. The spike's inference test extends
  from here.
- `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, nested-sealed tests, `NestedClassShapeAcceptanceTest` —
  the pickler/nested-class regression tripwires for the spike's regression run.

### Established Patterns
- `Scala3TreePickler.kt` "Invariant 1" (never do address bookkeeping) + the one narrow 08-06 exception
  (`Picked`/`Patch`/`resolvePatches`, DEFDEF-local `TYPEREFdirect` self-reference). The spike prototype
  extends this mechanism across a `TEMPLATE`→`DEFDEF` boundary — read the 08-06 KDoc first.
- "Measured, not assumed" — ground-truth every byte shape against real scalac/kotlinc output before trusting it.
- "Skip with warning, never abort" — the `UnsupportedFeature`/`UnsupportedConstruct` registry.

### Integration Points
- `.planning/REQUIREMENTS.md` traceability table (Phase 11 rows) — the closing plan updates these.
- `.planning/FEATURE-PARITY.md` — cross-reference; update its dated footer when the spike verdict lands.
- `examples/feature-showcase` + `examples/arrow-showcase` — rebuilt (not typechecked) on both legs at phase close.
</code_context>

<specifics>
## Specific Ideas

- Research is in `.planning/research/` — `SUMMARY.md` has the reconciled phase plan and the per-feature
  spike flags; `PITFALLS.md` §2 details the row 27 spike deliverables and the regression-guard list;
  `STACK.md` has the `SHAREDtype`/`TYPEPARAM` tag mechanics and the 08-06 `Picked`/`Patch` infra description.
- The go/no-go doc should be concrete enough that Phase 16's planner can scope GENINFER-02 from it alone
  without re-measuring.
</specifics>

<deferred>
## Deferred Ideas

- Implementing the row 27 fix (GENINFER-02) — Phase 16, gated on this phase's verdict.
- f-bounded type parameters (BOUNDS-02) — Phase 16.
- Any new construct support — Phases 12-17.
</deferred>
