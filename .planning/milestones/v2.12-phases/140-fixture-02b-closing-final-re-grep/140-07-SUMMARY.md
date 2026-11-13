---
phase: 140-fixture-02b-closing-final-re-grep
plan: 07
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, suspend]
requires:
  - phase: 139
    provides: 139-AFTER-plugin.cases baseline, manifest_check.py, parity_diff.py, runner keys
provides:
  - 32 suspend* folder fixtures replacing the string-embedded ScalaOracle.compile tests of 3 suspend classes
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{suspendmember,suspendabi,suspendmilestone}-*]
  modified: [SuspendClassMemberRuntimeRoundTripTest.kt]
  deleted: [SuspendAbiConstructionAcceptanceTest.kt, SuspendMilestoneAcceptanceTest.kt]
requirements-completed: []
completed: 2026-11-10
---

# Phase 140 Plan 07: SuspendClassMember / SuspendAbiConstruction / SuspendMilestone migration

32 manifest rows became 32 folder fixtures. `SuspendAbiConstructionAcceptanceTest` has no Kotlin test left (file deleted). `SuspendMilestoneAcceptanceTest` likewise has no Kotlin test left (all five rows migrate; file deleted). `SuspendClassMemberRuntimeRoundTripTest` keeps three tests, one of which (ground truth) is the named residue.

## Mapping (old class#name -> folder -> expect)

| Old test | Folder | Expect |
|---|---|---|
| Member#ground truth -- kotlinc's real member descriptors ... | suspendmember-ground-truth-kotlinc-s-real-member-descriptors (consumer compile only; Kotlin test stays) | compile-success |
| Member#SC1 did-not-suspend arity-0 primitive | suspendmember-sc1-did-not-suspend-arity-0-primitive-returning | success `true:42` |
| Member#SC1 constructor state with a param | suspendmember-sc1-did-not-suspend-class-member-reading | success `true:42` |
| Member#SC1 reference-returning | suspendmember-sc1-did-not-suspend-reference-returning-class | success `true:n=40` |
| Member#SC1 did-suspend-and-resumed | suspendmember-sc1-did-suspend-and-resumed-class-member | success `false:80` |
| Member#SC2 abstract interface member | suspendmember-sc2-did-not-suspend-abstract-interface-member | success `true:3` |
| Member#SC2 with a param | suspendmember-sc2-did-not-suspend-abstract-interface-member-2 | success `true:user7` |
| Member#SC2 Unit-returning | suspendmember-sc2-did-not-suspend-unit-returning-abstract | success `true:()` |
| Member#SC2 generic Store of String | suspendmember-sc2-did-not-suspend-generic-interface-member | success `true:item5` |
| Member#SC2 did-suspend-and-resumed | suspendmember-sc2-did-suspend-and-resumed-abstract-interface | success `false:slow7@kettle-resumer` |
| Member#runtime backing verified every ... | suspendmember-runtime-backing-verified-every-class-and (new consumer; key-set check stays Kotlin) | success |
| Member#SC3 default direct | suspendmember-sc3-did-not-suspend-default-method-called | success `true:hello, bob` |
| Member#SC3 default via interface | suspendmember-sc3-did-not-suspend-default-method-called-2 | success `true:hello, bob` |
| Member#SC3 overridden default | suspendmember-sc3-did-not-suspend-overridden-default-method | success `true:HELLO, BOB` |
| Member#SC3 default that suspends | suspendmember-sc3-did-suspend-and-resumed-default-method-that | success `false:later, bob@kettle-resumer` |
| Member#SC3 control | suspendmember-sc3-control-non-suspend-default-method-on-the | success `plain, bob` |
| Member#SC4 open override | suspendmember-sc4-did-not-suspend-open-suspend-fun-through | success `true:cached:k\|base:k` |
| Member#SC4 base implementation | suspendmember-sc4-did-not-suspend-the-base-implementation | success `true:base:k` |
| Member#SC4 suspending override | suspendmember-sc4-did-suspend-and-resumed-a-suspending | success `false:cached-later:k@kettle-resumer` |
| Member#SC4 control | suspendmember-sc4-control-non-suspend-open-override-dispatch | success `cached` |
| Member#value-class class member ... | suspendmember-value-class-class-member-a-suspend-member (inspection stays Kotlin) | compile-error |
| Abi#answer() | suspendabi-suspend-fun-answer-int-returns-42-on-a-real-jvm | success `42` |
| Abi#greetString() | suspendabi-suspend-fun-greetstring-string-returns-hi-the | success `hi` |
| Abi#triple(x) | suspendabi-suspend-fun-triple-x-composes-correctly-with-a | success `21` |
| Abi#SC4 scenario 2 | suspendabi-sc4-scenario-2-a-leading-context-parameter-plus | success `hello bob` |
| Abi#SC4 scenario 1 | suspendabi-sc4-scenario-1-suspend-plus-default-argument-s | compile-error |
| Abi#SC4 scenario 3 | suspendabi-sc4-scenario-3-suspend-plus-value-class | compile-error |
| Milestone#fixture derives cleanly | suspendmilestone-fixture-derives-cleanly-through-the-real-kettle | success `12:LoadingDock` |
| Milestone#run without kotlinx-coroutines | suspendmilestone-the-fixture-and-its-consumer-run-without | runtime-error |
| Milestone#did-not-suspend fast path | suspendmilestone-did-not-suspend-fast-path-returns-the-real-value | success |
| Milestone#genuinely suspends and resumes | suspendmilestone-genuinely-suspends-and-resumes-later-on-another | success |
| Milestone#cross-thread resumeWith failure | suspendmilestone-cross-thread-resumewith-failure-surfaces-as-a | success |

