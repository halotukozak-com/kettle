# Phase 123 Gate Evidence: Two-Worktree Before/After Proof

**Date:** 2026-11-05
**Protocol:** `kettle-gradle-build-hygiene` "Fresh verification runs" / "For a phase-wide before/after proof" — two detached worktrees (phase base, phase HEAD), one `./gradlew :MODULE:test --rerun --continue --no-build-cache` invocation per module per tree, per-testcase JUnit XML diff.

## SHAs

- **PHASE_BASE:** `388d2b840709ffaee74f7f7dd5f20e000d5027b0` (`docs(123): add validation strategy`)
  - Sanity check: `PHASE_BASE` is at the `docs(123): add validation strategy` commit; `git diff --stat $PHASE_BASE "$FIRST^"` (where `$FIRST` = `5fca028a` = the first `(123-01)`/`(123-02)`/`(123-03)` commit) is empty. Confirmed.
- **PHASE_HEAD:** `3325ca26ba1d1b94678da04002b3a8fcf995b3f7` (`refactor: finish NonEmptyString consistency in sidecar format parsing`) — `git rev-parse HEAD` at gate launch.

## Pre-flight

- `git worktree list` at launch: only the main working copy (`master`), no leftover `wt-123-*` worktrees.
- `ps aux | grep -iE "GradleDaemon"`: 3 live Gradle daemons (Gradle 9.8.2, JDK 21/17 corretto, JDK 21 homebrew) belonging to this and prior sessions. Not killed, per protocol.
- Scala matrix check: `gradle.properties` has `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0` — equal, so the matrix is single-leg. Only the default leg was run (no `-PscalaTestVersion=3.3.8` leg).

## Scope Guard

`git diff --name-status $PHASE_BASE $PHASE_HEAD -- . ':(exclude).planning'` returned **28 paths**: the 26-file expected union from this plan's own `<gate_definitions>` block (19 Plan 01/02 files + the 7 Plan 03 `kettle-compiler-plugin` test files), **plus 2 extra paths**:

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt`

Both extra paths are attributed entirely to one commit: `git log --format='%h %s' $PHASE_BASE..$PHASE_HEAD -- <those 2 paths>` returns exactly one hit:

```
3325ca26 refactor: finish NonEmptyString consistency in sidecar format parsing
```

This is a **foreign, non-123 commit** — a separate, explicit, direct user request to finish an in-progress `String`→`NonEmptyString` migration on those two files, left in a non-compiling intermediate state by a concurrent peer session. It is named here by SHA and subject and **excluded explicitly** from the phase's own scope, per this plan's own instruction and the `shared-worktree-foreign-dirty-files` skill's precedent (Phase 122 found `f06e4903` the same way). It is NOT one of this phase's DEDUP-01/02/04 files.

**Result: zero discrepancy.** The phase's own committed `src` diff touches exactly its 26 declared files; the only other touched files are fully attributed to the named foreign commit.

## Cache-Sharing Check

`grep -rln "DerivedJarCache\|defaultCacheRoot" --include="*.kt" kettle-metadata-frontend kettle-consumer kettle-testkit kettle-compiler-plugin kettle-tasty-emitter | grep -v /build/` → zero hits. `DerivedJarCache` lives in `kettle-consumer-support`, outside this gate's 5 modules. The two trees were run **in parallel** (not serialized), per the skill's own stated rule for this case.

## Worktrees

- `git worktree add --detach $SCRATCH/wt-123-base 388d2b84`
- `git worktree add --detach $SCRATCH/wt-123-head 3325ca26`
- Both freshly created (no prior `build/` directory existed in either), so the mere presence of `TEST-*.xml` after the run is itself proof that `--rerun` executed a real build in this session, not an up-to-date no-op.
- Both removed after extraction: `git worktree remove $SCRATCH/wt-123-base`, `git worktree remove $SCRATCH/wt-123-head`. `git worktree list` afterward shows only the main working copy.

## Per-Module Results

| Module | Base BUILD | Head BUILD | Base tests/fail/err/skip | Head tests/fail/err/skip | Per-testcase diff |
|---|---|---|---|---|---|
| kettle-metadata-frontend | BUILD SUCCESSFUL in 28s | BUILD SUCCESSFUL in 54s | 152/0/0/0 | 152/0/0/0 | 0 lines (identical) |
| kettle-consumer | BUILD SUCCESSFUL in 32s | BUILD SUCCESSFUL in 46s | 44/0/0/0 | 44/0/0/0 | 0 lines (identical) |
| kettle-testkit | BUILD SUCCESSFUL in 7m 8s | BUILD SUCCESSFUL in 6m 54s | 371/0/0/1 | 371/0/0/1 | 0 lines (identical) |
| kettle-compiler-plugin | BUILD SUCCESSFUL in 13m 41s | BUILD SUCCESSFUL in 14m 57s | 666/0/0/0 | 666/0/0/0 | 0 lines (identical) |
| kettle-tasty-emitter | BUILD SUCCESSFUL in 2m 32s | BUILD SUCCESSFUL in 2m 3s | 731/0/0/0 | 731/0/0/0 | 0 lines (identical) |

All 5 modules: base and head BUILD verdicts agree (`BUILD SUCCESSFUL` on both sides, every module), and the per-testcase `classname|name|PASS/FAIL/SKIP` diff (sorted, extracted from every `build/test-results/test/TEST-*.xml`) is byte-identical on both sides — **zero added, removed, or changed outcomes anywhere.** The one pre-existing `kettle-testkit` SKIP reproduces identically on both base and head (not a regression; it is the same skipped test on both sides).

**Pass bar met: 5/5 modules identical.**

### kettle-util (head-only, disclosed pure addition)

Per `<gate_definitions>`, `kettle-util` is not one of the 5 before/after gate modules (it did not exist as a dependency surface before this phase's `urlClassLoaderOf` addition in a comparable form) — it runs on HEAD only. `./gradlew :kettle-util:test --rerun --no-build-cache` in the head tree: **BUILD SUCCESSFUL in 6s**, 9 tests / 0 failures / 0 errors / 0 skipped:

- 4 new `dev.kettle.util.ClassLoadingTest` cases (`the given parent is used as is`, `a resource in a listed directory is visible`, `a null parent means the bootstrap loader`, `urls follow the given path order`) — the phase's **only new tests**, a disclosed pure addition, not a before/after comparison target.
- 5 pre-existing `dev.kettle.util.FreshNamesTest` cases, unaffected, all passing.

## Hazard-Excluded Scope Checks (re-run on PHASE_HEAD)

### DEDUP-04 — raw `URLClassLoader(` construction outside the factory and the hazard zone

```
grep -rln "URLClassLoader(" --include="*.kt" . \
  | grep -v '/build/' \
  | grep -v '/emitter/classfile/' \
  | grep -v '/emitter/asm/' \
  | grep -vE 'ModuleFacadeRuntimeBackingTest\.kt|RuntimeBackingPassTest\.kt|ClassFileEditorTest\.kt'
```

Result (2 hits):

- `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt` — `urlClassLoaderOf`'s own body (the designated shared factory; expected).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt:57` — a **KDoc comment** (`* \`URLClassLoader([jar] + [ScalaOracle.classpathEntries], platform)\` -- ...`), not a construction expression. Confirmed by direct read; this is prose describing the pre-migration shape, not a live call site.

**Zero real raw `URLClassLoader(` construction sites remain outside `urlClassLoaderOf`'s own definition and the 3 deferred hazard files** (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt` — all three are inside the concurrent peer session's live ASM-wrapper-migration edit zone and are explicitly excluded from this grep and deferred, see `deferred-items.md`). This matches Plan 03's own confirmed count exactly (15 call sites outside the factory, now fully migrated; the one comment mention is not a site).

