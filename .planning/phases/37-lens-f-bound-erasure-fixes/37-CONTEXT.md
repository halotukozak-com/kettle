# Phase 37: Lens & F-Bound Erasure Fixes - Context

**Gathered:** 2026-09-12 (auto mode — both fixes are already root-caused to a specific line in the
generics/erasure pipeline; no user-facing gray areas)
**Status:** Ready for planning

<domain>
## Phase Boundary

Two genuinely separate, already-diagnosed generics/erasure bugs, batched into one phase because they touch
the same pickler/erasure territory (`unsupported-construct-triage.md` buckets A6/A7):

1. **LENS-01** — a method/constructor type parameter whose bound references an enclosing class type
   parameter (e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }`) is unsupported end-to-end.
2. **FBOUND-01** — a bounded method type parameter (`fun <T : Comparable<T>> maxOf(...)`) is erased to
   `Object` in the module-facade forwarder's descriptor, breaking the descriptor match at the consumer call
   site.

Fixing the other five v1.5 gaps (Phases 38-40) or rewriting `examples/consumer-showcase` (Phase 41) is
explicitly OUT of this phase.

</domain>

<decisions>
## Implementation Decisions

### LENS-01's real target has shifted since v1.5 was scoped — IMPORTANT correction
- [auto] **Phase 36 (2026-09-12) discovered LENS-01 no longer throws at emission time.** v1.4 Phase 31
  already added a `kettle-mapper` `refuse(UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND, ...)` at
  `KotlinToScala3Mapper.kt:1620-1644` that silently intercepts this exact construct BEFORE it ever reaches
  `Scala3TreePickler`. REQUIREMENTS.md's LENS-01 wording ("no longer throws `IllegalArgumentException` at
  Kettle's emission time") is now already-trivially-true and NOT the actual goal. **The real fix for this
  phase is: (a) thread the real enclosing-class `owner` into `defDef`'s type-param-bound pickling (the
  `requireNotNull(owner)` throw site is `Scala3TreePickler.kt:1146`, reached via `typeRef`'s
  `isTypeParamRef` branch when `owner` is hardcoded `null` in the `selfAwareConstructorLevelTypeParam` /
  `upperBoundTree` call chain — see `Scala3TreePickler.kt:987`, `997`, `1057`, `1079-1100`), so the
  construct actually EMITS a correct `TYPEREF <param> -> THIS -> TYPEREF <owner> -> ...` chain per the
  existing `identTpt`/`ownerReference` pattern already used for ordinary enclosing-class references
  (`Scala3TreePickler.kt:1149-1165`'s own comment describes exactly this mechanism for a DIFFERENT case —
  reuse it); and (b) remove or narrow the Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse at
  `KotlinToScala3Mapper.kt:1620-1644` so the construct is no longer silently skipped once it actually works.**
- [auto] Full memory of this correction: `project_kettle_lens01_already_refused` memory file (this session).
  Research MUST re-verify this current mapper-refuse state by reading `KotlinToScala3Mapper.kt` directly
  (not trust `post-v1.4-candidates.md`'s original framing, which describes the PRE-Phase-31 state).

### FBOUND-01's real target
- [auto] `fun <T : Comparable<T>> maxOf(...)` erases the bounded method type param to `Object` in the
  module-facade forwarder's descriptor (`JvmErasure`-adjacent — see `kettle-mapper/src/main/kotlin/dev/
  kettle/mapper/JvmErasure.kt:64-79`'s `descriptorOf`, which returns `OBJECT_DESCRIPTOR` unconditionally for
  `ref.isTypeParamRef` at line 97, AND its documented byte-for-byte-duplicate sibling
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — both must be kept
  in sync per `JvmErasure.kt`'s own KDoc). Root-caused in `.planning/milestones/v1.1-*/15-02-SUMMARY.md`
  (referenced by `unsupported-construct-triage.md` bucket A7). Research must determine: does real kotlinc
  erase a bounded method type parameter to the BOUND's own erasure (e.g. `Comparable`) rather than `Object`
  — measure against real compiled Kotlin bytecode (`javap`) before changing either `descriptorOf`.
- [auto] `KotlinToScala3Mapper.kt:1608-1616`'s existing `FBOUNDED_METHOD_TYPE_PARAMETER` refuse (adjacent
  to the LENS-01 refuse in the same function) also needs removing/narrowing once the erasure fix lands —
  same "refuse became obsolete once the real capability shipped" pattern as LENS-01.

### Fix ordering within the phase
- [auto] Claude's discretion — research should determine whether LENS-01 (pickler owner-threading) or
  FBOUND-01 (erasure/descriptor fix) is more independent/lower-risk to land first; they touch different
  files (`kettle-tasty-emitter`'s pickler vs `kettle-mapper`'s erasure + both `JvmErasure.kt`/
  `JvmDescriptors.kt` duplicate-pair) so likely no strict ordering constraint, but confirm during planning.

### Regression proof shape
- [auto] Real `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}` (LENS-01) and a real bounded-method-
  type-parameter construct (FBOUND-01, e.g. Kotlin's own stdlib `maxOf`/`Comparable`-bounded generics, or a
  synthetic fixture matching real Kotlin's compiled shape if no clean real-library trigger exists) — rung-3:
  real derive → real scalac compile → real JVM execution, both Scala 3 matrix legs. Matches this project's
  own "measured, not assumed" discipline (v1.4 Phases 30-33's fixture-plus-real-library-rerun convention).
- [auto] Phase 36's own regression fixture (`PerUnitEmissionRobustnessTest.kt`, forged-`@kotlin.Metadata`
  trigger reaching the SAME `Scala3TreePickler.typeRef` `requireNotNull(owner)` throw site) documents an
  explicit "STALENESS MARKER" instructing Phase 37 to RE-POINT its trigger once this fix lands (never delete
  the `skipped.isNotEmpty()` assertions — Phase 36's per-unit-catch mechanism must still be exercised by
  SOME trigger after this phase removes the one it currently uses). Read `36-01-SUMMARY.md` and the test
  file's own KDoc before finalizing this phase's plan.

### Claude's Discretion
- Exact form of the pickler's owner-threading change (whether `defDef` itself gains a parameter, or the
  enclosing `Scala3ClassDef` is captured via existing pickler state)
- Whether `KotlinToScala3Mapper.kt`'s two refuses (lines ~1608-1616 and ~1620-1644) are deleted outright or
  narrowed to a smaller residual (e.g. keep a refuse for some deeper sub-case research doesn't cover)
- Exact regression fixture construction details for FBOUND-01

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Root cause and rationale
- `.planning/research/post-v1.4-candidates.md` § Thread 2b (Lens `owner = null` bug — read the CORRECTION
  note at the top; the original framing is pre-Phase-31)
- `.planning/research/unsupported-construct-triage.md` buckets A6 (Lens) and A7 (FBOUNDED_METHOD_TYPE_
  PARAMETER) — includes the Scala 3.9.0-reading notes (both are compiler-version-insensitive, emission/
  descriptor-side bugs)
- `.planning/milestones/v1.1-*/15-02-SUMMARY.md` — FBOUND-01's original root-cause investigation (v1.1
  Phase 15, BOUNDS-02's method-level half)
- `~/.claude/projects/.../memory/project_kettle_lens01_already_refused.md` (this session's finding — read
  via the PROJECT.md § Current Milestone note if the memory file itself is inaccessible to the researcher;
  the full text is reproduced in this CONTEXT.md's decisions above)
- `.planning/PROJECT.md` § "Current Milestone: v1.5 Engine Gap Closure"
- `.planning/ROADMAP.md` § Phase 37 — phase goal, success criteria, frozen-boundary expectation
  (`kettle-tasty-emitter`, `kettle-mapper`)
- `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md` — the staleness handoff for Phase
  36's own regression fixture, which currently exercises the SAME pickler throw site this phase fixes

### The code this phase touches
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `typeRef`
  (line ~1123, the `requireNotNull(owner)` throw at ~1146), `selfAwareConstructorLevelTypeParam`
  (~1079-1100), `upperBoundTree`/`selfAwareTypeRef` call sites at ~987, ~997, ~1057, all currently passing
  `owner = null`; `defDef` (the caller that needs the real enclosing class threaded through)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — both refuses at ~1608-1616
  (`FBOUNDED_METHOD_TYPE_PARAMETER`) and ~1620-1644 (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — `descriptorOf` (line 64), the
  `isTypeParamRef` → `OBJECT_DESCRIPTOR` erasure at line 97
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — the documented
  byte-for-byte duplicate of `JvmErasure.kt`'s erasure table, must be kept in sync by hand
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — where a
  descriptor mismatch causes the module-facade forwarder to be skipped (FBOUND-01's actual failure mode)

No other external specs — requirements fully captured in ROADMAP.md's LENS-01/FBOUND-01 wording and the
corrections above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `Scala3TreePickler.kt:1149-1165`'s existing enclosing-class-reference mechanism (`TYPEREF <param> -> THIS
  -> TYPEREF <owner> -> ...`, routed through `typeRef`/`ownerReference`) is the EXACT pattern LENS-01's fix
  needs to reuse for a type-parameter's upper bound, not a new mechanism.
- `identTpt` (line 1114) already writes `semantic = true` for applied-parent positions (the A1 fix,
  v1.4 Phase 34.1) — a precedent for how this pickler threads a boolean/contextual flag through call sites
  without breaking existing byte-identical output elsewhere.

### Established Patterns
- Both `KotlinToScala3Mapper.kt` refuses (FBOUNDED_METHOD_TYPE_PARAMETER, ENCLOSING_CLASS_TYPE_PARAM_BOUND)
  are narrowly-scoped, well-commented, and sit adjacent in the same function — read both together, they
  cross-reference each other's rationale.
- `JvmErasure.kt`'s own KDoc explicitly documents its duplicate-pair relationship with
  `JvmDescriptors.kt` and instructs "any change to the erasure table below must be mirrored" — do not
  forget the sibling file.
- Golden-byte / differential-equivalence gating (proven-zero unexpected movement) is this project's
  standard bar any time `Scala3TreePickler.kt` changes (v1.4 Phase 34.1's own precedent, `UNEXPECTED: 0`).

### Integration Points
- `defDef`'s call sites into `selfAwareConstructorLevelTypeParam`/`upperBoundTree` are the single integration
  point for LENS-01.
- `JvmErasure.descriptorOf` and `JvmDescriptors.descriptorOf` (the duplicate pair) are the two integration
  points for FBOUND-01 — both must change together or the collision-guard and the real forwarder descriptor
  will diverge.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the ROADMAP.md wording and the auto-selected decisions above — this phase
was pre-scoped during `/gsd:new-milestone`'s requirements-definition pass, refined by Phase 36's own
mid-milestone discovery about LENS-01's current mapper-refuse state.

</specifics>

<deferred>
## Deferred Ideas

None new — the other five v1.5 requirements (COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02) are
already scoped to Phases 38-41 in ROADMAP.md, and the broader fidelity-completeness backlog (A8/A9/A10,
METALS-01, kettle-runtime, comment de-slop) is already scoped OUT of v1.5 in REQUIREMENTS.md's v2 section.

</deferred>

---

*Phase: 37-lens-f-bound-erasure-fixes*
*Context gathered: 2026-09-12*
