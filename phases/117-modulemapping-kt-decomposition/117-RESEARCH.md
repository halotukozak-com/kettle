# Phase 117: ModuleMapping.kt Decomposition - Research

**Researched:** 2026-11-05
**Domain:** Internal Kotlin refactor — decomposing one nested local function's five sequential passes in Kettle's Kotlin→Scala3 mapper (`kettle-mapper`), zero behavior change
**Confidence:** HIGH (every structural finding below is verified by a direct full-file read of the current `ModuleMapping.kt` at HEAD `f2c8706a`, not by trusting the seeding audit's citations or training-data recall — this is a pure-refactor phase in a closed codebase, no external library research applies)

## Summary

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` is **491 lines** at current HEAD, and `resolveNameCollision` spans **lines 88-217** (the function's full `breakable { ... }` body) — exactly matching the seeding audit's cited range (`.planning/research/v2.10-cleanup-audit.md §1.7`, dated 2026-11-04) byte-for-byte. Neither Phase 114, 115, nor 116 touched this file, so the audit's line numbers and five-pass description are still fully current: no re-derivation surprises, only confirmation.

**The one finding that changes this phase's shape relative to its two closed siblings (Phase 115/116): `resolveNameCollision` is not a top-level or class-member function — it is a local function nested inside another local function's body**, itself nested inside the top-level `mergeCrossFileToplevelCollisions`. Its own enclosing scope declares a **local `data class FacadeRef`** (line 48) that `resolveNameCollision`'s own parameter list and two sibling local functions, `objectDefAt`/`updateFacade` (lines 75-86), all depend on. Local classes in Kotlin are invisible outside the function that declares them, so **no top-level `private fun` anywhere else in the file can even have `FacadeRef` in its signature** — the "named private helpers" the ROADMAP/REQUIREMENTS wording describes cannot literally be top-level `private fun`s without first hoisting `FacadeRef` to file scope, which is outside REFACTOR-07's stated remit and would itself be a second, unrequested structural change. The correct, lowest-risk reading of REFACTOR-07's "5 named private helpers" (and the audit's own phrasing, "decompose into named private functions of **the enclosing breakable scope**") is **5 named local functions declared directly inside `resolveNameCollision`'s own `breakable { ... }` body** — the same shape `resolveNameCollision`, `resolveCollisionsInPackage`, `objectDefAt`, `updateFacade`, and `isFacadeUnit` already use in this exact file (none of them carry a `private` modifier either, because Kotlin forbids visibility modifiers on local declarations — this is a compile error, not a style choice).

This nested shape is actually a **simplification** relative to Phase 115/116's extraction work, not a complication: because the 5 new helpers are lexically inside the same `breakable { ... }` body that already provides the implicit `BreakContext` (`resolveNameCollision`'s entire body literally *is* that lambda, since it is declared `fun resolveNameCollision(...) = breakable { ... }`), and the same scope that already captures `mapper` (the outer `context(mapper: KotlinToScala3Mapper)` on `mergeCrossFileToplevelCollisions`) and the `objectDefAt`/`updateFacade` closures, **none of the 5 new local functions need any `context(...)` parameter declaration at all** — they call `mapper.refuse(...)`, `abort()`, `objectDefAt(ref)`, and `updateFacade(ref, ...)` by plain lexical closure, exactly as the existing code already does. This is unlike Phase 115/116, both of which had to thread explicit `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)` parameter lists onto every new top-level helper.

**Primary recommendation:** Extract the 5 passes as local `fun`s (no modifier, no `context(...)` header) declared inside `resolveNameCollision`'s own body, called in the exact original sequence, each taking only the specific locals it needs as explicit parameters (`pkg`, `name`, `ordered`, `valueContributors`, `methodContributors`, `hostRef`, `nonHostRefs`, `valueRef`) — leave the short setup (`methodContributors`/`valueContributors`/`contributors`/`assume`/`ordered`, and the two-line `hostRef`/`nonHostRefs` split) inline in `resolveNameCollision` itself as orchestration, mirroring exactly how Phase 115/116 each left a short irreducible orchestration span inline in their own target functions. One pass (`filterErasureClashes`, the audit's "property/method erasure-clash filtering") must return `valueRef: FacadeRef?` so the orchestrator can pass it on to the final pass (`migrateValue`). The other four passes are pure side-effecting `Unit`-returning helpers. This phase has **one genuine test-coverage gap, not a behavioral hazard**: the value-vs-value collision refusal pass (lines 103-118) has zero existing test coverage anywhere in the repo (confirmed by repo-wide grep for its exact diagnostic string) — write one GREEN-first regression-pinning test for it before extracting that pass, following this project's own "Known engine gaps in sweep tests: tripwire pins" and Phase 115's "GREEN-first regression-pin-before-extract" discipline for a genuine, previously-unpinned hazard.

## User Constraints

<user_constraints>
## User Constraints (from CONTEXT.md)

No `CONTEXT.md` exists for Phase 117 (the phase directory contains no `*-CONTEXT.md` file; the phase has not yet run through `/gsd:discuss-phase`). No locked decisions or discretion areas to copy verbatim. The phase's scope is fixed entirely by `REQUIREMENTS.md`'s `REFACTOR-07` entry and `ROADMAP.md`'s Phase 117 description/success criteria (both reproduced below) — treat those as the binding constraint set, exactly as Phase 115's and 116's own RESEARCH.md did when no CONTEXT.md existed yet.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| REFACTOR-07 | `resolveNameCollision` (`kettle-mapper/.../ModuleMapping.kt`, ~130 lines) is split into named helper functions for its five independent passes (value-vs-value refusal, erasure-clash filtering, ownership backfill, method migration, value migration), with zero behavior change. | "The 5 `resolveNameCollision` Helper Passes" section below gives the verified exact current line ranges, inputs/outputs, and the one cross-pass data dependency (`valueRef`) for all 5 named passes, plus the structural finding (local-function nesting, no `context(...)` needed) that governs how they must be declared. |
</phase_requirements>

**ROADMAP.md Phase 117 (verbatim):**
> **Goal**: `resolveNameCollision`'s five independent passes are split into named helper functions, with zero behavior change.
> **Depends on**: Nothing (independent of every other phase)
> **Requirements**: REFACTOR-07
> **Success Criteria**:
>  1. `resolveNameCollision` is decomposed into 5 named private helpers: value-vs-value collision refusal, property/method erasure-clash filtering, ownership-backfill pass, method migration pass, value migration pass.
>  2. A real before/after test re-run for `kettle-mapper` and every downstream-dependent module produces byte-identical pass/fail/skip counts to the pre-change baseline.
>  3. `git diff` shows production-logic changes confined to `ModuleMapping.kt`.

## Exact Current Structure

**File:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` — **491 lines total**, confirmed by full read at current HEAD (`f2c8706a`, 2026-11-05, the commit that closed Phase 116's bookkeeping). Last 3 commits touching this file: `68f945e1`, `5b882a39`, `3ec36408` (all pre-dating the v2.10 milestone's own kickoff on 2026-11-04 — confirmed unrelated maintenance, not a v2.10 phase).