### DEDUP-01 — `AnnotationNode` extraction helper, single definition

```
grep -rn "fun <T> AnnotationNode.value" --include="*.kt" . | grep -v /build/
```

Result: exactly one definition, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:64` (`fun <T> AnnotationNode.value(key: String): T? = ...`). The only other `AnnotationNode`-related function found repo-wide is `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt:208`'s private `setAnnotationValue` — a distinct **write** helper (test-fixture mutation), unrelated to the shared **read** extraction logic DEDUP-01 targets, not a duplicate.

### DEDUP-02 — `METADATA_DESC` constant, single definition

```
grep -rln "METADATA_DESC\s*=" --include="*.kt" . | grep -v /build/
```

Result: exactly one definition, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt`. All other previously-duplicating files now reference this constant rather than redefining it (confirmed in Plan 01's own grep-to-zero, re-confirmed here on PHASE_HEAD).

## Log / TSV Paths

All logs and extracted TSVs live under the session scratchpad:
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/123-04/gate-{base,head}-<module>.log`
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/gate-{base,head}-<module>.tsv`

(Session-scoped scratch directory; not committed to the repo. The figures above are the durable record.)

## Verdict

**PASS.** All 5 gate modules (`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-tasty-emitter`) show byte-identical per-testcase PASS/FAIL/SKIP outcomes between `PHASE_BASE` and `PHASE_HEAD`, with matching `BUILD SUCCESSFUL` verdicts on every side. The scope guard confirms the phase's own `src` diff touches only its 26 declared files, with the sole 2 extra paths fully attributed to the named, excluded foreign commit `3325ca26`. The DEDUP-04 hazard-excluded grep-to-zero, DEDUP-01 single-definition, and DEDUP-02 single-definition checks all hold on PHASE_HEAD. `kettle-util`'s 4 new `ClassLoadingTest` cases are the phase's only new tests, a disclosed pure addition, correctly outside the before/after comparison. Worktrees removed; `git worktree list` clean.

This evidence satisfies ROADMAP Phase 123 Success Criterion 4 and clears the gate for closing DEDUP-01, DEDUP-02, and DEDUP-04 in `REQUIREMENTS.md` (Task 2 of this plan).
