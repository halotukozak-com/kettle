# Phase 129: RuntimeBackingPass.kt Decomposition - Research

**Researched:** 2026-11-06
**Domain:** Kotlin internal refactor (large-function decomposition, zero behavior change) inside Kettle's
`kettle-tasty-emitter` runtime-backing engine
**Confidence:** HIGH (every finding below is measured directly against the current HEAD source tree and
this repo's own git history, not training-data knowledge)

## Summary

`RuntimeBackingPass.kt` at current HEAD is **unchanged in shape from the roadmap's own citation**: `run()`
is still exactly 385 lines (the whole file is 385 lines, package line through closing brace), the
sealed-type dispatch is still a single exhaustive `when (spec) { is X -> ... }`, and the deepest
control-flow nesting is still 10 levels below `run()`'s own body (`for`/`try`/`else`/`when`/branch/`when`/
`Backed`/`for`/`if`/`if`). **One figure has drifted: the sealed interface `RuntimeBackingSpec` now has 12
direct implementors, not 11**, and `run()`'s `when (spec)` has exactly 12 branches, one per implementor,
with no `else`. The concurrent-session ASM-wrapper migration (`f06e4903`) and the later `Name`→
`NonEmptyString` rename (`c1e9163e`) both touched this file's imports/field types but did not change its
branch count, line count, or nesting shape — confirmed by `git log` on the file and by the fact that no
earlier v0.20 phase (123-128) performed any decomposition work on it (two phases' `deferred-items.md` only
*mention* it as a future, not-yet-started target).

Every one of the 12 branches follows the same two-step shape: resolve a host class file, call one
`XxxRuntimeBacking.apply(...)` function, then `when (result) { is Backed -> write bytes + record;
is Skipped -> record reason }`. This repeated shape is itself a secondary duplication opportunity, but the
phase's own success criteria only require per-branch extraction, not a further "apply-and-record" merge —
treat a shared result-handling helper as an optional stretch goal, not a requirement, since the dominant
in-repo precedent (Phase 115/116/117) is "one named private function per branch of the switch", not
"one shared dispatcher across all branches".

