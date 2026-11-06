# Phase 126 Gate Evidence

`PHASE_BASE: ba4d961028b4f9bdaf1a3c3cc6189a04af13be0f` (parent of the first phase-126 code commit, `8c5db724`)
`PHASE_HEAD: 860756acd5fc8d00c956c9803fc357a85a6307c8` (`HEAD` at gate launch, after all 4 wave-1 plans and their SUMMARY commits)

## Sanity checks

- `git merge-base --is-ancestor 217b5cd8 $PHASE_BASE` -- succeeds.
- `git diff --name-only 217b5cd8 $PHASE_BASE -- '*/src/*'` -- empty.

## Commit range `PHASE_BASE..PHASE_HEAD`

```
$ git log --format='%h %s' $PHASE_BASE..$PHASE_HEAD
860756ac docs(126): backfill ROADMAP checklist detail for plans 02 and 04
a7683f8a docs(126-03): complete DerivedJarAssembler explode-block extraction plan
032b58a4 docs(126-01): complete ClassFileFacts.kt callback-hell flattening plan
86ac1378 refactor(126-03): extract DerivedJarAssembler COPY-FIRST explode into explodeIntoWorkDir
9184359c docs(126-04): complete keptMovingMethods extraction plan
c2c50694 refactor(126-01): flatten ClassFileFacts readAll and referencesFrom visitor nesting
6ff00c8b docs(126-02): complete isKotlinRuntimeJar predicate-split plan
b68526bc refactor(126-04): extract keptMovingMethods from ModuleMapping migrateMethods
8c5db724 refactor(126-02): split isKotlinRuntimeJar zip signals into named predicates
```

9 commits total: exactly 4 `refactor(126-0N)` commits (`86ac1378`, `c2c50694`, `b68526bc`, `8c5db724`), and the
remaining 5 are all `docs(126...)` bookkeeping commits. No foreign commit lands inside this range.

## Scope guard

```
$ git diff --name-status $PHASE_BASE $PHASE_HEAD -- '*/src/*' '*.gradle.kts' 'gradle.properties'
M	kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
M	kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
M	kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt
```

Exactly the 4 expected files, all `M`. No extra path, no Gradle-script touch.

## Comment-hygiene guard

```
$ git diff $PHASE_BASE $PHASE_HEAD -- <4 files> | grep '^+' | grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[0-9]{2,3}-[0-9]{2}'
0
```

No GSD/phase/requirement-ID citation was introduced by any of the 4 refactor commits.

## Cache-sharing check

```
$ grep -rln "DerivedJarCache|defaultCacheRoot" kettle-mapper kettle-testkit kettle-consumer-support kettle-consumer kettle-tasty-emitter kettle-coroutines-runtime kettle-gradle-plugin kettle-compiler-plugin
kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KettleDoctorReportTest.kt
kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KettleDoctorReport.kt
kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt
kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/DerivedJarCacheTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginCacheNoOpTest.kt
kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt
```

Hits in both `kettle-consumer-support` and `kettle-gradle-plugin`, confirming the shared
`~/.kettle/consumer-cache` cache. `rm -rf ~/.kettle/consumer-cache` ran immediately before each tree's full
module sequence, and the two trees' 8-module sequences ran one after the other, never in parallel (BASE
launched 2026-11-06T00:05Z, HEAD launched 2026-11-06T01:00Z, after BASE's `base.done` appeared).

## Worktrees

`git worktree add --detach wt-126-base $PHASE_BASE` and `git worktree add --detach wt-126-head $PHASE_HEAD`,
both under the session scratchpad.

## Per-module table (two detached worktrees, `--rerun --continue --no-build-cache`, sequential)

| Module | Base BUILD | Head BUILD | Base tests/fail/err/skip | Head tests/fail/err/skip | Diff verdict |
|---|---|---|---|---|---|
| kettle-mapper | SUCCESSFUL (15s) | SUCCESSFUL (21s) | 445 / 0 / 0 / 0 | 445 / 0 / 0 / 0 | identical |
| kettle-testkit | SUCCESSFUL (6m 7s) | SUCCESSFUL (6m 19s) | 371 / 0 / 0 / 1 | 371 / 0 / 0 / 1 | identical |
| kettle-consumer-support | SUCCESSFUL (8s) | SUCCESSFUL (6s) | 29 / 0 / 0 / 0 | 29 / 0 / 0 / 0 | identical |
| kettle-consumer | SUCCESSFUL (18s) | SUCCESSFUL (17s) | 44 / 0 / 0 / 0 | 44 / 0 / 0 / 0 | identical |
| kettle-tasty-emitter | SUCCESSFUL (1m 50s) | SUCCESSFUL (1m 53s) | 740 / 0 / 0 / 0 | 740 / 0 / 0 / 0 | identical |
| kettle-coroutines-runtime | SUCCESSFUL (25s) | SUCCESSFUL (25s) | 15 / 0 / 0 / 0 | 15 / 0 / 0 / 0 | identical |
| kettle-gradle-plugin | FAILED (31m 52s) | FAILED (32m 1s) | 71 / 22 / 0 / 0 | 71 / 22 / 0 / 0 | identical |
| kettle-compiler-plugin | SUCCESSFUL (11m 52s) | SUCCESSFUL (11m 56s) | 666 / 0 / 0 / 0 | 666 / 0 / 0 / 0 | identical |

