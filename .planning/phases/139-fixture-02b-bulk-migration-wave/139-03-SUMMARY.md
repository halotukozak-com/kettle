---
phase: 139-fixture-02b-bulk-migration-wave
plan: 03
subsystem: testing
tags: [plugin-derive-fixtures, migration, kmp, companion, copy, abstract-defaults]
requires: [139-01]
provides:
  - 34 folder fixtures covering 27 string-embedded acceptance tests of 8 classes
affects: [139-05, 139-06, 139-07, 139-08]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CopyPartialApplicationAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DottedSourceFileFacadeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultArgumentAcceptanceTest.kt
  deleted:
    - CompanionFactoryAcceptanceTest.kt, CompanionFactoryRelocationAcceptanceTest.kt, CallableReferenceAcceptanceTest.kt, ExpectActualDefaultAcceptanceTest.kt (every test of these classes migrated, nothing left in them)
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{copypartial,compfactory,compreloc,callableref,expectactual,actualalias,dottedfacade,abstractdefault}-*
requirements-completed: [FIXTURE-02b]
completed: 2026-11-10
---

# Phase 139 Plan 03: Copy, companion, kmp, callable-reference and abstract-default migration Summary

Eight acceptance classes (Copy partial application, companion factory and relocation, callable reference, expect/actual defaults, actual typealias, dotted facade, abstract-member defaults) now run their Scala-consumer halves as 34 pluginDeriveFixtures folders, each restoring the original's emit-time checks; the three abstract-default legs that were failing as [E018] now pass.

## Counts

- Manifest rows: 31 = 25 migrate + 2 split + 4 stays-derive-only (28 original tests are replaced by fixtures; the 2 split rows keep their derive-only Kotlin half).
- Folders created: 34 (copypartial 7, compfactory 2, compreloc 8, callableref 2, expectactual 8, actualalias 1, dottedfacade 1, abstractdefault 5). The task-1 commit body says "18 fixture folders"; the correct number is 19 (copypartial is 7, not 6) -- the commit message was not rewritten.
- Class-restricted run (PluginDeriveFixtureFactoryTest + the 6 surviving classes): 90/90 passed. Full `:kettle-compiler-plugin:test`: 710 cases = 583 PASS / 127 FAIL.
- Parity against 139-BEFORE-plugin.cases (script exit 0): removed=25 (the migrated @Tests; 16 FAIL + 9 PASS), added=34 (all PASS factory cases), FAIL->PASS=3, unexplained=0.
- manifest_check.py --final with --floor-rev: OK (rows=31, waivers=1).

## Mapping (old class # test -> folder(s) -> expect)

| Original | Disposition | Folder(s) | Expect | Checks |
|---|---|---|---|---|
| Copy # a trailing field can be omitted from copy and keeps its current value | migrate | copypartial-a-trailing-field-can-be-omitted-from-copy-and | success | W+S |
| Copy # a LEADING field can be omitted when the fields have distinct JVM types | migrate | copypartial-a-leading-field-can-be-omitted-when-the-fields | success | W+S |
| Copy # a zero-argument copy returns an equal value | migrate | copypartial-a-zero-argument-copy-returns-an-equal-value | success | W+S |
| Copy # the full-arity copy still works unchanged -- regression | migrate | copypartial-the-full-arity-copy-still-works-unchanged | success | W+S |
| Copy # a three-field data class supports every shipped omission shape | migrate | copypartial-a-three-field-data-class-supports-every-shipped | success | W+S |
| Copy # a same-JVM-type data class keeps the documented partial | migrate | copypartial-a-same-jvm-type-data-class-keeps-the-documented-a (trailing, success) / -b (leading, compile-error) | success, compile-error | W+S |
| Copy # no Kettle warning and no runtime-backing skip is produced for any of these fixtures | stays-derive-only | - | - | - |
| CompanionFactory # operator fun invoke bare factory call | migrate | compfactory-a-companion-object-with-operator-fun-invoke-is | success | W+S |
| CompanionFactory # plain non-operator factory method | migrate | compfactory-a-companion-object-with-a-plain-non-operator | success | W+S |
| CompanionFactoryRelocation # 8 tests | migrate | compreloc-a-bare-qualified-reference-to-the-companion, -an-explicit-import-of-the-companion-resolves, -the-reduced-arity-factory-still-drops-both-the, -the-full-arity-factory-still-executes, -the-full-arity-factory-accepts-the-companion, -the-companion-handle-s-own-static-type-exposes, -an-enum-with-a-same-named-factory-keeps-today-s, -a-class-without-a-companion-keeps-its-same | success x8 | W+S (3 .kt files) |
| CallableReference # 2 tests | migrate | callableref-a-kotlin-function-taking-a-function-type-is, callableref-a-kotlin-function-typed-parameter-built | success x2 | W+S |
| ExpectActualDefault # greet | migrate | expectactual-greet-is-callable-with-and-without-the-expect-a/-b | success x2 | W+S |
| ExpectActualDefault # Greeter | migrate | expectactual-greeter-s-constructor-and-hello-are-both-a/-b | success x2 | W+S |
| ExpectActualDefault # sum3 | migrate | expectactual-sum3-is-callable-with-zero-one-and-two-of-its | success | W+S |
| ExpectActualDefault # middle | migrate | expectactual-middle-s-non-trailing-expect-only-default-can-a/-b/-c | success x3 | W+S |
| ActualTypeAlias # a monomorphic actual typealias is nameable and executable | migrate | actualalias-a-monomorphic-actual-typealias-is-nameable-and | success | W+S |
| ActualTypeAlias # no classfile of its own; same tasty set as ordinary typealias | stays-derive-only | - | - | - |
| DottedSourceFileFacade # a dotted source file derives a legal facade module | stays-derive-only | - | - | - |
| DottedSourceFileFacade # top-level members and the alias of a dotted file | migrate | dottedfacade-top-level-members-and-the-alias-of-a-dotted | success | W+S+files |
| AbstractMember # Scala calls interface and abstract-class default-valued members (parameterised 1.8 / 21) | split | abstractdefault-scala-calls-interface-and-abstract-class-a (jvm 1.8) / -b (jvm 21) | success x2 | W+S+jt |
| AbstractMember # -Xjvm-default=disable fallback | split | abstractdefault-xjvm-default-disable-still-resolves-via-the-svc | success | W+S+xa+jt |
| AbstractMember # a Scala class implementing the interface calls the defaulted overload | migrate | abstractdefault-a-scala-class-implementing-the-interface-calls-a (runGreeting) / -b (runSvc) | runtime-error x2 | W+S+jt |