Counts: manifest rows 32 (migrate 29, split 3, stays-derive-only 0), folders created 32 (one per row, no `-a/-b` splits), FAIL->PASS 0, factory cases added 32, Kotlin cases removed 29 (the 3 split tests stay). Residue: 1 (ground truth).

## Residue for the exception list

- `SuspendClassMemberRuntimeRoundTripTest#ground truth -- kotlinc's real member descriptors and the Scala call sites derived from Kettle's TASTY agree, all four member shapes`: keeps one `ScalaOracle.compile(` site (class `SuspendClassMemberRuntimeRoundTripTest`, 1 site). It reads the consumer's own output bytecode (call-site opcodes and owners via ASM) and compares it to kotlinc's class descriptors, which a folder cannot express. The folder `suspendmember-ground-truth-*` covers only the compile + emit checks.

## Kept in Kotlin (no runner key) and runner-key gaps

- Member#runtime backing verified: the 22-key `runtimeBacking.verified` exact set and "no verified entry naming DefaultGreeting" (no key for the verified list). The `no skips` half is in the folder.
- Member#value-class: `runtimeBacking.verified` has no `lengthPlusOneSuspend`, and the mangled `lengthPlusOne-<hash>` host method of kotlinc's real `Track` (ClassReader).
- Milestone#derives: the exactly-one-`$package.tasty` facade count has no key; the fixture is single-source so the folder pins the facade by `expectFiles=...Warehouse$package.tasty`.
- Milestone#no kotlinx: the manifest row is `migrate`, so the Kotlin test is gone; the static `"kotlinx" !in FIXTURE_SOURCE` check is dropped as trivially true (the fixture source has no such token) and the URLClassLoader check is replaced by the folder's Scala-side `Class.forName` expecting ClassNotFoundException.
- Runner-key gaps: verified-set / DefaultImpls style inspection, facade count.

## Disclosures

