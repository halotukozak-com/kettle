# Phase 122 Plan 01: Whole-Milestone Before/After Gate Evidence

**MILESTONE_BASE = `e0f497b9` / MILESTONE_HEAD = `ad1c57e0`**

## MILESTONE_BASE / MILESTONE_HEAD Re-Verification

```
$ git log -1 --format="%H %ai %s" e0f497b9
e0f497b97edea6d693c014c33f63e097f9a1241d 2026-11-04 18:50:49 +0100 docs: roadmap v2.10 (Phases 114-122, 19/19 requirements mapped)

$ git log -1 --format="%H %ai %s" ad1c57e0
ad1c57e037548afd91590a722a851b91f9fc5dfd 2026-11-05 10:44:16 +0100 docs(121): verify phase goal achievement

$ git merge-base --is-ancestor e0f497b9 ad1c57e0 && echo YES
YES

$ git rev-list e0f497b9..ad1c57e0 --count
136
```

Pre-execution protocol check (plan Task 1 step 0) also confirmed `git merge-base --is-ancestor ad1c57e0 HEAD`
prints `YES` (current `HEAD` at plan start was `d9f36b13`, 3 docs-only planning commits ahead of `ad1c57e0`) and
`git diff --stat ad1c57e0 HEAD -- . ':!.planning'` is empty — zero code drift between MILESTONE_HEAD and the
current tip. MILESTONE_HEAD therefore stays `ad1c57e0` exactly as the plan specifies; no re-derivation was needed.

## Task 1: Whole-Milestone Before/After Test Gate (10 modules, two sequential detached worktrees)

Two detached worktrees were created (`git worktree add --detach <scratch>/wt-base e0f497b9` and
`... wt-head ad1c57e0`). `~/.kettle/consumer-cache` was cleared (`rm -rf`) before EACH tree's run, and the two
trees' full 10-module sequences ran ONE AFTER THE OTHER (base first, then head), never in parallel, per
`kettle-gradle-build-hygiene`'s "Parallel builds" cache-note paragraph (`DerivedJarCache`/`defaultCacheRoot`
references confirmed present in `kettle-consumer-support/src` and `kettle-gradle-plugin/src`). Both worktrees
were removed afterward with `git worktree remove --force`; `git worktree list` now shows only the main tree.

| Module | Base BUILD | Head BUILD | Base tests/F/E/S | Head tests/F/E/S | Case-list diff (lines) |
|---|---|---|---|---|---|
| `kettle-util` | SUCCESSFUL (4s) | SUCCESSFUL (6s) | 0/0/0/0 | 5/0/0/0 | 5 (pure addition) |
| `kettle-model` | SUCCESSFUL (19s) | SUCCESSFUL (5s) | 137/0/0/0 | 138/0/0/0 | 1 (pure addition) |
| `kettle-mapper` | SUCCESSFUL (24s) | SUCCESSFUL (6s) | 429/0/0/0 | 440/0/0/0 | 11 (pure addition) |
| `kettle-compiler-plugin` | SUCCESSFUL (12m 4s) | SUCCESSFUL (12m 16s) | 666/0/0/0 | 666/0/0/0 | 0 |
| `kettle-tasty-emitter` | SUCCESSFUL (1m 43s) | SUCCESSFUL (1m 42s) | 729/0/0/0 | 731/0/0/0 | 2 (pure addition) |
| `kettle-consumer` | SUCCESSFUL (21s) | SUCCESSFUL (20s) | 44/0/0/0 | 44/0/0/0 | 0 |
| `kettle-testkit` | FAILED (5m 43s) | FAILED (5m 40s) | 371/1/0/1 | 371/1/0/1 | 0 |
| `kettle-metadata-frontend` | SUCCESSFUL (7s) | SUCCESSFUL (8s) | 145/0/0/0 | 152/0/0/0 | 7 (pure addition) |
| `kettle-consumer-support` | SUCCESSFUL (3s) | SUCCESSFUL (3s) | 29/0/0/0 | 29/0/0/0 | 0 |
| `kettle-gradle-plugin` | FAILED (32m 27s) | FAILED (38m 31s) | 71/22/0/0 | 71/22/0/0 | 0 |

**Every one of the 10 modules' base/head BUILD verdict agrees.** Total expected net-new passing tests across the
whole milestone: 5 + 1 + 11 + 0 + 2 + 0 + 0 + 7 + 0 + 0 = **26**, matching the plan's `<interfaces>` table exactly.
Every diff line across all 10 modules is a pure, head-only addition (`>` lines only) — **zero existing testcase
flipped PASS/FAIL/SKIP status anywhere**, including under `kettle-tasty-emitter`, where `f06e4903` rewrote the
implementation underneath 729 pre-existing, unchanged test names.

### Per-module case-list diff detail (new testcases only, all PASS)

- **`kettle-util` (+5):** `FreshNamesTest` — `OUTER_BASE_NAME is the literal outer()`, `one underscore is appended
  when the base alone is taken()`, `only the exact base being taken forces a suffix()`, `the base itself is
  returned when nothing collides()`, `two underscores are appended when the base and its single suffix are both
  taken()`.
