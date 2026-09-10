---
phase: 31-data-object-derivation
verified: 2026-09-10T00:00:00Z
status: passed
score: 3/3 success criteria verified
---

# Phase 31: Data Object Derivation Verification Report

**Phase Goal:** A Kotlin `data object` (the zero-constructor-parameter singleton variant of `data class`,
Kotlin 1.9+) derives successfully instead of aborting the WHOLE containing jar's derivation.
**Verified:** 2026-09-10
**Status:** passed
**Re-verification:** No — initial verification (lightweight mode; full dual-matrix-leg gate already run by
the closing plan, 31-06, and re-checked here against real code rather than re-run)

## Method

This is a LIGHTWEIGHT verification per the orchestrator's instruction: the phase's own closing plan
(31-06) already ran the full dual-matrix-leg engine gate (~40 min, both Scala 3.8.4 and 3.3.8 legs) and
recorded per-SC verdicts in `31-GATE-EVIDENCE.md` (216 classes / 1529 tests / 0 failures, both legs). That
full gate was NOT re-run. Instead this verification:

1. Read `ROADMAP.md` § Phase 31, `REQUIREMENTS.md` (DATAOBJ-01/02), `31-CONTEXT.md`, `31-RESEARCH.md`,
   `31-GATE-EVIDENCE.md`, `31-NESTED-OBJECT-VERDICT.md`, all six `31-0N-SUMMARY.md` files.
2. Inspected the real `git diff b1f9245..HEAD` for the three claimed-in-scope engine modules and confirmed
   the six claimed-frozen modules show an empty diff.
3. Read the actual `KotlinDecls.kt` fix in place and confirmed it matches the documented mechanism exactly.
4. Read the actual negative-case mapper tests (`NestedObjectSealedChildTest`,
   `EnclosingClassTypeParamBoundRefusalTest`) to confirm narrowness, not just positive-case existence.
5. Grepped `kettle-tasty-emitter/src/main` for any `ENCLOSING_CLASS_TYPE_PARAM_BOUND` reference — confirmed
   zero, i.e. that refuse genuinely never touched the emitter.
6. Re-ran ONLY the six Phase-31 test classes on the default (3.8.4) leg, fresh (`--rerun-tasks`), and cross-
   checked the resulting JUnit XML counts against the gate evidence's claimed per-class counts.
7. Checked `REQUIREMENTS.md`'s actual diff (not just its current content) to confirm only DATAOBJ-01/02
   were touched, and that Traceability + the Coverage summary were both updated.
8. Grepped the two v1.5 triage documents to confirm both routed-forward findings are named with root cause,
   not silently dropped.

## Goal Achievement

### Observable Truths / Success Criteria

| # | Criterion (ROADMAP Phase 31, verbatim intent) | Status | Evidence |
|---|---|---|---|
| SC1 | Bare `data object` derives — `KotlinDecls.kt` guard fixed for `kind == OBJECT`, real scalac compile + real JVM execution | ✓ VERIFIED | `KotlinDecls.kt:404`/`:412` (current file) show exactly the documented two-line relaxation (`... \|\| kind == KDeclKind.OBJECT`), byte-identical to the diff quoted in `31-GATE-EVIDENCE.md` SC1. `DataObjectFixtureTest`'s bare-singleton method re-run fresh this session: PASSED (`"a bare data object derives and executes as a Scala 3 singleton"`). |
| SC2 | `data object` nested in a sealed hierarchy derives and participates in exhaustive Scala 3 pattern matching, both the top-level-sibling AND http4k's real class-body-nested shape, real-scalac + real-JVM | ✓ VERIFIED | `NestedObjectSealedChildTest` (8/8, re-run fresh, 8/8 PASS) proves the mapper narrows the 08-07 `NESTED_CLASS` exclusion by exactly one case — 3 explicit negative tests keep non-sealed-owner, non-declared-child, and nested-enum shapes refused. `DataObjectFixtureTest`'s two exhaustive-match methods (top-level sibling `"dot\|line(3)"`, class-body-nested `"mem\|str"`) both re-run PASSED. `Scala3TreePickler`/`RuntimeBackingSpec` diffs (read directly) show the standalone-nested-module route is additive (appended after existing paired-nested handling), matching `31-NESTED-OBJECT-VERDICT.md`'s measured plain-`object` (not `case object`) decision. |
| SC3 | Real unmodified `http4k-core:6.58.0.0` derives end-to-end (whole jar), real scalac + real JVM execution of `BodyMode.Memory`/`.Stream`, bounded documented skip set | ✓ VERIFIED | `Http4kConsumerProofTest` (4/4, re-run fresh, 4/4 PASS): whole-jar derivation succeeds, `BodyMode`/`ParamMeta`/`ServerConfig` sealed hierarchies survive mapping, every derived `.tasty` entry loads under the real dotc reader. Gate evidence's own numbers (207/207 units emit, 0/207 sweep failures, exactly 3 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` declaring types) independently corroborated by the `EnclosingClassTypeParamBoundRefusalTest` narrow-guard proof (10/10 PASS, including the explicit Arrow sibling-bound negative case) and by the emitter-untouched grep in step 5 above. |

