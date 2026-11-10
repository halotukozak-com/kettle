# Phase 124 Gate Evidence: Two-Worktree Before/After Proof

**Date:** 2026-11-05
**Protocol:** `kettle-gradle-build-hygiene` "Fresh verification runs" / "For a phase-wide before/after proof" — two detached worktrees (phase base, phase HEAD), one `./gradlew :MODULE:test --rerun --continue --no-build-cache` invocation per module per tree, per-testcase JUnit XML diff.

## SHAs

- **PHASE_BASE:** `d2a0b546b4394f4caa87cac96c9d22c2f540cf37` (`docs(124): add validation strategy and downstream compiler-plugin gate`) — the SHA recorded in `124-01-SUMMARY.md`.
  - Cross-check: `FIRST=$(git log --reverse --format=%H --grep='(124-0[12])' | head -1)` = `61507eadf2c0e7b748fc8340b11a39dd9c1d4282`; `git rev-parse "$FIRST^"` = `d2a0b546b4394f4caa87cac96c9d22c2f540cf37` — matches PHASE_BASE exactly.
- **PHASE_HEAD:** `ecae8e754ad5812b29bec3c26b2e15431bfd6fc6` (`docs(124-02): complete ModuleMapping facade.fullName + Scala3JvmBackedMember plan`) — `git rev-parse HEAD` at gate launch.

## Pre-flight

- `git worktree list` at launch: only the main working copy (`master`), no leftover `wt-124-*` worktrees.
- `ps aux | grep -iE "GradleDaemon"`: 2 live Gradle daemons (Gradle 9.8.2 corretto-17, Gradle 9.8.2 openjdk@21) from prior sessions. Not killed, per protocol.
- Scala matrix check: `gradle.properties` has `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0` — equal, so the matrix is single-leg. Only the default leg was run (no `-PscalaTestVersion=3.3.8` leg).

## Scope Guard

`git diff --name-status $PHASE_BASE $PHASE_HEAD -- . ':(exclude).planning'` returned exactly the 8 expected files from `<gate_definitions>`, **zero extras**:

```
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt
A	kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt
A	kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt
```

**Result: zero discrepancy.** No foreign commit landed inside `PHASE_BASE..PHASE_HEAD`; nothing to attribute or exclude.

## Cache-Sharing Check

`grep -rln "DerivedJarCache|defaultCacheRoot" --include='*.kt' kettle-util kettle-model kettle-mapper kettle-tasty-emitter | grep -v /build/` → zero hits. The two trees were run **in parallel** (not serialized), per the skill's own stated rule for this case.

## Downstream Compile-Only Scope (re-derived from real imports)

```
grep -rl 'import dev\.kettle\.model\.\|import dev\.kettle\.mapper\.' */src/main/kotlin */src/test/kotlin 2>/dev/null | cut -d/ -f1 | sort -u
```
→ `kettle-compiler-plugin`, `kettle-consumer`, `kettle-gradle-plugin`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`, `kettle-tasty-emitter`, `kettle-testkit`.

Minus the 3 gate modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`) → 5 downstream modules, matching `<gate_definitions>`'s planning-time list exactly: `kettle-compiler-plugin`, `kettle-consumer`, `kettle-gradle-plugin`, `kettle-metadata-frontend`, `kettle-testkit`.

## Worktrees

- `git worktree add --detach $SCRATCH/wt-124-base d2a0b546`
- `git worktree add --detach $SCRATCH/wt-124-head ecae8e75`
- Both freshly created (no prior `build/` directory existed in either), so the presence of fresh `TEST-*.xml` after each run is itself proof that `--rerun` executed a real build, not an up-to-date no-op.
- Both removed after extraction: `git worktree remove $SCRATCH/wt-124-base`, `git worktree remove $SCRATCH/wt-124-head`. `git worktree list` afterward shows only the main working copy.

## Per-Module Results (gate modules)

| Module | Base BUILD | Head BUILD | Base tests/fail/err/skip | Head tests/fail/err/skip | Per-testcase diff |
|---|---|---|---|---|---|
| kettle-util | BUILD SUCCESSFUL in 31s | BUILD SUCCESSFUL in 13s | 9/0/0/0 | 13/0/0/0 | +4 lines (allowed addition) |
| kettle-model | BUILD SUCCESSFUL in 6s | BUILD SUCCESSFUL in 9s | 138/0/0/0 | 138/0/0/0 | 0 lines (identical) |
| kettle-mapper | BUILD SUCCESSFUL in 12s | BUILD SUCCESSFUL in 38s | 440/0/0/0 | 445/0/0/0 | +5 lines (allowed addition) |
| kettle-tasty-emitter | BUILD SUCCESSFUL in 1m 57s | BUILD SUCCESSFUL in 2m 20s | 731/0/0/0 | 731/0/0/0 | 0 lines (identical) |

