---
phase: 125-scala3typeref-sealed-hierarchy-remodel
verified: 2026-11-06T17:30:00Z
status: passed
score: 7/7 must-haves verified
---

# Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel Verification Report

**Phase Goal:** `Scala3TypeRef` is remodeled from one flat data class with nullable fields and 4 `require()`s
in its own `init {}` into a sealed hierarchy of its 3-4 mutually exclusive variants (top-level
package-rooted, type-parameter, owner-qualified nested, alias), structurally eliminating all 5
`ref.packageName!!`/`owner.packageName!!` sites in `Scala3TreePickler.kt` — with zero behavior change.

**Verified:** 2026-11-06 (retroactive — this phase was executed, gated, and closed during manual wave
orchestration earlier in this session; no `gsd-verifier` was spawned at close time, so this pass fills that
gap for `/gsd:audit-milestone`)

**Status:** passed

**Re-verification:** No — initial verification (retroactive)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `Scala3TypeRef` is a sealed class with exactly 4 mutually-exclusive data-class variants (TopLevel, TypeParam, Nested, Alias), no stored nullable fields on the base, no `init {}` | VERIFIED | Read `Scala3Tree.kt:42-177` live: `sealed class Scala3TypeRef` with abstract vals, `data class TopLevel`/`TypeParam`/`Nested`/`Alias` each overriding only their own fields via `get()`, no `init {}` anywhere in the declaration (the 7 other `init {` hits in the file at lines 380+ belong to unrelated classes `Scala3CopyOverload`, `Scala3DefDef`, etc. — confirmed by reading context) |
| 2 | Each variant's constructor shape structurally precludes an R1-R4 violation (TypeParam has no owner param; Nested's owner is non-null non-optional; TopLevel/Alias require non-null packageName; aliasModule only on Alias) | VERIFIED | Live read of each `data class` declaration: `TypeParam(simpleName, typeArguments)` — no owner/package param at all; `Nested(owner: Scala3TypeRef, simpleName, typeArguments)` — owner non-null, required; `TopLevel`/`Alias` both declare `override val packageName: NonEmptyString` (non-nullable); `aliasModule` exists only on `Alias` |
| 3 | The flat 7-parameter call shape survives only as a validating companion factory running R1-R4 verbatim, in order | VERIFIED | `Scala3Tree.kt:141-177`: `operator fun invoke(packageName, simpleName, typeArguments, isTypeParamRef, owner, aliasExpansion, aliasModule)` runs the 4 `require(...)` calls (R1-R4, exact message text matches ROADMAP/REQUIREMENTS citations) then dispatches via `when { owner != null -> Nested(...); isTypeParamRef -> TypeParam(...); ... }` |
| 4 | All 5 `ref.packageName!!`/`owner.packageName!!` sites in `Scala3TreePickler.kt` are gone, replaced by exhaustive `when (ref)` smart-cast access | VERIFIED | `grep -c 'packageName!!' Scala3TreePickler.kt` = 0 (measured live, this session). Read `typeRef()` (line 1266), `qualifier()` (line 1395): both exhaustive `when (ref)` over `Nested`/`Alias`/`TopLevel`/`TypeParam` (or the `PackageRooted` sealed interface), each branch a smart-cast non-null field read, no `!!` |
| 5 | `classSymbolRef`'s 5th `!!` site (which unwrapped `Scala3ClassDef.packageName`, not a `Scala3TypeRef` field) is closed via a `Scala3ClassDef.selfRef()` extension reusing the shared `qualifier()` helper | VERIFIED | `Scala3TreePickler.kt:1327-1328`: `private fun Scala3ClassDef.selfRef(): Scala3TypeRef = owner?.let { Scala3TypeRef.Nested(it, simpleName) } ?: Scala3TypeRef(packageName, simpleName)`, called from both `typeRef`'s type-param branch (line 1315) and `classSymbolRef` (confirmed function exists at line 1631) |
| 6 | Zero behavior change: a real before/after test re-run shows identical pass/fail/skip across kettle-model, kettle-mapper, kettle-tasty-emitter (plus allowed pure-addition tests), and 5 downstream modules compile clean | VERIFIED | `125-GATE-EVIDENCE.md`'s two-detached-worktree gate (GATE_BASE `86918e86` vs PHASE_HEAD `c8ef67f1`): kettle-mapper 445/445 byte-identical, kettle-tasty-emitter 740/740 byte-identical, kettle-model 163→169 (exactly the 6 disclosed Plan-02 pure-addition tests, all PASS); 5 downstream modules (`kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-gradle-plugin`) all `BUILD SUCCESSFUL`; warning counts head ≤ base in all 3 gate modules. Re-ran again, more broadly, by Phase 130's own whole-milestone two-worktree gate with zero regressions found (per task instructions, not re-verified by running Gradle here) |
| 7 | `git diff` shows zero touches under `emitter/{classfile,asm}/` **by this phase's own commits** (criterion 5, as corrected) | VERIFIED | `125-GATE-EVIDENCE.md`'s "Criterion 5 — CORRECTED" section: raw `PHASE_BASE..PHASE_HEAD` range is not empty (27 files) because the milestone-wide exclusion was explicitly lifted mid-phase by the user, authorizing unrelated emitter work (`9f3fe0e7`, `1cb31f2c`, `31744998`) into the same SHA range — all individually attributed and none is a 125-0x commit. All 9 of Phase 125's own commits (incl. the disclosed fallout commit `4ccf2e73`) checked individually against both paths: 0 hits each |

