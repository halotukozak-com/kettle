---
phase: 208-arrow-default-01-default-argument-collision
plan: 04
status: complete-with-notes
requirements: [ARROW-04]
base: origin/main d5e6e0004
branch: test/arrow-default-closure (local worktree, not pushed, no PR)
commits: [ae6d7b9b4, 7599e1919]
completed: 2026-12-09
---

# Phase 208 Plan 04: Closure Summary

`default-arg` is 0 in every lane on all three Scala legs; the real arrow-fx-coroutines jar returns the Kotlin result for `raceN`, `parZip` (with and without `CoroutineContext`) and `fixedRate` with omitted defaults; 208-02 changed no byte of the derived jar. Branch A/B gate: resolved by other work (fixedRate lifted, `duration-type`).

SCRATCH: `/private/tmp/claude-501/s/305952256886/scratchpad` (census JSON per leg, derive jars, logs).

## 1. Census (measure-arrow.sh, origin/main d5e6e0004, one run per leg)

All three legs ran fully (consumer lane, plugin-source lane, Gradle/sbt/mill build-tool lane): `GRADLE_EXTRA=-PscalaTestVersion=3.3.9 | 3.9.0 | 3.10.1`, exit 0, 39 lanes, 38 diagnostics each.

| Cause | Before (pre-fix, 208-01 measurement; confirmed by deriving c04693b4c: 13 refusals) | After (all 3 legs) |
|---|---|---|
| `default-arg` (consumer-arrow-fx) | 13 (raceN x2, parZip x8, fixedRate x3) | 0 |
| `default-arg` any other lane | 0 | 0 |
| `annotation-class` | 18 | 18 |
| `reified` | 3 (2 consumer + 1 plugin-source) | 2 |

"Before" for the other causes is the dashboard snapshot of 2026-11-26 (`arrow-failures.before.json`, copy kept in SCRATCH); the only other movement is `reified` in lane plugin-source 1 -> 0, from other work, not this phase. No new cause (`new_causes` empty on every leg). Build-tool lanes (gradle/sbt/mill x arrow-core/arrow-fx-coroutines): all `outcome: ok`. Legs 3.9.0 and 3.10.1 have 0 scalac failures in `consumer-arrow-fx`; leg 3.3.9 shows 3 whole-surface scalac errors, all `type Resource/RaiseHandler takes type parameters` (type alias shapes), unrelated to defaults and present before this work.

