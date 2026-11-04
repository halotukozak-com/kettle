# Phase 113 Gate Evidence

`PHASE113-GATE: PASS (disclosed: the inherited testKt19/testKt20 ResultValueClassRuntimeRoundTripTest
pair, present since Phase 110, still reports 2 failures each by design; both gates below are local,
CI-equivalent reproductions of ci.yml's own steps, not a hosted-CI run)`

Measured fresh on the final committed tree, `HEAD=001cf9eb` (113-02's own closing commit; this plan adds
only `.planning/**` after it). Full command transcript: `evidence/ci-gates-final.txt`.

## SC1 -- CI's existing grep-assertion gates pass for all six Kotlin lines plus the current line

**PASS.**

Both gates were extracted verbatim from `.github/workflows/ci.yml` via the `gate_script` helper and run
against the committed tree (confirmed no gate-relevant file was dirty in the working tree at run time:
`git status --short | grep -E 'ci\.yml|build\.gradle\.kts|gradle\.properties|libs\.versions\.toml|COMPATIBILITY\.md|settings\.gradle\.kts'`
was empty, so the working tree is HEAD-equivalent for every file either gate reads).

"Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties" (quoted from
`evidence/ci-gates-final.txt`):
```
output:
exit=0
```

"Assert the compatibility table lists every tested version" (quoted from `evidence/ci-gates-final.txt`):
```
output:
exit=0
```

**Pre-phase observation (why this gate was not already green before Phase 113):** at the phase's own base
commit `452e0176`, the same literal gate (over only the two pre-existing line keys) was already red: one
offender in `gradle/libs.versions.toml:48`, a comment naming the pinned `kettleKotlinVersion` value
(`gate-literals-local.txt`, captured by plan 01 Task 2, records this exact offender and its fix). Plan
01 Task 1/Task 2 reworded that comment plus three literal-bearing comments in
`kettle-compiler-plugin/build.gradle.kts` (naming 2.1.21/2.2.21/2.3.21) so the widened gate — now also
checking `kettleKotlinLine21Version`..`kettleKotlinLine24Version` — passes for the first time since the
`kettleKotlinVersion` bump to `2.5.0-Beta2`. Confirmed above: the gate is now unconditionally green on the
final tree, not merely "not regressed."

`testAllKotlinLines` runs all seven test tasks together: `./gradlew :kettle-compiler-plugin:testAllKotlinLines --dry-run --console=plain | grep -cE '^:kettle-compiler-plugin:test(Kt(19|20|21|22|23|24))? SKIPPED$'` = `7` (quoted from `evidence/ci-gates-final.txt`), the full dry-run listing shows exactly `test`, `testKt19`..`testKt24`, and `testAllKotlinLines` itself, one line each.

`ruby -ryaml -e 'YAML.load_file(".github/workflows/ci.yml")'` -> `yaml ok, exit=0` (`evidence/ci-gates-final.txt`) -- the widened gate steps are valid YAML, not merely textually present.

## SC2 -- `./gradlew testAllKotlinLines` runs all six line suites together in one invocation

**PASS.**

Plan 01's own real run (`evidence/gate-run-tasks.txt`, excerpted in `113-01-SUMMARY.md`) invoked
`testAllKotlinLines` once and that single invocation scheduled and executed all seven test tasks
(`test`, `testKt19`..`testKt24`) together: `BUILD FAILED in 1h 8m 22s`, the only failures being
`testKt19`/`testKt20`'s two pre-existing, disclosed `ResultValueClassRuntimeRoundTripTest` cases each --
every other task (`testKt21`, `testKt22`, `testKt23`, `testKt24`, `test`) `BUILD SUCCESSFUL`.

This plan's own dry-run count (SC1 above) independently confirms the task graph still wires all seven
tasks under `testAllKotlinLines` on the final tree: `7` SKIPPED lines, zero missing, zero extra.

## SC3 -- `docs/COMPATIBILITY.md` shows real, measured pass/exclude counts for 2.1.x/2.2.x/2.3.x/2.4.x

