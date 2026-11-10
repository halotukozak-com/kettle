---
phase: 125-scala3typeref-sealed-hierarchy-remodel
plan: 03
subsystem: compiler-backend
tags: [kotlin, sealed-class, scala3, tasty, pickler, exhaustive-when]

# Dependency graph
requires:
  - phase: 125-02
    provides: "Scala3TypeRef as a sealed class with 4 data-class variants (TopLevel, TypeParam, Nested, Alias), each storing only its own fields"
provides:
  - "Scala3TreePickler.kt's typeRef()/ownerModuleTypeRef()/classSymbolRef() dispatch over Scala3TypeRef's sealed variants exhaustively, with zero packageName!! sites"
  - "A shared qualifier() helper reused by ownerModuleTypeRef and classSymbolRef (via Scala3ClassDef.selfRef())"
affects: [125-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Exhaustive when (ref) over a sealed Scala3TypeRef, each branch a smart-cast non-null field access instead of !!"
    - "Scala3ClassDef.selfRef() extension builds a Scala3TypeRef self-reference reused by two independent callers (classSymbolRef, typeRef's type-param branch)"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt

key-decisions:
  - "classSymbolRef's packageName!! (line 1631 at planning time) unwraps Scala3ClassDef.packageName, not Scala3TypeRef — fixed by giving Scala3ClassDef its own selfRef() and routing through the same qualifier() helper, not by touching Scala3TypeRef itself"
  - "typeRef's TopLevel branch keeps one inline buffer{} (TYPEREF, utf8(name), TERMREFpkg, qualified(pkg) in one write) rather than routing through qualifier(), to keep the name-table interning order and buffer shape obviously unchanged from the original"
  - "Scala3TypeRef(obj.packageName, obj.simpleName) at the standalone-nested-companion site (moduleValue's standaloneOwner) stays on the flat factory because Scala3ObjectDef.packageName is nullable — only the owner-smart-cast nested-companion site and targetNameAnnotation's top-level literal migrated to subtype constructors"

requirements-completed: []

# Metrics
duration: 7min
completed: 2026-11-05
---

# Phase 125 Plan 03: Exhaustive Scala3TypeRef Dispatch in the Pickler Summary

**Removed all 5 `packageName!!` sites from Scala3TreePickler.kt by replacing nullable-field if-chains with an exhaustive `when (ref)` over the sealed `Scala3TypeRef`, plus a shared `qualifier()` helper and a new `Scala3ClassDef.selfRef()` extension — byte-identical pickler output confirmed by all 9 pin-test hashes and the full 740-test emitter suite.**

## Performance

- **Duration:** 7 min
- **Started:** 2026-11-05T23:02:29Z
- **Completed:** 2026-11-05T23:08:59Z
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments
- `typeRef()` now returns `when (ref) { is Nested -> ...; is Alias -> ...; is TopLevel -> ...; is TypeParam -> ... }`, each branch a smart-cast non-null `ref.packageName`/`ref.owner` read instead of `!!`.
- Added a private `qualifier(ref: Scala3TypeRef): ByteArray` helper (`when (ref) { is Nested -> ownerReference(ref.owner); is PackageRooted -> TERMREFpkg(qualified(ref.packageName)); is TypeParam -> error(...) }`), shared by `ownerModuleTypeRef` and `classSymbolRef`.
- Added a private `Scala3ClassDef.selfRef(): Scala3TypeRef` extension (`owner?.let { Nested(it, simpleName) } ?: Scala3TypeRef(packageName, simpleName)`), reused by both `classSymbolRef` and `typeRef`'s type-param `enclosingRef` construction — the one `!!` on a `Scala3ClassDef` field (not a `Scala3TypeRef` field) is eliminated by turning the class into its own self-reference and routing it through the shared `qualifier()`.
- Migrated 2 flat-factory `Scala3TypeRef(...)` construction sites to subtype constructors with no new `!!`/`requireNotNull`: `targetNameAnnotation`'s literal → `Scala3TypeRef.TopLevel(...)`, and `moduleValue`'s nested-companion `ctorResultDottedName` site (inside `if (owner != null)`, where `owner` smart-casts) → `Scala3TypeRef.Nested(owner, obj.simpleName)`.
- Updated the one KDoc sentence (`moduleClassTypeRef`'s KDoc) that described the removed `ref.owner != null` check by name, to name the `Nested` variant instead.
- `namesOwnerClass` is byte-for-byte unchanged (confirmed by `git diff HEAD -- Scala3TreePickler.kt | grep -c namesOwnerClass` = 0).

## Task Commits

1. **Task 1: Exhaustive variant dispatch in typeRef / ownerModuleTypeRef / classSymbolRef** — no commit (plan specifies verification only; the edit is carried into Task 2's single commit).
2. **Task 2: Full kettle-tasty-emitter suite and commit** — `2fd7150d` (refactor)

**Plan metadata:** (this SUMMARY.md + STATE.md update, committed separately per the orchestrator's instruction not to touch REQUIREMENTS.md/ROADMAP.md myself)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `typeRef()` rewritten to an exhaustive `when (ref)`; new `qualifier()` helper; new `Scala3ClassDef.selfRef()` extension; `ownerModuleTypeRef()` and `classSymbolRef()` now call `qualifier()`; 2 flat-factory call sites migrated to subtype constructors; 1 KDoc sentence updated to name the `Nested` variant.

## Before/After `!!` Grep

Before (measured 2026-11-05, re-confirmed fresh at execution start — identical, no drift):
```
grep -n 'packageName!!' Scala3TreePickler.kt
1294:                    writeNat(names.qualified(ref.packageName!!))
1299:                    writeNat(names.qualified(ref.packageName!!))
1308:                writeNat(names.qualified(ref.packageName!!))
1386:                writeNat(names.qualified(owner.packageName!!))
1631:                writeNat(names.qualified(owner.packageName!!))
```

After:
```
grep -c 'packageName!!' Scala3TreePickler.kt
0
```

## Factory-Site Migration Outcomes

| Site | Old | Outcome | Reason |
|---|---|---|---|
| `targetNameAnnotation` (was line 181) | `Scala3TypeRef(NES("scala.annotation"), NES("targetName"))` | Migrated → `Scala3TypeRef.TopLevel(...)` | Both arguments are non-null literals; no smart-cast or nullability obstacle. |
| `moduleValue`'s nested-companion `ctorResultDottedName` (was line 767) | `Scala3TypeRef(null, obj.simpleName, owner = owner)` inside `if (owner != null)` | Migrated → `Scala3TypeRef.Nested(owner, obj.simpleName)` | `owner: Scala3TypeRef?` is a stable function parameter; it smart-casts to non-null inside the `if` block. |
| `nestedObjectMembers`'s `standaloneOwner` (was line 859) | `Scala3TypeRef(obj.packageName, obj.simpleName)` | Left on the flat factory | `Scala3ObjectDef.packageName` is `NonEmptyString?` (nullable) — the research note that assumed otherwise was wrong, confirmed against `Scala3Tree.kt`'s own `Scala3ObjectDef` declaration. Migrating would need a `requireNotNull`/`!!`, which the plan forbids. |
| `typeRef`'s former type-param `enclosingRef` (was lines 1317-1320) | `if (enclosing.owner != null) Scala3TypeRef(null, ..., owner = enclosing.owner) else Scala3TypeRef(enclosing.packageName, ...)` | Folded into `Scala3ClassDef.selfRef()` (decision item 4), called from both `typeRef` and `classSymbolRef` | The expression was identical in both now-separate call sites; extracting it as a named extension, rather than migrating only the `Nested` branch to a subtype constructor, is what let `classSymbolRef`'s `Scala3ClassDef`-side `!!` disappear too. |

## Decisions Made
- `classSymbolRef`'s `!!` unwraps `Scala3ClassDef.packageName`, not `Scala3TypeRef.packageName` — the research's assumption that it was a second `ownerModuleTypeRef` call was wrong (disclosed already in the plan's own `<decisions>`, re-confirmed during execution via fresh read of the function). Resolved by `Scala3ClassDef.selfRef()` + the shared `qualifier()` helper rather than touching the sealed type.
- `typeRef`'s `TopLevel` branch intentionally keeps its own single inline `buffer {}` (not routed through `qualifier()`), per the plan's explicit instruction, so the TERMREFpkg/TYPEREF name-table interning order stays obviously unchanged from the original — `ownerModuleTypeRef`/`classSymbolRef` are the only two callers of `qualifier()`.
- Kept `val aliasModule = ref.aliasModule` as a local binding inside the `Alias` branch (rather than inlining `ref.aliasModule` everywhere), preserving the original code shape exactly aside from the `!!` removal, per the plan's "verbatim" instruction.

## Deviations from Plan

None — plan executed exactly as written. All 5 target sites, the `qualifier()` helper, the `Scala3ClassDef.selfRef()` extension, the two factory-site migrations, and the one KDoc update all match `<decisions>` items 1-5 precisely. No Rule 1-4 auto-fixes were needed; the rewrite compiled and passed on the first attempt.

## Behavior Notes (Not Regressions, Disclosed Per Plan)

Two unreachable-from-a-valid-model crash paths changed their exception type, as anticipated by the plan:
- `ownerModuleTypeRef` given a `TypeParam` owner: previously threw `NullPointerException` from `owner.packageName!!`; now throws `IllegalStateException` from `qualifier()`'s `error(...)` branch. Owners passed to `ownerModuleTypeRef` are always objects in practice, so this path is unreachable from any real model.
- `classSymbolRef` on a root-package top-level `ClassDef` (null `packageName`, null `owner`): previously threw `NullPointerException` from `owner.packageName!!`; now throws the `Scala3TypeRef` companion factory's own `IllegalArgumentException` (its R2 check: a package-less, non-type-param, non-owner-qualified ref is invalid). `KFileDecl.toScala3()` refuses an unnamed package upstream, so this path is also unreachable from any real model.

Neither path is exercised by any test (the full suite stayed green with identical counts), and both were anticipated and explicitly disclosed in the plan's own `<decisions>` block before execution began.

## Verification Performed

1. **Fresh re-grep before editing:** `packageName!!` hits at lines 1294, 1299, 1308, 1386, 1631 — identical to the plan's measured line numbers, confirming no drift since planning time.
2. **Compile:** `./gradlew :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:compileTestKotlin --rerun --console=plain` → `BUILD SUCCESSFUL in 13s`. Confirms the `qualifier(owner)` local-val-vs-function-name shadowing and the `is Scala3TypeRef.PackageRooted ->` sealed-interface `when` branch both resolve and smart-cast exactly as the plan's decision block specified.
3. **Targeted pin tests:** `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --tests 'dev.kettle.emitter.Scala3TreePicklerTest' --rerun --console=plain` → `BUILD SUCCESSFUL in 6s`. XML totals: `Scala3TypeRefPicklingPinTest` `tests="9" failures="0" errors="0"` (identical test count to Plan 01's own measured 9), `Scala3TreePicklerTest` `tests="67" failures="0" errors="0"`.
4. **Full `kettle-tasty-emitter` suite:** `./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain` → `BUILD SUCCESSFUL in 1m 41s`. Aggregate XML totals across all 68 test-result files: **740 tests, 0 skipped, 0 failures, 0 errors** — matching the orchestrator-confirmed pre-plan baseline exactly (740+ tests, 0 failures).
5. **Scope checks:** `git diff HEAD -- Scala3TreePickler.kt | grep -c namesOwnerClass` = 0 (untouched); `git status --short` before staging showed only the one pickler file modified (plus pre-existing untracked `.metals/`/`.openidea/` IDE scratch dirs, unrelated); `git diff --name-only bbdb7ee8..HEAD -- .../classfile .../asm` = empty.
6. **Commit:** `git add` scoped to the one file, `git diff --cached --name-only` confirmed exactly that path, then committed with the exact plan-specified subject line. `git show --stat HEAD` confirms 1 file changed (65 insertions, 64 deletions). `git show HEAD:<pickler> | grep -c 'packageName!!'` = 0 on the committed blob.

## Issues Encountered

None. The edit compiled and passed verification on the first attempt — no auto-fixes, no re-grep mismatches, no pin hash changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 125's criterion 3 (zero `packageName!!` in `Scala3TreePickler.kt`, exhaustive variant dispatch) is met on a committed head.
- `INVARIANT-01` deliberately stays `[ ]` — per the plan's own `<success_criteria>`, it closes in Plan 125-04 after the full phase gate. No action needed here; this plan intentionally does not touch REQUIREMENTS.md or ROADMAP.md (left for the orchestrator per explicit instruction).
- Plan 125-04 can proceed: Scala3TreePickler.kt no longer has any `packageName!!`/`owner`-null-check `!!` site; `namesOwnerClass` and the other explicitly-excluded functions are confirmed untouched and available for 125-04's own scope.

---
*Phase: 125-scala3typeref-sealed-hierarchy-remodel*
*Completed: 2026-11-05*
