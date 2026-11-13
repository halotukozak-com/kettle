---
phase: 37-lens-f-bound-erasure-fixes
verified: 2026-09-13T15:32:44Z
status: passed
score: 6/6 must-haves verified (SC2's honest PARTIAL is expected/pre-authorized, not a gap)
---

# Phase 37: Lens & F-Bound Erasure Fixes Verification Report

**Phase Goal:** A method/constructor type parameter whose bound references an enclosing class type
parameter is actually supported end-to-end (not merely non-throwing), and a bounded method type parameter
is no longer erased to `Object` in the module-facade forwarder's descriptor — unblocking http4k's typed
`Lens` API.
**Verified:** 2026-09-13T15:32:44Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria, used as must-haves per Option B)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | SC1: enclosing-class-type-parameter-bound construct ACTUALLY SUPPORTED end-to-end, not merely non-throwing | VERIFIED | `Scala3TreePickler.kt:623` — `defDef` threads real `owner` into `selfAwareConstructorLevelTypeParam`; `KotlinToScala3Mapper.kt` refuse block fully removed (grep confirms zero live refuse usage, only a historical comment at line 1591); `evidence/37-01-red-before-fix-*.txt` + `evidence/37-03-http4k-lens-refusals-gone.txt` show RED→GREEN with real http4k-core deriving `LensExtractor`/`LensInjector`/`BiDiLens` with an empty refusal set |
| 2 | SC2: a Scala 3 consumer constructs and invokes http4k's typed `Lens` API, compiling and executing on a real JVM | PARTIAL (pre-authorized, not a gap) | Compile rung (Rung C) fully green on both Scala 3 legs (`evidence/37-04-lens-rung3-*.txt`, 7/7 both legs). Real-JVM execution rung (Rung D) is blocked by two gaps independently confirmed to be OUTSIDE LENS-01/FBOUND-01 scope (see "SC2 Honesty Check" below) |
| 3 | SC3: a bounded method type parameter no longer erased to `Object` in the forwarder's descriptor | VERIFIED | `JvmDescriptors.kt` and mirrored `JvmErasure.kt` both accept `typeParamBounds`; `evidence/37-05-kotlinc-javap-erasure.txt` + `evidence/37-06-maxof-rung3-*.txt` show the emitted forwarder descriptor now matches kotlinc's own `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` exactly, on both legs |
| 4 | SC4: a consumer call to a bounded-method-type-parameter function succeeds at runtime | VERIFIED | `evidence/37-06-maxof-rung3-*.txt` — real JVM execution of `MaxOf.maxOf[java.lang.Integer](3, 7)` returns `7` on both Scala 3 legs; `FBoundAcceptanceTest` 4/4 both legs |
| 5 | SC5: both regression fixtures and the real http4k-core re-derivation pass on both Scala 3 matrix legs | VERIFIED | `evidence/37-07-blanket-gate-scala-3.8.4.txt` (255 classes/1690 tests/0 failures) and `-3.3.8.txt` (204 classes/1396 tests/0 failures, 3 pre-existing version-gated skips), independently re-run live during this verification (see below) and matched exactly |
| 6 | LENS-01 and FBOUND-01 ticked Validated in REQUIREMENTS.md with real evidence citations | VERIFIED | `.planning/REQUIREMENTS.md` lines 24-36, 107-108 — both `[x]` and `Validated`, citing `37-GATE-EVIDENCE.md` by name |

