# Phase 127 Gate Evidence

PHASE_BASE: 0bf9e992b5cb7cb940c42ead17c9eb481306314c
PHASE_HEAD: 896d16c370ee509360a963a8b0e1137df56e7c1b

## Closure derivation

Raw `project(":...")` declarations per module (`for f in */build.gradle.kts; do echo "$(basename $(dirname $f)): $(grep -oE 'project\(":[a-z-]+"\)' $f | sort -u | tr '\n' ' ')"; done`):

```
buildSrc:
kettle-compiler-plugin: project(":kettle-consumer") project(":kettle-metadata-frontend") project(":kettle-runtime") project(":kettle-testkit")
kettle-consumer-support:
kettle-consumer: project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-coroutines-runtime: project(":kettle-runtime") project(":kettle-testkit")
kettle-gradle-plugin: project(":kettle-consumer-support") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-mapper: project(":kettle-model") project(":kettle-util")
kettle-metadata-frontend: project(":kettle-model") project(":kettle-util")
kettle-model: project(":kettle-util")
kettle-runtime:
kettle-tasty-emitter: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-testkit") project(":kettle-util")
kettle-testkit: project(":kettle-consumer") project(":kettle-mapper") project(":kettle-metadata-frontend") project(":kettle-model") project(":kettle-runtime") project(":kettle-tasty-emitter") project(":kettle-util")
kettle-util:
```

Derived closure (modules depending, directly or transitively, on `kettle-mapper` or `kettle-tasty-emitter`, plus those two themselves):

- Level 0 (touched): `kettle-mapper`, `kettle-tasty-emitter`
- Level 1 (direct dependents of either): `kettle-consumer` (deps on both), `kettle-testkit` (deps on both)
- Level 2 (dependents of level-1 modules): `kettle-compiler-plugin` (deps on `kettle-consumer` and `kettle-testkit`), `kettle-coroutines-runtime` (deps on `kettle-testkit`), `kettle-gradle-plugin` (deps on `kettle-testkit`)
- Level 3: nothing depends on `kettle-compiler-plugin`, `kettle-coroutines-runtime`, or `kettle-gradle-plugin` (no `project(":kettle-compiler-plugin")` / `project(":kettle-coroutines-runtime")` / `project(":kettle-gradle-plugin")` hits anywhere) — closure complete.

