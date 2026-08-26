---
phase: 05-sealed-hierarchies
verified: 2026-08-26T09:46:32Z
status: passed
score: 3/3 must-haves verified
---

# Phase 5: Sealed Hierarchies Verification Report

**Phase Goal:** Kotlin sealed class/interface hierarchies, including nested and multi-file ones, are
exhaustively pattern-matchable from Scala 3 at every level.

**Success Criteria:**
1. A Kotlin sealed class/interface is represented as a Scala 3 sealed trait + case-class hierarchy (never a
   Scala 3 `enum`)
2. Subclasses of a sealed hierarchy declared across multiple files within the same module are all discovered
   before TASTY emission (two-pass whole-module analysis, not per-file)
3. A Scala 3 `match` over a nested/multi-level Kotlin sealed hierarchy is exhaustiveness-checked correctly at
   every level, not just the root

**Verified:** 2026-08-26T09:46:32Z
**Status:** passed
**Re-verification:** No — initial verification (no prior VERIFICATION.md existed)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A Kotlin `sealed interface`/`sealed class` is represented as a Scala 3 `sealed trait`/`sealed abstract class` + independent case-class subtype declarations, never a Scala 3 `enum` (SEALED-01) | ✓ VERIFIED | `SealedHierarchyAcceptanceTest` (real kotlinc → Kettle → real scalac), re-run live this session on both `-PscalaTestVersion=3.3.8` and `=3.8.4`: "a Scala 3 consumer sees a sealed trait, not an enum" (asserts `values`/`valueOf`/`fromOrdinal` absent from `Shape` via `TastyInspector`), "a Kotlin sealed class maps to a sealed abstract class..." (instantiating `new kettle.sample.Expr()` fails), exhaustive/non-exhaustive match tests, object-subtype test — all 8 tests PASSED both legs. |
| 2 | Sealed subclasses declared across multiple files in the same module are all discovered before TASTY emission, order-independent (SEALED-02) | ✓ VERIFIED | `IrModuleExtractor` reads `irClass.sealedSubclasses` directly (Kotlin's own whole-module `FirSealedClassInheritorsProcessor` result — genuinely two-pass, not a hand-rolled per-file scan; confirmed by `grep -rn "class .*SealedDiscovery\|fun discoverSealed"` returning no matches). `MultiFileSealedHierarchyAcceptanceTest` (5 tests, real kotlinc, 3-/4-file fixtures, root-file-last variant), re-run live both matrix legs: all PASSED. |
| 3 | A Scala 3 `match` over a nested/multi-level Kotlin sealed hierarchy is exhaustiveness-checked correctly at every level, not just the root (SEALED-03) | ✓ VERIFIED | `SealedHierarchySynthesis` applies uniformly to root and intermediate nodes (no `isRoot`/`rootSealed` branch anywhere in `kettle-mapper/src/main`, grep-confirmed). `NestedSealedHierarchyAcceptanceTest` (6 tests, real 2-level Kotlin hierarchy across 5 files) plus `NestedSealedExhaustivenessAcceptanceTest` (8 tests, hand-built 2-and-3-level hierarchies) prove root-over-intermediate, root-expanded-into-leaves (load-bearing: scalac reads the intermediate node's own `@Child` list two levels up from the root), intermediate-direct, and three-level-deep exhaustiveness — all 14 tests re-run live, PASSED both matrix legs. |

**Score:** 3/3 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-model/.../intermediate/KotlinDecls.kt` | `KSealedSubclass`, `KClassDecl.isSealed`/`sealedSubclasses`, additive invariants | ✓ VERIFIED | Present: `KSealedSubclass` data class, `isSealed: Boolean = false`, `sealedSubclasses: List<KSealedSubclass> = emptyList()`, three `require()` invariants (sealed only on CLASS/INTERFACE, no children without sealedness, no duplicates). No TODO/FIXME/placeholder found. |
| `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` | Reads `irClass.modality == Modality.SEALED` + `irClass.sealedSubclasses` directly | ✓ VERIFIED, ✓ WIRED | `extractClass` computes `isSealed = irClass.modality == Modality.SEALED`, `sealedChildren = ... irClass.sealedSubclasses.map { it.toKSealedSubclass() }`, wires into `sealedSubclasses = sealedChildren` on the constructed `KClassDecl`; `isAbstract` extended to include `Modality.SEALED`. `toKSealedSubclass()` helper present (`@OptIn(UnsafeDuringIrConstructionAPI::class)`). |
| `kettle-model/.../scala3/Scala3Tree.kt` | `Scala3Annotation.typeArgument` (class child) / `termArgumentPackage`+`termArgumentName` (object child), additive to Phase 4's `termArgumentOwner` shape | ✓ VERIFIED | All four fields present with three mutual-exclusivity `require()` invariants (owner XOR package, qualifier implies name, type XOR term). |
| `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | `@Child` encoding via `childArgument()`; flags reordered to `CASE, ENUM, SEALED, TRAIT, ABSTRACT` | ✓ VERIFIED, ✓ WIRED | `childArgument()` present, branches the TYPEAPPLY argument node on the three `Scala3Annotation` shapes; `annotation()` calls it inside `lengthFramed(TastyFormat.TYPEAPPLY(), ctorSelect + childArgument(ann, owner))`. Flag reorder confirmed via KDoc and byte-identity assertions in `Scala3TreePicklerTest.kt` (05-03-SUMMARY); frozen `SealedGroundTruthTest` constants re-verified live this session (6/6 PASSED). |
| `kettle-mapper/.../SealedHierarchySynthesis.kt` | `childAnnotations()` + `unrepresentableReason()`/`childMappingFailureReason` fail-safe | ✓ VERIFIED | Full file read directly: `childAnnotations()` builds one `@Child` per direct subclass (type-shaped for a class, term-shaped for an object); `unrepresentableReason()` returns non-null for (a) zero subclasses, (b) any non-top-level (nested) child, (c) a top-level child that itself fails to map via the `childMappingFailureReason` lambda — exactly the three refuse-to-seal branches the SUMMARY claims. No stub/placeholder logic. |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | Wires `SealedHierarchySynthesis` into `mapClassDef`/`mapObjectDef`, `sealedChildMappingFailureReason()`, `topLevelDeclsByFullName` module index | ✓ VERIFIED, ✓ WIRED | `topLevelDeclsByFullName` built once per `map()` call; `mapClassDef` computes `sealedReason` via `SealedHierarchySynthesis.unrepresentableReason(decl, ::sealedChildMappingFailureReason)`, sets `emitSealed = decl.isSealed && sealedReason == null`, and only then calls `SealedHierarchySynthesis.childAnnotations(...)`. `sealedChildMappingFailureReason()`/`typeParamIsMappable()` private helpers present. `grep -rn "isRoot\|rootSealed\|topOfHierarchy"` returns no matches — confirms no root-special-casing exists anywhere. |
| `kettle-compiler-plugin/.../SealedHierarchyAcceptanceTest.kt`, `MultiFileSealedHierarchyAcceptanceTest.kt`, `NestedSealedHierarchyAcceptanceTest.kt` | Real-pipeline (kotlinc → Kettle → scalac) acceptance, 19 tests | ✓ VERIFIED, ✓ PASSING | Re-run live this session on both `-PscalaTestVersion=3.3.8` and `=3.8.4`: all 19 tests PASSED both legs (38 total test executions). |
| `kettle-tasty-emitter/.../SealedGroundTruthTest.kt`, `SealedShapeAcceptanceTest.kt`, `NestedSealedExhaustivenessAcceptanceTest.kt` | Ground-truth measurement + hand-built-fixture shape/exhaustiveness acceptance, 20 tests | ✓ VERIFIED, ✓ PASSING | Re-run live both legs: all 20 tests PASSED both legs (40 total test executions). |
| `kettle-mapper/.../SealedMappingTest.kt` | Mapper-level unit tests for synthesis + wiring, 15 tests | ✓ VERIFIED, ✓ PASSING | Re-run live (version-independent, pure Kotlin unit tests, no real scalac involved): 15/15 PASSED, 0 failures, 0 errors (confirmed via JUnit XML report). |
| `.planning/REQUIREMENTS.md` | SEALED-01/02/03 marked `[x]` Complete only after real-pipeline evidence exists | ✓ VERIFIED | Lines 49/51/53 show `[x] **SEALED-01**`/`[x] **SEALED-02**`/`[x] **SEALED-03**`; traceability table (lines 133-135) shows `Complete`/`Complete`/`Complete`. Matches 05-06-SUMMARY.md's recorded diff. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `IrClass.sealedSubclasses` (Kotlin's own whole-module frontend result) | `KClassDecl.sealedSubclasses` | `IrModuleExtractor.extractClass` → `toKSealedSubclass()` | ✓ WIRED | Direct read confirmed; no hand-built discovery pass exists (`grep` for `SealedDiscovery`/`discoverSealed` returns nothing) — genuinely reuses Kotlin's own two-pass (`FirSealedClassInheritorsProcessor`) analysis rather than reimplementing it. |
| `KClassDecl.isSealed`/`sealedSubclasses` | `Scala3ClassDef.isSealed`/`annotations` | `KotlinToScala3Mapper.mapClassDef` → `SealedHierarchySynthesis.childAnnotations`/`unrepresentableReason` | ✓ WIRED | `emitSealed` gate confirmed to guard both the `isSealed` flag AND the annotation list together — a hierarchy that fails the fail-safe check gets `isSealed = false` and `annotations = emptyList()` (open type), never a half-sealed state. |
| `Scala3Annotation` (`typeArgument`/`termArgumentPackage`) | Pickled `@Child` TASTY bytes | `Scala3TreePickler.annotation()` → `childArgument()` | ✓ WIRED | `childArgument()` branches directly on which `Scala3Annotation` shape is populated; live-tested by `SealedGroundTruthTest`/`SealedShapeAcceptanceTest`, both re-run this session, PASSED both legs. |
| Real Kotlin sealed source (multi-file, nested) | Real scalac exhaustiveness checking | Full pipeline: `IrModuleExtractor` → `KotlinToScala3Mapper` → `Scala3TreePickler` → `.tasty` → real `scalac -Werror` | ✓ WIRED | `SealedHierarchyAcceptanceTest`/`MultiFileSealedHierarchyAcceptanceTest`/`NestedSealedHierarchyAcceptanceTest` (19 tests) exercise this exact end-to-end path with genuine Kotlin source (not hand-built `Scala3SourceUnit` fixtures) for the first time in the phase — re-run live, PASSED both matrix legs. |
| Refuse-to-seal fail-safe | A genuinely OPEN Scala 3 type (no false `@Child`) | `SealedHierarchySynthesis.unrepresentableReason` (nested-child branch) → `KotlinToScala3Mapper` diagnostic → `Scala3ClassDef(isSealed=false)` | ✓ WIRED | `SealedHierarchyAcceptanceTest`'s "a hierarchy with a nested subclass is emitted OPEN with a diagnostic, never falsely sealed" test does BOTH: asserts the diagnostic text (`"exhaustiveness"` + `"Leaf"`) AND asserts a real scalac match with only the known pattern (no default case) FAILS to compile against the emitted `Tree` type — proving the type is genuinely open, not falsely sealed. Re-run live, PASSED both legs. |

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|--------------|--------------|--------|----------|
| SEALED-01 | 05-01, 05-03, 05-04, 05-06 | Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed trait + case-class hierarchies (not Scala 3 `enum`) | ✓ SATISFIED | REQUIREMENTS.md line 49 shows `[x] SEALED-01`. Full chain proven: ground-truth flag/`@Child` shapes (05-01) → pickler implementation (05-03) → mapper synthesis (05-04) → real-pipeline acceptance (05-06, `SealedHierarchyAcceptanceTest`, re-run live, PASSED both legs). |
| SEALED-02 | 05-02, 05-04, 05-06 | Sealed hierarchy subclass discovery is complete across multiple Kotlin files within the same module before TASTY is emitted (two-pass whole-module analysis) | ✓ SATISFIED | REQUIREMENTS.md line 51 shows `[x] SEALED-02`. `IrModuleExtractor` reads Kotlin's own whole-module `IrClass.sealedSubclasses` (05-02); `MultiFileSealedHierarchyAcceptanceTest` (05-06) proves 3-/4-file, order-independent discovery with real kotlinc, re-run live, PASSED both legs. |
| SEALED-03 | 05-01, 05-04, 05-05, 05-06 | Nested/multi-level Kotlin sealed hierarchies remain exhaustiveness-checkable on the Scala 3 side at every level, not just the root | ✓ SATISFIED | REQUIREMENTS.md line 53 shows `[x] SEALED-03`. `SealedHierarchySynthesis` applies uniformly to root and intermediate nodes (05-04, no root-special-casing, grep-confirmed); hand-built (05-05) and real-Kotlin (05-06, `NestedSealedHierarchyAcceptanceTest`) multi-level exhaustiveness proofs both re-run live, PASSED both legs, including the load-bearing "root match expanded into intermediate node's own leaves" test. |

No orphaned requirements: REQUIREMENTS.md's "Sealed Hierarchies" section declares exactly SEALED-01/02/03, and
every plan's `requirements:` frontmatter across 05-01 through 05-06 collectively covers all three, with 05-06
as the sole plan permitted to (and which did) flip them to `[x]`.

### Anti-Patterns Found

None. `grep -rn "TODO|FIXME|XXX|HACK|PLACEHOLDER"` across all Phase 5 production files (`KotlinDecls.kt`,
`Scala3Tree.kt`, `IrModuleExtractor.kt`, `Scala3TreePickler.kt`, `SealedHierarchySynthesis.kt`,
`KotlinToScala3Mapper.kt`) returned zero matches. No empty-return stubs, no console-log-only handlers, no
`return null`/`return emptyList()` masquerading as real logic — every fail-safe path (`unrepresentableReason`,
`sealedChildMappingFailureReason`) returns a specific, tested diagnostic string, and the "open type" fallback
is proven to genuinely reject an incomplete match at real scalac (see Key Link Verification, refuse-to-seal
row).

### Human Verification Required

None. Every observable truth is proven by real kotlinc + real Kettle plugin + real scalac (`-Werror`) on both
supported Scala matrix legs, re-executed live during this verification session (not read passively from
SUMMARYs). One explicit, already-documented scope boundary (not a gap, not requiring human sign-off): runtime
behavior of a Kotlin `object` sealed subtype (calling into an executed Scala 3 consumer) remains out of scope
for Phase 5 per 05-06-SUMMARY.md's own "Runtime Behaviour of `object` Sealed Subtypes" section — SEALED-01/
02/03 are explicitly compile-time requirements (TASTY representation + exhaustiveness), and this matches
REQUIREMENTS.md's own wording for all three.

### Gaps Summary

No gaps found. All three observable truths hold, all required artifacts exist with the claimed exports and no
stub/placeholder markers, all key links are genuinely wired (traced by direct source read, not SUMMARY trust),
and all 74 sealed-hierarchy-specific tests (20 in kettle-tasty-emitter + 15 in kettle-mapper + 19 in
kettle-compiler-plugin = 54 unique tests, each executed on both Scala matrix legs = 93 total test executions
where scalac is involved, plus the 15 version-independent mapper tests) were independently re-run live during
this verification session and PASSED. All 19 named commits from the phase (`b6f54b3` through `b82c27a`) exist
in `git log`. `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` are already consistent with this result
(SEALED-01/02/03 `[x]` Complete, Phase 5 marked complete). A targeted regression check of Phase 3/4's
pre-existing acceptance tests (`DataClassAcceptanceTest`, `DataClassRuntimeRoundTripTest`,
`EnumRuntimeRoundTripTest`, `SimpleEnumAcceptanceTest` — 23 tests) plus a full downstream gate
(`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`) confirms sealed hierarchies
did not regress the case-class runtime backing Phase 4 built (sealed data-class subtypes reuse
`CaseClassRuntimeBacking` unconditionally, per 05-06-SUMMARY.md's explicit scope note).

Phase 5 is verified **passed**. No further bookkeeping changes are needed.

---

*Verified: 2026-08-26T09:46:32Z*
*Verifier: Claude (gsd-verifier)*