Side effect: the script rewrote `~/gsd-dashboard/arrow-failures.json` (last leg, 3.10.1). The previous file is saved as `arrow-failures.before.json` in SCRATCH. The one-line mapping edit in `~/gsd-dashboard/arrow-build.py` is done (backup `arrow-build.py.before-208-04`): `default-arg` plan now "208-01..04 (...)", status `done` (the file's status vocabulary had no "done" yet; the cause is 0, so it only matters if the cause comes back).

## 2. Real-jar smoke (arrow-fx-coroutines-jvm 2.3.0, derived by main in `ArrowFxCoroutinesRealLibraryConsumerProofTest`)

Added test `raceN and parZip run with and without the CoroutineContext argument` (commit ae6d7b9b4); the existing tests already covered `fixedRate` (defaults omitted, both overloads) and `parZip` without context. Whole class: 6 tests, 0 failures on each of 3.3.9, 3.9.0, 3.10.1. Derivation on all legs: `ARROWFX-REFUSED-NAMES: []`, `UNSUPPORTED: 0`, `SKIPPED: 0`.

Scala outputs (identical on all three legs):

```
ARROWFX-RACE-PARZIP: race=Either.Left(1)|raceCtx=Either.Left(1)|parZip=3|parZipCtx=3
ARROWFX-PARZIP: 3
ARROWFX-FIXEDRATE: duration:3:true|duration-undampened:3:true|long:3:true
```

Kotlin outputs, same calls against the original jar (kotlinc 2.0.21 with `-Xskip-metadata-version-check`, real JVM 21; `raceN({1},{Thread.sleep(300);2})`, `parZip({1},{2},{a,b->a+b})`, `fixedRate(100ms)`, `fixedRate(100ms,false)`, `fixedRate(100L)`):

```
ARROWFX-KT-FIXEDRATE: duration:3:true|duration-undampened:3:true|long:3:true
ARROWFX-KT-RACEN: Either.Left(1)
ARROWFX-KT-RACEN-CTX: Either.Left(1)
ARROWFX-KT-PARZIP: 3
ARROWFX-KT-PARZIP-CTX: 3
```

Match. Note: the Scala `raceN(fa, fb)` is the facade overload that the library itself declares without the context parameter (javap), reached through the derived surface; the Kotlin source is the real jar's `raceN` with the default context.

## 3. "Non-colliding functions unchanged" evidence (the NOT PROVEN item of the verification)

Derived the real jar three times (scratch test, Scala 3.3.9): `c04693b4c` (= 3ddb23f0d^1, before 208-02), `3ddb23f0d` (208-02 merged), `d5e6e0004` (main).

| Comparison | Result |
|---|---|
| c04693b4c vs 3ddb23f0d (208-02 alone) | 520 entries each, **520/520 byte-identical** (SHA-256 of every .class/.tasty entry). Diagnostics only: 13 `[default argument]` refusals -> 3 (the fixedRate ones). |
| c04693b4c vs main | 504/520 identical. `Race2Kt`, `Race3Kt`, `ParZipKt` and every other facade of non-colliding functions byte-identical. 16 entries differ, all explained by later work: `AcquireStep`, `ExitCase$Completed` (object-as-value move: `AcquireStep$object$package*` added, `AcquireStep$`/`ExitCase$Completed$` removed), `FlowExtensions$package$` (+6 public methods: the `fixedRate(Duration...)` overloads and `metered(Flow, Duration)`), and `FlowExtensions$package`, `ResourceExtensions$package`, `ResourceScope`, `ExitCase` whose `javap -p -s -c` is identical (bytes differ in the class attribute/TASTY only; not bisected to a specific commit). |

`javap -p` diffs: only the added `fixedRate`/`metered` Duration methods; no existing method signature changed or vanished. So 208-02 is proven to change nothing outside its diagnostics, and the later differences are the expected lifts plus unrelated work. Honest limit: the main-vs-208-02 byte differences for `ResourceScope`/`ExitCase`/`ResourceExtensions$package` were not attributed to individual PRs.

## 4. Docs and baseline

- `docs/guide/unsupported-constructs.md` "Default argument": already described the shipped behaviour (no "cannot be lifted (inferred)" left, no Arrow names). Added the missing half: an omitted default whose signature a declared overload occupies calls that overload silently, and refined the remaining refusal wording (commit 7599e1919). `docs/COMPATIBILITY.md` has no default-argument wording; `ARROW-COVERAGE-BASELINE.md` already says `default argument | 0`: baseline unaffected.
- Identifier grep on the diff and on `git log origin/main..HEAD` for phase/plan/ARROW/208/151-34/spike: empty. `ktlintCheck` (root, own invocation): BUILD SUCCESSFUL.

## Commits (branch `test/arrow-default-closure`, local only)

- ae6d7b9b4 Prove raceN and parZip with and without CoroutineContext on the real arrow-fx-coroutines jar
- 7599e1919 Document that an omitted default resolves to a declared overload of the same signature

## Replacement roadmap lines (not applied; ROADMAP.md untouched)

- `[x] 208-01-PLAN.md` measurement; `[x] 208-02-PLAN.md` (shipped, #262); `[x] 208-03-PLAN.md` fixedRate Long/Duration lifted by other work (#284, #309, decision `duration-type`); `[x] 208-04-PLAN.md` closure: census on 3 legs `default-arg` = 0, real-jar smoke equal to Kotlin, 208-02 byte-identical on 520/520 entries.
- ARROW-04 line: drop "(plan 151-34)".

## Deviations

None to code. Not run: nothing from the plan was skipped; the PR step was replaced by a local worktree branch per the instruction (no push, no PR). Scratch derive test was never committed.

## Self-Check: PASSED