**Score:** 3/3 success criteria verified.

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-model/.../KotlinDecls.kt` | `:404`/`:408`-area `require`s relaxed for `OBJECT` | ✓ VERIFIED | Read directly; diff matches gate evidence byte-for-byte; both directions (data class/interface/enum still refused) pinned by `DataObjectRequireTest` (5/5 re-run PASS). |
| `kettle-model/.../UnsupportedFeature.kt` | new `ENCLOSING_CLASS_TYPE_PARAM_BOUND` constant | ✓ VERIFIED | Present in diff; referenced and asserted against in `EnclosingClassTypeParamBoundRefusalTest`. |
| `kettle-model/.../Scala3Tree.kt` | `Scala3ObjectDef` `nestedObjects`/`nestedClasses` partition | ✓ VERIFIED | In diff (57 lines changed); backs the standalone-nested-module route used by mapper/emitter. |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | nested-sealed-child object route + enclosing-bound refusal | ✓ VERIFIED | 185 lines changed; both routes exercised by `NestedObjectSealedChildTest` and `EnclosingClassTypeParamBoundRefusalTest`, both re-run fully green. |
| `kettle-mapper/.../SealedHierarchySynthesis.kt` | owner-qualified TERM `@Child` for nested object children | ✓ VERIFIED | 32 lines changed; asserted by `NestedObjectSealedChildTest`'s `@Child`-annotation test. |
| `kettle-tasty-emitter/.../RuntimeBackingSpec.kt` | `standaloneNestedModuleSpecsFor` | ✓ VERIFIED | Read directly; additive `MODULE_FACADE` spec generation for standalone nested singletons, appended to existing `nestedSpecsFor`. |
| `kettle-tasty-emitter/.../Scala3TreePickler.kt` | `moduleClass` emits standalone `nestedObjects` entries | ✓ VERIFIED | Read directly; additive `standaloneNested` list appended after existing `nested`, preserving byte-identical output when no standalone entries exist. |
| `31-GATE-EVIDENCE.md` | per-SC verdicts backed by committed evidence | ✓ VERIFIED | Present, 594 lines, each SC PASS with quoted evidence-file excerpts, both-legs gate table, frozen-boundary proof, deviations section, routed-forward section. |
| `31-NESTED-OBJECT-VERDICT.md` | ground-truth measurement authorizing the emitter unfreeze | ✓ VERIFIED | Present; documents native dotc TASTY ground truth for plain vs. case object, and the measured layers-that-change list. |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `KotlinDecls.kt` relaxed guard | `DataObjectFixtureTest` bare/sibling methods | real derivation + real scalac + real JVM | ✓ WIRED | Re-run fresh this session: PASSED, literal `"hi from BareSingleton"` / `"dot\|line(3)"` matches gate evidence. |
| Mapper nested-sealed-child route | `Scala3TreePickler`/`RuntimeBackingSpec` standalone-nested handling | `nestedObjects` partition threaded model→mapper→emitter | ✓ WIRED | `DataObjectFixtureTest`'s nested-sealed method PASSED (`"mem\|str"`); `Scala3TreePickler`/`RuntimeBackingSpec` diffs read directly confirm the consuming code exists and is reachable (no orphaned partition). |
| `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refusal (mapper) | real http4k `LensExtractor`/`LensInjector`/`BiDiLens` | per-member refusal during whole-jar derivation | ✓ WIRED | `Http4kConsumerProofTest` re-run PASSED; gate evidence's own measured list (8 entries, exactly 3 declaring types) independently corroborated by the mapper-level unit test's own equivalent shapes. |
| DATAOBJ-01/DATAOBJ-02 | `REQUIREMENTS.md` | `[x]` tick + Traceability row + Coverage summary | ✓ WIRED | Actual diff of `REQUIREMENTS.md` confirmed: both requirement checkboxes flip `[ ]`→`[x]`, both Traceability rows flip `Pending`→`Validated`, Coverage summary flips `2/13`→`4/13`, closing changelog note appended. No other requirement ID touched. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| DATAOBJ-01 | 31-03 (fix), 31-06 (tick) | Bare + top-level-sibling `data object` derives, real scalac+JVM | ✓ SATISFIED | `KotlinDecls.kt` diff, `DataObjectRequireTest` (5/5), `DataObjectFixtureTest` bare/sibling methods, both re-run PASS. `REQUIREMENTS.md` `[x]`, Traceability `Validated`. |
| DATAOBJ-02 | 31-02/31-04/31-05 (proof), 31-06 (tick) | Real unmodified http4k-core:6.58.0.0 derives cleanly end-to-end | ✓ SATISFIED | `Http4kConsumerProofTest` (4/4 re-run PASS), whole-jar 207/207 unit emission + 0/207 dotc-sweep failures per gate evidence. `REQUIREMENTS.md` `[x]`, Traceability `Validated`. Requirement text itself was corrected in the same diff (`GzipCompressionMode$Memory` removed as a false example, replaced with the four `javap`-confirmed real ones) — an honest self-correction, not a silent scope change. |