- **`kettle-model` (+1, the one named behavior-change exception, HELPER-01):** `JvmErasureTest#a type named Array
  outside package scala erases to its own class descriptor()`.
- **`kettle-mapper` (+11):** 2 `ContextParameterMappingTest`, 2 `CrossFileToplevelMergeTest`, 2
  `DataClassMappingTest`, 1 `NestedClassMappingTest`, 4 `ValueClassMappingTest` — pure coverage additions from
  Phases 115-117.
- **`kettle-tasty-emitter` (+2):** `Scala3TreePicklerTest` pins from Phase 119 — "a standalone nested object
  pickles VALDEF and TYPEDEF into the enclosing module-class TEMPLATE()" and "paired nested members precede
  standalone nested objects in the module-class TEMPLATE()".
- **`kettle-metadata-frontend` (+7):** 1 `MetadataClassExtractionTest` secondary-constructor pin (Phase 119) + 6
  `SplitClassNameTest` cases (Phase 114).

### Pre-existing failures/skips named (reproduced identically on both trees, byte-for-byte)

- **`kettle-testkit`:** `dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest#the two parts extract into exactly
  ONE merged KFileDecl() FAIL` and its paired `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock -
  per-compile ContextBase versus shared ContextBase(Path) SKIP` — identical on base and head, disclosed since
  Phase 114's own gate.
