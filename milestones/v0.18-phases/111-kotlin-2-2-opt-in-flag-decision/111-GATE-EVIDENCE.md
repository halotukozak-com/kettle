# Phase 111 Gate Evidence

`PHASE111-GATE: PASS (disclosed: one pre-existing failure pair on kt19/kt20, one unthreaded Arrow
holdsIn-contract flag on kt22/kt23)`

Measured fresh on the final tree, commit `00048e0b` (the plan 111-03 Task 2 gate commit) and its parent
(no source, build, or ledger file changed between the gate run and this evidence). Tree fingerprint
(`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`) stayed
`ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5` throughout this plan's gate run --
the only uncommitted edit in the tree, `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt`, never moved.

## SC1 -- testKt22 runs the full suite against 2.2.21 + kctfork 0.9.0 via the shared helper

**PASS.**

Structural (`kettle-compiler-plugin/build.gradle.kts`):
- `grep -c 'fun registerKotlinLineTestTask('` = 1
- `grep -c '^registerKotlinLineTestTask('` = 5 (the 19/20/21/22/24 call sites)

Jar-probe VERDICT (`evidence/kt22-jar-probe.txt`), quoted verbatim:
```
VERDICT: same shape as 2.1.21 (compatPre22+compatKt20, UnsafeDuringIrConstructionAPI only)
```

Resolved-version lines, `evidence/kt22-wiring-neutrality.txt`, quoted verbatim:
```
dev.zacsweers.kctfork:core resolves to 0.9.0 (the pinned catalog alias).
org.jetbrains.kotlin:kotlin-compiler resolves to 2.2.21 (the pinned line version).
org.jetbrains.kotlin:kotlin-compiler-embeddable resolves to 2.2.21 (bumped up from kctfork 0.9.0's own
requested 2.2.20, because the shared function's resolutionStrategy forces every module whose name starts
with "kotlin-compiler" -- which includes "kotlin-compiler-embeddable" -- to the line's pinned version...)
```
The other four pre-existing lines' and default `test`'s resolved classpaths stayed `EMPTY`-diffed before and
after the fifth call site was added (same file, `testKt19RuntimeClasspath`..`testRuntimeClasspath: EMPTY`).

The classpath fix was needed: `evidence/kt22-classpath-fix.txt` measured the plain `kotlin-compiler-2.2.21.jar`
resolving BEFORE `kotlin-compiler-embeddable-2.2.21.jar` on `testKt22RuntimeClasspath` -- the same
classpath-collision class of bug Phase 110 found on line 21 -- fixed with the existing
`embeddableCompilerOnlyAtTestRuntime = true` per-line knob (111-01 Task 3).

This plan's own fresh `--rerun` gate (`evidence/gate-testKt22.txt`):
```
TOTAL tests=629 failures=0 errors=0 skipped=0
```
`diff evidence/testKt22-final.txt evidence/gate-testKt22.txt` -- EMPTY (reproduces plan 111-02's final
green result exactly).

## SC2 -- kt22.txt is empirically populated, reflecting one explicit decision

**PASS.**

Per-category entry counts (`evidence/testKt22-counts.txt`, quoted verbatim):
```
## per-category entry counts (kt22.txt non-comment lines)

      1 CONSTRUCT-ABSENT
      3 K1-BEHAVIOURAL
      8 OTHER

(the 8 OTHER lines ledger 33 testcases: 5 whole classes at 5/6/6/6/7 methods each, plus
ArrowSourceFixtureTest's 2 of 3 methods and support.ArrowEmittedClasspathSmokeTest's 1 method)

## flag recovery

flag_off_ctxflag=32
flag_on_ctxflag_recovered=31

(32 CTXFLAG failures measured flag-off in testKt22-first-run.txt; 31 now PASS with
-Xcontext-parameters threaded; the 32nd, ContextParameterIrProbeTest's own no-flag test, is
deliberately compiled without the flag on every line and is ledgered CONSTRUCT-ABSENT here --
the honest, by-design outcome, not a recovery failure)
```

`evidence/testKt22-first-run.txt`'s CTXFLAG/OTHER lines, the flag-off measurement the decision controlled:
```
CTXFLAG=32
OTHER=36
```
32 of the 68 flag-off failures were the `-Xcontext-parameters`-gated family (CTXFLAG) -- the decision
(thread the flag) recovers 31 of them, leaving only the one deliberately flag-free probe test excluded. The
other 36 (and the 33-case Arrow `holdsIn` subset of them, reclassified from CONSTRUCT-ABSENT on kt21 to
OTHER on kt22 -- see Disclosures) are untouched by this decision, exactly as the decision's scope promised.