**Primary recommendation:** Re-measure `385`/`12`/`10` fresh at plan-phase kickoff (trivial: `wc -l` +
`grep -c "is RuntimeBackingSpec\."`), then extract each of the 12 `when (spec)` branches into its own
private member function of `object RuntimeBackingPass`, named after the sealed subtype it handles (e.g.
`applyCaseClass`, `applyEnumClass`, `applyModuleFacade`), declared immediately after `run()` in branch
order, each taking the branch's own `spec` subtype plus whatever of `rootDir`/`rootClassFile` it needs plus
the three mutable accumulator lists (`backedFiles`, `skippedReasons`, `verifiedMembers`) it mutates — a
verbatim body move, zero logic change, matching this project's own `kotlin-extract-helper-zero-behavior-
change` skill and its own `FunctionMapping.kt`/`ClassDefMapping.kt`/`ModuleMapping.kt` precedent.

## Current State of RuntimeBackingPass.kt (measured fresh, not trusted from the roadmap)

| Property | Roadmap citation | Measured at HEAD (2026-11-06) | Drift? |
|---|---|---|---|
| File/`run()` line count | 385 | 385 (`wc -l` on the whole file; `run()` spans lines 27-384 of a 385-line file) | None |
| Sealed-subtype branch count | 11 | **12** (`grep -c "is RuntimeBackingSpec\."` → 12; `RuntimeBackingSpec.kt` declares exactly 12 direct `: RuntimeBackingSpec` implementors) | **Drifted: +1** |
| Deepest nesting below `run()`'s own body | 10 levels | 10 levels (`for(sidecar)` → `try` → `else`-of-if → `when(spec)` → `is ModuleFacade` branch body → `when(result)` → `is Backed` body → `for(parent)` → `if(Files.exists)` → `if(patch is Patched)`) | None |
| `when (spec)` exhaustiveness | — | Exhaustive, no `else` branch (confirmed: the `when` closes immediately after the 12th `is ModuleFacade ->` arm) | n/a |

**The 12 direct implementors of `sealed interface RuntimeBackingSpec`** (`kettle-tasty-emitter/src/main/
kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:64` declares the interface; lines 74-194 declare
the 12 `data class`es, each ending `) : RuntimeBackingSpec`):

1. `CaseClass`
2. `EnumClass`
3. `ModuleFacade`
4. `PlainAccessors`
5. `DefaultForward`
6. `OperatorAliasRoot`
7. `CtorDefaultForward`
8. `SuspendForward`
9. `ValueClass`
10. `DirectBoxBridgeRoot`
11. `ValueClassMemberBridgeRoot`
12. `ValueClassErasureBridge`

All 12 appear as `is RuntimeBackingSpec.<Name> ->` arms in `run()`'s `when (spec)`, in exactly that order
(lines 55/89/112/143/164/188/212/232/251/284/305/328 of the current file).

**No earlier phase has touched this file's structure.** `git log --oneline -- .../RuntimeBackingPass.kt`
shows the file's real content-changing history ends at `c1e9163e` (the repo-wide `Name`→`NonEmptyString`
rename) and `f06e4903` (the ASM-wrapper migration) — both mechanical, field-type-only edits, confirmed by
the file's line count being unchanged (385 both before and after per the roadmap's own citation). A grep
across `.planning/phases/` finds only forward-looking mentions (Phase 125's and 128's own
`deferred-items.md` note this file as "whoever next touches these files", i.e. Phase 129 itself) — nothing
has pre-empted this phase's scope.

## Per-Branch Complexity (measured)

| Branch (sealed subtype) | Lines (current file) | Approx. own-body depth below `when(spec)` | Shape |
|---|---|---|---|
| `CaseClass` | 55-87 (33) | 4 (nested `when(result)`'s own `is Backed` writes 2 files + a `requireNotNull`) | apply → Backed/Skipped, writes root+module |
| `PlainAccessors` | 89-110 (22) | 3 | apply → Backed/Skipped, writes root only |
| `DefaultForward` | 112-141 (30, mostly a 7-line comment) | 3 | apply → Backed/Skipped, writes root, extra `skippedReasons += result.value.skipped` |
| `OperatorAliasRoot` | 143-162 (20) | 3 | apply → Backed/Skipped, writes root |
| `DirectBoxBridgeRoot` | 164-186 (23) | 3 | apply → Backed/Skipped, writes root (no host-bytes lambda arg, unlike CaseClass/PlainAccessors/DefaultForward) |
| `CtorDefaultForward` | 188-210 (23) | 3 | apply → Backed/Skipped, writes root |
| `EnumClass` | 212-230 (19) | 4 | apply → Backed/Skipped, writes root+module, `requireNotNull` |
| `SuspendForward` | 232-249 (18) | 3 | **different shape**: no `apply`/`Backed`/`Skipped` — a `for (forwarder in spec.suspendForwarders)` loop calling `SuspendRuntimeBacking.verify`, writes nothing, only appends to `verifiedMembers`/`skippedReasons` |
| `ValueClass` | 251-282 (32) | 5 (own extra `if (!Files.exists(moduleClassFile))` guard before the apply/Backed/Skipped shape) | apply → Backed/Skipped, writes module only, `requireNotNull` + file-exists guard unique to this branch |
| `ValueClassMemberBridgeRoot` | 284-303 (20) | 3 | apply → Backed/Skipped, writes root |
| `ValueClassErasureBridge` | 305-326 (22) | 3 | apply → Backed/Skipped, writes root |
| `ModuleFacade` | 328-375 (48, the largest) | **7** (own extra `for (parent in supertypes.distinct())` → `if (Files.exists)` → `if (patch is Patched)` after the Backed arm) | apply → Backed/Skipped, writes module, plus a `PermittedSubclasses` patch loop over supertypes — the deepest and longest branch in the file |

No branch is a true one-liner; the shortest (`SuspendForward`, 18 lines) is still a `for` loop with a
`when`. Every branch is a reasonable extraction candidate; none should be left inline.

## Shared State / Closures (what each extracted function needs)

`run()`'s body declares these locals before the `for (sidecar in sidecars)` loop, all of which the when-
branches read or mutate:

| Local | Type | Read by | Mutated by |
|---|---|---|---|
| `backedFiles` | `MutableList<Path>` | — | **All 12 branches** (every `Backed` arm appends to it) |
| `skippedReasons` | `MutableList<String>` | — | **All 12 branches** (every branch's `Skipped` arm, plus several `Backed` arms' own `result.value.skipped*` lines, plus the pre-`when` missing-root-class-file guard) |
| `verifiedMembers` | `MutableList<String>` | — | **Only `SuspendForward`** |
| `rootDir` | `Path` (the `run(rootDir: Path)` parameter) | **All 12 branches** resolve at least one `rootDir.resolve(...)` path inside their own body (module class file, parent/supertype class file, or the host-bytes lambda) | — |
| `rootClassFile` | `Path` (`rootDir.resolve(spec.rootInternalName + ".class")`, computed once per sidecar before the `when`) | Every branch **except `ModuleFacade`** and **except `ValueClass`** (which uses `moduleClassFile` instead) | — |
| `spec` | the matched `RuntimeBackingSpec` subtype (smart-cast per branch by the `when`) | All 12 | — |

**Design implication for extracted functions:** each extracted function needs, at minimum, `spec: Runtime-
BackingSpec.<Variant>` (the already-smart-cast subtype) and `rootDir: Path`. Every branch except
`ModuleFacade`/`ValueClass` also wants `rootClassFile: Path` passed straight through (it is already computed
once per sidecar above the `when`, so each branch should keep receiving it as a parameter rather than
recomputing `rootDir.resolve(spec.rootInternalName + ".class")` a second time — recomputing it would be a
needless behavior-preserving-but-redundant change and would drop the one-time-computation property the
current code has). All branches need `backedFiles`/`skippedReasons` (pass both to every function, even the
few that only touch one, for signature uniformity — `SuspendForward` is the only branch that also needs
`verifiedMembers`).

Zero-behavior-change route for the mutation: since `MutableList` is passed by reference in Kotlin, passing
`backedFiles: MutableList<Path>` etc. as ordinary parameters and calling `.add(...)` on them inside the
extracted function mutates the exact same list `run()` already owns — this is a verbatim-body move with
only the enclosing function's name and parameter list changed, not a redesign into return values. This
matches the `kotlin-extract-helper-zero-behavior-change` skill's explicit instruction: "Move each block
verbatim; re-indentation is the only allowed change."

An alternative (each function returns a small result value that `run()` then folds into the three lists)
is more idiomatic but is a bigger diff against the "verbatim move" discipline this milestone has used in
every prior phase (115-128) and raises the risk of a real behavior change (e.g. forgetting the `Skipped`
arm's side-specific reason text). **Recommend the mutable-list-parameter route** as the lower-risk, more
literally verbatim option; note the alternative as a discretionary, not required, stretch.

## Existing Precedent for "N branches → N named functions"

The closest and most directly applicable precedent in this codebase is **not** a sealed-`when` dispatch
being split one-arm-per-function (no prior v0.19/v0.20 phase decomposed an exhaustive `when` over a sealed
type into named functions) — it is the **sequential-pipeline decomposition** shape used by Phase 115
(`FunctionMapping.kt`), Phase 116 (`ClassDefMapping.kt`), and Phase 117 (`ModuleMapping.kt`), which is the
pattern this milestone has used every time a single oversized function needed splitting into several named
pieces:

- **Naming:** each extracted function is a `private fun` named for exactly what it does, verb-first
  (`refuseUnsupportedShapes`, `erasePrimarySignature`, `computeDirectResultBridges`, `buildPrimaryDefDef`,
  `synthesizeDefaultOverloads`, in `FunctionMapping.kt`; `synthesizeCtorDefaultOverloads` in
  `ClassDefMapping.kt`; `keptMovingMethods` in `ModuleMapping.kt`). Applied to Phase 129: name each function
  for the branch it backs, e.g. `applyCaseClass`, `applyPlainAccessors`, `applyDefaultForward`,
  `applyOperatorAliasRoot`, `applyDirectBoxBridgeRoot`, `applyCtorDefaultForward`, `applyEnumClass`,
  `applySuspendForward`, `applyValueClass`, `applyValueClassMemberBridgeRoot`, `applyValueClassErasureBridge`,
  `applyModuleFacade` — a consistent `apply<Variant>` verb matching the existing `XxxRuntimeBacking.apply(...)`
  calls each branch already makes internally, so the new function name and the thing it calls read
  consistently.
- **Placement:** `FunctionMapping.kt` places `internal fun KFunctionDecl.toScala3(...)` (the original,
  now-shortened entry point) **first** in the file (line 54), then every extracted `private fun` **after
  it, in the order the entry point calls them** (lines 110, 180, 325, 357, 422, 485, 593, 633) — confirmed
  by grepping the live file. `ModuleMapping.kt`'s `keptMovingMethods` (Phase 126) is the one exception: it
  is a **local** function nested inside `resolveNameCollision`'s own body, because it closes over a locally-
  declared `data class FacadeRef` that a top-level function cannot name. **RuntimeBackingPass.kt has no such
  local type** — `RuntimeBackingSpec` and `BackingResult` are both declared in other files — so the
  top-level-after-the-caller placement (the dominant precedent, not the one exception) applies here: declare
  all 12 new functions as **private member functions of `object RuntimeBackingPass`**, placed after `run()`,
  in the same order as the `when (spec)` branches they replace.
- **Signature style:** `FunctionMapping.kt`'s helpers are extension functions on the receiver the *original*
  function was itself an extension of (`KFunctionDecl`), because `toScala3` was `internal fun
  KFunctionDecl.toScala3(...)`. `RuntimeBackingPass.run()` is a plain member function of an `object`, not an
  extension function, so its extracted helpers should be plain private member functions of the same object
  (not extension functions on `RuntimeBackingSpec.<Variant>`) — matching the kind of function being split,
  not forcing an extension-function shape that the original code never had.
- **Verification discipline:** every one of 115/116/117's summaries records a `verify_verbatim_move.py
  <pre-phase-ref> <file> <start-marker> <end-marker>` proof per moved block (script at
  `.claude/skills/kotlin-extract-helper-zero-behavior-change/scripts/verify_verbatim_move.py`), plus a grep
  for `(private|internal|public) fun <helper>` confirming each new name appears exactly once. Apply the same
  proof per branch here (12 separate verbatim-move proofs, or one proof per plan/wave if branches are grouped).

## Don't Hand-Roll / Anti-Patterns to Avoid

| Problem | Don't | Do instead |
|---|---|---|
| Recomputing `rootDir.resolve(spec.rootInternalName + ".class")` inside each extracted function | A second, independent resolve call per function | Keep `rootClassFile` as a parameter computed once, exactly as `run()` already does, and pass it through unchanged |
| Merging all 12 branches' repeated `when (result) { is Backed -> ...; is Skipped -> ... }` shape into one generic dispatcher as part of *this* phase | Redesigning the Backed/Skipped handling into a shared higher-order helper in the same change that does the required per-branch split | Treat that merge as a separate, optional follow-up (it changes more than extraction alone and risks conflating two kinds of behavior-preserving change in one diff) — the phase's own success criteria only ask for "each branch's logic lives in its own named function", not for eliminating the repeated shape across branches |
| Returning a new result type from each extracted function to avoid mutable-list parameters | A larger redesign that is harder to prove byte-identical by verbatim-move tooling | Pass `backedFiles`/`skippedReasons`(/`verifiedMembers`) as `MutableList` parameters and mutate in place, matching the project's own "verbatim move" discipline |
| Widening `RuntimeBackingSpec`'s nested `data class`es' visibility to let extracted functions live in a different file | Splitting `RuntimeBackingPass.kt` into multiple files as part of this phase | Keep all 12 new functions in the same file as `run()` — nothing in this phase's scope calls for a file split (unlike Phase 118's `ClassDefMapping.kt` file split, which was its own separate, later phase after 116's decomposition) |

## Common Pitfalls

### Pitfall 1: Trusting the roadmap's "11 branches" figure
**What goes wrong:** Planning for 11 extracted functions when 12 actually exist, silently dropping
`ValueClassErasureBridge` (or any other branch) from the plan's own success-criteria checklist.
**Why it happens:** The roadmap's own branch count was measured before the ASM-wrapper migration and never
re-measured since, even though the roadmap's own warning says to re-measure.
**How to avoid:** State "12" explicitly in the plan's own success criteria, matching the measured
`RuntimeBackingSpec.kt` implementor count, and list all 12 names so none is silently skipped.
**Warning signs:** A plan's task list with fewer than 12 named extraction tasks (or sub-bullets) for this
file.

### Pitfall 2: Treating `SuspendForward` like the other 11 branches
**What goes wrong:** Assuming every branch follows the `apply(...)` → `when (result) { Backed/Skipped }`
shape and writing a generic extraction template that doesn't fit `SuspendForward`'s `for`-loop-over-
`verify()` shape, producing a function that compiles but silently drops the loop or the `verifiedMembers`
accumulation.
**Why it happens:** 11 of 12 branches share one shape; `SuspendForward` is the one structural outlier (it
never calls `Files.write`, only `SuspendRuntimeBacking.verify`).
**How to avoid:** Extract `SuspendForward` as its own, differently-shaped function (`applySuspendForward`
loops and verifies, no `Backed`/`Skipped` branch, no `backedFiles` mutation) — do not force it into the
template the other 11 share.
**Warning signs:** A plan that describes "extract the apply/Backed/Skipped pattern into a shared template"
without a carve-out for `SuspendForward`.

### Pitfall 3: Missing `ModuleFacade`'s extra `PermittedSubclasses` patch loop
**What goes wrong:** Extracting only the `apply(...)`/`Backed`/`Skipped` part of the `ModuleFacade` branch
and leaving the trailing `for (parent in supertypes.distinct())` loop (lines ~354-368, the branch's own
`PermittedSubclasses` patch, its own deepest nesting in the whole file) inline in `run()`, defeating
Criterion 1 ("no inline branch logic for any... case").
**Why it happens:** The `PermittedSubclasses` loop is visually separated from the `Backed`/`Skipped` match
by a multi-line comment, making it easy to read as a separate concern rather than part of the same branch.
**How to avoid:** Extract the entire `is ModuleFacade ->` arm (lines 328-375) as one function, including the
supertype loop.
**Warning signs:** `run()`'s post-extraction body still containing a `for (parent in ...)` or any reference
to `ClassFileEditor.addPermittedSubclass`.

### Pitfall 4: Scope creep into the deferred `URLClassLoader`/DEDUP-04 sites in `RuntimeBackingPassTest.kt`
**What goes wrong:** Touching `RuntimeBackingPassTest.kt`'s 3 `URLClassLoader(` construction sites (lines
555, 710, 1043 per `.planning/phases/123-.../deferred-items.md`) while working in this area, conflating an
already-deferred, unrelated requirement (DEDUP-04) with this phase's DECOMP-01 scope.
**Why it happens:** The test file sits right next to the file being decomposed and the deferred item is easy
to rediscover mid-phase.
**How to avoid:** Leave `RuntimeBackingPassTest.kt`'s `URLClassLoader` sites untouched; they are intentionally
out of scope (blocked by the same concurrent ASM-migration directory exclusion that originally deferred
DECOMP-01, now a stale blocker for DEDUP-04 specifically, not for this phase).
**Warning signs:** A diff touching `RuntimeBackingPassTest.kt` for any reason other than adding/adjusting
test coverage directly tied to the decomposition itself.

## Code Examples

### The repeated per-branch shape (verbatim from current HEAD, `OperatorAliasRoot` as a representative
"typical" branch — source: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/
RuntimeBackingPass.kt:143-162`)
```kotlin
is RuntimeBackingSpec.OperatorAliasRoot -> {
    when (
        val result = OperatorAliasRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))
    ) {
        is BackingResult.Backed -> {
            Files.write(rootClassFile, result.value.rootBytes)
            backedFiles.add(rootClassFile)
            skippedReasons += result.value.skipped
        }

        is BackingResult.Skipped -> {
            skippedReasons += result.reason
        }
    }
}
```
Recommended extraction shape (illustrative, not literal — the real body moves verbatim):
```kotlin
private fun applyOperatorAliasRoot(
    spec: RuntimeBackingSpec.OperatorAliasRoot,
    rootClassFile: Path,
    backedFiles: MutableList<Path>,
    skippedReasons: MutableList<String>,
) {
    when (val result = OperatorAliasRuntimeBacking.apply(spec, Files.readAllBytes(rootClassFile))) {
        is BackingResult.Backed -> {
            Files.write(rootClassFile, result.value.rootBytes)
            backedFiles.add(rootClassFile)
            skippedReasons += result.value.skipped
        }

        is BackingResult.Skipped -> {
            skippedReasons += result.reason
        }
    }
}
```
`run()`'s own `when (spec)` arm then shrinks to `is RuntimeBackingSpec.OperatorAliasRoot -> applyOperatorAliasRoot(spec, rootClassFile, backedFiles, skippedReasons)`.