- **`kettle-gradle-plugin`:** 22 sbt/mill/scala-cli external-tool-availability failures, identical on base and
  head (`diff` of the two trees' `FAIL`-suffixed lines is empty). **This is the first time this comparison has
  ever been run against MILESTONE_BASE** (every prior phase could only compare against its own `PHASE_BASE`,
  since `kettle-gradle-plugin` was first gated at Phase 121). The MILESTONE_BASE count matched 71/22/0/0 exactly
  — the same 22 named tests fail identically at `e0f497b9`, confirming the baseline predates the whole v2.10
  milestone, not just Phase 121, and is genuinely environmental (sbt/mill/scala-cli binary availability), not
  test-content-driven. The 22 named failing tests:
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

### Freshness checks

```
$ find wt-base -path '*build/test-results/test/*.xml' ! -newermt "2026-11-04T18:50:49+01:00" | wc -l
0
$ find wt-head -path '*build/test-results/test/*.xml' ! -newermt "2026-11-05T10:44:16+01:00" | wc -l
0
```

Both print `0` — every JUnit XML on both trees is fresh (newer than its own tree's base/head commit time),
confirming `--rerun` actually executed real test runs, not stale up-to-date caches.

## Scope Guard: src/main

```
$ git diff --name-status e0f497b9 ad1c57e0 -- '*/src/main/*' | sort
```
Produced **exactly 57 entries** (14 added, 3 deleted, 40 modified) — matching this plan's own corrected count.

```
$ git show --name-status --format= f06e4903 -- '*/src/main/*' | sort
```
Produced **exactly 37 entries** (9 added, 3 deleted, 25 modified) — `f06e4903`'s own `src/main` footprint.

```
$ comm -23 <(git diff --name-only e0f497b9 ad1c57e0 -- '*/src/main/*' | sort -u) <(git show --name-only --format= f06e4903 -- '*/src/main/*' | sort -u)
```
Produced **exactly these 20 files, in sorted order** — matching the plan's canonical list character-for-character,
zero discrepancy:
```
kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt
kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt
```

**Finding: zero discrepancy.** 57 - 37 = 20, exactly, with zero overlap and zero mismatch against the union of
every phase's own declared `files_modified` (114 through 121). No file was touched that no phase declared, and no
phase's declared file is missing from the diff.

## Scope Guard: emitter/{classfile,asm} — the f06e4903 Finding

```
$ git log --oneline e0f497b9..ad1c57e0 -- \
    kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile \
    kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm
f06e4903 refactor(kettle-tasty-emitter): migrate ASM wrapper to dev.kettle.emitter.asm, fix dispatch and descriptor bugs
```

**Exactly one commit touches this path across the whole milestone range, and it is `f06e4903`.**

`f06e4903` ("refactor(kettle-tasty-emitter): migrate ASM wrapper to dev.kettle.emitter.asm, fix dispatch and
descriptor bugs", 2026-11-05 00:21:40 +0100) is a **concurrent peer session's already-committed ASM-wrapper
migration** — it is **NOT a v2.10 phase commit**. It landed between Phase 115's own last plan commit (`229b0ede`)
and Phase 115's own closing-gate commits, and touches `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
{classfile,asm}/` extensively: 37 `src/main` files (9 added under `emitter/asm/`, 1 added
`emitter/classfile/JvmNames.kt`, 3 deleted old `emitter/*.kt`, 24 modified files including
`kettle-util/.../Name.kt`).

This finding was already disclosed by every phase gate since Phase 115:
- Phase 115's own closing gate (`115-05-SUMMARY.md`) resolved its own `PHASE_HEAD` to `229b0ede`, one commit
  before `f06e4903`, explicitly to exclude it from its own before/after range.
- `REQUIREMENTS.md`'s "Out of Scope" table carries an `ASM-MIGRATION-FOLLOWUP` row: "Once the concurrent peer
  session's `kettle-tasty-emitter/.../emitter/{classfile,asm}/` migration lands and is committed, that directory
  (29+8 files, ~9000 lines — the single largest cluster in the repo) needs its own cleanup/refactor audit pass,
  deliberately excluded from this [v2.10] milestone."
- Phase 119's own `119-06-SUMMARY.md`/`119-RESEARCH.md` also name and disclose it.

**This is the first evidence file in the milestone whose own commit range cannot exclude `f06e4903` by choosing a
later `PHASE_HEAD`** — `MILESTONE_HEAD` is, by definition, the milestone's own final state, and `f06e4903` sits
chronologically inside `MILESTONE_BASE..MILESTONE_HEAD` regardless of which phase boundary is chosen. It is
therefore named and quoted here explicitly, not silently relied upon via an earlier phase's own narrower exclusion.

**Behavioral neutrality re-confirmed fresh by this plan's own Task 1 gate:** `kettle-tasty-emitter`'s 729
pre-existing testcases (same names on both sides) show byte-identical PASS status at both MILESTONE_BASE and
MILESTONE_HEAD despite `f06e4903` having rewritten the implementation underneath them — the only diff lines in
that module are the 2 new Phase-119 `Scala3TreePicklerTest` pins (head-only additions), confirming `f06e4903`'s own
commit-message claim ("Verified: kettle-tasty-emitter (729), kettle-compiler-plugin (666), and
kettle-metadata-frontend (151) tests all pass with zero failures/errors") still holds through the whole milestone's
own fresh re-run.

## src/test Sanity

```
$ git diff --name-status e0f497b9 ad1c57e0 -- '*/src/test/*' | sort
```
Produced **exactly 45 entries** (3 added, 42 modified):
```
A	kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SplitClassNameTest.kt
A	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt
A	kettle-util/src/test/kotlin/dev/kettle/util/FreshNamesTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FacadeJvmGroundTruthTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationProbeTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt
M	kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/ContextParameterMappingTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt
M	kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
M	kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
M	kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt
M	kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionFieldRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/OperatorAliasRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBackingSpecTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBackingTest.kt
M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt
M	kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt
```

Every path's module (`kettle-compiler-plugin`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`,
`kettle-tasty-emitter`, `kettle-testkit`, `kettle-util`) is one of the 10 gated modules. No stray module
(`kettle-consumer`, `kettle-consumer-support`, `kettle-gradle-plugin`) appears in the `src/test` diff.

## Zero-Drift-Elsewhere Guard

```
$ git diff --name-only e0f497b9 ad1c57e0 | grep -v '^\.planning/' | grep -v '/src/main/' | grep -v '/src/test/'
(empty)
```

Zero build-script or non-`.planning` doc drift anywhere in the whole milestone range.

## Requirements Re-Confirmation

```
$ grep -cE '^- \[x\] \*\*(REFACTOR|DEDUP|HELPER|COMMENT)-[0-9]+\*\*' .planning/REQUIREMENTS.md
19
$ grep -cE '^\| (REFACTOR|DEDUP|HELPER|COMMENT)-[0-9]+ \| Phase 1[0-9]+ \| Complete \|' .planning/REQUIREMENTS.md
19
```

All 19 v1 requirements remain ticked `[x]` Complete with correct phase-mapping traceability rows — zero drift,
zero regression since the last check.

## Worktree Cleanup

```
$ git worktree remove --force <scratch>/wt-base
$ git worktree remove --force <scratch>/wt-head
$ git worktree list
/Users/bartlomiejkozak/IdeaProjects/kettle  d9f36b13 [master]
```

Only the main tree remains — neither `wt-base` nor `wt-head` appears. The ~50-file uncommitted peer-session state
in the main tree (an in-flight continuation of the same `f06e4903` ASM-wrapper migration) was never touched,
staged, or stashed at any point during this plan's execution; the worktree route excluded it by construction.

## Conclusion

All three must-haves this plan's evidence was required to disclose hold with zero discrepancy:
1. Every one of the 10 gated modules' per-testcase PASS/FAIL/SKIP list at MILESTONE_HEAD equals MILESTONE_BASE's
   exactly, with the only differences being the 26 disclosed net-new, passing additions (1 Phase-120 behavior-change
   exception in `kettle-model`, 25 ordinary pure-coverage additions across `kettle-util`/`kettle-mapper`/
   `kettle-tasty-emitter`/`kettle-metadata-frontend`) — zero undisclosed differences anywhere.
2. The whole-milestone `src/main` diff, after subtracting `f06e4903`'s own 37 files by name, is exactly the
   20-file canonical union of every phase's declared `files_modified` — zero discrepancy in either direction.
3. Exactly one commit, `f06e4903`, touches `kettle-tasty-emitter`'s `emitter/{classfile,asm}` directories across
   the whole milestone range; it is not a Phase 114-121 commit, and it is named and quoted above, not silently
   relied upon.

ROADMAP SC1 and SC2 (with their planning-time premise corrections) now have fresh, quoted evidence. This file is
the first half of ROADMAP SC3.