**PASS.**

Quoted verbatim from the final `docs/COMPATIBILITY.md` table (grep-confirmed present: `grep -n '2.1.21\|2.2.21\|2.3.21\|2.4.21' docs/COMPATIBILITY.md` includes each row below):

| Line | Quoted cell | Evidence file |
|---|---|---|
| `2.1.21` | "tested via kctfork `0.7.1`: 598 run, 68 excluded (65 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL), 0 files not compiled" | `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-counts.txt` |
| `2.2.21` | "tested via kctfork `0.9.0`, with `-Xcontext-parameters` passed: 629 run, 37 excluded (1 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL, 33 OTHER — vendored Arrow's `holdsIn` contract, gated on this line), 0 files not compiled" | `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-counts.txt` |
| `2.3.21` | "tested via kctfork `0.12.1` (bundles 2.3.0, forced to the exact `2.3.21` patch), with `-Xcontext-parameters` passed: 665 run, 1 excluded (1 CONSTRUCT-ABSENT), 0 files not compiled" | `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-counts.txt` |
| `2.4.21` | "tested via kctfork `0.14.0` (forced to the exact `2.4.21` patch): 666 run, nothing excluded, 0 files not compiled" | `.planning/phases/109-kotlin-2-4-freeze/109-01-SUMMARY.md` |

Each number traces through `evidence/doc-counts.txt`'s own cross-check (`ledger_counts.py` reproduced the
published kt21/kt22/kt23 breakdowns exactly, zero `UNMATCHED` lines, before being trusted for the kt19/kt20
correction below).