## SC3 -- The decision and its reasoning are recorded durably

**PASS.**

`build.gradle.kts`'s own comment above `fun registerKotlinLineTestTask(`, `grep -n` output:
```
234:// contextParametersNeedFlag: context parameters are Preview on 2.2.x and 2.3.x (they compile only with
235:// -Xcontext-parameters) and Stable from 2.4.0. A line passing true runs its tests with
236:// kettle.kctfork.contextParametersFlag=true, and the context-parameter fixture helpers then add
237:// -Xcontext-parameters to their kctfork compiles, so those tests run on that line instead of being
238:// ledger-excluded. This module already builds with other preview flags (-Xcollection-literals,
239:// -Xreturn-value-checker=full), so the flag is threaded rather than the tests excluded.
240:fun registerKotlinLineTestTask(
```

`kotlin-line-exclusions/kt22.txt`'s own decision header block, `grep -n` output:
```
6:# Context parameters are Preview on Kotlin 2.2.x (compile only with -Xcontext-parameters) and Stable from
7:# 2.4.0. Decision: this line threads the flag instead of excluding the context-parameter tests --
8:# testKt22 sets kettle.kctfork.contextParametersFlag=true (contextParametersNeedFlag in build.gradle.kts),
9:# and the context-parameter fixture helpers pass -Xcontext-parameters to their kctfork compiles.
```

The decision: thread `-Xcontext-parameters` on the 2.2.x line (rather than ledger-excluding its
context-parameter tests). Reasoning, in two sentences: the module already compiles under other preview
flags (`-Xcollection-literals`, `-Xreturn-value-checker=full`), so adding one more additive opt-in costs
nothing new mechanically; threading recovers 31 of 32 flag-gated testcases into real, executed coverage
instead of silently excluding an entire construct category this line can otherwise exercise.

## No-regression (mandatory) -- the flag mechanism is a strict no-op off line 22

**PASS.**