### Nesting structure (the key structural fact for this phase)

```
internal fun mergeCrossFileToplevelCollisions(...)        // top-level, context(mapper: KotlinToScala3Mapper), lines 44-259
├── data class FacadeRef(...)                              // LOCAL class, line 48 — invisible outside this function
├── fun isFacadeUnit(unit): Boolean                        // local fun, line 55
├── val working = ...                                      // local mutable state, line 73
├── fun objectDefAt(ref: FacadeRef): Scala3ObjectDef        // local fun, closes over `working`, line 75
├── fun updateFacade(ref: FacadeRef, newObjectDef)          // local fun, closes over `working`, line 82
├── fun resolveNameCollision(...) = breakable { ... }       // ***THIS PHASE'S TARGET*** — local fun, lines 88-217
│   └── closes over: mapper (context param), objectDefAt, updateFacade
└── fun resolveCollisionsInPackage(pkg, refs)               // local fun, calls resolveNameCollision, lines 219-242
```

`resolveNameCollision`'s own signature (lines 88-94):
```kotlin
fun resolveNameCollision(
    pkg: Name?,
    refs: List<FacadeRef>,
    name: Name,
    initialByRef: Map<FacadeRef, Scala3ObjectDef>,
    methodNamesByRef: Map<FacadeRef, List<Name>>,
    valueNamesByRef: Map<FacadeRef, Set<Name>>,
) = breakable { ... }
```
Its one call site is line 240, inside `resolveCollisionsInPackage`'s own `for (name in allNames)` loop — unaffected by this phase, signature unchanged.