All 4 gate modules: base and head BUILD verdicts agree (`BUILD SUCCESSFUL` on both sides, every module). `kettle-model` and `kettle-tasty-emitter` are **byte-identical per testcase** — zero added, removed, or changed outcomes. `kettle-util` and `kettle-mapper` differ by exactly the disclosed pure additions below, each `PASS`, with **zero removed/changed lines**.

**Pass bar met: 4/4 modules — identical or allowed-addition-only.**

### kettle-util head-only additions (4, all PASS)

```
dev.kettle.util.QualifiedNameTest|a dollar-suffixed facade-object simple name joins the same way()|PASS
dev.kettle.util.QualifiedNameTest|a non-nullable package value passes in directly()|PASS
dev.kettle.util.QualifiedNameTest|a null package leaves the simple name unchanged()|PASS
dev.kettle.util.QualifiedNameTest|a present package is dot-joined before the simple name()|PASS
```

Matches `124-01-SUMMARY.md`'s 4-case `QualifiedNameTest` pin exactly (null package, present package, `$`-suffixed facade-object name, non-nullable package pass-through).

### kettle-mapper head-only additions (5, all PASS)

```
dev.kettle.mapper.CompanionFactoryRelocationTest|a factory refused for an occupied apply signature is reported under its facade's qualified name()|PASS
dev.kettle.mapper.CompanionFactoryRelocationTest|a top-level property sharing a companion's name is reported under its facade's qualified name()|PASS
dev.kettle.mapper.CompanionFactoryRelocationTest|an extension factory that stays at package level is reported under its facade's qualified name()|PASS
dev.kettle.mapper.CrossFileToplevelMergeTest|a skipped same-signature cross-file copy is reported under its origin facade's qualified name()|PASS
dev.kettle.mapper.CrossFileToplevelMergeTest|a skipped zero-argument function is reported under its facade's qualified name()|PASS
```

Matches `124-02-SUMMARY.md`'s "New Test Method Names (verbatim, for Plan 03's gate)" list exactly (2 in `CrossFileToplevelMergeTest`, 3 in `CompanionFactoryRelocationTest`).

## Downstream Compile-Only Results (PHASE_HEAD tree only)

| Module | Compile result |
|---|---|
| kettle-compiler-plugin | BUILD SUCCESSFUL in 30s (`compileKotlin` + `compileTestKotlin`) |
| kettle-consumer | BUILD SUCCESSFUL in 5s |
| kettle-gradle-plugin | BUILD SUCCESSFUL in 10s |
| kettle-metadata-frontend | BUILD SUCCESSFUL in 6s |
| kettle-testkit | BUILD SUCCESSFUL in 10s |

All 5 downstream consumers of `dev.kettle.model.*`/`dev.kettle.mapper.*` compile clean (main + test) on PHASE_HEAD, including `kettle-compiler-plugin` — no base-tree comparison was needed since every head compile already succeeded.

## Criterion Greps (re-run on PHASE_HEAD content via `git show`, not the working tree)

### C1 — `jvmOwnerIsStatic` (DEDUP-03)

```
git show $PHASE_HEAD:kettle-model/.../Scala3Tree.kt | grep -n 'jvmOwnerIsStatic: Boolean'
```
```
317:    val jvmOwnerIsStatic: Boolean
347:    override val jvmOwnerIsStatic: Boolean = true,
473:    override val jvmOwnerIsStatic: Boolean = true,
```
→ **3 lines** (1 abstract declaration on `Scala3JvmBackedMember`, 2 KDoc-less `override val` constructor parameters on `Scala3DefDef`/`Scala3ValDef`) — matches the corrected premise from `124-02-SUMMARY.md` exactly (`all=3`, not 1).