All 8 modules: per-testcase `classname#name STATUS` lines, sorted, `diff`-empty between the two trees. Every
module's `.cases` file is non-empty. Every XML's mtime postdates its tree's `gradlew` launch (confirmed via
`find -newer`), so `--rerun` genuinely re-executed rather than reusing a stale result.

## Pre-existing failures (identical on both sides, not a regression)

All 22 `kettle-gradle-plugin` failures below are present byte-for-byte identically on `PHASE_BASE` and
`PHASE_HEAD`. Root cause, confirmed on the `PHASE_BASE` tree (i.e. already broken before any of this phase's
4 commits): `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettleClasspathOverride.scala:56` references
`DerivedJarCache.Companion`, but `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/
DerivedJarCache.kt` declares `class DerivedJarCache(private val cacheRoot: File)` with no companion object at
all (confirmed via `grep -n "companion object" DerivedJarCache.kt` -- zero hits) -- a pre-existing Scala/Kotlin
API mismatch in a file this phase never touches, unrelated to CALLBACK-01..05. That one `sbt publish` failure
cascades into every test that depends on a working published `kettle-sbt-plugin`/`kettle-mill-plugin` jar.
Named by testcase:

```
dev.kettle.gradle.KettleKmpGroundTruthDualTargetTest#initializationError
dev.kettle.gradle.KettleKmpGroundTruthTest#initializationError
dev.kettle.gradle.spike.KettleDoctorCrossToolTest#gradle, sbt and mill print an identical-shaped kettle doctor report for the same real dependencies(Path)
dev.kettle.gradle.spike.MillBspExportProbeTest#a real Mill BSP session is classified for Kettle substitution visibility, cross-checked against compileClasspath(Path)
dev.kettle.gradle.spike.MillPluginArrowValidationTest#real published Arrow consumed through only the KettleModule mixin compiles and executes on a real JVM(Path)
dev.kettle.gradle.spike.MillPluginCacheNoOpTest#a second consecutive real Mill build reuses the cached derived jar and never re-derives(Path)
dev.kettle.gradle.spike.MillPluginHostileNeighborTest#a real conflicting ASM on a sibling module leaves the KettleModule probe tool-clean across two invocations sharing one persistent daemon(Path)
dev.kettle.gradle.spike.MillPluginHostileNeighborTest#derivation runs out of process even inside a persistent daemon that already evaluated a hostile neighbor(Path)
dev.kettle.gradle.spike.MillPluginPurityTest#a bare KettleModule consumer resolves the isolated kettle tool classpath with no other Kettle setting in its build mill(Path)
dev.kettle.gradle.spike.MillPluginPurityTest#the published kettle-mill-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives(Path)
dev.kettle.gradle.spike.MillPluginSubstitutionTest#a bare KettleModule consumer gets the derived jar on BOTH compileClasspath and runClasspath and executes it on a real JVM(Path)
dev.kettle.gradle.spike.SbtBspExportProbeTest#sbt native BSP export and sbt-bloop's bloopInstall export are each classified for Kettle substitution visibility(Path)
dev.kettle.gradle.spike.SbtPluginArrowValidationTest#real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM(Path)
dev.kettle.gradle.spike.SbtPluginCacheNoOpTest#a second consecutive real sbt invocation reuses the cached derived jar and never re-derives(Path)
dev.kettle.gradle.spike.SbtPluginHostileNeighborTest#a conflicting global-plugin ASM leaves both scoped classpaths tool-clean and substitution intact(Path)
dev.kettle.gradle.spike.SbtPluginHostileNeighborTest#derivation runs out of process -- ConsumerMain and kotlin-metadata are not loadable from sbt's own classloader(Path)
dev.kettle.gradle.spike.SbtPluginPurityTest#a bare addSbtPlugin consumer resolves the hidden kettle-tool config with no Kettle setting in its own build sbt(Path)
dev.kettle.gradle.spike.SbtPluginPurityTest#the published kettle-sbt-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives(Path)
dev.kettle.gradle.spike.SbtPluginSubstitutionTest#a bare addSbtPlugin consumer gets the derived jar on BOTH Compile and Runtime, compiles TASTY-only Scala 3, and runs on a real JVM(Path)
dev.kettle.gradle.spike.SbtZincRecompileSetProbeTest#Zinc's own recompile set after a one-class dependency bump is measured on a Kettle leg and a no-Kettle control leg(Path)
dev.kettle.gradle.spike.ScalaCliExportMillTest#scala-cli export --mill, retrofitted with kettle-mill-plugin, compiles a TASTY-only construct and runs on a real JVM(Path)
dev.kettle.gradle.spike.ScalaCliExportSbtTest#scala-cli export --sbt, retrofitted with kettle-sbt-plugin, compiles a TASTY-only construct and runs on a real forked JVM(Path)
```

