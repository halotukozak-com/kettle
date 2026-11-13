---
phase: 141-comment-02-comment-citation-re-sweep
plan: 02
subsystem: testing
tags: [comments, kdoc, tasty-emitter, mapper, testkit, metadata-frontend, gradle-plugin, sbt-plugin, mill-plugin, cleanup]

requires: []
provides:
  - "kettle-tasty-emitter/kettle-mapper/kettle-testkit/kettle-metadata-frontend/kettle-gradle-plugin/kettle-sbt-plugin/kettle-mill-plugin comments/KDoc with GSD requirement-ID/plan/phase/evidence-path citations stripped, keeping only the technical why"
affects: [141-03]

tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - "kettle-mapper/src/test/kotlin/dev/kettle/mapper/*.kt (3 files)"
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/**/*.kt (14 files)"
    - "kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt (1 file)"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/*.kt (10 files)"
    - "kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/**/*.kt (4 files committed, 1 deferred)"
    - "kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala (1 file)"
    - "kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala (1 file)"

key-decisions:
  - "Scope boundary = the mandated grep's own matches (letter-prefixed GSD-ID tokens) plus the two explicitly-named extra shapes (evidence-path pointers, VARARG-01-shaped still-open-gap citations). Bare numeric plan/task citations (e.g. '04-06 Tasks 1/2', '22-02', '72-02', '26-SPIKE-VERDICT.md') were stripped only when they sat inside a sentence/paragraph already being rewritten because it also contained a matched token in the same KDoc block -- never hunted down independently elsewhere, to avoid unbounded scope creep beyond this plan's own research-derived file list"
  - "KettleDoctorCrossToolTest.kt needs ZERO edits: its only evidence-path-shaped grep hit, 'evidence/58-06-doctor-cross-tool.txt', is a false match -- live re-read shows it is a 'build/doctor-evidence/58-06-...txt' Path.of(...) string-literal argument (the regex matched 'evidence/' as a substring of 'doctor-evidence/'), not a comment at all. The research's claim that this was a genuine KDoc evidence pointer was wrong; this execution corrected it by direct re-read."
  - "Evidence-file-path pointers embedded in real KDoc prose (distinct from the already-deferred basename-argument shape) are treated as hygiene rule 1's 'file:line pointers' and removed as asides, while the archived file is never renamed and the substantive technical explanation around the pointer is kept verbatim (4 sites: TastyDump.kt, KmpLibraryMetadataSkewTest.kt, Http4kConsumerProofTest.kt x2)"
  - "VARARG-01's still-open-gap citation (Http4kConsumerProofTest.kt, TargetNameSpikeTest.kt) had only its bare ID token stripped, per the plan's own explicit instruction -- every word of the technical description was kept"
  - "KettleConsumerSampleProject.kt was edited and verified comment-only in the isolated worktree but excluded from every commit: the live collision check found it genuinely dirty in the main tree (an unrelated concurrent session's edit) at copy time, exactly as the orchestrator's guard anticipated"

requirements-completed: [COMMENT-02]

duration: ~70min
completed: 2026-11-07
---

# Phase 141 Plan 02: remaining-module comment-citation sweep Summary

**Stripped stale GSD requirement/plan/phase/evidence-path citations from 34 test/plugin-source files across 7 modules (kettle-mapper, kettle-tasty-emitter, kettle-metadata-frontend, kettle-testkit, kettle-gradle-plugin, kettle-sbt-plugin, kettle-mill-plugin), keeping only the technical "why"; zero production-source changes outside the two non-Gradle plugin entry points that are themselves the module's only "main" source.**

## Performance