**Current-line 666 (not the stale 601):** `docs/COMPATIBILITY.md`'s `2.5.0-Beta2` row reads "full suite
(666), nothing excluded" -- matches `evidence/gate-test-default.txt`'s `TOTAL tests=666 failures=0 errors=0
skipped=0` exactly.

**1.9.25/2.0.21 rows corrected (beyond the four new rows, pre-identified as in-scope by the plan's own
objective section):** `docs/COMPATIBILITY.md`'s `1.9.25` row now reads "579 run, 2 known failures ..., 74
excluded (57 CONSTRUCT-ABSENT, 17 K1-BEHAVIOURAL)" and `2.0.21` reads "593 run, 2 known failures ..., 60
excluded (57 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL)" -- both cross-checked in `doc-counts.txt`
(`cross_check: CONSTRUCT-ABSENT + K1-BEHAVIOURAL == excluded -> 57 + 17 = 74 == 74 -- HOLDS (kt19)`; the
analogous kt20 line holds too), replacing the stale `514`/`528 run` claims.

## SC4 -- `docs/COMPATIBILITY.md` discloses the current-line kctfork/Kotlin skew with the measured classpath

**PASS.**

`docs/COMPATIBILITY.md`'s own "Known gap: the current line's in-process compiler" section, quoted verbatim:
```
The pinned `kettleKotlinVersion` (`2.5.0-Beta2`) drives the compiler-plugin SPI and puts
`kotlin-compiler:2.5.0-Beta2` on the default test classpath. kctfork `0.14.0`, the newest kctfork release,
pulls in its own, unforced `kotlin-compiler-embeddable:2.4.20` as a transitive dependency, and kctfork drives
that embeddable compiler in-process -- so the default suite's in-process compiler is one minor behind the
pin.
```
next to the measured classpath lines it quotes, matching `evidence/current-line-classpath.txt` byte-for-byte:
```
+--- org.jetbrains.kotlin:kotlin-compiler:2.5.0-Beta2
...
+--- dev.zacsweers.kctfork:core:0.14.0
|    ...
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20
|    |    +--- org.jetbrains.kotlin:kotlin-build-tools-api:2.4.20 -> 2.5.0-Beta2
|    |    +--- org.jetbrains.kotlin:kotlin-stdlib:2.4.20 -> 2.5.0-Beta2 (*)
```
`evidence/current-line-classpath.txt` itself was measured via
`./gradlew -q :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` in a detached
worktree at commit `a6d2c5b4` (plan 01 Task 2). The disclosure states plainly that no kctfork release
targets Kotlin 2.5.x yet (`KTMATRIX-11`, deferred) -- a known, out-of-scope gap, not silently undocumented.

## No-regression (mandatory) -- nothing a test reads changed after plan 01's gate commit

**PASS.**

Plan 01's own gate commit is `G=cd2f87f1` ("test(113-01): every Kotlin line reproduces its baseline in one
testAllKotlinLines run"). `git diff --stat cd2f87f1..HEAD -- . ':(exclude).planning' ':(exclude)docs'
':(exclude)README.md'` is EMPTY (`evidence/ci-gates-final.txt`) -- every file touched after the gate commit
is either under `.planning/`, `docs/`, or `README.md`; none of those are read by any test. No second
seven-line run was required to close the phase; the table below is plan 01's own measured TOTAL lines,
carried forward unchanged.

| Line/task | TOTAL (plan 01's one real `testAllKotlinLines` run, commit `a6d2c5b4`) | Diff vs Phase 112's established baseline |
|-----------|-------------------------------------------------------------|-------------------------------|
| test (default) | `tests=666 failures=0 errors=0 skipped=0` | `evidence/gate-test-default.txt` -- matches Phase 112's `666/0` exactly |
| testKt19 | `tests=579 failures=2 errors=0 skipped=0` | `evidence/gate-testKt19.txt` -- matches Phase 112's `579/2` exactly |
| testKt20 | `tests=593 failures=2 errors=0 skipped=0` | `evidence/gate-testKt20.txt` -- matches Phase 112's `593/2` exactly |
| testKt21 | `tests=598 failures=0 errors=0 skipped=0` | `evidence/gate-testKt21.txt` -- matches Phase 112's `598/0` exactly |
| testKt22 | `tests=629 failures=0 errors=0 skipped=0` | `evidence/gate-testKt22.txt` -- matches Phase 112's `629/0` exactly |
| testKt23 | `tests=665 failures=0 errors=0 skipped=0` | `evidence/gate-testKt23.txt` -- matches Phase 112's `665/0` exactly (TOTAL-line format; see `113-01-SUMMARY.md`'s own disclosed benign evidence-format note vs. `testKt23-final.txt`) |
| testKt24 | `tests=666 failures=0 errors=0 skipped=0` | `evidence/gate-testKt24.txt` -- matches Phase 112's `666/0` exactly |

Every TOTAL line matches its Phase 112 (or, for `testKt24`, Phase 109) established baseline byte-for-byte --
confirmed again here, independent of plan 01's own self-check, by directly reading each `gate-test*.txt`
file's first line (quoted above).

## Scope guard (whole phase, base `452e0176` .. `HEAD`)

**PASS, all checks hold.**

- `git diff --stat 452e0176..HEAD -- . ':(exclude).planning'` lists exactly seven files: `.github/workflows/ci.yml`, `README.md`, `build.gradle.kts`, `docs/COMPATIBILITY.md`, `docs/version-configuration.md`, `gradle/libs.versions.toml`, `kettle-compiler-plugin/build.gradle.kts` -- matches the plan's own named scope exactly.
- `git diff --stat 452e0176..HEAD -- '*/src/*' buildSrc gradle.properties kettle-compiler-plugin/kotlin-line-exclusions kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile` -- EMPTY. No `src/`, no ledger, no `buildSrc`, no `gradle.properties` edit, and nothing under the peer session's `classfile/` directory, across the whole phase.
- `git diff 452e0176..HEAD -- kettle-compiler-plugin/build.gradle.kts | grep -E '^[-+]' | grep -vE '^(\+\+\+|---)' | grep -v '^[-+] *//' | grep -v 'dependsOn('` -- EMPTY. Every non-comment, non-`dependsOn(` line in this file is unchanged across the phase; the only edits are comment rewording (literal-gate fix) and `dependsOn(...)` widening (SC2's own wiring).
- `git diff -U0 452e0176..HEAD -- gradle/libs.versions.toml | grep -E '^[-+]' | grep -vE '^(\+\+\+|---)' | grep -v '^[-+]#'` -- EMPTY (comment-only change: the `kotlinMetadataJvm` comment reworded, the value line itself untouched).
- Gate still valid: `git diff --stat cd2f87f1..HEAD -- . ':(exclude).planning' ':(exclude)docs' ':(exclude)README.md'` -- EMPTY (repeated above under No-regression).
- Citations: `grep -cE 'Phase [0-9]|KTMATRIX' .github/workflows/ci.yml docs/COMPATIBILITY.md docs/version-configuration.md` = `0` for all three files. The one pre-existing `gradle/libs.versions.toml` citation this phase touched (`# Phase 19 / v1.2: ...` above the `kotlinMetadataJvm` comment) was *removed*, not added, by plan 01's literal-gate fix -- confirmed by a `diff` against `452e0176`'s own copy showing only a deletion, no new `Phase [0-9]|KTMATRIX` match anywhere in either Gradle build file or the toml.

## Configuration cache

**PASS** (inherited; plan 01's own dry-run measured `0` configuration-cache problems for `testAllKotlinLines`'s
widened `dependsOn` graph; this plan ran no new Gradle task shape beyond another `--dry-run` and
`printResolvedVersions -q`, neither of which mutates or stresses the cache).

## Disclosures

- The inherited `testKt19`/`testKt20` pair of `ResultValueClassRuntimeRoundTripTest` failures (2 each)
  reproduces on every baseline since Phase 110 -- by design, documented in `docs/COMPATIBILITY.md`'s own
  "Not covered" section, out of this phase's scope to fix.
- These two gates are **local, CI-equivalent reproductions** of `.github/workflows/ci.yml`'s own steps
  (extracted verbatim via `gate_script`), not a hosted GitHub Actions run. Whether hosted CI itself runs the
  widened "Build and test" step correctly remains a Manual-Only Verification per `113-VALIDATION.md`
  (requires a push, out of this plan's scope without the user's go-ahead).
- No flaky case was observed across this plan's own re-runs (gates, `printResolvedVersions`, dry-runs).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` and
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/OpCode.kt` were not read, staged, or touched
  by any command or commit in this plan (confirmed by the scope-guard diff above, which greps those exact
  paths and finds zero phase-wide change).

## Scope Decision (also recorded in `113-VALIDATION.md` and `deferred-items.md`)

Deliberately left for later, not this phase:
- The current-line kctfork/Kotlin skew itself (`KTMATRIX-09`'s disclosed gap) -- no kctfork release targets
  Kotlin 2.5.x yet; closing it for real is `KTMATRIX-11`, a v2 requirement waiting on an upstream release.
- Consumer-side skew fixtures for the 2.2.21/2.3.21/2.4.21 lines -- no real-kotlinc fixture exists; disclosed
  as "not tested" in `docs/COMPATIBILITY.md`, not built here.
- The inherited `testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` failures -- a parse-level
  rejection pre-dating this phase, disclosed, not fixed.
- Renaming `compatPre22` (now holds only IR accessors shared with lines 19-23, not a "pre-2.2" boundary) --
  a naming-hygiene candidate Phase 112 handed off, not acted on here (outside this plan's `.planning`-only
  scope guard).
- Re-measuring `-Xallow-holdsin-contract` on line 22 specifically (Phase 111 left it unthreaded; Phase 112
  measured it `NOT NEEDED` on 2.3.21/2.4.21/2.5.0-Beta2 but never re-measured 2.2.21 directly) -- a candidate
  follow-up Phase 112 named, not acted on here.
- Hosted-CI confirmation of the widened "Build and test" step (Manual-Only Verification, requires a push).