`kettle-testkit`'s 1 `skipped` testcase (present identically on both sides, not named individually here) is
also pre-existing and unrelated to this phase's scope.

## Criterion greps (against committed content via `git show`)

**C1** (`ClassFileFacts.kt`, `referencesFrom`):
- `grep -c 'object : MethodVisitor'` on PHASE_HEAD = `0`
- `grep -c 'private class MemberRefMethodVisitor'` on PHASE_HEAD = `1`
- `awk '/fun referencesFrom/,/^    }$/' | grep -c 'override fun'` on PHASE_HEAD = `1`; on PHASE_BASE = `3`

**PASS.**

**C2** (`ClassFileFacts.kt`, `readAll`):
- `grep -c 'buildMap'` on PHASE_HEAD = `0` (PHASE_BASE = `1`)
- `grep -c 'Files.walk'` on PHASE_HEAD = `1` (PHASE_BASE = `2`)

**PASS.**

**C3** (`KotlinJarClassifier.kt`, `isKotlinRuntimeJar`):
- `grep -c 'hasRuntimeComponentManifestMarker(zip) || hasKotlinModuleEntry(zip)'` on PHASE_HEAD = `1`
- `grep -c 'manifestHasMarker'` on PHASE_HEAD = `0` (PHASE_BASE = `2`)

**PASS.**

**C4** (`DerivedJarAssembler.kt`, `assembleFromModule`):
- `grep -c 'private fun explodeIntoWorkDir(plainJar: Path, work: Path)'` on PHASE_HEAD = `1`
- `awk '/private fun assembleFromModule/,/^    }$/' | grep -cE 'ZipFile\(|getInputStream'` on PHASE_HEAD = `0`
  (PHASE_BASE = `3`, satisfying the plan's "base: >= 3")

**PASS.**

**C5** (`ModuleMapping.kt`, `migrateMethods`):
- `grep -c 'keptMovingMethods'` on PHASE_HEAD = `2`
- `grep -cE '(private|internal|public) fun keptMovingMethods'` on PHASE_HEAD = `0` (plain local `fun`, no
  visibility modifier)
- `awk '/fun migrateMethods\(/,/^        }$/' | grep -cE 'buildList|context\(KSourceLocation'` on PHASE_HEAD =
  `0` (PHASE_BASE = `2`)

**PASS.**

**C6**: the before/after gate's own verdict -- see the per-module table above. All 8 modules: identical
per-testcase PASS/FAIL/SKIP, matching BUILD verdicts, non-empty `.cases` files. **PASS.**

## Warning counts (`clean compileKotlin compileTestKotlin`, `grep -c '^w: '`, sequential, not parallel with
the module-test jobs)

| Module | Base | Head | Head <= Base? |
|---|---|---|---|
| kettle-mapper | 6 | 6 | yes (equal) |
| kettle-testkit | 52 | 52 | yes (equal) |
| kettle-consumer-support | 5 | 5 | yes (equal) |
| kettle-consumer | 4 | 4 | yes (equal) |

## Cleanup

`git worktree remove --force` on both `wt-126-base` and `wt-126-head`. `git worktree list` afterward shows
only the main tree. `git status --short | wc -l` = `2` (`.metals/`, `.openidea/` -- both untracked IDE scratch,
unchanged from the pre-gate baseline; no new foreign-dirty entry). One shared Gradle daemon observed via
`ps aux | grep -iE GradleDaemon` both before and after -- not stopped, per the gradle-build-hygiene skill.

## Log and `.cases` paths

All under the session scratchpad (`$S`):
- `$S/base-<module>.log`, `$S/head-<module>.log` -- full `./gradlew :<module>:test --rerun --continue
  --no-build-cache --console=plain` output, one per module per tree (8 + 8 = 16 files).
- `$S/base-<module>.cases`, `$S/head-<module>.cases` -- sorted `classname#name STATUS` lines, one per module
  per tree (8 + 8 = 16 files).
- `$S/warn-base-<module>.log`, `$S/warn-head-<module>.log` -- `clean compileKotlin compileTestKotlin` output
  for the 4 touched modules, one per module per tree (4 + 4 = 8 files).

One operational pitfall encountered and corrected before any gate measurement was taken: the user's login
shell is `zsh`, and `zsh` does not word-split an unquoted `for m in $MODS` the way `bash` does -- the first
launch attempt treated the entire space-separated module list as one literal (invalid) Gradle task name and
failed in 16s with `Cannot locate tasks that match ':kettle-mapper kettle-testkit ...'`. Every module-loop
invocation in this gate was wrapped in an explicit `bash -c '...'` to force POSIX word-splitting; all 16
module-test logs and all 8 warning-count logs cited above are from the corrected, `bash -c`-wrapped runs.