### The 5 helper passes, in file order — all 5 line ranges confirmed exact against the live file, matching the audit precisely

| Lines | Audit's name | What it does |
|---|---|---|
| 96-101 | (unnamed setup, stays inline) | Computes `methodContributors`, `valueContributors`, `contributors`, `assume(contributors.size >= 2)`, `ordered` — needed by multiple passes below, trivial orchestration. |
| 103-118 | **value-vs-value collision refusal** | `if (valueContributors.size > 1)`: refuses every non-first contributor as a `property`/`MEMBER_NAME_COLLISION`, then unconditionally `abort()`s (a `Nothing`-returning throw caught by the enclosing `breakable`). **No existing test coverage anywhere in the repo — see Pitfall 1.** |
| 119-153 | **property/method erasure-clash filtering** | `val valueRef = valueContributors.singleOrNull()` (line 119, must be returned — see below); if non-null, filters every method contributor's zero-arg overload whose erased signature clashes with the property's getter, refuses each as `function`/`MEMBER_NAME_COLLISION`, and `updateFacade`s the stripped method list. |
| 158-173 | **ownership-backfill pass** | `for (ref in ordered)`: fills in each contributing method's `jvmOwnerInternalName` from its own origin facade, before any method is moved — must run before the migration passes below (RuntimeBackingSpec falls back to the *new* owner's facade name after a move). |
| 175-206 | **method migration pass** | Builds `hostFacade` from the host's own existing methods plus every non-host contributor's same-named methods, skipping (and refusing) any whose erased signature already collides; ends with `updateFacade(hostRef, hostFacade)`. |
| 208-216 | **value migration pass** | `if (valueRef != null && valueRef != hostRef)`: moves the property itself from `valueRef`'s facade to `hostRef`'s facade, re-owning it the same way the method pass does. |

Lines 155-156 (`val hostRef = ordered.first()`; `val nonHostRefs = ordered.drop(1)`) sit between the erasure-clash pass and the ownership-backfill pass, used by passes 3, 4, and 5 — trivial, two-line, irreducible orchestration; leave inline in `resolveNameCollision` itself, exactly as Phase 115/116 each left their own short "not worth a 6th/4th helper name" spans inline.

### The one real cross-pass data dependency: `valueRef`

`valueRef: FacadeRef?` is computed at line 119 (inside the erasure-clash-filtering pass's own span) and read again at line 208 (the value-migration pass's guard condition). This is the only value that must flow from one named helper to another; every other helper's inputs come from the setup lines (96-101, 155-156) that stay inline in the orchestrator. Recommended signatures (all as local `fun`s inside `resolveNameCollision`'s body, no `context(...)`, no `private` modifier — see "Nested-Function Constraint" below for why):

```kotlin
fun refuseValueValueCollisions(pkg: Name?, ordered: List<FacadeRef>, valueContributors: List<FacadeRef>, name: Name)
// Unit; internally calls abort() when valueContributors.size > 1 — never returns past that branch.

fun filterErasureClashes(
    pkg: Name?,
    name: Name,
    methodContributors: List<FacadeRef>,
    valueContributors: List<FacadeRef>,
): FacadeRef?
// Returns valueRef (possibly null) for the orchestrator to hold and later pass to migrateValue.

fun backfillOwnership(ordered: List<FacadeRef>, name: Name)
// Unit; pure side effect via updateFacade.

fun migrateMethods(pkg: Name?, name: Name, hostRef: FacadeRef, nonHostRefs: List<FacadeRef>)
// Unit; pure side effect via updateFacade(hostRef, ...).

fun migrateValue(name: Name, valueRef: FacadeRef?, hostRef: FacadeRef)
// Unit; pure side effect via updateFacade when valueRef != null && valueRef != hostRef.
```