## FAIL -> PASS (allowed improvement, recorded)

- AbstractMemberDefaultArgumentAcceptanceTest `[1] 1.8`, `[2] 21` and `-Xjvm-default=disable still resolves via the Svc DefaultImpls fallback(Path)`: the Kotlin cases remain (derive + patched-bytecode half, no scalac) and now pass; their collapsed-Scala consumer lives in a real `Consumer.scala` and passes in the three `abstractdefault-*-a/-b/xjvm` fixtures.
- The other 16 originally-failing [E018] cases (copy 6, companion factory 2, relocation 6, expect/actual 1, dotted 1) were migrated tests: their old case lines are removed (manifest rows) and the recovered consumers pass as fixtures. All 34 new fixture cases PASS.

## Restored checks and waivers

Every fixture carries `emitChecks=no-kettle-warnings,no-runtime-backing-skips`. Per-fixture extras: `jvmTarget` (abstractdefault x5; 1.8 for -a, 21 otherwise), `kotlincArgs=-Xjvm-default=disable` (xjvm fixture), `expectFiles=kettle/dottedfacade/...Handlers_common$package.tasty` (dotted; an addition beyond the original compile test, since the surviving Kotlin test keeps the equivalent files assertion too). scalaOptions stays the default `-Werror` everywhere: every original passed `-Werror`.

