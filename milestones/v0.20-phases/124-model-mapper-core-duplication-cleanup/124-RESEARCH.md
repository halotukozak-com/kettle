# Phase 124: Model & Mapper Core Duplication Cleanup - Research

**Researched:** 2026-11-05
**Domain:** Internal Kotlin refactor (zero-behavior-change deduplication) across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`
**Confidence:** HIGH (every citation re-verified against the live tree today; no external library research applies — this is a pure internal-codebase refactor)

## Summary

This phase is a narrow, mechanical, zero-behavior-change dedup across three sites: (1) collapse the
duplicated `jvmOwnerIsStatic` field declaration in `Scala3Tree.kt` to one, (2) rewrite 6 sites in
`ModuleMapping.kt` that re-derive a qualified name to call `facade.fullName` instead, and (3) extract the
`if (packageName == null) X else NES("$packageName.$X")` join pattern into one shared helper called from
6 sites across `Scala3Tree.kt`, `KotlinDecls.kt`, and `MinimalClassDef.kt`. No new tests are required by
the ROADMAP's success criteria — the proof obligation is a before/after full-suite re-run with identical
pass/fail/skip counts across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`.

The single most important finding is **not** about the code shapes (those are simple and already fully
cited with exact current-tree line numbers below) — it is that **every line number in the ROADMAP and in
the v0.20 audit is stale by 1-3 lines**, and that **two of this phase's three target files
(`Scala3Tree.kt`, `KotlinDecls.kt`) plus the shared `NonEmptyString.kt` utility are themselves currently
dirty with small, unrelated, uncommitted foreign edits** that were not present when Phase 123 closed
minutes before this research ran. The declared "hazard zone" in this phase's brief
(`kettle-tasty-emitter/.../{classfile,asm}/`) is demonstrably **narrower than the live hazard right now** —
dirty files also exist in `kettle-model`, `kettle-util`, and two `kettle-compiler-plugin` test files. The
planner must treat this as an active, moving target, not a frozen snapshot.