Orchestrator body after extraction (illustrative, not literal source):
```kotlin
fun resolveNameCollision(...) = breakable {
    // ... 5 local fun declarations above ...

    val methodContributors = refs.filter { name in methodNamesByRef.getValue(it) }
    val valueContributors = refs.filter { name in valueNamesByRef.getValue(it) }
    val contributors = (methodContributors + valueContributors).distinct()
    assume(contributors.size >= 2)
    val ordered = contributors.sortedBy { initialByRef.getValue(it).simpleName }

    refuseValueValueCollisions(pkg, ordered, valueContributors, name)
    val valueRef = filterErasureClashes(pkg, name, methodContributors, valueContributors)

    val hostRef = ordered.first()
    val nonHostRefs = ordered.drop(1)

    backfillOwnership(ordered, name)
    migrateMethods(pkg, name, hostRef, nonHostRefs)
    migrateValue(name, valueRef, hostRef)
}
```

State this exact decomposition (which lines stay inline, the `valueRef` threading, the local-vs-top-level choice) explicitly in the plan, the same discipline Phase 115 and 116 each applied to their own open design choices (`mappedTypeParams` placement, `emitSealed`'s dual output, the ungrouped 247-269 span) — do not resolve it silently.

## Nested-Function Constraint (the phase's one genuinely new finding vs. Phase 115/116)

**What goes wrong if ignored:** A plan that follows Phase 115/116's own precedent literally (top-level `private fun` in the file) will not compile, because `FacadeRef` — the type threaded through every one of `resolveNameCollision`'s own parameters and all 5 new helpers' parameter lists — is a **local class** declared inside `mergeCrossFileToplevelCollisions`'s body (line 48), not visible at file scope. A top-level function cannot declare a parameter of a locally-scoped type declared inside a different function.

**Why it happens:** `FacadeRef`, `objectDefAt`, `updateFacade`, and `resolveNameCollision` itself were all written as mutually-recursive-feeling local declarations sharing one enclosing function's closure, a deliberate (if unusual) design already present before this milestone. REFACTOR-07's "named private helpers" wording was written (like REFACTOR-01/02/03 before it) assuming the general shape of a large function broken into cohesive top-level pieces — the audit's own authors anticipated this exact mismatch and phrased the finding carefully: "decompose into named private functions of **the enclosing `breakable` scope**", i.e., local to the scope, not top-level.

**How to avoid:** Declare all 5 helpers as local `fun`s directly inside `resolveNameCollision`'s own `breakable { ... }` body (not siblings of `resolveNameCollision` at `mergeCrossFileToplevelCollisions`'s own nesting level — nothing requires that wider scope, and keeping them one level deeper minimizes the diff and keeps them invisible to `resolveCollisionsInPackage` and everything else). None of the 5 may carry a `private`/`internal`/`public` modifier — Kotlin rejects a visibility modifier on a local function declaration at compile time, so the first `./gradlew :kettle-mapper:compileKotlin` after the first extraction step will catch this immediately if attempted. Record this explicitly in the plan as the reason the success criteria's "private helpers" wording is satisfied in spirit (encapsulated, invisible outside `resolveNameCollision`) rather than literally (the `private` keyword).

**Warning signs:** A compile error naming `FacadeRef` as "cannot be accessed" or "unresolved reference" from a function declared outside `mergeCrossFileToplevelCollisions`'s body; or a compile error rejecting a `private` modifier on a local function declaration ("local function `...` is not allowed").

## Common Pitfalls