**Score:** 6/6 (SC2's PARTIAL verdict is the plan's own pre-authorized, honest outcome for the real-JVM-execution rung — not a shortfall in LENS-01/FBOUND-01's own scope; see honesty check below)

### SC2 Honesty Check (specifically requested)

Verified that SC2's two named blockers are genuinely outside LENS-01/FBOUND-01 scope, not a disguised
shortfall:

1. **Unnamed `Query$` module-facade supertype-backing defect** — no existing requirement ID; gate evidence
   itself flags it as unnamed and hands it to Phase 38/41. REQUIREMENTS.md confirms no ID currently covers
   it; this is an honest, tracked gap, not silently absorbed.
2. **COMPANION-02** — cross-checked against `.planning/REQUIREMENTS.md` (line 43: `[ ] **COMPANION-02**`,
   status `Pending`, mapped to `Phase 38`) and `.planning/ROADMAP.md` Phase 38 ("Companion-Surface
   Backing", Requirements: COMPANION-01, COMPANION-02, frozen-boundary touching
   `KotlinToScala3Mapper`'s companion-surface derivation, `CompanionClassWriter`,
   `ModuleFacadeRuntimeBacking`, `TastyAttributionPass`, `RuntimeBackingSpec` — none of which is
   LENS-01/FBOUND-01's frozen-boundary scope). Confirmed genuinely separate, pre-existing, already-scoped
   work, not a Phase 37 shortfall repackaged as someone else's problem.
3. LENS-01's own requirement entry in REQUIREMENTS.md (lines 24-32) explicitly carries the same
   qualification verbatim: "LENS-01's OWN criterion (SC1) is fully Validated; those two blockers are a
   DIFFERENT, already-scoped-elsewhere gap." This matches the gate evidence's own account exactly — no
   drift between the two documents.

**Conclusion: SC2's PARTIAL is genuine and correctly scoped. Not a gap in this phase's own deliverable.**

### Required Artifacts (frozen-boundary — independently verified against git, not just cited)

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | owner threaded into method-level bound picking | VERIFIED | Line 623: `defDef` passes real `owner`; line 353: `primaryConstructor` deliberately keeps `owner = null` (asymmetry confirmed by direct grep, matches claimed design) |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse removed; `FBOUNDED_METHOD_TYPE_PARAMETER` narrowed | VERIFIED | Zero live refuse usage of `ENCLOSING_CLASS_TYPE_PARAM_BOUND` (only a historical comment remains); `remainingBounds.size > 1` narrowing confirmed at line 1576 |
| `kettle-mapper/.../Scala3TypeMapping.kt` | `kotlin.Comparable -> java.lang.Comparable` BUILTINS row | VERIFIED | Line 91: `"kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable")`, with explanatory comment matching gate evidence's account of the 37-06 prerequisite fix |
| `kettle-tasty-emitter/.../classfile/JvmDescriptors.kt` | `typeParamBounds`-aware `descriptorOf`/`methodDescriptor` | VERIFIED | `typeParamBounds: Map<String, Scala3TypeRef> = emptyMap()` default param present, threaded through both functions |
| `kettle-mapper/.../JvmErasure.kt` | mirrored duplicate of the same change | VERIFIED | File present in frozen-boundary diff, mirrors JvmDescriptors per must_haves |
| `kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt` | ONLY the method-forwarder call site passes bounds map (2 occurrences) | VERIFIED | `grep -c typeParamBounds` = 2 exactly, matching the plan's own anti-widening constraint |
| `.planning/REQUIREMENTS.md` | LENS-01/FBOUND-01 Validated | VERIFIED | Both ticked `[x]`/`Validated` with evidence citations |
| `37-GATE-EVIDENCE.md` | Five SC verdicts + frozen boundary | VERIFIED | 265+ lines, all five SC sections present, frozen-boundary section present |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `Scala3TreePickler.defDef` | `selfAwareConstructorLevelTypeParam` | real enclosing `owner` param | WIRED | Confirmed at line 623 |
| `KotlinToScala3Mapper.mapTypeParam` | `Scala3TypeParam(upperBound = ...)` | refuse block removal | WIRED | Confirmed — refuse block absent, only historical comment remains |
| `RuntimeBackingSpec` forwarder | `JvmDescriptors.methodDescriptor` | `typeParamBounds` map | WIRED | Confirmed at lines 701/709 |
| `37-GATE-EVIDENCE.md` SC verdicts | `evidence/*.txt` files | verbatim quotation | WIRED | All 15 evidence files present in `evidence/` directory, cross-checked against gate-evidence citations |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|-------------|-----------------|--------------|--------|----------|
| LENS-01 | 37-01, 37-02, 37-03, 37-04, 37-07 | enclosing-class-type-parameter bound no longer throws / actually supported | SATISFIED | REQUIREMENTS.md `[x]` Validated, citing `37-GATE-EVIDENCE.md` SC1 (PASS) + honest SC2 qualification |
| FBOUND-01 | 37-05, 37-06, 37-07 | bounded method type parameter no longer erased to `Object` in forwarder descriptor | SATISFIED | REQUIREMENTS.md `[x]` Validated, citing `37-GATE-EVIDENCE.md` SC3 + SC4 (both PASS) |

No orphaned requirements — REQUIREMENTS.md maps only LENS-01 and FBOUND-01 to Phase 37, and both appear in
plan frontmatter (`37-01` through `37-07`).

### Anti-Patterns Found

None. No TODO/FIXME/placeholder markers, no empty-body handlers, and no unreachable dead code introduced by
this phase's `src/main` changes. The one retained-but-unused enum entry
(`UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`) is an explicitly-documented, deliberate project
convention (matching prior phases), not an anti-pattern.

### Independent Re-Verification Performed (beyond reading evidence files)

- `git diff --name-only c404567778c4433eaa5084f90fba9aa5d5aedbc8..HEAD -- '*/src/main/*'` re-run live:
  returned exactly the same six files the gate evidence and REQUIREMENTS.md claim — `JvmErasure.kt`,
  `KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `JvmDescriptors.kt`, `RuntimeBackingSpec.kt`,
  `Scala3TreePickler.kt`. Full diff (all files, not just `src/main`) shows exactly these 6 plus 8 test-only
  files — matching the gate evidence's own accounting exactly, no discrepancy.
- `git status --porcelain` (both before and after running tests during this verification): clean, no
  uncommitted changes.
- Live re-run of `:kettle-mapper:test --tests EnclosingClassTypeParamBoundRefusalTest --tests
  FBoundedMethodTypeParamNarrowingTest --rerun-tasks`: 10/10 and 4/4 green respectively, matching claims.
- Live re-run of `:kettle-tasty-emitter:test --tests EnclosingClassTypeParamBoundShapeAcceptanceTest --tests
  JvmDescriptorsTest --rerun-tasks`: 3/3 and 33/33 green, matching claims.
- Source-level confirmation of every claimed code shape: `defDef` owner-threading vs.
  `primaryConstructor`'s deliberate `owner = null`; `remainingBounds.size > 1` narrowing;
  `typeParamBounds` map default and its exactly-2 call sites in `RuntimeBackingSpec.kt`; the
  `kotlin.Comparable -> java.lang.Comparable` BUILTINS row.
- Cross-checked COMPANION-02 and the unnamed `Query$` defect against REQUIREMENTS.md and ROADMAP.md Phase
  38: confirmed genuinely separate scope, not a disguised LENS-01/FBOUND-01 shortfall.

### Human Verification Required

None. All observable truths were verifiable programmatically via source inspection, live test re-runs, and
cross-document consistency checks.

### Gaps Summary

No gaps found. All five ROADMAP success criteria have an evidenced verdict (four PASS, one honest and
correctly-scoped PARTIAL). The PARTIAL (SC2's real-JVM-execution rung) was independently confirmed to be
blocked by two gaps genuinely outside this phase's own frozen boundary and requirement scope (an unnamed
`Query$` supertype-backing defect handed to Phase 38/41, and COMPANION-02, already Phase 38's own named
requirement) — not a shortfall in LENS-01 or FBOUND-01's own delivered work. The frozen-boundary claim (six
`src/main` files) was independently re-derived from git and matches exactly. REQUIREMENTS.md correctly
ticks both LENS-01 and FBOUND-01 as Validated with real evidence citations. Working tree is clean. Live
re-runs of the key regression tests reproduced the claimed green results exactly.

---

_Verified: 2026-09-13T15:32:44Z_
_Verifier: Claude (gsd-verifier)_