### Existing in-repo decomposition precedent (source: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/
FunctionMapping.kt`, confirmed live at HEAD)
```kotlin
internal fun KFunctionDecl.toScala3(...): Scala3DefDef { /* short, calls the helpers below */ }

private fun KFunctionDecl.refuseUnsupportedShapes(...): List<Scala3TypeParam> { ... }
private fun KFunctionDecl.erasePrimarySignature(...): ErasedPrimarySignature { ... }
private fun KFunctionDecl.computeDirectResultBridges(): DirectResultBridges { ... }
// ... 5 more, each declared after the entry point, in call order
```

## Test Coverage (which tests exercise `run()`'s dispatch today)

`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` has **16 `@Test`
methods** and is the only test file that calls `RuntimeBackingPass.run(...)` directly. It directly pins
only **4 of the 12 branches**:

| Branch pinned directly | Representative test(s) |
|---|---|
| `CaseClass` | `run backs the root and module class files and deletes the sidecar`, `running twice leaves both class files byte-identical`, `two nested-case-class sidecars...` |
| `EnumClass` | `an ENUM-kind sidecar backs both the root and module class files` |
| `ModuleFacade` | `a MODULE_FACADE sidecar produces a real module class file...`, `...whose host is missing...`, `a MODULE_FACADE implementing a JVM-sealed interface is added to its PermittedSubclasses` |
| `PlainAccessors` | the 7 "accessor"/"bridge" tests (lines 729-1053: final-bridge inheritance, non-final inherited method, private final inherited method, several-accessors, mutable bridged property, unreadable superclass) |

Plus 2 tests that exercise the pre-`when` shared logic, not any specific branch: `a missing root class file
is reported skipped...` and `run on a nonexistent directory returns an empty report...`.

**The other 8 branches (`DefaultForward`, `OperatorAliasRoot`, `DirectBoxBridgeRoot`, `CtorDefaultForward`,
`SuspendForward`, `ValueClass`, `DirectBoxBridgeRoot`, `ValueClassMemberBridgeRoot`,
`ValueClassErasureBridge`) have no direct pin in this file** — they are exercised only indirectly, through
full end-to-end derivation suites elsewhere that produce real `.kettle-backing` sidecars of those kinds
(e.g. `ClassMemberSuspendRuntimeBackingTest.kt`, `ValueClassMemberBridgeRuntimeBackingTest.kt`,
`ArrowModuleCompileSmokeTest.kt`, `DefaultArgumentAcceptanceTest.kt`, and the various `OperatorAlias`/
`ValueClass` runtime-backing spec tests cited in `STATE.md`'s own history — these test the `XxxRuntimeBacking
.apply(...)` functions themselves, not `RuntimeBackingPass.run()`'s dispatch around them). This means the
**targeted** `--tests 'RuntimeBackingPassTest'` run alone is NOT sufficient to prove all 12 branches are
behavior-preserved — the phase's own gate must run the full `kettle-tasty-emitter:test` suite (not only this
one class) plus the downstream closure, matching this project's own "fresh verification runs" discipline.
`RuntimeBackingPassTest.kt` also carries 3 deferred `URLClassLoader(` sites (DEDUP-04, lines 555/710/1043)
that are explicitly out of scope — do not touch them (see Pitfall 4).

## Downstream-Dependent-Module Closure (re-derived fresh from `project(":...")`)

`kettle-tasty-emitter` has exactly 2 direct dependents: `kettle-consumer` and `kettle-testkit`. Those two
have 4 further dependents between them (`kettle-compiler-plugin` depends on both; `kettle-coroutines-runtime`
and `kettle-gradle-plugin` depend on `kettle-testkit`). None of those 4 has any further dependent (`grep -rl
'project(":kettle-compiler-plugin")'`/`kettle-coroutines-runtime`/`kettle-gradle-plugin` across every
`build.gradle.kts` returns empty) — the closure is a leaf set. **Full gate module set: 6 modules** —
`kettle-tasty-emitter` (touched) + `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`,
`kettle-coroutines-runtime`, `kettle-gradle-plugin` (downstream closure). Re-confirm this with the same grep
at plan/gate time, per every prior v0.20 phase's own precedent — dependency declarations can shift between
phases.

## Scala Leg

Confirmed single-leg: `gradle.properties` sets `kettleScalaLtsVersion=3.9.0` and
`kettleScalaLatestVersion=3.9.0` (both equal since commit `8c34f2c8`, 2026-10-02, per the
`kettle-gradle-build-hygiene` skill's own note) — run only the default leg, no `-PscalaTestVersion` override
needed.

## State of the Art / What Changed Since the Roadmap Was Written

| Old assumption (roadmap, written before the ASM migration landed) | Current measured reality | Impact |
|---|---|---|
| 11 sealed-subtype branches | 12 (one more: confirm which was undercounted originally — likely `ValueClassErasureBridge` or `DirectBoxBridgeRoot`, both added across earlier v1.x/v2.x phases per `git log`'s `62.1`/`62.2`/`84-02` commit tags) | Plan's own success-criteria list and task count must say 12, not 11 |
| 385-line, 10-nesting-level `run()` | Unchanged: 385 lines, 10 levels | No impact — the roadmap's warning to re-measure was prudent but this figure held |
| Concurrent ASM-wrapper migration "may have partially decomposed it" | It did not — `f06e4903`/`c1e9163e` only changed field types (`String`→`Name`→`NonEmptyString`) and import paths, confirmed by identical line count | No impact on this phase's scope |

## Open Questions

1. **Should the repeated `apply(...)`/`Backed`/`Skipped` shape be further merged into one shared helper
   across all 11 "normal" branches, beyond the required one-function-per-branch split?**
   - What we know: 11 of 12 branches share an identical two-step shape; only `SuspendForward` differs.
   - What's unclear: whether a further merge is in scope — the roadmap's success criteria only require
     "each branch's logic lives in its own named function", which per-branch extraction alone satisfies.
   - Recommendation: do the required per-branch split first; treat any further merge as an optional,
     separately-proposed follow-up (record in `deferred-items.md` if raised and not taken), per Phase 126/
     127/128's own precedent of flagging, not chasing, every adjacent duplication found mid-phase.

2. **Exact extracted-function names for the 12 branches.**
   - What we know: the `apply<Variant>` naming convention (verb-first, matching the `XxxRuntimeBacking.apply`
     call each branch already makes) is consistent and readable.
   - What's unclear: whether the planner prefers a shorter prefix (e.g. `backCaseClass` matching the file's
     own "backing" vocabulary) over `applyCaseClass`.
   - Recommendation: either is defensible; pick one prefix and apply it uniformly across all 12 — do not mix
     `apply*`/`back*`/`handle*` across branches.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), via Gradle `test` task |
| Config file | each module's own `build.gradle.kts` (`useJUnitPlatform()`); no central JUnit config file |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` |
| Full suite command | `./gradlew :kettle-tasty-emitter:test --rerun` (then the 5-module downstream closure, one `test --rerun` per module, per the gate protocol below) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| DECOMP-01 (branch 1-4 direct) | `run()` dispatch for `CaseClass`/`EnumClass`/`ModuleFacade`/`PlainAccessors` unchanged after extraction | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` | ✅ |
| DECOMP-01 (branches 5-12, indirect) | `run()` dispatch for the other 8 branches unchanged after extraction | integration (via full-module + downstream suites) | `./gradlew :kettle-tasty-emitter:test --rerun` plus the 5-module downstream closure's own `test --rerun` | ✅ (spread across many existing test files, no single targeted glob covers all 8) |
| DECOMP-01 (nesting depth) | No function in the file exceeds a reasonable nesting depth | manual/grep-based (count max indent in the file, confirm ≤ roughly 5 levels post-extraction) | n/a — a structural grep/`awk` check, not a JUnit test | n/a |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` (fast, pins the 4 directly-covered branches) plus a `verify_verbatim_move.py` proof for each moved branch body.
- **Per wave merge:** `./gradlew :kettle-tasty-emitter:test --rerun` (full module, catches the 8 indirectly-covered branches via their own home test files).
- **Phase gate:** two-detached-worktree before/after proof across all 6 closure modules (`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`), per-testcase diff, matching Phase 126/127/128's own gate protocol exactly (including the `~/.kettle/consumer-cache` shared-cache caveat — run the two trees sequentially, never in parallel).

### Wave 0 Gaps
None — `RuntimeBackingPassTest.kt` already exists and exercises 4 of the 12 branches directly; the
remaining 8 are already covered by pre-existing test files elsewhere in the suite (see Test Coverage
section above). No new test framework or fixture is needed before implementation; a before/after
verbatim-move proof is the phase's own primary evidence, not a new permanent test.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DECOMP-01 | `RuntimeBackingPass.kt`'s 385-line, 10-nesting-level `run()` (now measured as 12 sealed-subtype branches, not 11) decomposed into one named private function per branch, zero behavior change | This document's "Current State" section gives the corrected 12-branch count and confirms the 385-line/10-nesting-level figures still hold; "Per-Branch Complexity" and "Shared State/Closures" give exact per-branch signatures; "Existing Precedent" gives the naming/placement convention to follow; "Test Coverage" and "Downstream-Dependent-Module Closure" give the exact gate scope needed to prove Success Criterion 3 |
</phase_requirements>

## Sources

### Primary (HIGH confidence — all measured directly against this repo's own files/git history)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` (read in full at HEAD, 385 lines)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (grepped for `: RuntimeBackingSpec` implementors, confirmed 12)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` (grepped for `@Test`/`fun` names, confirmed 16 tests, 4 branches directly pinned)
- `git log --oneline -- .../RuntimeBackingPass.kt` (confirmed the ASM migration and rename commits did not change line count or branch count)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` (grepped for `private fun`, confirmed the naming/placement precedent)
- `.planning/ROADMAP.md` Phase 126/127/128/129/130 sections (gate protocol, module closure, requirement history)
- `.planning/REQUIREMENTS.md` (DECOMP-01 entry, traceability table)
- `.planning/STATE.md` Current Position + Phase 126-128 session history (precedent conventions, `~/.kettle/consumer-cache` caveat, two-detached-worktree gate protocol)
- `gradle.properties` (confirmed single-leg Scala 3.9.0/3.9.0)
- `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md`, `kettle-gradle-build-hygiene/SKILL.md`, `kotlin-invariant-sealed-hierarchy/SKILL.md`, `kettle-code-comment-hygiene/SKILL.md` (project-specific technique and gate conventions)
- `grep -rl 'project(":...")'` across every `build.gradle.kts` (downstream closure, re-derived fresh)
- `.planning/phases/123-.../deferred-items.md`, `125-.../deferred-items.md`, `128-.../128-04-SUMMARY.md` (confirmed no earlier phase touched this file's structure; confirmed the deferred DEDUP-04 `URLClassLoader` sites in `RuntimeBackingPassTest.kt` are out of this phase's scope)

No Context7/WebSearch/WebFetch sources were used — this is a pure internal-codebase refactor with no
external library surface, matching this milestone's own established precedent (v0.19/v0.20 phases use
targeted measurement, not domain research, per `REQUIREMENTS.md`'s "Out of Scope" table).

## Metadata

**Confidence breakdown:**
- Current-state measurements (line/branch/nesting counts): HIGH — read directly from the file and confirmed with `wc -l`/`grep -c`/indentation measurement, not trusted from the roadmap
- Extraction technique/naming/placement precedent: HIGH — confirmed by reading the live, already-shipped `FunctionMapping.kt`/`ClassDefMapping.kt`/`ModuleMapping.kt` decompositions, not inferred
- Test coverage mapping: HIGH — confirmed by reading `RuntimeBackingPassTest.kt`'s test names and cross-referencing which branch each test's own sidecar kind exercises
- Downstream module closure: HIGH — confirmed by a fresh `grep -rl 'project(":...")'` across every `build.gradle.kts`, re-derived rather than copied from a prior phase's figure

**Research date:** 2026-11-06
**Valid until:** This is a snapshot of a file this phase itself will immediately rewrite; valid only until
the first extraction commit lands. Re-measure line/branch counts again at the start of the plan-phase step
if any time passes between this research and plan creation.