| Line/task | TOTAL (this plan's fresh gate) | Diff vs established baseline |
|-----------|-------------------------------|-------------------------------|
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | `diff 110.../gate-testKt19.txt 111.../gate-testKt19.txt` -- EMPTY |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | `diff 110.../gate-testKt20.txt 111.../gate-testKt20.txt` -- EMPTY |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` | `diff 110.../gate-testKt21.txt 111.../gate-testKt21.txt` -- EMPTY |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | `diff 110.../gate-testKt24.txt 111.../gate-testKt24.txt` -- EMPTY |
| test (default) | `tests=666 failures=0 errors=0 skipped=0` | `diff evidence/test-default-pre.txt evidence/gate-test-default.txt` -- EMPTY |
| testKt22 (flag on) | `tests=629 failures=0 errors=0 skipped=0` | `diff evidence/testKt22-final.txt evidence/gate-testKt22.txt` -- EMPTY |

No flaky case was observed: every diff was empty on the first `--rerun`, with no retry needed. `testKt21`'s
own fresh reproduction also confirms the Task 1 `kt21.txt` prose-only edit (two reason-text sentences) is a
strict no-op on that line's test results.

Smoke-measurement ANSWER lines (`evidence/context-parameters-flag-smoke.txt`), why the gate keeps the flag
off the 2.4.x/current lines regardless:
```
ANSWER 2.2.21: flag accepted silently; no-flag Ctx.kt fails: the feature "context parameters" is
experimental and should be enabled explicitly. This can be done by supplying the compiler argument
'-Xcontext-parameters', but note that no stability guarantees are provided.
ANSWER 2.4.21: flag accepted with warning: the argument '-Xcontext-parameters' is redundant for the
current language version 2.4.; no-flag Ctx.kt compiles
ANSWER 2.5.0-Beta2: flag accepted with warning: the argument '-Xcontext-parameters' is redundant for the
current language version 2.5.; no-flag Ctx.kt compiles
```
On 2.4.x/2.5.x the flag is merely redundant (a warning, not an error) if ever passed, but
`contextParametersNeedFlag` defaults `false` and is opted into only by the `line = "22"` call site -- so the
gate's own structural check (`grep -c 'contextParametersNeedFlag = true'` = 1, only on line 22) plus this
table's empty diffs are the proof those lines never receive it.

## kt21.txt correction (Task 1)

**PASS.**

Before (two entries' trailing clause):
```
... stable with no flag only from Kotlin 2.2
```
After:
```
... Preview from Kotlin 2.2.0 (still behind that flag), Stable with no flag only from Kotlin 2.4.0
```
`diff <(cut -d'|' -f1,2 kt21-before.txt) <(cut -d'|' -f1,2 kt21.txt)` -- EMPTY (exclusion targets and
categories byte-identical); `wc -l` equal on both (38 lines). `grep -c 'stable with no flag only from Kotlin
2.2' kt21.txt` = 0; `grep -c 'Stable with no flag only from Kotlin 2.4.0' kt21.txt` = 2. The sweep
(`grep -rn 'from Kotlin 2\.2$\|only from Kotlin 2\.2\b' kotlin-line-exclusions/`) found no other
context-parameter "stable from 2.2" claim in any ledger; the Arrow `ExperimentalExtendedContracts,
introduced in Kotlin 2.2` entries are a different, correct claim and were left untouched.

## Configuration cache

**PASS.**

`./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 :kettle-compiler-plugin:testKt21 :kettle-compiler-plugin:testKt22 :kettle-compiler-plugin:testKt24 :kettle-compiler-plugin:test --dry-run --console=plain`
ended `BUILD SUCCESSFUL in 2s` / `Configuration cache entry stored.`; `grep -ni 'configuration cache
problem\|problems were found'` over that log printed nothing. All five compiler-plugin line tasks plus the
default test task are configuration-cache-clean.

## Scope guard (whole phase, base `14e703da~1` .. `HEAD`)

**PASS, all checks hold.**

- `git diff --stat -- docs .github build.gradle.kts buildSrc README.md kt19.txt kt20.txt kt24.txt` -- EMPTY
- `testAllKotlinLines` block in `build.gradle.kts` -- zero added/removed lines
- `git diff --stat -- 'kettle-*/src/main'` -- EMPTY
- `src/compatPre22`/`src/compatKt20` diff, non-comment lines -- only three `//` range-comment pairs
  (`2.0.x-2.1.x -> 2.0.x-2.2.x`, `1.9.x-2.1.x -> 1.9.x-2.2.x` x2)
- `grep -rn 'IrParameterKind' src/compatPre22 src/compatKt20 src/main` -- zero matches
- `git diff --stat -- kettle-compiler-plugin/src/test` -- exactly the six context-fixture helper files plus
  `support/KettleCompilation.kt`, zero other test files

## Disclosures

- The pre-existing `testKt19`/`testKt20` pair of `ResultValueClassRuntimeRoundTripTest` failures reproduces
  on every baseline since Phase 110 -- out of this phase's scope, logged in `deferred-items.md` originally
  by Phase 110, not fixed here.
- No flaky case was observed in this plan's gate: every diff against the cited baseline file was empty on
  the first `--rerun`, with no retry needed.
- The tree fingerprint never moved across the whole gate run (one fixed value throughout); no detached
  worktree reproduction was needed.
- `deferred-items.md` item 1 (from plan 111-02): the vendored Arrow fixture's `holdsIn`-contract failures
  (33 testcases, ledgered `OTHER` in `kt22.txt`) are gated by a separate, unthreaded `-Xallow-holdsin-contract`
  compiler flag this phase's decision does not cover -- disclosed, not fixed, handed to Phase 112.

## Scope Decision (also recorded in `111-VALIDATION.md` and `deferred-items.md`)

Deliberately left for later phases, not this one:
- `testAllKotlinLines` still does not depend on `testKt21`/`testKt22`/`testKt24`; CI's grep-assertion gates
  do not yet enumerate 2.1.21/2.2.21/2.4.21; `docs/COMPATIBILITY.md` does not yet list a 2.2.21 row; the
  root `printResolvedVersions` task's `kettleKotlinMatrix` label does not yet list 2.2.x -- all four handed
  to Phase 113 (CI/docs wrap-up), inherited unchanged from Phase 110's own hand-off.
- No consumer-side kotlinc-2.2 skew fixture was added -- `KTMATRIX-03`'s wording (unlike `KTMATRIX-02`)
  names only the author-side `testKt22` line and the opt-in-flag decision, not a consumer-side proof.
- `IrFunction.getParameters()`/`IrParameterKind` (the unified parameter-list IR shape) remain
  present-but-unadopted at 2.2.21, same as Phase 110 found at 2.1.21 -- `mainKt22` stays on the
  pre-unification `compatPre22`/`compatKt20` compat seam deliberately.
- The `compatPre22` directory name is now stale for three lines (1.9.x/2.0.x/2.1.x/2.2.x all share it,
  not just "pre-2.2") -- rename deferred until the 2.3.x line (Phase 112) shows which lines actually share
  a seam, per `111-RESEARCH.md`'s own recommendation.
- `-Xallow-holdsin-contract` (the vendored Arrow fixture's separate preview-flag gate) is not threaded here
  -- handed to Phase 112, which will very likely hit the identical gate on its own 2.3.x line, since the
  Arrow fixture is shared across lines, not line-specific.