`kettle-consumer-support` has zero `project(":...")` declarations at all, so it is NOT in the closure (confirmed, matches the plan's own expectation).

**MODS (re-derived, matches the plan's expected set exactly) = `kettle-mapper kettle-tasty-emitter kettle-consumer kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`** (7 modules).

### Scala-leg check

`grep -h 'kettleScala\(Lts\|Latest\)Version' gradle.properties` → `kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0`. Equal — single-leg gate, no second leg needed.

## PHASE_BASE / PHASE_HEAD sanity

- `FIRST=$(git log --reverse --format=%H -E --grep='^refactor\(127-0[1-4]\)' | head -1)` = `f03bc949a87ebe75403353706a239ca925d22cf2`
- `PHASE_BASE=$(git rev-parse "$FIRST^")` = `0bf9e992b5cb7cb940c42ead17c9eb481306314c` (`docs(127): create phase plan`)
- `git merge-base --is-ancestor 8ae88f03 $PHASE_BASE` → succeeds (exit 0)
- `git diff --name-only 8ae88f03 $PHASE_BASE -- '*/src/*' '*.gradle.kts'` → empty

## Commit range and per-plan attribution

`git log --format='%h %s' $PHASE_BASE..$PHASE_HEAD`:

```
896d16c3 docs(127-04): complete plan summary
7d1f5e81 refactor(127-04): merge unrepresentableReason/Construct into one unrepresentableInfo
f3691c0c docs(127-03): complete plan summary
72b03cd8 refactor(127-03): capture the vararg element name once in targetNames
bec123d2 docs(127-02): complete plan summary
d962b53c refactor(127-02): capture inner-class refusal reasons once in emittableNestedDecls
c5bd9507 docs(127-01): append self-check results to plan summary
54312477 docs(127-01): complete plan summary
f03bc949 refactor(127-01): name the moduleClassPath-implies-objectDef reason in Scala3TastyEmitter
```

`refactor(127-0[1-4])` grep over the same range: exactly 4 commits, one per plan (`f03bc949`=127-01, `d962b53c`=127-02, `72b03cd8`=127-03, `7d1f5e81`=127-04). Every other commit in the range is a `docs(127-0N)` commit. Zero foreign commits in range.

Per-plan attribution (`git diff --name-only <sha>^ <sha>`):

- `f03bc949` (127-01): `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt`
- `d962b53c` (127-02): `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt`
- `72b03cd8` (127-03): `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`
- `7d1f5e81` (127-04): `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`

Each matches its plan's declared files exactly.

## Scope guard

`git diff --name-status $PHASE_BASE $PHASE_HEAD -- '*/src/*' '*.gradle.kts' 'gradle.properties'`:

```
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
```

Exactly the 7 files expected for 127-04's Path A (4 files: `Scala3TypeMapping.kt`, `FunctionMapping.kt`, `KotlinToScala3Mapper.kt`, `ModuleMapping.kt`) plus the 3 files from 127-01/02/03 — all `M`, no extras, no attribution needed.

## Comment-hygiene guard

`git diff $PHASE_BASE $PHASE_HEAD -- <the 7 scope-guard files> | grep '^+' | grep -v '^+++' | grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[0-9]{2,3}-[0-9]{2}'` = **0**

## Worktrees

- `git worktree add --detach $S/wt-127-base 0bf9e992b5cb7cb940c42ead17c9eb481306314c`
- `git worktree add --detach $S/wt-127-head 896d16c370ee509360a963a8b0e1137df56e7c1b`
- `~/.kettle/consumer-cache` cleared before each tree's run; the two trees ran sequentially (base fully finished before head started), never in parallel.

### Shell hazard found and worked around (disclosed, not a phase finding)

The Bash tool's underlying shell is zsh, which applies history-style `:t`/`:r`/`:e`/`:h` modifiers to a bare `$var:literal` parameter expansion (not just inside history expansion). A first attempt at the per-module loop used `:$m:test` unquoted and unbraced, which zsh mangled into `:kettle-mapperest` (eating the leading `t` of `test`), and `for m in $MODS` over an unquoted multi-word string did not word-split at all (zsh's default, unlike bash) — so the loop body ran once with every module name concatenated into a single garbled task selector, which failed and left only a `base.done`/`head.done` sentinel plus a handful of same-session leftover log/`.cases` files from this scratchpad's own history of earlier phases (notably Phase 126's own gate, whose diagnostic text embedbs absolute paths literally containing `wt-126-base`/`wt-126-head`, which is what first exposed the mismatch). All stale leftover `base-*`/`head-*` log, `.cases`, and `.xml` files were deleted from the scratchpad before the real run. The real run used an explicit `bash` script (`run-base.sh`/`run-head.sh`, written with `${m}` braces) invoked via `bash <script>`, which is immune to the zsh modifier/word-split behavior; its results are the ones recorded below. This is an environment/tooling hazard, not a Phase 127 code finding, and is recorded here per `kettle-gradle-build-hygiene`'s "Attributing gate failures" guidance (verify, don't assume) and disclosed rather than hidden.

## Per-module table

Ran sequentially, BASE tree first, then HEAD tree, each via `./gradlew :<module>:test --rerun --continue --no-build-cache --no-configuration-cache --console=plain`, one `./gradlew` invocation per module (not a combined multi-module `--tests` call).

| Module | Base BUILD | Head BUILD | Tests (base/head) | Failures (base/head) | Diff verdict |
|---|---|---|---|---|---|
| kettle-mapper | SUCCESSFUL (5s) | SUCCESSFUL (24s) | 445 / 445 | 0 / 0 | identical |
| kettle-tasty-emitter | SUCCESSFUL (1m 52s) | SUCCESSFUL (2m 9s) | 740 / 740 | 0 / 0 | identical |
| kettle-consumer | SUCCESSFUL (20s) | SUCCESSFUL (20s) | 44 / 44 | 0 / 0 | identical |
| kettle-testkit | SUCCESSFUL (6m 17s) | SUCCESSFUL (6m 15s) | 371 / 371 | 0 / 0 | identical |
| kettle-compiler-plugin | SUCCESSFUL (11m 57s) | SUCCESSFUL (11m 15s) | 666 / 666 | 0 / 0 | identical |
| kettle-coroutines-runtime | SUCCESSFUL (25s) | SUCCESSFUL (26s) | 15 / 15 | 0 / 0 | identical |
| kettle-gradle-plugin | FAILED (31m 45s) | FAILED (31m 56s) | 71 / 71 | 22 / 22 (pre-existing, see below) | identical |

`classname#name PASS|FAIL|SKIP` lines (via `.planning/phases/118-classdefmapping-kt-file-split/scripts/cases.py`) are byte-identical between base and head for all 7 modules (`diff -q` empty on every pair). Every JUnit XML's mtime is after its tree's own launch time, confirming `--rerun` actually executed on both sides (not stale/cached).