### Pitfall 1: The value-vs-value collision pass has zero existing test coverage
**What goes wrong:** Extracting lines 103-118 (`refuseValueValueCollisions`) is the one pass in this phase whose current behavior — two or more files of one package independently declaring a top-level property of the same name — is not exercised by any test in the repo. A repo-wide grep for the pass's own diagnostic text (`"is declared as a top-level property in more than one file"`) matches only `ModuleMapping.kt` itself; `CrossFileToplevelMergeTest.kt` (the dedicated 14-test suite for this exact merge pass) never builds two `propertyFile(...)`s sharing one name — every one of its property-collision tests pairs a property against a *function* (the erasure-clash pass, lines 119-153), never a property against another property.
**Why it happens:** The merge pass has two independent collision shapes (value-vs-value, and value-vs-method-erasure); the existing suite happens to have been written covering only the second, more common shape.
**How to avoid:** Before extracting this pass, add one GREEN-first regression-pinning test to `CrossFileToplevelMergeTest.kt` (two `propertyFile(...)`s declaring the same property name in one package) asserting the current, pre-extraction behavior: exactly one `MEMBER_NAME_COLLISION` diagnostic is reported for the non-first file's property (the diagnostic's `construct` label is `"property"`, per line 109 of the live source), and the collision resolution aborts for that name (both properties stay split — neither moves to a shared host facade). This mirrors this project's own "Known engine gaps in sweep tests: tripwire pins" and Phase 115's "GREEN-first regression-pin-before-extract" discipline for a genuinely previously-unpinned path. Run it on the unmodified code first to confirm it is GREEN before touching any production code, then extract the pass and re-run to confirm it is still GREEN.
**Warning signs:** A silent behavior change in this pass (for example, accidentally treating a value-value collision as resolvable rather than always aborting) would have no existing test to catch it — this pin is the only thing that would turn red.

### Pitfall 2: The destructured-`name` shadow inside the erasure-clash pass
**What goes wrong:** Line 131 of the live source, `for ((name) in clashing)`, destructures each `Scala3DefDef`'s own `name: Name` field, **shadowing** the outer `name: Name` parameter for the remainder of that `for` loop's body. This is pre-existing, intentional, and harmless in the current code (nothing after that specific loop body needs the outer `name` within that scope), but a mechanical cut-and-paste extraction must preserve this exact shadow rather than "fixing" it by renaming — renaming would not be a behavior change, but it would make the diff larger and riskier to review than a pure move.
**Why it happens:** The two `name`s happen to share a type and a plausible purpose (both identify "the colliding name"), making the shadow easy to miss on a skim.
**How to avoid:** When extracting `filterErasureClashes`, keep every line of lines 119-153 textually identical (whitespace/indentation aside) inside the new function body — do not rename any local variable while moving code, even one that looks like an accidental collision.
**Warning signs:** A diff on this pass showing anything beyond re-indentation and the function signature/closing-brace lines.

### Pitfall 3: `abort()`/`assume()` require `BreakContext`, already supplied — do not add it explicitly
**What goes wrong:** `dev.kettle.util.assume(pred: Boolean)` and `dev.kettle.util.abort(): Nothing` (the two-arg-free overloads actually used here — `kettle-util/.../Nullable.kt:17,40`) both declare `context(_: BreakContext)`. A plan unfamiliar with how context parameters compose with lexical nesting might assume the 5 new helpers need their own `context(_: BreakContext)` declaration to call `abort()`/`assume()`. They do not, as long as they stay declared *inside* `resolveNameCollision`'s own body — because `resolveNameCollision`'s entire function body *is* the trailing lambda passed to `breakable(op: context(BreakContext) () -> Unit)` (the function is declared `= breakable { ... }`), the implicit `BreakContext` is already in lexical scope for the whole body, including any local function declared inside it, exactly as it already is for the unextracted code today.
**How to avoid:** Do not add `context(_: BreakContext)` (or `context(mapper: KotlinToScala3Mapper)`) to any of the 5 new local functions' signatures — leave them as plain `fun name(params): ReturnType`. Confirm this compiles on the very first extraction step (per `kettle-gradle-build-hygiene`'s "compile per step" refactor-sweep discipline) rather than assuming it from this research alone.
**Warning signs:** A spurious compile error demanding a `BreakContext`/`KotlinToScala3Mapper` context argument at one of the 5 new functions' call sites would only appear if a helper were mistakenly hoisted to top-level scope (see "Nested-Function Constraint" above) — within the correct local-nested placement, no such error should occur.

## Existing Test Coverage

`kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` (431 lines, 14 `@Test` methods) is the dedicated suite for `mergeCrossFileToplevelCollisions`/`resolveNameCollision`, covering: two-file extension-name merges with distinct receivers, JVM-owner-after-move correctness, non-colliding members staying put, a facade becoming empty and being dropped, same-name-different-package non-merging, default-argument-overload co-migration, a same-signature function-function clash (erasure-clash pass, functions only), a property-and-differently-aritied-function merge (erasure-clash pass, property+function, 2 directions: host-sorts-first and host-sorts-second), a mutable property merge, a zero-arg-function-vs-property clash with located diagnostic (erasure-clash pass), a defaulted function keeping its full-arity overload, a single-file no-op case, and a cross-file-factory-vs-companion relocation (a different function, `relocateCompanionNamedFactories`, out of this phase's scope). **Confirmed gap:** no test anywhere declares two properties of the same name in two different files of one package (the value-vs-value collision pass, Pitfall 1 above).

**Quick run command:** `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` for the targeted suite; `./gradlew :kettle-mapper:test --rerun` for the full module (fast, hand-built-fixture unit tests, no real `kotlinc`/`scalac` invocation — same as Phase 115/116 found).

### Downstream modules depending on `kettle-mapper` — identical graph to Phase 115/116, re-confirmed fresh via grep today

| Module | Dependency kind | Why it matters |
|---|---|---|
| `kettle-compiler-plugin` | shadow-jar relocation list (`build.gradle.kts:83`, not a plain `implementation(project(...))`) | Real IR-plugin pipeline; routes every class through this exact mapper via the composite-build relocation mechanism Phase 115/116 already gated on. |
| `kettle-consumer` | `implementation` | Consumer-side derivation tool. |
| `kettle-tasty-emitter` | `testImplementation` only | Its own tests build `Scala3ObjectDef`/`MappedUnit` via this mapper. |
| `kettle-testkit` | `testImplementation` only | Shared test-harness module. |
| `kettle-gradle-plugin` | composite-build publish list only (`build.gradle.kts:160-164`) | Not a real Gradle project dependency; not needed for this gate (same conclusion as Phase 115/116). |
| `kettle-metadata-frontend` | **no dependency found** | Correctly excluded from "real" coverage; Phase 115/116 each ran it anyway as a zero-impact negative control — same recommendation here. |

**Recommended gate scope** (identical to Phase 115's and Phase 116's own closing-gate set): `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` (control). Phase 116's own fresh closing-gate counts (`PHASE_HEAD f194934a`, i.e. the current HEAD's recent ancestor, same day): `kettle-mapper` 438/0/0/0, `kettle-compiler-plugin` unchanged from Phase 115's 666/0/0/0 baseline (not independently re-measured by Phase 116, since it touched only `kettle-mapper`), `kettle-tasty-emitter` 729/0/0/0, `kettle-consumer` 44/0/0/0, `kettle-testkit` 371/1/0/1 (one pre-existing, disclosed, deliberately-RED `MultiFileFacadeFixtureTest` plus its paired `ContextReuseCanaryTest` SKIP — exclude from the regression count per `kettle-gradle-build-hygiene`'s "Attributing gate failures to a phase" protocol), `kettle-metadata-frontend` 151/0/0/0. **Treat these as a sanity cross-check only** — re-measure fresh on this phase's own `PHASE_BASE` per the two-detached-worktree protocol below; do not assume zero drift between sessions (Phase 116's own research stated the identical caveat about Phase 115's numbers, and it held).

## Decomposition Precedent (house idiom — same as Phase 115/116, applied to a narrower local scope here)