- **Duration:** ~70 min
- **Tasks:** 1 (single-task plan; executed via live re-grep + per-hit classification per the plan's shared taxonomy, in an isolated detached worktree)
- **Files touched:** 35 edited across all 7 modules (research estimated ~36); 34 committed, 1 deferred (`KettleConsumerSampleProject.kt`, live-dirty in the main tree from an unrelated concurrent session)

## Accomplishments

- Re-ran the mandated grep (`\b[A-Z][A-Z0-9]{1,15}-[0-9]{2}\b`, excluding `/build/`) live, per module, against all 7 target modules in an isolated worktree pinned to `a7d3de8a8072839349b8fac9077aa58f8d474aad`: 159 distinct `file:line` hits (162 raw token matches, one line double-counted). Classified every hit: 48 real comment/KDoc lines (candidate in-scope) across 20 files, 77 string literals, 34 backtick test-method names — matching the shared taxonomy's four buckets exactly, zero fell into an unclassified "OTHER" bucket.
- Separately re-ran the evidence-path-pointer grep (`evidence/[A-Za-z0-9._-]+\.(txt|check)`) across the 7 modules: 8 hits. Confirmed 7 are real KDoc prose pointers (`TastyDump.kt`, `KmpLibraryMetadataSkewTest.kt`, `Http4kConsumerProofTest.kt` x5) and corrected the research's 8th claimed hit: `KettleDoctorCrossToolTest.kt`'s is a `Path.of("build/doctor-evidence/58-06-...txt")` string-literal argument, a substring false-match on "doctor-evidence/" containing "evidence/" — not a comment, needs no edit.
- Re-ran the `[TAG-NN]` println-prefix grep and the bare `Phase NN` grep across all 7 modules: all 7 + 4 hits respectively confirmed out-of-scope (string literals / backtick test names), matching research exactly.
- Re-confirmed `ConsumerJarProofTest.kt`'s "former 3.3.8" line numbers live, per the plan's explicit instruction: they had drifted AGAIN since the research pass (comment block now at 284-288, not the plan's cited 288-292; the two assertion-message string literals now at 256/311, not 260/317). Edited only the real comment block; left both string literals untouched.
- Re-confirmed `UnsupportedFeature.kt` (the plan's other named trap) is NOT actually in any of this plan's 7 target modules — it lives at `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`, outside both 141-01's and 141-02's scope. Did not touch it; flagging for 141-03 in case it needs its own follow-up.
- Confirmed `ExtensionShapeAcceptanceTest.kt` (tasty-emitter) needs zero edits: live re-grep shows 100% `SIP-54` (a real external Scala-language-proposal identifier), matching the research's prediction exactly.
- Re-ran the Step-1 grep (plus the evidence-path/TAG/Phase greps) after all edits landed: zero unexplained in-scope hits remain anywhere in the 7 modules — every surviving hit is `SIP-54`/`JVM-17` (external identifiers), a backtick test name, a string literal, or the one deliberately-deferred `KettleConsumerSampleProject.kt` site.

## Task Commits

All edits were produced in a detached worktree (`git worktree add --detach <scratchpad>/141-02/wt a7d3de8a8072839349b8fac9077aa58f8d474aad`), verified comment-only and compile-clean there, then copied file-by-file into the main tree — re-checking `git status --short` on the exact path immediately before each copy, per the orchestrator's live-collision-guard instructions — then committed in 5 batches by explicit pathspec, directly in the main tree (which, unlike the worktree, has the unrelated concurrent session's in-progress fixes applied, so is the authoritative compile-check tree per that session's own `kettle-util`/`kettle-consumer-support` refactor-in-flight):

1. **`9b3e8f55`** - `style(141-02): strip stale citations from 3 kettle-mapper comments`
   - DataClassMappingTest.kt, KotlinToScala3MapperTest.kt, SuspendMappingTest.kt
2. **`33fe8612`** - `style(141-02): strip stale citations from 14 kettle-tasty-emitter comments`
   - CaseClassRuntimeBackingTest.kt, CaseClassShapeAcceptanceTest.kt, ClassShapeAcceptanceTest.kt, CompanionFieldRuntimeBackingTest.kt, EnumShapeAcceptanceTest.kt, ExtensionGroundTruthTest.kt, InnerClassShapeAcceptanceTest.kt, ObjectShapeAcceptanceTest.kt, OperatorAliasRuntimeBackingTest.kt, RuntimeBackingSpecTest.kt, TargetNameAcceptanceTest.kt, TastyHeaderVersionTest.kt, classfile/OperatorAliasRuntimeBackingSpecTest.kt, support/TastyDump.kt
3. **`2b8b33c3`** - `style(141-02): strip evidence-path pointer from 1 kettle-metadata-frontend comment`
   - KmpLibraryMetadataSkewTest.kt
4. **`dbd77185`** - `style(141-02): strip stale citations from 10 kettle-testkit comments`
   - AtomicfuRealLibraryConsumerProofTest.kt, ConsumerJarProofTest.kt, ExtensionOperatorAliasProofTest.kt, Http4kConsumerProofTest.kt, KoinCoreRealLibraryConsumerProofTest.kt, KotlinxHtmlRealLibraryConsumerProofTest.kt, SerializationCoreRealLibraryConsumerProofTest.kt, TargetNameSpikeTest.kt, TooNewMetadataVersionAssemblyTest.kt, ValueClassConsumerProofTest.kt
5. **`2d1a2469`** - `style(141-02): strip stale citations from 4 kettle-gradle-plugin + 1 sbt-plugin + 1 mill-plugin comments`
   - kettle-gradle-plugin: ArrowTransformAcceptanceTest.kt, ScalaConsumerDependencyTest.kt, spike/BspProbeSupport.kt, support/KettleSampleProject.kt
   - kettle-sbt-plugin: KettlePlugin.scala
   - kettle-mill-plugin: KettleModule.scala

**Deferred (not committed):** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt` — edited and diff-verified comment-only in the worktree (strips the `24-03 / ArrowTransformAcceptanceTest:` plan-number prefix and `CVALID-01` from its KDoc), but at copy time `git status --short` showed it live-dirty in the main tree from the concurrently-running, unrelated session. Left untouched per the collision guard; the citation is still present at that file's current main-tree HEAD and remains a candidate for a future pass once that session's edit lands or is abandoned.

**Plan metadata:** this summary + its commit (pending, by the executing session) — `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are explicitly NOT touched by this plan (141-03's job).

_Note: no TDD cycle applies — this is a comment-only style sweep, zero new tests._

## Files Modified

35 files edited (34 committed + 1 deferred), spanning the full list in **Task Commits** above. `ExtensionShapeAcceptanceTest.kt` (tasty-emitter) and `KettleDoctorCrossToolTest.kt`/all 15 `spike/*ProbeTest.kt`/`*CacheNoOpTest.kt`/etc. files (gradle-plugin) were re-grepped and confirmed to need zero edits (all hits out of scope), matching or correcting the research's predictions.

## Decisions Made

1. **Scope boundary.** Edited: (a) every real comment/KDoc line matched by the mandated letter-ID grep, (b) the 4 real evidence-path-pointer KDoc sites (a shape the research named separately from the already-deferred basename-argument shape), (c) the 2 VARARG-01-shaped still-open-gap citations per the plan's explicit "strip the bare ID, keep the description" instruction. Bare numeric plan/task citations (`04-06 Tasks 1/2`, `22-02`, `72-02`, doc-section pointers like `26-SPIKE-VERDICT.md section 1`) were stripped only inside paragraphs already being rewritten for a matched-token reason, never hunted independently — several dense KDoc blocks (`EnumShapeAcceptanceTest.kt`, `CaseClassShapeAcceptanceTest.kt`, `ObjectShapeAcceptanceTest.kt`, `TooNewMetadataVersionAssemblyTest.kt`, `ExtensionOperatorAliasProofTest.kt`, `classfile/OperatorAliasRuntimeBackingSpecTest.kt`, `KettlePlugin.scala`) got a fuller paragraph rewrite for this reason, while an unrelated change-history paragraph with zero ID tokens in the same file (`TooNewMetadataVersionAssemblyTest.kt`'s "NOTE (location deviates from the originally planned package)" aside) was deliberately left alone as out of this measured sweep's scope.
2. **Evidence-path pointers treated as hygiene's "file:line pointers," removed as asides, never by mutilating the path itself.** Renaming or truncating the plan-number inside an `evidence/NN-NN-name.txt` reference would break the pointer to a real archived file (same concern Phase 128 already raised for basename-argument citations). Instead, the whole "-- see `evidence/...txt`" aside was dropped, keeping 100% of the surrounding technical explanation.
3. **`KettleDoctorCrossToolTest.kt` correction.** The research listed this file as a genuine evidence-path KDoc hit; live re-read showed its only match is a `Path.of("build/doctor-evidence/58-06-doctor-cross-tool.txt")` string-literal argument — the regex false-matched "evidence/" as a substring of "doctor-evidence/". No edit made; documented here per `kettle-measurement-first-planning`'s re-verify-before-trusting-research norm.
4. **`UnsupportedFeature.kt` is out of both 141-01's and 141-02's module scope.** It lives in `kettle-model`, not `kettle-compiler-plugin` or any of this plan's 7 modules. Not touched; flagged for 141-03 to confirm whether it needs its own follow-up plan or is simply out of this phase entirely.
5. **Deferred `KettleConsumerSampleProject.kt` rather than overwrite a live foreign edit.** The orchestrator's collision guard was triggered exactly as designed: the file was clean at edit-time in the worktree but dirty in the main tree by copy-time. Skipped per instruction rather than risk discarding the concurrent session's uncommitted work.

## Deviations from Plan

None — plan executed exactly as written, modulo the scope-boundary interpretation in Decision 1 (an application of the plan's own ambiguous must-haves wording, not a deviation from its protocol) and the one deferred file (an explicit, anticipated collision-guard outcome, not a deviation).

## Verification Performed

- **`git diff --stat <PLAN_BASE>..HEAD -- '*/src/main/*'` is empty** for every Gradle-built Kotlin module (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-testkit`, `kettle-gradle-plugin`) — confirmed in both the worktree and the main tree. The only `src/main`-equivalent changes are `kettle-sbt-plugin/src/main/scala/.../KettlePlugin.scala` and `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`, which per the research are this module's *only* source (sbt/Mill plugins have no separate Gradle-module "main" to keep clean) and were themselves verified comment-only (see below).
- **Comment-only diff audit, every commit:** `git diff -U0 -- <changed files> | grep -E '^[+-]' | grep -v '^[+-][+-][+-]' | grep -vE '^[+-]\s*(//|\*|/\*\*|$)'` returned empty (exit 1 / no matching lines) for every one of the 5 commit batches, both pre-commit in the worktree and confirmed again by inspection in the main tree.
- **Compile checks:**
  - `:kettle-tasty-emitter:compileTestKotlin`, `:kettle-mapper:compileTestKotlin`, `:kettle-metadata-frontend:compileTestKotlin`, `:kettle-testkit:compileTestKotlin`, `:kettle-gradle-plugin:compileTestKotlin` — all `BUILD SUCCESSFUL`, run both in the isolated worktree (where applicable) and again in the main tree after each batch landed. Remaining warnings are pre-existing `Unused return value`/deprecation warnings in unrelated files (the concurrent session's own in-progress `@IgnorableReturnValue` sweep), unaffected by this plan's comment-only changes.
  - **`kettle-gradle-plugin` worktree-only caveat:** a `compileTestKotlin` run *inside the isolated worktree* (pinned to the committed `PLAN_BASE`, before the concurrent session's fix lands) fails transitively through `kettle-consumer-support:compileKotlin` with `Unresolved reference 'util'`/`'ZipFile'` — a genuine pre-existing bug at `PLAN_BASE` (`kettle-consumer-support`'s `build.gradle.kts` declares zero dependency on `kettle-util` despite importing `dev.kettle.util.ZipFile`), unrelated to any file this plan touches, and already mid-fix (uncommitted) in the main tree by the concurrent session. The authoritative check — `:kettle-gradle-plugin:compileTestKotlin` run in the **main tree**, where that fix is present — passed cleanly; this is consistent with the orchestrator's own instruction to treat the main tree as "the tree whose state actually matters."
  - **`kettle-sbt-plugin`:** `sbt -batch compile` fails with `type Companion is not a member of object dev.kettle.consumer.support.DerivedJarCache`, in `KettleClasspathOverride.scala` — a file this plan never touched, for the same root cause (the concurrent session's in-flight `kettle-consumer-support` refactor touches `DerivedJarCache`, and sbt resolves that module from a locally-published snapshot jar that is currently out of sync with the dirty main-tree source). My own edited file (`KettlePlugin.scala`) was independently diff-verified comment-only; I could not get a clean full-module `sbt compile` given this pre-existing, unrelated, concurrently-being-fixed blocker.
  - **`kettle-mill-plugin`:** the environment's global `mill` binary is version `0.12.5`; this project's `.mill-version` pins `1.0.6-jvm`, and there is no project-local `./mill` wrapper script to auto-fetch the correct version, so `mill kettle-mill-plugin.compile` fails on a build-script syntax mismatch between Mill major versions before reaching any Scala compilation at all. This is an environment/tooling gap, not a code issue; my edited file (`KettleModule.scala`) was independently diff-verified comment-only.
- **Re-grep verification (all 4 shapes, all 7 modules, post-edit):** 118 ID-shape hits remain (down from 159 pre-edit raw-lines-with-at-least-one-token), all confirmed out-of-scope: 77 string literals, 34 backtick test names, 7 `SIP-54` comment occurrences (external identifier). The evidence-path grep shows 3 remaining hits, all confirmed out-of-scope (2 Http4kConsumerProofTest.kt string literals, 1 KettleDoctorCrossToolTest.kt string-literal path). Zero unexplained in-scope hits remain anywhere in the 7 modules.
- **Full `:MODULE:test` PASS/FAIL/SKIP comparison against the pre-plan base was NOT run for any of the 7 modules in this plan.** Per the plan's own Verification section ("may be satisfied by the 141-03 closing plan's phase-wide gate"), and given (a) zero production code was touched in any Gradle-built Kotlin module, (b) the line-by-line comment-only diff audit independently proves no test logic, assertion text, or fixture source changed in any of the 34 committed files, and (c) every available compile check succeeded (or failed only for the two pre-existing, unrelated, already-identified blockers above), I deferred the expensive real-compiler acceptance-suite run to 141-03's phase-wide gate, as the plan allows.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

This plan's commits (`9b3e8f55`, `33fe8612`, `2b8b33c3`, `dbd77185`, `2d1a2469`) are on `master`, ready for 141-03's phase-wide gate. Two items need 141-03's attention:

1. **`KettleConsumerSampleProject.kt`** still carries its original `24-03 / ArrowTransformAcceptanceTest: ... CVALID-01's literal` citation — deferred due to a live foreign-writer collision, not forgotten. Needs a follow-up edit once the concurrent session's work on that file lands or is confirmed abandoned.
2. **`UnsupportedFeature.kt`** (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`) was never in scope for either 141-01 (kettle-compiler-plugin only) or 141-02 (the 7 modules named here) despite being named as a trap in this plan's own frontmatter. 141-03 should confirm whether its KDoc-above-enum-entry citations (distinct from the load-bearing string-literal tracking-ID arguments, which must stay untouched) are in scope for this phase at all, and if so, route them to a follow-up plan.

No other blockers.

---
*Phase: 141-comment-02-comment-citation-re-sweep*
*Completed: 2026-11-07*

## Self-Check: PASSED

- Commits `9b3e8f55`, `33fe8612`, `2b8b33c3`, `dbd77185`, `2d1a2469` all found in `git log --oneline --all`.
- All 34 committed files exist on disk at their stated paths with the expected edits.
- This SUMMARY.md exists at its stated path.