No orphaned requirements: `REQUIREMENTS.md`'s "Data Object Support" section maps exactly DATAOBJ-01/02 to
Phase 31, both accounted for above.

### Anti-Patterns Found

None. Scanned the seven changed `src/main` files (via the diffs read directly above) for TODO/FIXME/
placeholder/stub markers, empty-return handlers, and console-log-only implementations — none found. Both
new mapper/emitter code paths are exercised by real tests with real assertions, not stubbed.

### Frozen-Boundary Check

Re-verified independently of the gate evidence's own claim:

- `git diff --stat b1f9245..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main` → exactly 7 real content files (plus 3 harmless empty `.gitkeep` deletions), matching the closing plan's own claim byte-for-byte.
- `git diff --stat b1f9245..HEAD -- kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main kettle-sbt-plugin/src/main kettle-mill-plugin/src/main kettle-metadata-frontend/src/main` → empty. All six frozen modules genuinely untouched.
- `grep -r "ENCLOSING_CLASS_TYPE_PARAM_BOUND\|enclosingClassTypeParam" kettle-tasty-emitter/src/main` → zero matches, confirming the enclosing-bound refuse is genuinely mapper-only and never touched the emitter, as claimed.

### Six Phase-31 Test Classes — Fresh Re-Run (Default Leg, `--rerun-tasks`)

| Test class | Module | Result |
|---|---|---|
| `DataObjectFixtureTest` | kettle-testkit | 4/4 PASS |
| `Http4kConsumerProofTest` | kettle-testkit | 4/4 PASS |
| `DataObjectRequireTest` | kettle-model | 5/5 PASS |
| `MetadataDataObjectExtractionTest` | kettle-metadata-frontend | 2/2 PASS |
| `NestedObjectSealedChildTest` | kettle-mapper | 8/8 PASS |
| `EnclosingClassTypeParamBoundRefusalTest` | kettle-mapper | 10/10 PASS |

All six counts match `31-GATE-EVIDENCE.md`'s own both-legs table exactly (33 tests, 0 failures). Full
`BUILD SUCCESSFUL` in 1m 8s. (One evidence text file — `31-02-http4k-dataobject-probe-scala-3.8.4.txt` —
was incidentally regenerated by this re-run with a different tmpdir path and a Scala-implicit-resolution-
order variation in an unrelated recorded compiler error message; it was reverted with `git checkout --`
to leave the working tree clean, since the underlying finding it records is unchanged.)

### Routed-Forward v1.5 Findings — Confirmed Named, Not Dropped

1. **`fun <R : EnclosingClassTypeParam>` generics bug** (Lens API downstream cost) — named with root cause
   in `31-GATE-EVIDENCE.md` § "Routed forward" #1, `.planning/research/post-v1.4-candidates.md` (lines
   42-52), and `.planning/research/unsupported-construct-triage.md` § A1 (folded into the existing
   `APPLIEDtpt`/162 root-cause family).
2. **`Wildcard` applied-type PARENT-position `APPLIEDtpt`/162 finding** — named with root cause in
   `31-GATE-EVIDENCE.md` § "Routed forward" #2, `post-v1.4-candidates.md` (lines 57-61), and
   `unsupported-construct-triage.md` § A1 (broadens A1's framing to "any applied-type position at
   class-definition scope, parents included").

Both are present in both destination documents, correctly attributed, and not silently absorbed.

### Human Verification Required

None. Every phase-31 claim (bytecode shape, derivation, exhaustive matching, real-JVM execution, whole-jar
sweep, frozen boundary) is backed by a real scalac/JVM/dotc-reader invocation captured in committed
evidence files and independently re-verified in this session via direct code inspection and a fresh partial
test re-run. No visual, UX, or unmeasurable behavior is in scope for this phase.

### Gaps Summary

None found. All three ROADMAP success criteria are genuinely met by real code, not documentation claims:
the `KotlinDecls.kt` fix is present and correctly scoped (both directions still refused); the
nested-sealed-child object route exists across all three claimed modules with explicit negative-case tests
proving the narrowing (not a blanket lift); the `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refusal is narrow
(explicitly does not refuse Arrow's real sibling-bound shape) and genuinely never touched the emitter; the
frozen-boundary claim holds under independent re-diff; REQUIREMENTS.md ticks exactly DATAOBJ-01/02; and
both v1.5-routed findings are documented with root cause in the shared triage files. The six re-run test
classes reproduce the gate evidence's exact pass counts on a fresh, independent invocation.

---

_Verified: 2026-09-10_
_Verifier: Claude (gsd-verifier)_