- Literals: every `success` expected.check was pasted from the real `actual:` line (PLACEHOLDER measure run first) and equals the original `assertEquals` literal (Abi 42/hi/21/hello bob, Member and Milestone strings). No mismatch. Two new fixtures with no original literal: `suspendmember-runtime-backing-verified-every-class-and` (`42,42,n=40,3,user7,(),item5,HELLO, BOB,cached:k|base:k`) and `suspendmilestone-fixture-derives-cleanly...` (`12:LoadingDock`), both measured.
- Stricter than the original (all measured): the three negative compiles pin the exact Scala diagnostic (`value greetDefault is not a member of kettle.sample`, `value addMeter is not a member of kettle.sample`, `value lengthPlusOneSuspend is not a member of kettle.sample.Track`); originals asserted only failure plus the name in the output. The two Abi/Member refusal folders use `expected.warnings` (exactly one warning containing the symbol and `SUSPEND-02`, plus for scenario 1 the label text), so unrelated extra warnings now fail where the originals tolerated them. The value-class folders add `no-runtime-backing-skips` scoped to the refused symbol (as the original). Scenario 1 originally had no skip check; none added.
- Blank `scalaOptions=` on the three negative compiles (originals passed `options = []`/`emptyList()`).
- Weaker-than-original / changed shape: the ground-truth original compiled with `-Werror` and never executed; folder is compile-success with `-Werror` default. The Milestone "derives cleanly" original had no consumer; the folder gets a tiny executed consumer so the runner can assert (expect success). The no-kotlinx folder loads `kotlin.coroutines.Continuation` then `kotlinx.coroutines.CoroutineScope` from Scala and expects `ClassNotFoundException` (consumerClasspath `kettle-runtime` only, no derived stdlib, mirroring the original classpath).
- Emit checks: every executed fixture of Member/Abi/Milestone sets `emitChecks=no-kettle-warnings,no-runtime-backing-skips` (the original `run` helper asserted both). The Abi scenario-1 folder has W via `expected.warnings` only (original asserted no skip check).
- skipKotlinLines: Abi folders answer/greetString/triple/scenario-2 carry `19,20,21` (ledger kt19/kt20/kt21 name those four tests); Member ground-truth folder carries `19,20,21,22` (kt19..kt22 name it; kt20 plus kt19/21/22 entries). Ledger files untouched. `SuspendAbiConstructionAcceptanceTest` no longer exists as a class: its four ledger entries each in kt19, kt20, kt21 are stale; `SuspendMilestoneAcceptanceTest` is not in any ledger and also no longer exists as a class for the closing plan (140-10) to report. The Member ground-truth Kotlin test survives, so its entries remain valid. The two Abi negative folders (scenarios 1 and 3) are not ledgered and have no skip, matching the original.
- Commits: Task 1 and Task 2 plus Task 3 were run in one measure + one final Gradle run per the standing rules and landed as one code commit and one docs commit instead of three.
- Dead helpers removed after `grep -F` showed no user: `kettleRuntimeDerivedStdlibJars`, `compileConsumer`, `ScalaCompileResult`, `assertEquals/assertFalse` imports in the Member class; Abi and Milestone helpers went with their files.
- New Scala is brace-style .scala files (HEAD sources were indentation style).
- Foreign dirty files in the main tree at start: none (`git status --short` clean).

## Commands

- Measure runs (detached worktree, `--no-daemon`, class-restricted): first run failed in 80 s on a missing `entryPoint` for the runtime-error folder (fixed); second run 691 s, 6 expected failures (5 PLACEHOLDERs plus the compile-error ones), all others PASS.
- Final run: `./gradlew --no-daemon :kettle-compiler-plugin:test --rerun --continue --console=plain --tests PluginDeriveFixtureFactoryTest --tests SuspendClassMemberRuntimeRoundTripTest --tests SuspendMilestoneAcceptanceTest`: 689 s, BUILD SUCCESSFUL, 400/400 cases PASS, 32/32 of this plan's fixture cases PASS.
- `manifest_check.py --classes ... --floor-rev f98cff4b --final` and `--prefix suspendmember,suspendabi,suspendmilestone --final`: MANIFEST CHECK OK rows=32 waivers=1.
- `cases.py | sort`, `parity_diff.py --before 139-AFTER-plugin.cases`: removed=29 added=32 fail_to_pass=0 unexplained=0.
- `grep -c -F 'ScalaOracle.compile('`: Member 1 (ground truth residue), Milestone and Abi files deleted. The final Gradle run listed `--tests SuspendMilestoneAcceptanceTest` after its file had been deleted; Gradle still exited 0 because the factory filter ran, so no stale-class failure.