- **`37cb0b30`** ("split `Scala3TreePickler.defDef` into focused helpers") — extract each cohesive group into a helper, called from the orchestrator in the *exact original sequence*.
- Phase 115's and Phase 116's own freshly-closed 5-plan and 6-plan sequences (`.planning/phases/115-functionmapping-kt-decomposition/`, `.planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/`) are the most directly comparable in-repo examples of this exact milestone's discipline applied end to end: GREEN-first regression pin(s) for any genuine hazard in an early plan, extraction plan(s) in the middle (one or two helper groups per plan, each a small, atomically-committed step), one closing plan for the fresh two-detached-worktree before/after gate plus scope guards plus requirement bookkeeping. This phase's much smaller scope (1 function, 5 passes, ~130 lines, vs. 250-510 lines across 6-8 helpers in the two prior phases) likely fits comfortably into **3 plans**: (1) the Pitfall-1 regression pin plus the first 2 passes (`refuseValueValueCollisions`, `filterErasureClashes`), (2) the remaining 3 passes (`backfillOwnership`, `migrateMethods`, `migrateValue`), (3) the closing before/after gate. State the final plan count and grouping explicitly in the plan itself; this research does not mandate an exact split.
- Both prior phases added regression-pinning tests **only** where a genuine, previously-unpinned hazard was found (Phase 115: 4 tests for 2 real hazards; Phase 116: 0 new tests, no hazard found). This phase's own finding is exactly one such hazard (Pitfall 1) — expect exactly 1 new regression-pinning test (plus, at the plan's discretion, a positive-control pair proving the match set used in the pin's assertion is non-empty, per `kettle-test-authoring`'s "Negative assertions: prove the match set is non-empty").

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Config file | each module's own `build.gradle.kts` (`tasks.test { }` block); no shared root test config beyond `allprojects { }` group/version |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| REFACTOR-07 (value-vs-value pass) | Two files of one package declaring the same top-level property name: exactly one located `MEMBER_NAME_COLLISION` (`property`) diagnostic, both properties stay split | unit (hand-built-fixture) | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ❌ Wave 0 — new test required, see Pitfall 1 |
| REFACTOR-07 (erasure-clash, ownership-backfill, method-migration, value-migration passes) | Byte-identical `MappedUnit`/`Scala3ObjectDef` output before/after decomposition, across every existing collision/merge/no-op shape | integration (hand-built-fixture, existing suite) | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ✅ (13 of 14 existing tests; see Existing Test Coverage) |
| REFACTOR-07 (all passes) | Downstream real-`kotlinc`/real-`scalac` pipelines see no observable change | integration/acceptance | `./gradlew :kettle-compiler-plugin:test --rerun` and `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate per extracted helper, per `kettle-gradle-build-hygiene`'s "compile per step" discipline — this is the step that will surface a mistaken top-level/`private`-modifier extraction immediately, see "Nested-Function Constraint").
- **Per plan close:** `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun`, plus the full `:kettle-mapper:test --rerun` once at the end of the extraction plans.
- **Phase gate:** the fresh two-detached-worktree, 6-module before/after diff (same protocol Phase 115/116 each used — see `kettle-gradle-build-hygiene`'s "For a phase-wide before/after proof" section), byte-identical apart from the one new Pitfall-1 pin (plus its positive control, if added), before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] One new `@Test` in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` — covers REFACTOR-07's value-vs-value collision pass (Pitfall 1), written and confirmed GREEN on the unmodified code before extracting `refuseValueValueCollisions`.

## Open Questions

1. **Exact plan count/grouping for the 5-pass extraction.**
   - What we know: the scope is small enough (~130 lines, 5 passes, 1 cross-pass data dependency) to plausibly fit in fewer plans than Phase 115 (5 plans) or Phase 116 (6 plans).
   - What's unclear: whether the planner wants one pin-plus-two-passes plan followed by a three-passes plan (this research's illustrative 3-plan split above), or a different grouping (for example, all 5 passes in one plan after the pin, given the small size and the absence of any other hazard).
   - Recommendation: state the chosen plan count and grouping explicitly in the plan, as Phase 115/116 each did for their own larger splits.

2. **Should the 5 new local functions be declared inside `resolveNameCollision`'s body at the top (before any code that calls them) or interleaved with the orchestration code they replace, in original source order?**
   - What we know: either is zero-behavior-change; Kotlin allows a local function to be declared anywhere in its enclosing block as long as it is declared before its first *call* (not necessarily contiguous with that call).
   - What's unclear: which reads more naturally — this research found no existing local-function-ordering convention elsewhere in this exact file to follow (the existing `isFacadeUnit`/`objectDefAt`/`updateFacade`/`resolveNameCollision`/`resolveCollisionsInPackage` sequence in `mergeCrossFileToplevelCollisions`'s own body does declare each helper immediately before the code that first uses it, which is a mild precedent for the "declare each helper just before its own call" style, but not a hard rule).
   - Recommendation: declare each of the 5 helpers immediately above the point in `resolveNameCollision`'s orchestration where it is called, matching the one precedent found in this same file; state the choice if the plan diverges.