`grep -c 'singleton reached through'` → **1** (the KDoc sentence lives once, on the interface's abstract declaration).

`git diff --stat $PHASE_BASE $PHASE_HEAD -- kettle-mapper/.../FunctionMapping.kt` → **empty** (its `:496` use site, a plain function-parameter read, is unaffected).

### C2 — `ModuleMapping.kt` facade-name re-derivation (DEDUP-07)

```
git show $PHASE_HEAD:kettle-mapper/.../ModuleMapping.kt | grep -cE '\$pkg\.\$\{(facade|originFacade)\.simpleName\}'
```
→ **0** (no re-derivation pattern remains).

```
git show $PHASE_HEAD:kettle-mapper/.../ModuleMapping.kt | grep -cE 'NES\("\$\{(facade|originFacade)\.fullName\}\.'
```
→ **6** (all 6 collision-diagnostic subjects now call `facade.fullName`/`originFacade.fullName`).

### C3 — package/simple-name join helper (DEDUP-08)

```
git grep -n 'fun qualifiedName' $PHASE_HEAD -- '*.kt'
```
→ **1** definition: `kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt:4`.

```
git grep -nE 'get\(\) = if \(packageName == null\) (simpleName|rootName) else NES|get\(\) = NES\("\$packageName\.\$simpleName"\)' $PHASE_HEAD -- '*/src/main/*.kt'
```
→ **0 matches** (no independently-reimplemented inline join logic remains).

```
git grep -c 'qualifiedName(packageName, ' $PHASE_HEAD -- '*/src/main/*.kt'
```
→ `KotlinDecls.kt:2`, `Scala3Tree.kt:3`, `MinimalClassDef.kt:1` — all 6 call sites present, matching the research-time count exactly.

**All C1/C2/C3 outputs match the expected values from the plan's step 8 exactly.**

## DEDUP-03 Premise Correction (recorded here, carried into ROADMAP.md)

ROADMAP Phase 124 Success Criterion 1 originally said `jvmOwnerIsStatic` would be "declared exactly once" as a single token count. The shipped mechanism — a `sealed interface Scala3JvmBackedMember { val jvmOwnerIsStatic: Boolean }` implemented by both `Scala3DefDef` and `Scala3ValDef` — makes `grep -c 'jvmOwnerIsStatic: Boolean' Scala3Tree.kt` **3**, not 1: Kotlin requires every data-class constructor property to be redeclared in that class's own primary constructor, so the two implementers each still carry a plain (KDoc-less) `override val jvmOwnerIsStatic: Boolean = true`. "Declared exactly once" is satisfied as: the **contract and its KDoc** exist on exactly one abstract declaration (the interface) — the two overrides are plain constructor plumbing with no KDoc of their own, confirmed above (`all=3 abstract=1 overrides=2`, `singleton reached through` KDoc count = 1). This correction was already recorded in `124-02-SUMMARY.md` before this gate ran; it is not a deviation introduced by this plan.

## DEDUP-07 Null-Package Reachability Argument (re-confirmed, unaffected by this plan)

`124-02-SUMMARY.md` re-verified live (not from memory) that `pkg` is unreachably null at all 6 `ModuleMapping.kt` sites: both enclosing functions (`mergeCrossFileToplevelCollisions`, `relocateCompanionNamedFactories`) are `internal` with `mapModule` as their sole caller anywhere in the repo, and `KFileDecl.toScala3()` refuses an unnamed package (`UnsupportedConstruct.UNNAMED_PACKAGE`) before any facade unit is built. This gate's own scope-guard and criterion greps (C2 above) confirm `ModuleMapping.kt`'s committed content on PHASE_HEAD still reflects exactly that rewrite — no further verification of the reachability argument itself was needed since nothing touched it between 124-02 and this gate.

## Foreign-Dirty Files Seen During This Phase (named, not fixed)

`git status --short | wc -l` = 48 both before this plan's gate work started and after (unchanged), confirming nothing foreign was touched. The same broader foreign-dirty footprint 124-01 and 124-02 disclosed is still present on disk, uncommitted, belonging to a separate actively-running Claude Code session:

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (`facadeBaseName by lazy`)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (import-block reorder + `kotlin.contracts` additions)
- `kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/{AbstractMemberDefaultGroundTruthTest,EnumRuntimeBackingTest}.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/*.kt` (8 files)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/*.kt` (19 files)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt` (8 files) and `.../classfile/*.kt` (6 files)

None of these were staged, touched, or committed by this plan — they live in neither `wt-124-base` nor `wt-124-head` (both worktrees were built from committed SHAs). This plan's own untracked working-tree additions (`.metals/`, `.openidea/` — IDE metadata, not phase content) are also unrelated and untouched.

## Log / TSV Paths

All logs and extracted TSVs live under the session scratchpad:
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/124-03/gate-{base,head}-<module>.log`
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/124-03/gate-{base,head}-<module>.tsv`
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/124-03/compile-head-<module>.log`

(Session-scoped scratch directory; not committed to the repo. The figures above are the durable record.)

## Verdict

**PASS.** All 4 gate modules (`kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`) show either byte-identical (`kettle-model`, `kettle-tasty-emitter`) or allowed-addition-only (`kettle-util` +4, `kettle-mapper` +5, all `PASS`, each name matching the two prior SUMMARYs verbatim) per-testcase outcomes between `PHASE_BASE` and `PHASE_HEAD`, with matching `BUILD SUCCESSFUL` verdicts on every side. The scope guard confirms the phase's committed `src` diff touches exactly its 8 declared files, with zero foreign commits in range. All 5 downstream consumers (including `kettle-compiler-plugin`) compile clean (main + test) on PHASE_HEAD. The C1/C2/C3 criterion greps all match the expected values, with DEDUP-03's premise correction (`all=3`) carried forward. Worktrees removed; `git worktree list` clean. Foreign-dirty file count unchanged (48) across the whole gate.

This evidence satisfies ROADMAP Phase 124 Success Criteria 1-4 and clears the gate for closing DEDUP-03, DEDUP-07, and DEDUP-08 in `REQUIREMENTS.md` (Task 2 of this plan).