### Pre-existing failures (kettle-gradle-plugin, 22, reproduce identically on both sides)

Same 22 `MillPluginCacheNoOpTest`/`SbtPluginCacheNoOpTest`-family testcases Phase 126's own gate found and root-caused: `KettleClasspathOverride.scala:56` references `DerivedJarCache.Companion`, but `DerivedJarCache.kt` declares a plain `class` with no companion object — pre-existing, unrelated to Phase 127, reproducing byte-for-byte on `PHASE_BASE` itself (`diff` between base and head FAIL-line sets is empty).

## Criterion greps (C1-C5), committed content via `git show $REF:<path>`

**C1 — `Scala3TastyEmitter.kt` (`requireNotNull(unit.objectDef)`):**
- `grep -c 'requireNotNull(unit.objectDef) {'`: head **1** / base **0**
- `grep -cE 'requireNotNull\(unit\.objectDef\)\.'`: head **0** / base **1**

**C2 — `NestedClassRouting.kt`:**
- `grep -c '!!'`: head **0** / base **1**
- `grep -c 'innerRefusalReason('`: head **2** / base **3**
- `grep -c 'innerRefusalReason(this, bad)'`: head **0** / base **1**

**C3 — `VarargOverloadDisambiguation.kt`:**
- `grep -c '!!'`: head **0** / base **1**
- `grep -c 'varargElementInternalName?.let { def to it }'`: head **1** / base **0**
- `git show $PHASE_BASE:<path> | grep -n 'varargElementInternalName!!'` → **line 110** (`keyOf(def) to $$"$${def.name}$vararg$$${simpleElementName(d.varargElementInternalName!!)}"`), confirming 127-03's own citation correction (not `:109`)

**C4 — `Scala3TypeMapping.kt` / `FunctionMapping.kt` / `KotlinToScala3Mapper.kt` (Path A):**
- `grep -c 'DeepRecursiveFunction<KTypeRef'` (Scala3TypeMapping.kt): head **1** / base **2**
- `grep -c 'val unrepresentableInfo = DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?>'`: head **1** / base **0**
- `grep -c '!!'` (FunctionMapping.kt): head **0** / base **1**
- `grep -c '!!'` (KotlinToScala3Mapper.kt): head **0** / base **1**
- `git grep -c fallbackConstruct $PHASE_HEAD -- kettle-mapper/src`: **no output** (zero matches) / base (`KotlinToScala3Mapper.kt` alone): **3**

**C5:** per-module table above — all 7 modules byte-identical per-testcase.

## Warning counts

Sequentially, after each tree's own test job finished (never in parallel with the test runs): `./gradlew :T:clean :T:compileKotlin :T:compileTestKotlin --no-build-cache --no-configuration-cache --console=plain 2>&1 | grep -c '^w: '`

| Module | Base | Head | head <= base? |
|---|---|---|---|
| kettle-mapper | 6 | 6 | yes (equal) |
| kettle-tasty-emitter | 70 | 70 | yes (equal) |

## Cleanup

- `git worktree remove --force $S/wt-127-base` and the same for head — both removed.
- `git worktree list` after removal: only the main tree (`896d16c3 [master]`), zero `wt-127-` entries.
- `git status --short | wc -l` = 2 (unchanged): `?? .metals/`, `?? .openidea/` — no foreign-dirty footprint introduced or left behind.
- `ps aux | grep -iE GradleDaemon` after the gate: one idle shared Gradle daemon (pid 15881, started before this session) plus Kotlin compile daemons — none killed, none `--stop`'d, per policy.

## Log and `.cases` file paths (scratchpad, not committed)

- Logs: `$S/base-<module>.log`, `$S/head-<module>.log` for each of the 7 modules, plus `$S/base-<module>-warnings.log`/`$S/head-<module>-warnings.log` for kettle-mapper and kettle-tasty-emitter.
- Cases: `$S/base-<module>.cases`, `$S/head-<module>.cases` for each of the 7 modules.
- `$S` = `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad` (this session's scratchpad; ephemeral, not part of the repo).

## Verdict

PASS. All 7 gate modules identical per-testcase between `PHASE_BASE` and `PHASE_HEAD`; scope guard matches the 7 declared files exactly (4 refactor commits, one per plan); comment-hygiene count 0; C1-C5 all match their expected head/base values, including 127-03's own `:110` (not `:109`) line-number correction; warnings not increased on either touched module; worktrees cleaned up; zero foreign-dirty footprint.