## Sources

### Primary (HIGH confidence — direct source read against current HEAD)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` (full file read, all 491 lines, at HEAD `f2c8706a`) — exact nesting structure, `resolveNameCollision`'s full body, all 5 pass boundaries, the `FacadeRef` local-class constraint, the `valueRef` cross-pass dependency, the line-131 destructured-`name` shadow.
- `kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt` (full file read) — confirmed `assume(pred: Boolean)`/`abort(): Nothing` both declare `context(_: BreakContext)`, and `breakable`'s own signature (`op: context(BreakContext) () -> Unit`) is exactly the lambda `resolveNameCollision`'s body already is, which is why no new helper needs its own `context(...)` header.
- `.planning/research/v2.10-cleanup-audit.md §1.7` — the original seeding citation, re-verified exact against the current file rather than trusted blindly (confirmed zero drift since the 2026-11-04 audit).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` (full file read, all 431 lines) — confirmed the existing 14-test coverage map and the Pitfall-1 gap, via a repo-wide grep for the pass's own diagnostic string that matched only the production file.
- `.planning/phases/115-functionmapping-kt-decomposition/115-RESEARCH.md`, `115-01..05-{PLAN,SUMMARY}.md`; `.planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-RESEARCH.md`, `116-01..06-{PLAN,SUMMARY}.md` — the two directly comparable, freshly-closed sibling phases' established process, plan-granularity precedent, module dependency graph, and before/after gate protocol, directly reused here.
- `build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts` (grepped fresh, today) — re-confirmed the downstream module dependency graph is unchanged since Phase 115/116.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 114-118 sections), `.planning/STATE.md` (grepped for Phase 116/117 status) — scope, success criteria, confirmation the phase has not started.
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`, `.claude/skills/kettle-toplevel-name-collisions/SKILL.md` (read in full) — before/after gate protocol, idiom conventions, the project's own description of this exact merge pass's purpose and residual-diagnostic conventions, tripwire-pin discipline for an untested path.

### Secondary (MEDIUM confidence)
None — no WebSearch or Context7 lookups were needed or performed; this phase is a pure internal refactor with no external library surface, identical in kind to Phase 115/116.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Exact function/pass structure, all 5 helper passes' line ranges, the `valueRef` dependency, the local-class/nested-function constraint: HIGH — verified by direct full-file read against current HEAD and by reading `Nullable.kt`'s own context-parameter declarations line by line.
- Absence of a non-local-return hazard: HIGH — `resolveNameCollision` has no `return` statement at all (it relies on `abort()`'s thrown `Break`, caught by the enclosing `breakable`), so there is no analogue of Phase 115's Pitfall 1.
- Test-coverage gap (Pitfall 1): HIGH — confirmed by a repo-wide grep for the exact diagnostic string across every module's test sources, not just `kettle-mapper`'s.
- Module dependency graph: HIGH — re-confirmed via fresh grep across every `build.gradle.kts`, identical to Phase 115's and Phase 116's own findings.
- Baseline test counts: MEDIUM — carried forward from Phase 116's own closing-gate evidence (same-day, same HEAD lineage), not independently re-run by this research pass; re-measure fresh per the two-detached-worktree protocol before relying on them as this phase's own gate baseline.

**Research date:** 2026-11-05
**Valid until:** Effectively indefinite for the structural findings (a point-in-time snapshot of an unchanging file, not a moving external dependency) — re-verify exact line numbers with a fresh read if any other phase or concurrent session touches `ModuleMapping.kt` before this phase's plan is executed. The fresh test-count baseline above is valid only as of HEAD `f2c8706a`-adjacent commits; re-measure before relying on it as a gate baseline.
