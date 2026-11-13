---
phase: 135-ktyperef-sealed-hierarchy-remodel
verified: 2026-11-08T01:25:21Z
status: passed
score: 7/7 must-haves verified
---

# Phase 135: KTypeRef Sealed-Hierarchy Remodel Verification Report

**Phase Goal:** `KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`) is
remodeled from its nullable-field tagged-union shape into a sealed hierarchy of mutually exclusive variants
(matching the pattern already validated on `Scala3TypeRef`), with zero behavior change.
**Requirement:** INVARIANT-06
**Verified:** 2026-11-08T01:25:21Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | All 13 commits exist and each commit's file list matches its SUMMARY's claims; no extra production files | ✓ VERIFIED | `git show --name-only` run on all 13 SHAs; each lists exactly the file(s) its plan/SUMMARY declares. See "Commit Audit" below. |
| 2 | `KTypeRef` at HEAD is a single `data class` with `shape: Shape` first, nested `sealed interface Shape { Named, TypeParam }`, computed `packageName`/`isTypeParameterRef`, no `init {}`, invariant message exactly once inside companion `operator fun invoke` | ✓ VERIFIED | Read `KotlinDecls.kt` lines 37-175 directly at current HEAD — exact structural match. |
| 3 | `SealedHierarchySynthesis.kt`'s `jvmInternalName` is an exhaustive `when` over `shape`, not a nullable `packageName` check | ✓ VERIFIED | Read lines 147-151: `when (val refShape = shape) { is KTypeRef.Named -> ...; KTypeRef.TypeParam -> "" }`; zero occurrences of `packageName == null` in the file. |
| 4 | `baseline/*.cases` vs `head/*.cases` identical across all 10 modules except exactly 3 new PASS lines in kettle-model | ✓ VERIFIED | Independent diff of all 10 module pairs: 9 modules 0 diff lines; `kettle-model` exactly 3 `>` lines, all the 3 allowed new `KTypeRefTest` Shape tests, all ` PASS`. |
| 5 | Derived stdlib/coroutines jar name+CRC listings byte-identical base vs head | ✓ VERIFIED | `diff base-std.names head-std.names`, `base-std.crc`/`head-std.crc`, `base-co.{names,crc}`/`head-co.{names,crc}` all 0 lines of diff. |
| 6 | `base-warnings.tsv` vs `head-warnings.tsv`: kettle-model/kettle-mapper counts not higher on head | ✓ VERIFIED | Both files identical: `kettle-model 50`, `kettle-mapper 6` on both sides. |
| 7 | REQUIREMENTS.md INVARIANT-06 tick, ROADMAP.md Phase 135 `4/4 \| Complete` row, STATE.md Current Position entry all actually landed | ✓ VERIFIED | Read live files directly: REQUIREMENTS.md line 67 `[x] **INVARIANT-06**`, line 252 traceability row `Complete`; ROADMAP.md line 557 phase checkbox ticked, lines 756-780 three dated correction notes, line 982 Progress row `135. KTypeRef Sealed-Hierarchy Remodel \| 4/4 \| Complete \| 2026-11-08`; STATE.md lines 6 and 3778 both carry the Phase 135 closure entry. |

**Score:** 7/7 truths verified

### Commit Audit (all 13 commits)

| SHA | Subject | Files (git show --name-only) | Matches SUMMARY claim |
|---|---|---|---|
| `ec918c66` | docs(135-01): record KTypeRef census and gate closure | `135-GATE-EVIDENCE.md` | Yes |
| `2bac46b2` | test(135-01): pin KTypeRef flat-shape behavior | `KTypeRefTest.kt` | Yes |
| `c2aa481c` | docs(135-01): record GATE_BASE and pins | `135-GATE-EVIDENCE.md` | Yes |
| `989750cb` | docs(135-01): complete KTypeRef census and pins plan | `135-01-SUMMARY.md` | Yes (SUMMARY-commit housekeeping, not individually named in the task brief but harmless, doc-only, in-scope) |
| `4deecfcd` | docs(135-02): record pre-remodel per-testcase baseline | `135-GATE-EVIDENCE.md` + 14 `baseline/` files | Yes |
| `3095dee6` | docs(135-02): add plan summary | `135-02-SUMMARY.md` | Yes |
| `e0501261` | test(135-03): add failing KTypeRef Shape tests | `KTypeRefTest.kt` | Yes |
| `f4ca64ab` | refactor(135-03): model KTypeRef package/type-param invariant as a sealed Shape | `KotlinDecls.kt` | Yes |
| `70f945c6` | refactor(135-03): read sealed-child JVM names through KTypeRef shape | `SealedHierarchySynthesis.kt` | Yes |
| `8cb5a69f` | docs(135-03): record KTypeRef remodel summary | `135-03-SUMMARY.md` | Yes |
| `0c7749c7` | docs(135-04): record before/after gate evidence | `135-GATE-EVIDENCE.md` + 14 `head/` files | Yes |
| `980a2db7` | docs(135-04): close INVARIANT-06 and record deferred items | `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`, `deferred-items.md` | Yes |
| `ab6abd66` | docs(135-04): add plan summary | `135-04-SUMMARY.md` | Yes |