**Primary recommendation:** Re-grep every cited line number at execution time (not plan time, not this
research's time); use `git diff --stat` before and after each edit to prove only this phase's own hunks
changed; follow the project's `shared-worktree-foreign-dirty-files` and `kettle-gradle-build-hygiene` skills
for the two currently-dirty core files rather than stashing/touching them; and run the before/after gate in
detached worktrees exactly as Phase 123 did.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEDUP-03 | `jvmOwnerIsStatic` field declared at `Scala3Tree.kt:340,469` (per ROADMAP/audit) consolidated to one declaration; `FunctionMapping.kt:496` use site unaffected | See "Current Exact Sites — DEDUP-03" below; current tree has these at lines 343/472, use site at 497 |
| DEDUP-07 | `ModuleMapping.kt`'s 6 sites re-deriving `"$pkg.${facade.simpleName}.$x"` rewritten to call `facade.fullName` | See "Current Exact Sites — DEDUP-07" below; current tree has these at lines 105,133,187,336,359,383 |
| DEDUP-08 | Package/simple-name join logic, independently implemented 5-6 times, consolidated into one shared helper | See "Current Exact Sites — DEDUP-08" below; current tree has 6 sites across `Scala3Tree.kt` (3), `KotlinDecls.kt` (2), `MinimalClassDef.kt` (1) |
</phase_requirements>

## Live Hazard State (re-verified 2026-11-05, immediately before writing this doc)

This section supersedes the phase brief's hazard description — re-run `git status --short` at plan time
and again at execution time, because this is demonstrably still moving.

**Confirmed via fresh `git status --short`:**

```
M kettle-compiler-plugin/.../AbstractMemberDefaultGroundTruthTest.kt
M kettle-compiler-plugin/.../EnumRuntimeBackingTest.kt
M kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt      <-- DEDUP-08 target file
M kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt            <-- DEDUP-03 + DEDUP-08 target file
M kettle-tasty-emitter/.../emitter/{asm,classfile}/*  (23 files — the declared, known hazard zone)
M kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt                 <-- the "Name type" DEDUP-08 builds on
```

**`MinimalClassDef.kt` (the third DEDUP-08 file) is confirmed CLEAN** — `git status --short` shows no entry
for `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt`. It lives in
`emitter/model/`, a sibling of the dirty `emitter/{classfile,asm}/` directories, not inside either. This
file is safe to edit directly.

**`ModuleMapping.kt` and `FunctionMapping.kt` (the DEDUP-07 and the DEDUP-03 use-site files) are confirmed
CLEAN.** Safe to edit directly.

**What the two dirty core-model files actually contain** (verified via `git diff`, each diff read in full):

- `Scala3Tree.kt`: one hunk, import-block only — reorders `NonEmptyList`/`NonEmptyString` imports and adds
  two new imports, `kotlin.contracts.ExperimentalContracts` and `kotlin.contracts.contract`. Neither new
  import is referenced anywhere else in the file (`grep -n "contract("` returns zero hits) — this file is
  mid-edit by another session; whatever contract-based change it is building has not landed yet. This
  shifts every line number below the import block by **+3** relative to HEAD.
- `KotlinDecls.kt`: one hunk, far down the file (around what is HEAD line ~605) — converts
  `KFileDecl.facadeBaseName` from a plain `get()` to a `by lazy { }` property. This hunk is **after** both
  `dottedName` (line 95) and `fullName` (line 550), so it does not shift either DEDUP-08 citation line
  relative to HEAD.
- `NonEmptyString.kt`: cosmetic — blank-line removal and marking `removeSurrounding` as `inline`. No
  behavioral relevance to this phase.
- The two `kettle-compiler-plugin` test files: mechanical syntax modernization (`"\$default"` string
  literals rewritten to Kotlin's multi-dollar `$$"...$default..."` form, `listOf(...)` call sites rewritten
  to `[...]` collection literals). Unrelated to this phase's scope; do not touch.

**Working hypothesis, not confirmed:** these look like the same kind of repo-wide mechanical sweep the
project has run before (collection-literal adoption, `Name`→`NonEmptyString` rename finishing touches —
see `c1e9163e "refactor: rename Name to NonEmptyString"`, the most recent commit touching both
`Scala3Tree.kt` and `KotlinDecls.kt`). Do not assume this from the diff alone; if the executor needs to
know definitively, check `ListAgents` / running session state per the `shared-worktree-foreign-dirty-files`
skill before resolving anything in these files.

**Planner guidance:** Do not plan a task that stages, stashes, resets, or reverts any part of these three
dirty files. Plan this phase's edits to `Scala3Tree.kt` and `KotlinDecls.kt` as surgical, line-targeted
changes that leave the foreign hunks untouched, and gate each commit with
`git diff --cached --stat` to confirm only the phase's own lines are staged. If a compile or test run on
these files fails for a reason unrelated to this phase's own edit, treat it as the foreign session's
unfinished work (per `kettle-gradle-build-hygiene`'s "Attributing gate failures" guidance) and verify on a
detached worktree at the pre-phase base rather than patching the foreign file to turn the build green.

## Current Exact Sites (re-verified by fresh grep against the live working tree, 2026-11-05)

All ROADMAP/audit line numbers are stale. Re-grep again immediately before planning and again before each
task's edit — this tree has moved multiple times today and the dirty files above are still moving.

### DEDUP-03: `jvmOwnerIsStatic`

| File | ROADMAP cites | Live tree (today) | Note |
|---|---|---|---|
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | `:340` (`Scala3DefDef`) | `:343` | shifted +3 by the file's own live foreign dirty edit (see above) |
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | `:469` (`Scala3ValDef`) | `:472` | same shift |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` | `:496` (use site) | `:497` | file is clean; shift is from a prior committed change, not live-dirty |

Both declarations are byte-identical except KDoc wording (`Scala3ValDef`'s KDoc explicitly says "(mirrors
`[Scala3DefDef.jvmOwnerIsStatic]`)" — the duplication is self-acknowledged in source, as the audit noted):

```kotlin
// Scala3DefDef, line 343
/** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
 *  method on a Kotlin `object` singleton reached through its `INSTANCE` field. */
val jvmOwnerIsStatic: Boolean = true,

// Scala3ValDef, line 472
/** True when [jvmOwnerInternalName]'s member is a JVM STATIC (a file facade) rather than an instance
 *  method on a Kotlin `object` singleton reached through its `INSTANCE` field (mirrors
 *  [Scala3DefDef.jvmOwnerIsStatic]). */
val jvmOwnerIsStatic: Boolean = true,
```

**`Scala3DefDef` and `Scala3ValDef` do not share a common supertype today** (confirmed by reading
`Scala3Tree.kt`'s class hierarchy) — there is no existing shared runtime-backing base class to hoist this
field onto without introducing one. The ROADMAP's own success criterion #1 only requires the *field* be
declared exactly once, not that a new supertype be introduced — the straightforward, lowest-risk reading is
to **extract a small shared data holder/interface that both classes delegate to**, or, more simply, define
one named constant/default and have each class's KDoc point to a single source of truth while the
Kotlin-language-legal minimal fix is: introduce a tiny shared marker interface (e.g.
`JvmOwnerStaticCarrier { val jvmOwnerIsStatic: Boolean }`) both `Scala3DefDef` and `Scala3ValDef` implement,
with the field declared with its KDoc only on the interface. This keeps `FunctionMapping.kt:497`'s read
(`jvmOwnerIsStatic: Boolean` as a plain constructor parameter, not a read through either class) completely
unaffected, matching the ROADMAP's explicit "unaffected" requirement — confirmed by reading
`FunctionMapping.kt` lines 494-497: the function receives `jvmOwnerIsStatic` as its own parameter, not
through either model class, so this is a model-only change with no mapper-side signature change needed.

### DEDUP-07: `ModuleMapping.kt` re-derivation

| ROADMAP cites | Live tree (today) | Current code |
|---|---|---|
| `:104` | `:105` | `NES("$pkg.${facade.simpleName}.$name")` |
| `:132` | `:133` | `NES("$pkg.${facade.simpleName}.$name")` |
| `:186` | `:187` | `NES("$pkg.${originFacade.simpleName}.${def.name}")` |
| `:335` | `:336` | `NES("$pkg.${facade.simpleName}.${m.name}")` |
| `:358` | `:359` | `NES("$pkg.${facade.simpleName}.${m.name}")` |
| `:382` | `:383` | `NES("$pkg.${facade.simpleName}.$name")` |

Clean file; consistent +1 shift from the audit's committed base. Each site has a `facade`/`originFacade`
value of type `Scala3ObjectDef` in scope. `Scala3ObjectDef.fullName` (`Scala3Tree.kt:797` live) is:
`if (packageName == null) simpleName else NES("$packageName.$simpleName")`, and `pkg` at every one of
these 6 call sites is `facade.packageName`/`originFacade.packageName`, so `facade.fullName` already equals
`"$pkg.${facade.simpleName}"`. The rewrite is a direct substitution:

```kotlin
// before
NES("$pkg.${facade.simpleName}.$name")
// after
NES("${facade.fullName}.$name")
```

**Two sibling lines in the same file are explicitly NOT in scope** (confirmed by the audit and by reading
the file): line `:312`→`:313` (`NES("$pkg.${m.name}")`) and `:378`→`:379` (`NES("$pkg.$name")`) — neither has
an in-scope facade object to call `.fullName` on; they only have the bare `pkg` string and a member name.
Do not touch these; converting them would require introducing a facade reference that is not naturally in
scope and would be a different (out-of-scope) change.

**Verify at execution time** whether `facade.fullName` and `originFacade.fullName` can be used
interchangeably with the raw-`pkg`-based expression bit-for-bit — this is the exact kind of "sites written
with different checks" trap the `kotlin-extract-helper-zero-behavior-change` skill calls out. Since
`fullName` is a direct value substitution (not a different code path), a before/after assertion-level test
diff should show zero behavior change, but confirm `pkg` truly equals `facade.packageName` at all 6 sites
(not some other locally-shadowed `pkg`) by reading the surrounding ~15 lines of each site before editing.

### DEDUP-08: package/simple-name join logic

| ROADMAP cites | Live tree (today) | Class / property |
|---|---|---|
| `Scala3Tree.kt:676` | `:679` | `Scala3ClassDef.fullName` |
| `Scala3Tree.kt:794` | `:797` | `Scala3ObjectDef.fullName` |
| `Scala3Tree.kt:841` | `:844` | (unnamed facade root type — uses `rootName` instead of `simpleName`) |
| `KotlinDecls.kt:94` | `:95` | `KTypeRef.dottedName` |
| `KotlinDecls.kt:549` | `:550` | `KClassDecl.fullName` (approx. name — verify exact enclosing class at execution time) |
| `MinimalClassDef.kt:16` | `:17` | `MinimalClassDef.fullName` (simpler, always-non-null-package variant) |

Current exact code at each of the 6 sites, live tree:

```kotlin
// Scala3Tree.kt:679 — Scala3ClassDef.fullName
val fullName: NonEmptyString get() = if (packageName == null) simpleName else NES("$packageName.$simpleName")

// Scala3Tree.kt:797 — Scala3ObjectDef.fullName
val fullName: NonEmptyString get() = if (packageName == null) simpleName else NES("$packageName.$simpleName")

// Scala3Tree.kt:844 — uses rootName, not simpleName
val fullName: NonEmptyString get() = if (packageName == null) rootName else NES("$packageName.$rootName")

// KotlinDecls.kt:95 — KTypeRef.dottedName
val dottedName: NonEmptyString get() = if (packageName == null) simpleName else NES("$packageName.$simpleName")

// KotlinDecls.kt:550 — fullName
val fullName: NonEmptyString get() = if (packageName == null) simpleName else NES("$packageName.$simpleName")

// MinimalClassDef.kt:17 — always-non-null packageName, no null check
val fullName: NonEmptyString get() = NES("$packageName.$simpleName")
```

**Important shape detail for the planner:** 5 of the 6 sites share the identical
`if (packageName == null) X else NES("$packageName.$X")` shape where `X` varies (`simpleName` x4,
`rootName` x1). The 6th (`MinimalClassDef.kt:17`) has a structurally different signature —
`packageName: NonEmptyString` (non-nullable) there, vs. `packageName: NonEmptyString?` (nullable) at the
other 5 — so a single shared helper must accept a **nullable** `packageName` to cover all 6 call shapes
without changing `MinimalClassDef`'s own non-nullable field to nullable (that would be an unrelated,
unauthorized type change). The natural shared-helper shape is a top-level function, e.g.:

```kotlin
fun qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString =
    if (packageName == null) simpleName else NES("$packageName.$simpleName")
```

placed in `kettle-util` (alongside `NonEmptyString`/`NES`, the natural home per this project's conventions
of keeping `NonEmptyString`-adjacent helpers in `kettle-util`) or in `kettle-model` if `kettle-util` must
stay free of any model-shaped vocabulary — confirm module dependency direction before choosing: `kettle-util`
has zero dependents' knowledge of `kettle-model`'s types, and `NonEmptyString`/`NES` already live there, so
`kettle-util` is the lower-risk placement (no new inter-module dependency introduced; `kettle-tasty-emitter`'s
`MinimalClassDef.kt` already imports `dev.kettle.util.NES`/`NonEmptyString` directly, confirming it already
depends on `kettle-util`).

At `MinimalClassDef.kt:17`, calling the shared helper means passing its non-nullable `packageName` where
the helper's parameter is typed nullable — this compiles directly (a `NonEmptyString` argument satisfies a
`NonEmptyString?` parameter) with zero behavior change, since `packageName == null` is simply always false
for that call site.

**Caution (from `kettle-type-driven-migration` skill, "Two field families in one tree"):** do not combine
this helper extraction with any unrelated type change to `packageName`/`simpleName`/`rootName` fields in
the same tree — those fields are explicitly named in that skill as "deferred for their own reasons" and
must stay out of scope here.

## Standard Stack

Not applicable — this is a pure internal Kotlin refactor with no new library, framework, or external
dependency. No Context7/WebSearch research was performed because none applies; see the project's own
precedent (v0.19, and this milestone's own `Out of Scope` table: "Re-running GSD's standard 4-domain domain
research... This is a pure internal refactor/cleanup milestone").

## Architecture Patterns

### Recommended task shape (3 independent sub-changes, can be sequenced or parallelized across waves)

1. **DEDUP-03** (`Scala3Tree.kt` + verify `FunctionMapping.kt` unaffected) — model-only, no mapper changes.
2. **DEDUP-08** (shared helper in `kettle-util`, call sites in `Scala3Tree.kt` x3, `KotlinDecls.kt` x2,
   `MinimalClassDef.kt` x1) — spans two modules (`kettle-util`, `kettle-model`) plus one file in
   `kettle-tasty-emitter`.
3. **DEDUP-07** (`ModuleMapping.kt` only, `kettle-mapper` module) — fully independent of 1 and 2, but
   logically benefits from running *after* DEDUP-08 lands, since `facade.fullName` at that point calls
   through the new shared helper rather than the old inline conditional (no functional difference, but
   keeps the dependency direction clean: DEDUP-07 reuses whatever DEDUP-08 produces).

Given `ModuleMapping.kt` depends on `kettle-model`'s `Scala3ObjectDef.fullName`, and DEDUP-08 touches that
exact property's body (not its signature), DEDUP-07 has no hard ordering dependency on DEDUP-08 — only a
soft, cleanliness-motivated one. Either order compiles. Recommend DEDUP-08 first, DEDUP-03 in parallel
(fully disjoint files), DEDUP-07 last since it's the only cross-module one depending on `kettle-model`'s
`fullName` already compiling.

### Module/test command reference

| Module | Gradle path | Relevant existing tests |
|---|---|---|
| `kettle-model` | `:kettle-model` | `Scala3TreeTest.kt`, `KotlinDeclsTest.kt`, `KTypeRefTest.kt` |
| `kettle-mapper` | `:kettle-mapper` | no test directly named after `ModuleMapping`, but `KotlinToScala3MapperTest.kt` and others exercise it indirectly |
| `kettle-tasty-emitter` | `:kettle-tasty-emitter` | no test directly named after `MinimalClassDef` |

No existing unit test asserts `jvmOwnerIsStatic`, `fullName`, or `dottedName` by name in isolation — all
three are exercised only indirectly through broader derivation/mapping tests. This matches ROADMAP success
criterion #4's framing: the proof obligation is a **full-suite before/after count match**, not new unit
tests for these three items specifically (though nothing prevents adding a small pinning test per
`kotlin-extract-helper-zero-behavior-change`'s "pin behavior with a GREEN-first test" guidance if the
planner wants extra safety on the shared helper).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Qualified-name join | A second bespoke join helper per call site | One shared `qualifiedName(packageName, simpleName)` in `kettle-util` | This is the entire point of DEDUP-08; a second ad hoc helper reintroduces the exact duplication being removed |
| `jvmOwnerIsStatic` shared declaration | A copy-pasted field in a new 3rd class | A shared interface/marker both `Scala3DefDef` and `Scala3ValDef` implement | Keeps KDoc and default in exactly one place per DEDUP-03's success criterion |

**Key insight:** every "don't hand-roll" item in this phase is itself the finding being fixed — there is no
external-library equivalent to reach for; the fix is purely intra-repo extraction.

## Common Pitfalls

### Pitfall 1: Trusting any cited line number without a fresh grep
**What goes wrong:** Every line number in ROADMAP.md and the v0.20 audit is already stale by 1-3 lines, and
two of the three target files are *currently* dirty with foreign, moving edits.
**Why it happens:** Intermediate commits (`c1e9163e` rename, Phase 123's own closure) plus a live
concurrent session's uncommitted work shift lines continuously.
**How to avoid:** Re-grep the exact pattern (`jvmOwnerIsStatic: Boolean = true,`, `val fullName:
NonEmptyString get()`, etc.) immediately before each edit, not just once at planning time.
**Warning signs:** An edit tool reports "file changed since last read" or a line-number-based patch lands on
the wrong line.

### Pitfall 2: Touching the two currently-dirty core-model files' foreign hunks
**What goes wrong:** Staging, stashing, or reverting any part of `Scala3Tree.kt`'s or `KotlinDecls.kt`'s
existing uncommitted foreign edits while making this phase's own edits, which then either destroys another
session's in-progress work or gets this phase's own commit blamed for unrelated changes.
**Why it happens:** `git add -A` or a broad `git commit` without an explicit pathspec stages everything
dirty in the file, not just the phase's own hunk.
**How to avoid:** Edit only the exact lines belonging to this phase's change; before every commit, run
`git diff --cached -- <file>` and confirm it shows ONLY the phase's own intended lines, not the pre-existing
foreign hunk. If both the foreign hunk and the phase's edit land in the exact same few lines (unlikely here
— confirmed no overlap today — but re-check at execution time), stop and surface it per
`shared-worktree-foreign-dirty-files`' "If a foreign file blocks your work, stop and surface it".
**Warning signs:** `git diff --cached --stat` on a commit shows more lines changed than the plan's own task
described.

### Pitfall 3: A compile/test failure in these files blamed on this phase's edit
**What goes wrong:** A build failure surfaces in `Scala3Tree.kt`, `KotlinDecls.kt`, or a file near them, and
gets "fixed" by patching the foreign hunk to make the build green.
**Why it happens:** The two dirty files currently have an unused-import pair
(`kotlin.contracts.ExperimentalContracts`/`contract`) that is a sign of genuinely mid-flight, unfinished
foreign work — any build issue originating there is very plausibly not this phase's fault.
**How to avoid:** Per `kettle-gradle-build-hygiene`'s "Attributing gate failures" and
"When unrelated uncommitted edits in the main tree stop a module from compiling" sections: reproduce on a
clean detached worktree at the phase's own pre-phase base commit before attributing any failure to this
phase, and never patch a file outside the phase's declared scope to turn a build green.
**Warning signs:** A failure trace points into code this phase did not touch.

### Pitfall 4: Unifying `ModuleMapping.kt`'s 6 sites changes behavior at a site with a subtly different check
**What goes wrong:** Assuming all 6 sites compute `pkg` the same way (`facade.packageName`) without reading
each site's local context; one site using a locally-shadowed or differently-scoped `pkg` would silently
change behavior when switched to `facade.fullName`.
**Why it happens:** Audits and ROADMAPs describe the *shape* of duplication, not every local binding.
**How to avoid:** Read ~15 lines of context around each of the 6 sites before rewriting; per
`kotlin-extract-helper-zero-behavior-change`, "Unifying sites that were written with different checks is a
behavior change" — if found, pin it with a RED-first test before fixing, not silently "zero behavior
change".
**Warning signs:** `pkg` is reassigned, shadowed, or sourced from something other than the facade's own
`packageName` at one of the 6 sites.

## Code Examples

### DEDUP-08 shared helper (proposed, `kettle-util`)
```kotlin
// Source: synthesized from the 6 existing independent implementations (Scala3Tree.kt:679,797,844;
// KotlinDecls.kt:95,550; MinimalClassDef.kt:17), all confirmed structurally identical modulo the
// varying second field name (simpleName/rootName) and nullability of packageName.
fun qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString): NonEmptyString =
    if (packageName == null) simpleName else NES("$packageName.$simpleName")
```

### DEDUP-07 rewrite pattern (one of 6, `ModuleMapping.kt:105` live)
```kotlin
// before
NES("$pkg.${facade.simpleName}.$name")
// after
NES("${facade.fullName}.$name")
```

### DEDUP-03 shared-interface pattern (proposed)
```kotlin
// Source: synthesized — Scala3DefDef (Scala3Tree.kt:343) and Scala3ValDef (Scala3Tree.kt:472) do not
// share a supertype today; introducing a minimal marker interface is the lowest-risk way to declare the
// field exactly once while leaving FunctionMapping.kt:497's plain-parameter read unaffected.
interface JvmOwnerStaticCarrier {
    /** True when [Scala3DefDef.jvmOwnerInternalName]/[Scala3ValDef.jvmOwnerInternalName]'s member is a
     *  JVM STATIC (a file facade) rather than an instance method on a Kotlin `object` singleton reached
     *  through its `INSTANCE` field. */
    val jvmOwnerIsStatic: Boolean
}
```
Confirm at execution time whether a marker interface or a different Kotlin-idiomatic mechanism (e.g. both
classes delegating to a shared private `data class` holder) better matches this project's established
house style — check `AsmAccessFlags.kt`'s `MethodNode.isStatic` and other `is*`-extension-property
precedents cited in REQUIREMENTS.md's HELPER-01 for the project's preferred idiom before choosing.

## State of the Art

Not applicable (no external library/framework involved).

## Open Questions

1. **Exact mechanism for DEDUP-03's single declaration**
   - What we know: `Scala3DefDef` and `Scala3ValDef` do not share a supertype today; the field's default
     (`= true`) and KDoc are identical/near-identical between the two.
   - What's unclear: Whether the project's idiom favors a marker interface, a shared delegate/holder, or
     some other Kotlin mechanism for "declared exactly once" across two unrelated data classes.
   - Recommendation: Planner should pick one mechanism and state it explicitly in the plan; either compiles
     and satisfies the ROADMAP's literal success criterion ("declared exactly once... not at both :340 and
     :469"). Re-grep `AsmAccessFlags.kt` and other `is*`-extension precedents at plan time for house-style
     confirmation.

2. **`kettle-util` vs `kettle-model` placement for the DEDUP-08 helper**
   - What we know: `kettle-util` already hosts `NonEmptyString`/`NES`; `MinimalClassDef.kt`
     (`kettle-tasty-emitter`) already imports directly from `kettle-util`, confirming that dependency edge
     already exists.
   - What's unclear: Whether the project has an established convention reserving `kettle-util` for
     type-only helpers (no "qualified name" business-shaped vocabulary).
   - Recommendation: Default to `kettle-util` (lowest new-dependency risk, matches existing `NES`-adjacent
     placement); the planner should do one more grep of `kettle-util`'s existing file list for a closer
     precedent (e.g. a "naming" or "qualified-name" utility file) before finalizing the exact file.

3. **Whether the live foreign dirty state in `Scala3Tree.kt`/`KotlinDecls.kt` will have moved again by
   execution time**
   - What we know: It moved between Phase 123's closure (no model-file dirt) and this research (dirt
     appeared in `kettle-model`, `kettle-util`, two compiler-plugin test files).
   - What's unclear: Whether it will move further, possibly overlapping this phase's own target lines, by
     the time plans execute.
   - Recommendation: The executor must re-run `git status --short` and re-diff these three files
     immediately before editing them, every time, not rely on this research's snapshot.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Gradle `useJUnitPlatform()`), standard across all Kotlin modules in this repo |
| Config file | per-module `build.gradle.kts` (`kettle-model/build.gradle.kts`, `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`) |
| Quick run command | `./gradlew :kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun` (and the same for `:kettle-mapper`, `:kettle-tasty-emitter`) per `kettle-gradle-build-hygiene`'s "Refactor sweeps: compile per step, test once at the end" |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test --rerun --console=plain` (one module per invocation per the same skill's "Run one module per `--rerun` invocation" rule) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| DEDUP-03 | `jvmOwnerIsStatic` declared once, `FunctionMapping.kt:497` unaffected | compile + full-suite regression (no dedicated unit test exists) | `./gradlew :kettle-model:test :kettle-mapper:test --rerun` | ✅ (existing `Scala3TreeTest.kt` exercises the model classes indirectly) |
| DEDUP-07 | `ModuleMapping.kt` 6 sites use `facade.fullName` | grep-for-zero-matches + full-suite regression | `grep -n '\${facade\.simpleName}\.' kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` (must be empty) then `./gradlew :kettle-mapper:test --rerun` | ✅ (mapper tests exercise `ModuleMapping` indirectly via `KotlinToScala3MapperTest.kt` and others) |
| DEDUP-08 | Shared helper exists, called from all 6 sites | grep-for-single-definition + full-suite regression across 3 modules | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test --rerun` | ✅ (`Scala3TreeTest.kt`, `KotlinDeclsTest.kt` exist; `MinimalClassDef` has no dedicated test but is exercised via `kettle-tasty-emitter`'s broader suite) |

### Sampling Rate
- **Per task commit:** compile-only gate for the touched module(s) (`compileKotlin`/`compileTestKotlin --rerun`).
- **Per wave merge:** full `:MODULE:test --rerun` for every touched module, run one module per invocation.
- **Phase gate:** two-detached-worktree before/after proof across `kettle-model`, `kettle-mapper`,
  `kettle-tasty-emitter` (mirror Phase 123's own closing-gate method exactly: `git worktree add --detach
  wt-base <phase-base-sha>` and `wt-head <phase-head-sha>`, run each module's `test --rerun --continue`
  in each tree, then diff every `<testcase>`'s classname/name/PASS-FAIL-SKIP from the JUnit XML between
  the two trees). This directly satisfies ROADMAP success criterion #4's literal wording ("identical
  pass/fail/skip counts to the pre-change baseline").

### Wave 0 Gaps
None — existing test infrastructure (`Scala3TreeTest.kt`, `KotlinDeclsTest.kt`, `KTypeRefTest.kt` in
`kettle-model`; the broad `kettle-mapper` and `kettle-tasty-emitter` suites) already exercises every call
site this phase touches, indirectly. No new test framework, config, or fixture is needed before
implementation starts. Optionally, per `kotlin-extract-helper-zero-behavior-change`'s "pin behavior with a
GREEN-first test" guidance, the planner may add one small direct unit test for the new shared
`qualifiedName` helper (e.g. in a new or existing `kettle-util` test file) — this is a nice-to-have, not a
gap blocking Wave 0.

## Sources

### Primary (HIGH confidence — direct repo measurement, re-verified today)
- `git status --short` (run live during this research) — confirmed current dirty-file set
- `git diff` on `Scala3Tree.kt`, `KotlinDecls.kt`, `NonEmptyString.kt`, both dirty `kettle-compiler-plugin`
  test files — confirmed exact foreign-hunk content
- `git show HEAD:<file>` + live `grep -n` on the working tree — confirmed every current line number cited
  above, for `Scala3Tree.kt`, `KotlinDecls.kt`, `FunctionMapping.kt`, `ModuleMapping.kt`, `MinimalClassDef.kt`
- `.planning/research/v0.20-cleanup-audit-A.md` Sections 2 and 3b — origin of the DEDUP-03/07/08 findings,
  cross-checked line-by-line against the live tree
- `.claude/skills/shared-worktree-foreign-dirty-files/SKILL.md`,
  `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`,
  `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md`,
  `.claude/skills/kettle-type-driven-migration/SKILL.md`,
  `.claude/skills/kettle-code-comment-hygiene/SKILL.md` — read in full, directly inform the Pitfalls and
  Validation sections above
- `.planning/REQUIREMENTS.md`, `.planning/STATE.md` (Current Position + surrounding entries) — phase
  sequencing rationale and Phase 123's own precedent-setting before/after gate methodology

### Secondary (MEDIUM confidence)
- None — no WebSearch/Context7 research applies to this phase.

### Tertiary (LOW confidence)
- "Working hypothesis" note above (that the live dirty files are a continuation of the `Name`→
  `NonEmptyString` rename / collection-literal sweep) — plausible from commit history (`c1e9163e`) but not
  independently confirmed; flagged explicitly as unconfirmed in the text above.

## Metadata

**Confidence breakdown:**
- Exact current code/line citations (DEDUP-03/07/08 sites): HIGH — every one re-grepped against the live
  working tree today, not copied from the audit or ROADMAP.
- Live hazard-zone scope: HIGH for what is currently dirty (direct `git status`/`git diff` evidence); LOW
  for predicting what will still be dirty at plan/execution time — explicitly flagged as moving.
- Proposed DEDUP-03/DEDUP-08 mechanisms (marker interface, `kettle-util` placement): MEDIUM — compiles and
  satisfies the literal ROADMAP wording, but the "idiomatic for this project" judgment call is left to the
  planner with explicit pointers to check house-style precedent.

**Research date:** 2026-11-05
**Valid until:** Hours, not days — the dirty-file hazard state and exact line numbers are actively moving;
re-verify both immediately before planning and again immediately before execution.