Waiver (row AbstractMember # Scala calls interface...): `REREAD-NOT-IN-ORIGINAL:files` -- re-read of the HEAD original (before this plan): `runLeg` (lines 100-135) asserts `out.kettleWarnings.isEmpty()` (112), `runtimeBacking.skipped.isEmpty()` (114-116), consumer compile success, the joined result `impl:5|impl:5|a3|14|14|impl:9` (123-132) and `assertPatchedBytecode` (134, defined 143); it never asserts the emitted file list. The third test (205-268) likewise asserts no file presence: W (213), S (215-217), two `assertThrows<InvocationTargetException>` (246, 258) with message equality (255, 267). `KEPT-IN-KOTLIN`: `assertPatchedBytecode` (ACC_ABSTRACT/ACC_PUBLIC of `Svc.bar()` / `Base.baz()`, `bar$default` INVOKESTATIC owner and RefKind, `baz$default` METHOD kind, frozen class files under build/ground-truth) stays in the two surviving Kotlin tests, still run per jvmTarget leg and for the disable leg; W+S are also kept there (plus on the fixtures).

## Disclosures

- Literal check: every `expected.check` equals the original's literal and passes against the real `actual:` value (no mismatch found). Literals were taken from the originals directly rather than PLACEHOLDER-first; the single non-literal (copypartial-...-b, compile-error) was PLACEHOLDER-first, then pasted from the real diagnostic (`method copy in class Point: (x: Int): kettle.sample.Point does not have a parameter y`).
- Runtime-error fixtures: the original asserted exact equality of the NoSuchMethodError message (quotes trimmed); the runner asserts a substring of `<class>: <message>`. I pinned the full `java.lang.NoSuchMethodError: '<message>'` text, so the class is now also asserted; the only looseness left is substring-versus-equality of the cause chain.
- Dual-outcome originals: none. The leading-copy compile-error (`-b`) is a single measured outcome (original asserted `!success`); the fixture additionally pins the scalac message, so it is stricter than the original.
- Copy leading half: the original asserted no runtime-backing skips only on the trailing half; the `-b` fixture asserts W+S (same source, so identical outcome).
- Whole-class deletion: CompanionFactoryAcceptanceTest, CompanionFactoryRelocationAcceptanceTest, CallableReferenceAcceptanceTest and ExpectActualDefaultAcceptanceTest had nothing left after migration, so their files were deleted. The plan's per-class `grep -c 'ScalaOracle.compile(' <file>` verify lines therefore error on a missing file; the equivalent check (no `ScalaOracle.compile(` left) holds trivially. The `--tests` filter naming a deleted class is harmless when other filters match.
- Semantic-drift guard: the generator compared whitespace-stripped triple-quoted blocks of `0c221ed1` against HEAD for all 8 classes; they are identical, so the recovered indentation-faithful Scala is the original semantics. The recovered consumers are plain files in the original indentation-based Scala syntax (no inline Scala was written, so no braces were needed).
- Scala files for Relocation/ExpectActual/ActualTypeAlias multi-file originals rely on the runner's name sort (`Api.kt`<`ApiJvm.kt`, `Clock.kt`<`ClockJvm.kt`, `Cfg.kt`<`CfgFactory.kt`<`Controls.kt`); all pass with `fromFiles`, so multi-file parity with the original holds. `Handlers.common.kt` (dotted) goes through the single-file path and passes.

## Residue / kept in Kotlin (for Phase 140's exception list)

No `ScalaOracle.compile(` site remains in any of the 8 classes. Kept as Kotlin derive-only tests (no compile call): Copy `no Kettle warning and no runtime-backing skip is produced for any of these fixtures`; ActualTypeAlias `an actual typealias produces no classfile of its own` and `the actual typealias derives the same tasty set as an ordinary typealias`; DottedSourceFileFacade `a dotted source file derives a legal facade module`; AbstractMember `Scala calls interface and abstract-class default-valued members without the omitted argument` ([1] 1.8, [2] 21) and `-Xjvm-default=disable still resolves via the Svc DefaultImpls fallback`.

## Deviations from Plan

- [Rule 3 - tooling] The landing script first invoked via zsh word-splitting passed all paths as one argument and produced no commit; no state changed. Re-run with a path list file.
- Task 1 commit body states 18 folders (actual 19); not rewritten (no amend).
- Foreign dirty files: `git status --short` at start listed ~75 IDE-modified files (reformatting, none inside this plan's owned paths except AbstractMemberDefaultArgumentAcceptanceTest.kt). Also staged by others: buildSrc/settings.gradle.kts, kettle-testkit ScalaVersion.kt/ScalaVersions.kt, kettle-util AssertThrows.kt, kettle-compiler-plugin DataClassAcceptanceTest.kt; not touched.

## Precondition (AbstractMemberDefaultArgumentAcceptanceTest.kt)

The main-tree copy is dirty (IDE) and was NOT touched or refreshed: HEAD now holds the trimmed version (landed from the worktree blob), so the user must discard or merge the IDE copy; until then the main tree shows it as modified against the new HEAD. The other 7 owned Kotlin paths (4 deleted, 3 trimmed) and all fixture files were clean/absent in the main tree and were refreshed from HEAD; cmp confirmed 164 files byte-identical to the worktree copies that ran green.

## Commands and times

- Quick loops (`:kettle-compiler-plugin:test --rerun --tests PluginDeriveFixtureFactoryTest + surviving classes`): 4m15s (1 expected placeholder failure), 3m44s (green), 2m38s (factory only, after pinning the NoSuchMethodError class).
- Full gate: `:kettle-compiler-plugin:test --continue --rerun-tasks` 28m17s wall-clock (run concurrently with sibling executors): 710 tests, 127 failed (the [E018] family); counts from build/test-results XML via cases.py -> /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/139-03-AFTER.cases.
- `manifest_check.py --final --floor-rev` OK; `parity_diff.py` removed=25 added=34 fail_to_pass=3 unexplained=0. `git diff --stat` of `*/src/main`: empty.

## Self-Check: PASSED

Commits 849874ab and 84cf1b7d exist and touch only owned paths; the 34 fixture folders, the 4 trimmed Kotlin files and the 4 deletions match the worktree that ran green; manifest and parity checks pass.