Zero commits touched a file outside their plan's declared scope. Across all 13 commits, the union of `.kt`/`.scala` files touched is exactly `KotlinDecls.kt`, `KTypeRefTest.kt`, `SealedHierarchySynthesis.kt` — the 3 production files declared across all 4 plans' `files_modified`, confirmed by `git show --name-only` on every commit filtered to `*.kt`/`*.scala`.

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-model/.../KotlinDecls.kt` | `KTypeRef` remodeled with nested `Shape`, computed properties, `invoke` bridge | ✓ VERIFIED | Read directly at HEAD; matches plan's exact interface spec verbatim, including all 12 named constants rewritten through `Named(kotlinPkg)` and `typeParameter` via `KTypeRef(TypeParam, name)`. |
| `kettle-mapper/.../SealedHierarchySynthesis.kt` | `jvmInternalName` over `shape`, exhaustive `when` | ✓ VERIFIED | Read directly; exhaustive `when (val refShape = shape)` with no `else` branch, confirming it stays exhaustive over the sealed `Shape`. |
| `kettle-model/.../KTypeRefTest.kt` | 8 Plan-01 pins + 3 Plan-03 Shape tests | ✓ VERIFIED | `grep -c "@Test"` = 21 (10 pre-existing + 8 + 3). |
| `135-GATE-EVIDENCE.md` | PHASE_BASE/GATE_BASE/PHASE_HEAD, census, baseline, head-run, criteria, gate verdict | ✓ VERIFIED | All sections present: `## SHAs`, `## Census`, `## Gate closure`, `## Baseline (GATE_BASE)`, `## Head run`, `## Per-testcase verdict`, `## Derived jars`, `## Warnings`, `## Criteria`, `## Gate verdict: PASS`. |
| `baseline/` + `head/` case/jar/warning files | per-testcase baselines and head runs for all 10 GATE_MODULES | ✓ VERIFIED | All present and independently diffed (see Observable Truths 4-6). |
| `deferred-items.md` | items (a)-(e) | ✓ VERIFIED | File exists, 76 lines, starts with `(a) The flat-shape bridge...`. |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| Flat `KTypeRef(packageName = ..., isTypeParameterRef = ..., ...)` call sites (both producers, mapper, ~317 tests) | `KTypeRef.companion.invoke` | Kotlin overload resolution (first param type mismatch routes to the bridge) | ✓ WIRED | `operator fun invoke` present with the exact flat 11-arg signature; both producer modules (`kettle-compiler-plugin`, `kettle-metadata-frontend`) confirmed byte-identical per-testcase in the head run, proving the bridge actually compiles and runs their real call sites unchanged. |
| `KTypeRef.packageName`/`isTypeParameterRef` reads (FunctionMapping, Scala3TypeMapping, NestedClassRouting, KSealedSubclass) | `shape` | computed `get()` | ✓ WIRED | `val packageName: NonEmptyString? get() = (shape as? Named)?.packageName`; `val isTypeParameterRef: Boolean get() = shape is TypeParam` present; all 10 gate modules compiled/tested green at head. |
| `SealedHierarchySynthesis.jvmInternalName` | `KTypeRef.shape` | exhaustive `when` | ✓ WIRED | Confirmed directly; targeted mapper tests (`PermittedSubclassesPrecedenceTest`, `SealedMappingTest`, `NestedObjectSealedChildTest`) pass unchanged per 135-03-SUMMARY and the head-run `.cases` diff for `kettle-mapper` (0 diff lines). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| INVARIANT-06 | 135-01, 135-02, 135-03, 135-04 | Remodel `KTypeRef`'s nullable-field tagged union into a sealed `Shape` hierarchy, zero behavior change | ✓ SATISFIED | REQUIREMENTS.md line 67 ticked `[x]`, traceability row line 252 `Complete`; backed by the structural match in KotlinDecls.kt and the before/after gate (Observable Truths 2, 4-6). |

No orphaned requirements found — INVARIANT-06 is the sole requirement mapped to Phase 135 in REQUIREMENTS.md, and it is claimed by all 4 plans' frontmatter.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|---|---|---|---|---|
| — | — | none found | — | `grep -nE "TODO\|FIXME\|XXX\|HACK\|PLACEHOLDER\|placeholder\|coming soon"` and the GSD-ID-citation grep (`[Pp]hase [0-9]\|INVARIANT-\|[0-9]{3}-0[0-9]`) both returned zero hits across all 3 production source files. |

### Human Verification Required

None. This phase is a pure structural refactor verified entirely by a real before/after test gate (per-testcase diff across 10 modules, both real producers, derived-jar byte-identity, warning-count parity) and direct source inspection — no UI, no external service, no behavior requiring human judgment.

### Gaps Summary

No gaps. Every must-have — the commit audit, the exact `KotlinDecls.kt`/`SealedHierarchySynthesis.kt` structure, the 10-module per-testcase parity (including both real producers), the derived-jar byte-identity, the warning-count non-regression, and the REQUIREMENTS/ROADMAP/STATE bookkeeping — was independently re-verified against the live codebase and matched the SUMMARY claims exactly. All 4 SUMMARY.md files carry `Self-Check: PASSED` with no `Self-Check: FAILED` anywhere. The only `BUILD FAILED` string in any SUMMARY is the expected TDD RED-phase compile failure in 135-03, not a self-check failure.

One pre-existing, explicitly disclosed and out-of-scope condition is worth naming for completeness (not a gap in this phase): `kettle-gradle-plugin` has 0 tests at both `GATE_BASE` and `PHASE_HEAD` because `:kettle-consumer-support:compileKotlin` fails upstream on a missing `kettle-util` dependency, unrelated to `KTypeRef` and reproduced identically on both sides of the gate (documented in 135-02-SUMMARY.md and 135-03-SUMMARY.md, and the case-diff for that module is correctly 0 lines on both sides since both are equally empty).

---

_Verified: 2026-11-08T01:25:21Z_
_Verifier: Claude (gsd-verifier)_