**Score:** 7/7 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | sealed `Scala3TypeRef` + 4 variants + `PackageRooted` + flat-shape factory + `withTypeArguments` | VERIFIED | Live-read; matches exactly (lines 42-177) |
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` | exhaustive `when (ref)` erasure dispatch over 4 variants | VERIFIED | `internalNameOf` (lines 60-63) and `descriptorOf` (lines 87-100) each have exactly 4 `is Scala3TypeRef.(Alias\|Nested\|TypeParam\|TopLevel) ->` arms |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` | exhaustive variant dispatch, zero `packageName!!` | VERIFIED | `grep -c 'packageName!!'` = 0; `qualifier()`/`typeRef()` both exhaustive `when (ref)` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TypeRefPicklingPinTest.kt` | byte-level golden pins (SHA-256 AST + name-table bytes) over every pickler dispatch path | VERIFIED (via SUMMARY + gate) | Created in Plan 01, 9/9 passing before AND after Plan 03's rewrite per `125-GATE-EVIDENCE.md`'s targeted-test confirmation and the full-suite 740/740 byte-identical result |
| `.planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-GATE-EVIDENCE.md` | PHASE_BASE, GATE_BASE, PHASE_HEAD, pre-change census, before/after gate, criterion greps | VERIFIED | Read in full — complete, internally consistent, self-correcting on criteria 3/5 with disclosed reasoning |
| `.planning/phases/125-scala3typeref-sealed-hierarchy-remodel/deferred-items.md` | remaining flat-factory callers and why each is deferred | VERIFIED (exists) | Listed in Plan 04 SUMMARY's key-files; present on disk per directory listing |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `Scala3TypeRef` companion | `TopLevel`/`TypeParam`/`Nested`/`Alias` constructors | `operator fun invoke` dispatch after R1-R4 | WIRED | Confirmed live at `Scala3Tree.kt:163-176`: `when { owner != null -> Nested(...); isTypeParamRef -> TypeParam(...); aliasExpansion == null -> TopLevel(...); else -> Alias(...) }` |
| `Scala3TreePickler.kt` / `JvmErasure.kt` / `Scala3TypeMapping.kt` | `Scala3TypeRef.withTypeArguments` | replaces every `ref.copy(typeArguments = ...)` | WIRED | `withTypeArguments` defined at `Scala3Tree.kt:124-129`; call sites confirmed present in both pickler (`appliedType`, line 1352) and `JvmErasure.kt` (per 125-02-SUMMARY's grep evidence: 3/1/2/1 sites across the 4 files, zero remaining raw `.copy(typeArguments` on `Scala3TypeRef`) |
| `Scala3TreePickler.typeRef` | `Scala3TypeRef` subtypes | `when (ref)` smart casts | WIRED | Confirmed live at `Scala3TreePickler.kt:1273-1321`: exhaustive `when (ref)` over `Nested`/`Alias`/`TopLevel`/`TypeParam` |
| `Scala3TreePickler.classSymbolRef` | the shared `qualifier()` helper | `Scala3ClassDef` → `Scala3TypeRef` self reference via `selfRef()` | WIRED | `selfRef()` at line 1327-1328, `qualifier()` at line 1395, `classSymbolRef` at line 1631 — all confirmed present and connected per 125-03-SUMMARY's described wiring, consistent with the live source |
| `125-GATE-EVIDENCE.md` | `REQUIREMENTS.md` INVARIANT-01 checkbox | flipped only on a passing gate | WIRED | `REQUIREMENTS.md:82` shows `- [x] **INVARIANT-01**` with corrected line citations matching `125-GATE-EVIDENCE.md`'s measured values exactly (`:41-70`, pickler `:1294,1299,1308,1386,1631`) |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| INVARIANT-01 | 125-01, 125-02, 125-03, 125-04 | Remodel `Scala3TypeRef` into a sealed hierarchy, eliminate 5 `packageName!!` sites in the pickler, zero behavior change | SATISFIED | `REQUIREMENTS.md:82-95` ticked `[x]` with corrected citations matching the live source and `125-GATE-EVIDENCE.md`; `ROADMAP.md`'s traceability table row `| INVARIANT-01 | 125 | Complete |` (line 172); ROADMAP's Phase 125 section (lines 606-652) carries all 5 success criteria, each with a dated correction note where the original premise drifted, all independently re-confirmed against the live codebase in this verification pass |

No orphaned requirements found: `grep -E "Phase 125" .planning/REQUIREMENTS.md` maps only INVARIANT-01 to this
phase, and INVARIANT-01 is the only requirement ID declared in any of the 4 plans' frontmatter
(`requirements: [INVARIANT-01]` on all 4).

### Anti-Patterns Found

None. Scanned the 8 phase-owned `src/*` files (`Scala3Tree.kt`, `JvmErasure.kt`, `Scala3TreeTest.kt`,
`JvmErasureTest.kt`, `Scala3TypeMapping.kt`, `Scala3TreePickler.kt`, `Scala3TreePicklerTest.kt`,
`Scala3TypeRefPicklingPinTest.kt`) via live reads and grep during this pass:

- No `TODO`/`FIXME`/`PLACEHOLDER` introduced by this phase's commits.
- No stub bodies (`return null`, empty lambdas) in the sealed hierarchy or pickler dispatch — every
  variant's accessor overrides a real value (`get() = false`, `get() = null` where semantically correct per
  the variant, not a placeholder).
- The one disclosed scope gap (pickling-pin shape 10, a CRTP self-bound class-level type parameter inside a
  nested class) was explicitly disclosed in 125-01-SUMMARY.md as a deliberate, investigated drop under the
  plan's own stated allowance ("drop one shape if it cannot be built"), not a silent omission — 9/10 target
  shapes were pinned, meeting the plan's own acceptance bar (`tests >= 8`).
- Two disclosed changed exception TYPES (not behavior) on code paths confirmed unreachable from any valid
  model (`ownerModuleTypeRef` given a `TypeParam` owner; `classSymbolRef` on a root-package top-level class
  with no owner) — both explicitly anticipated in Plan 03's own `<decisions>` block before execution and
  re-confirmed as untested/unreachable in the SUMMARY. Not a blocker: the full before/after gate shows zero
  change in any exercised test.

### Human Verification Required

None. This is a pure internal refactor (data model + bytecode-pickler internals) with no user-facing surface,
fully covered by the automated pin-test suite and the two-worktree before/after gate. Nothing here requires
visual, UX, or external-service verification.

### Gaps Summary

No gaps. All 7 derived observable truths hold against the live codebase, not merely against SUMMARY claims:

- Live-read confirmation of the sealed hierarchy's exact shape (4 variants, no stored nullable fields, no
  `init {}`) matches both the SUMMARYs' description and the ROADMAP/REQUIREMENTS citations word-for-word.
- `grep -c 'packageName!!' Scala3TreePickler.kt` = 0, measured fresh in this verification pass (not trusted
  from any prior claim) — matches the cited "5 → 0" claim exactly.
- The one disclosed FALLOUT125 commit (`4ccf2e73`) is independently confirmed named and classified (not
  hidden) in Phase 130's own milestone-wide gate (`130-GATE-EVIDENCE.md` lines 61-488), consistent with the
  verification task's instruction to check this specifically.
- `125-GATE-EVIDENCE.md`'s two self-corrections (criterion 3's stale line numbers, criterion 5's "own
  commits only" reinterpretation after the mid-phase `classfile/asm` exclusion lift) are both disclosed with
  full reasoning, not silently patched over, and both corrections are mirrored verbatim into `ROADMAP.md`'s
  Phase 125 section and `REQUIREMENTS.md`'s INVARIANT-01 entry.
- No `./gradlew` command was run in this verification pass, per the task's explicit instruction — all
  evidence here is either (a) a fresh live read/grep of the committed source, or (b) cross-referenced against
  the phase's own prior gate evidence and Phase 130's whole-milestone re-gate, both of which did run the real
  test suites and found zero regressions.

---

*Verified: 2026-11-06*
*Verifier: Claude (gsd-verifier)*
