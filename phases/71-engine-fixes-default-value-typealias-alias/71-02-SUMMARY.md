---
phase: 71-engine-fixes-default-value-typealias-alias
plan: 02
subsystem: testing
tags: [kotlin-compiler, expect-actual, kmp, typealias, tasty, scalac, kotlin-metadata-jvm, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 70-ground-truth-spike-real-gradle-kmp-build
    provides: "Real Gradle KMP build proof that a jvm() target's single-fragment actualization is byte-identical to a plain jvm() control (KMP-01 Validated)"
provides:
  - "A real kotlinc(kettlePinnedKotlinVersion) -Xmulti-platform/-Xcommon-sources fixture jar (kettle.aliasfix.*: expect class AtomicRef<V> + actual typealias AtomicRef<V> = AtomicReference<V>), exported via actualTypeAliasFixtureElements"
  - "Measured @Metadata shape: FIX-COMMON-USE-SITE-ABBREVIATED/FIX-JVM-USE-SITE-ABBREVIATED/FIX-ALIAS-FACADE/FIX-STDLIB-ARRAYLIST lines"
  - "Measured real-scalac TASTY shapes for a GENERIC top-level alias declaration (LAMBDAtpt) and for a name-based same-package and cross-package alias use-site reference: GT-GENERIC-ALIAS-DECL/GT-ALIAS-REF-PREFIX/GT-ALIAS-REF-PREFIX-CROSS-PACKAGE/GT-ALIAS-REF-SHAPE lines"
affects: [71-03, 71-04, 71-05, 71-06-closing-plan, kettle-mapper, kettle-tasty-emitter]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "JavaExec K2JVMCompiler fixture now covers genuine -Xmulti-platform/-Xcommon-sources/-Xexpect-actual-classes multiplatform compiles, not just plain-kotlinc or cross-version skew -- mirrors the existing skewFixtureKt19 JavaExec recipe exactly (resolvable compiler+stdlib configurations, doFirst-built args, Jar + consumable *Elements configuration, tasks.test CommandLineArgumentProvider wiring)."
    - "-Xcommon-sources requires exact source FILE paths (not directory arguments) to match and split the multiplatform module boundary -- passing a directory silently collapses common/platform into one module and surfaces as an 'expect and corresponding actual are declared in the same module' error with no other symptom."

key-files:
  created:
    - kettle-testkit/src/actualTypeAliasFixture/common/kettle/aliasfix/Atomics.kt
    - kettle-testkit/src/actualTypeAliasFixture/jvm/kettle/aliasfix/AtomicsJvm.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "expect class AtomicRef's own type parameter must be named V (not T), matching java.util.concurrent.atomic.AtomicReference<V>'s own declared name verbatim -- kotlinc's actual-typealias-to-Java-generic-class checker rejects a same-shape-but-differently-NAMED type parameter ('the names of type parameters are different'), measured against this exact fixture. The actual typealias declaration in AtomicsJvm.kt keeps its own <T> naming (that name is irrelevant to the check); only the expect class's internal declaration needed renaming."
  - "-Xexpect-actual-classes and -Xcommon-sources=<exact file paths> (not directories) are both required for the JavaExec compile to genuinely split common/platform into two modules; both were measured necessary via real compiler failures before being added."
  - "FIX-COMMON-USE-SITE-ABBREVIATED measured yes: real kotlinc DOES preserve the alias name at common-file use sites (newRef/readRef), contradicting what might have been assumed needed verification for -- no blocking finding for 71-04 on this axis."
  - "GT-ALIAS-REF-PREFIX-CROSS-PACKAGE measured 'package' (bare SELECTtpt chain, no $package module mention) vs same-package 'package-module' (TYPEREF through a TERMREF to the declaring file's own Atomics$package module value) -- these are genuinely different TASTY shapes, not just a naming variant of the same one."

requirements-completed: []

# Metrics
duration: ~45min
completed: 2026-10-07
---

# Phase 71 Plan 02: KMP-05 Groundwork -- Real Multiplatform Alias Fixture + Generic-Alias TASTY Ground Truth Summary

**A real kotlinc `-Xmulti-platform` compile of `expect class AtomicRef<V>` / `actual typealias AtomicRef<V> = AtomicReference<V>` measures that kotlinc preserves the alias name (`abbreviatedType`) at every use site, common and JVM alike; a real scalac compile measures that a generic top-level `type` alias pickles as a `LAMBDAtpt`-bodied `TYPEDEF` and that its name-based use-site reference differs structurally between same-package (`TERMREF <File>$package`) and cross-package (bare `SELECTtpt` chain, no module mention).**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-10-07
- **Tasks:** 2
- **Files modified:** 1 modified, 4 created

## Accomplishments

- Built a genuinely new JavaExec-driven Gradle fixture (`actualTypeAliasFixtureClasses`/`actualTypeAliasFixtureJar`/`actualTypeAliasFixtureElements`) compiling `kettle.aliasfix.*` with the pinned kotlinc in real `-Xmulti-platform -Xcommon-sources -Xexpect-actual-classes` mode -- the first fixture in this module compiled in genuine multiplatform mode (every prior fixture is plain single-target kotlinc).
- Measured and pinned the real compiled `@Metadata` shape via `ActualTypeAliasFixtureHygieneTest` (4 tests, all green): class inventory (no JVM class for the `expect class`), which facade's `kmPackage.typeAliases` declares each of `AtomicRef`/`Lock`/`Label`, and every use site's `KmType.abbreviatedType` (common-file `newRef`/`readRef`, jvm-file `jvmRef`/`newLock`, and the out-of-jar stdlib `ArrayList` alias via `names()`).
- Measured and pinned the real scalac TASTY shapes via `GenericTypeAliasGroundTruthTest` (4 tests, all green): a generic alias declaration's `LAMBDAtpt`-bodied `TYPEDEF`, a same-package name-based use-site reference (alias name preserved, `TERMREF Atomics$package` prefix), a cross-package name-based use-site reference (bare qualified `SELECTtpt` chain, no module mention), and a real set-then-get execution round trip through the alias end to end.
- Confirmed zero production-source changes: `git diff --stat HEAD -- kettle-tasty-emitter/src/main kettle-mapper/src/main kettle-metadata-frontend/src/main kettle-model/src/main` is empty.
- Re-ran `*TypeAliasGroundTruth*` + `*Scala3TreePickler*` together: all pre-existing tests still green, zero regression.

```
FIX-COMMON-USE-SITE-ABBREVIATED: yes
FIX-JVM-USE-SITE-ABBREVIATED: yes
FIX-ALIAS-FACADE: AtomicRef=AtomicsJvmKt Lock=AtomicsJvmKt Label=AtomicsKt
FIX-STDLIB-ARRAYLIST: classifier=java/util/ArrayList abbreviation=kotlin/collections/ArrayList
```

```
GT-GENERIC-ALIAS-DECL: TYPEDEF,LAMBDAtpt,TYPEPARAM,TYPEBOUNDStpt,TYPEREF,SHAREDtype,TYPEREF,SHAREDtype,APPLIEDtpt,SELECTtpt,SELECT,SELECT,SELECT,TERMREFpkg,IDENTtpt,TYPEREFdirect
GT-ALIAS-REF-PREFIX: package-module
GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package
GT-ALIAS-REF-SHAPE: APPLIEDtpt,IDENTtpt,TYPEREF,TERMREF,SHAREDtype,IDENTtpt,SHAREDtype
```

## Task Commits

Each task was committed atomically:

1. **Task 1: Real multiplatform-compiled actual-typealias fixture jar + metadata hygiene test** - `3b6e4023` (feat)
2. **Task 2: Ground-truth the scalac TASTY shapes for a generic alias declaration and a name-based alias use-site reference** - `77f0d891` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - added `kettlePinnedKotlinVersion`, `kotlinPinnedCompiler`/`kotlinPinnedStdlib` configurations, `actualTypeAliasFixtureClasses` (JavaExec) + `actualTypeAliasFixtureJar` + `actualTypeAliasFixtureElements`, and `tasks.test` wiring (`-Dkettle.actualTypeAliasFixture.jar`)
- `kettle-testkit/src/actualTypeAliasFixture/common/kettle/aliasfix/Atomics.kt` - `expect class AtomicRef<V>`, `newRef`/`readRef`, `typealias Label`, `names(): ArrayList<String>`
- `kettle-testkit/src/actualTypeAliasFixture/jvm/kettle/aliasfix/AtomicsJvm.kt` - `actual typealias AtomicRef<T> = AtomicReference<T>`, `typealias Lock`, `newLock`, `jvmRef`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt` - 4 tests measuring and pinning the fixture jar's real `@Metadata` shape
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt` - 4 tests measuring and pinning the real scalac TASTY shapes for a generic alias declaration and its use sites

## Decisions Made

- **`expect class AtomicRef<V>`, not `<T>`.** The plan's literal fixture text used `<T>` for the expect class's own type parameter. A real compile failed with `atomicRef: expect and corresponding actual are declared in the same module` cascading into an unresolved-`AtomicReference` error; the root cause, isolated via a manual CLI probe before touching the Gradle build, is that kotlinc's actual-typealias-to-Java-generic-class checker compares the expect's own type-parameter name against the real Java class's declared name (`V` for `java.util.concurrent.atomic.AtomicReference<V>`) and rejects a mismatch, independent of what name the `actual typealias` declaration itself uses. Renaming only the expect class's internal parameter to `V` (leaving `AtomicsJvm.kt`'s own `actual typealias AtomicRef<T> = AtomicReference<T>` and every use-site `<T>` untouched) fixed it with no other change. This is a Rule 1 (bug) / Rule 3 (blocking) auto-fix: necessary to make the real compile succeed at all, discovered only by actually running the pinned kotlinc, not knowable from the plan text alone.
- **`-Xexpect-actual-classes` added.** The pinned kotlinc 2.4.0 CLI gates `expect`/`actual` classes (including `actual typealias`) behind this still-Beta flag; without it the compile fails with the same "same module" symptom as above. Added once isolated via `-X` help output. Rule 3 (blocking).
- **`-Xcommon-sources` needs exact file paths, not directories.** Passing `commonDir.absolutePath`/`jvmDir.absolutePath` as the compiled sources (with `-Xcommon-sources` pointing at one file inside `commonDir`) silently failed to split the module boundary -- scalac's directory expansion produces a path that does not string-match the `-Xcommon-sources` argument. Switched to walking each directory and passing every `.kt` file's own absolute path explicitly, matching a manual CLI probe that was confirmed to work before being ported into the Gradle task. Rule 3 (blocking).
- **Companion-object frozen constants, not bare println.** Task 2's TASTY shapes are pinned as `GENERIC_ALIAS_TAGS`/`GENERIC_ALIAS_REF_TAGS`/`MONO_ALIAS_REF_TAGS`/`ALIAS_REF_PREFIX`/`ALIAS_REF_PREFIX_CROSS_PACKAGE` constants with hard `assertEquals`, matching `TypeAliasGroundTruthTest`'s own established convention (pin-and-assert, not just print-and-observe) -- every `GT-*` line is still printed first, for evidence, before the assertion runs.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1/3] `expect class AtomicRef<V>`, not `<T>` as the plan's fixture text specified**
- **Found during:** Task 1 (first real compile attempt)
- **Issue:** The plan's literal `expect class AtomicRef<T>(initial: T) { ... }` fails a real kotlinc 2.4.0 compile against `actual typealias AtomicRef<T> = AtomicReference<T>` with `atomicRef: expect and corresponding actual are declared in the same module` (cascading to an unresolved-reference error) -- isolated to a type-parameter-name mismatch against the real Java class's own declared name (`V`).
- **Fix:** Renamed only the expect class's own type parameter from `T` to `V` in `Atomics.kt` (one file); `AtomicsJvm.kt`'s `actual typealias AtomicRef<T> = AtomicReference<T>` and every use-site `<T>` are unchanged, matching the plan's acceptance-criteria text for `AtomicsJvm.kt` verbatim.
- **Files modified:** `kettle-testkit/src/actualTypeAliasFixture/common/kettle/aliasfix/Atomics.kt`
- **Verification:** `./gradlew :kettle-testkit:actualTypeAliasFixtureJar` succeeds; `unzip -l` on the resulting jar shows `AtomicsKt.class`/`AtomicsJvmKt.class` and no `AtomicRef.class`.
- **Committed in:** `3b6e4023` (Task 1 commit)
- **Note:** this means the plan's own acceptance-criteria substring check `Atomics.kt` contains `expect class AtomicRef<T>` does NOT literally hold against the real, compiling fixture -- the real, measured, correct text is `expect class AtomicRef<V>`. This is a plan-authoring assumption invalidated by real measurement, not a defect in the committed fixture.

**2. [Rule 3] Added `-Xexpect-actual-classes` and switched `-Xcommon-sources` to explicit file paths**
- **Found during:** Task 1 (same compile attempts)
- **Issue:** Without `-Xexpect-actual-classes`, the pinned kotlinc 2.4.0 CLI rejects `expect`/`actual` classes outright (still Beta). Separately, passing source DIRECTORIES (rather than individual file paths) to `-Xcommon-sources`/the source-file argument list silently fails to split common/platform into two modules.
- **Fix:** Added `-Xexpect-actual-classes` to the JavaExec args; changed the `doFirst` block to `walkTopDown()` each source directory and pass every `.kt` file's own absolute path explicitly, both as the compiled sources and as the (now multi-file-capable, comma-joined) `-Xcommon-sources` value.
- **Files modified:** `kettle-testkit/build.gradle.kts`
- **Verification:** `./gradlew :kettle-testkit:actualTypeAliasFixtureJar` succeeds end-to-end; `./gradlew :kettle-testkit:compileTestKotlin --configuration-cache` reports zero configuration-cache problems mentioning `actualTypeAlias`.
- **Committed in:** `3b6e4023` (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1/3 -- real-compile-blocking issues discovered only by running the pinned kotlinc; no scope creep, no architectural change).
**Impact on plan:** Both fixes were required just to get the fixture to compile at all; the measured `@Metadata` and TASTY shapes documented above are otherwise exactly what the plan asked for.

## Issues Encountered

- **Concurrent-wave git index contamination (process note, not a code issue).** This plan ran concurrently with 71-01 in the same working directory (shared `.git` index, not separate worktrees). After staging Task 1's four files with a scoped `git add`, a `git status` recheck showed them folded into 71-01's own commit (`1b5bed5e`) alongside `ROADMAP.md`/`STATE.md`/`71-01-SUMMARY.md` -- a genuine race between two agents' `git add`/`git commit` calls against the same index, not a mistake by either agent's own `git add` invocation. The 71-01 agent independently detected and corrected this by amending its own commit down to its own 3 files (`52de5549`), which returned this plan's 4 files to the working tree uncommitted; they were then committed cleanly under this plan's own two commits (`3b6e4023`, `77f0d891`) with no further contamination. No destructive git command was run by this agent at any point; recovery was a plain `git reset HEAD -- <3 foreign paths>` (index-only, working-tree-safe) followed by a re-check, not a revert/checkout/amend of anyone else's work.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The `actualTypeAliasFixtureElements` configuration and its measured `FIX-*` metadata shape, plus the `GT-*` TASTY shapes, are the measured premises plans 71-03..71-05 need to design the alias-name-preserving pickler change against.
- `FIX-COMMON-USE-SITE-ABBREVIATED: yes` means there is **no** blocking finding for 71-04 on that axis -- real kotlinc already preserves the alias name at common-file use sites, same as at jvm-file use sites.
- `GT-ALIAS-REF-PREFIX` (same-package) vs `GT-ALIAS-REF-PREFIX-CROSS-PACKAGE` (cross-package) are genuinely different TASTY shapes (`TERMREF <File>$package` vs a bare `SELECTtpt` chain) -- 71-03's pickler work needs to account for both, not assume one generalizes to the other.
- Per this project's `kettle-gsd-plan-bookkeeping` skill, KMP-05 itself is NOT ticked in `REQUIREMENTS.md` by this plan -- that is the closing plan's (71-06) exclusive responsibility.
- Zero bytes changed under `kettle-tasty-emitter/src/main`, `kettle-mapper/src/main`, `kettle-metadata-frontend/src/main`, or `kettle-model/src/main` -- this plan's own scope boundary (measurement-only, as its frontmatter's `files_modified` anticipated) holds exactly.

## Self-Check: PASSED

All 6 created/modified files confirmed present on disk; both task commits (`3b6e4023`, `77f0d891`) confirmed present in `git log --oneline --all`.

---
*Phase: 71-engine-fixes-default-value-typealias-alias*
*Completed: 2026-10-07*
