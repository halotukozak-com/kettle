# Phase 77 Gate Evidence (local half)

Per-success-criterion evidence (ROADMAP.md's Phase 77 Success Criteria SC1-SC3) plus the gate commands, their
output, and the local CI-equivalent run's failure classification. Gate run by plan 77-03, by hand, at this
plan's closing HEAD -- not `blanket-gate.sh`. **This file covers only what can be proven on a local machine.**
The real GitHub Actions infrastructure run, final `PHASE77-GATE:` verdict, and all `.planning/REQUIREMENTS.md`
/`.planning/ROADMAP.md`/`.planning/STATE.md` bookkeeping are explicitly left to plan 77-04 -- not attempted
here.

## SC1: matrix runs (or discloses) with a designed-in 429 mitigation

ROADMAP.md's Phase 77 SC1 wording ("the 6-leg CI matrix runs green...") was written before the 2026-10-08
architecture correction settled the real shape. The actual shape, measured by running the real matrix-
generation script (not hand-counted or assumed):

**N = 1 Scala leg** (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` at this HEAD, the same
pre-existing coincidence 75-04/76-04/76-05/77-01 already recorded) **x 3 Kotlin-line test tasks**
(`test`/`testKt19`/`testKt20`, all three run inside the SAME `./gradlew build :...:testKt19 :...:testKt20`
invocation per leg) = **3 Kotlin-line suite runs per workflow run today**, NOT the ROADMAP's literal "6-leg"
wording, which assumed 2 Scala legs. If `kettleScalaLtsVersion`/`kettleScalaLatestVersion` diverge again
(N=2 legs), the shape becomes 2 x 3 = 6 Kotlin-line suite runs across 2 parallel `build` jobs -- the
mitigation below is already sized for that case, not just today's N=1.

**Per-leg results** (the one real leg, `3.9.0`):

| task | tests | failures | errors | skipped |
|------|-------|----------|--------|---------|
| `test` (kettle-compiler-plugin) | 601 | 0 | 0 | 0 |
| `testKt19` | 514 | 0 | 0 | 0 |
| `testKt20` | 528 | 0 | 0 | 0 |

**Mitigation as built**, each item tied to the mechanism it addresses:

| mitigation | mechanism it addresses |
|---|---|
| Combined invocation (`build` + `testKt19` + `testKt20` in one `./gradlew` call, one dependency-resolution pass) | Fewer discrete resolution bursts against Maven Central for the NEW ordinary-resolution coordinates (`kotlin-compiler-embeddable:1.9.25`/`2.0.21`, kctfork `0.4.1`/`0.6.0`) than a separate step/task invocation would cause |
| Top-level `concurrency: { group: workflow-ref, cancel-in-progress: pull_request-only }` | Overlapping runs of the SAME ref never resolve the same new coordinates at the same time |
| `strategy.job-index`-based per-leg stagger (`sleep job-index * 45`) | Parallel cache-cold Scala legs (today a no-op at N=1; load-bearing the moment N>=2 again) don't burst-request the same Maven Central coordinates simultaneously |

**The pre-existing nested-subprocess 429 hazard is separate and unaddressed by this phase**: `:kettle-gradle-
plugin:test`'s Mill/sbt/scala-cli spawned subprocesses make their own live network calls, bypassing the
parent build's cache and GitHub Actions' setup-gradle caching entirely -- this is the historical 5-of-7 v0.9
closing-gate hazard (`RETROSPECTIVE.md`), untouched by Phase 77's mitigation (which targets only the NEW
ordinary-resolution path the testKt19/testKt20 wiring introduces), and not claimed fixed here (see "Not
claimed" below).

**No HTTP 429 of either mechanism was observed in this local run** (see "429 observations" below) -- this is
a local, not CI-infrastructure, measurement; see "Not claimed."

## SC2: GitHub Actions concurrency

Copied verbatim from `evidence/77-01-kgate02-concurrency.txt`'s own verdict lines:

```
KGATE02-ACCOUNT-TYPE: User
KGATE02-PLAN: unreadable via API, floor applied
KGATE02-QUOTA-FLOOR: 20
KGATE02-PEAK-CONCURRENT-JOBS-PER-RUN: 1
KGATE02-WORST-CASE-JOBS-PER-RUN: 2
KGATE02-VERDICT: SUFFICIENT
```

(`PEAK_PER_RUN=1` today since `matrix`/`build` are strictly sequential via `needs:` and there is only 1 Scala
leg; `WORST_CASE_PER_RUN=2` if the Scala keys diverge to 2 legs again -- both measured against the documented
Free-tier floor of 20 concurrent jobs, the lowest tier this personal User account could be on.)

## SC3: compatibility table

**Path:** `docs/COMPATIBILITY.md` (created by plan 77-02, `f3a2ece2`).

**Forbidden-phrase grep** (0 matches on the committed file):
```
$ grep -qi 'currently maintained' docs/COMPATIBILITY.md ; echo $?
1
```
(`grep -q` returns 1 when NOT found -- confirms the phrase is absent.)

**Version-presence check** (every one of the five `gradle.properties` version keys' values is mentioned):
```
$ for k in kettleKotlinLine19Version kettleKotlinLine20Version kettleKotlinVersion kettleScalaLtsVersion kettleScalaLatestVersion; do
    v=$(grep -E "^$k=" gradle.properties | cut -d= -f2)
    grep -qF "$v" docs/COMPATIBILITY.md && echo "$k=$v FOUND"
  done
kettleKotlinLine19Version=1.9.25 FOUND
kettleKotlinLine20Version=2.0.21 FOUND
kettleKotlinVersion=2.4.20 FOUND
kettleScalaLtsVersion=3.9.0 FOUND
kettleScalaLatestVersion=3.9.0 FOUND
```

**CI drift guard and its planted-failure proof** (step `Assert the compatibility table lists every tested
version`, added to `.github/workflows/ci.yml` by this plan's Task 1, commit `cdda0c32`):

- Green on the committed docs: `DRIFT-GUARD-GREEN-OK`.
- Planted failure A (`kettleKotlinLine19Version`'s value replaced with `X.Y.Z` in a scratch copy): exits 1,
  naming `kettleKotlinLine19Version` by key -- `docs/COMPATIBILITY.md does not mention
  kettleKotlinLine19Version=1.9.25`.
- Planted failure B (`echo 'currently maintained' >> docs/COMPATIBILITY.md`): exits 1 --
  `docs/COMPATIBILITY.md must not describe older Kotlin lines as 'currently maintained'`.
- Both planted failures restored `docs/COMPATIBILITY.md` byte-identical to its committed version
  (`git diff --quiet -- docs/COMPATIBILITY.md` exited 0 both times -- `RESTORED-CLEAN-A`/`RESTORED-CLEAN-B`).
- The anti-hardcode guard ("Assert no Kotlin or Scala 3 version literal is hardcoded outside
  gradle.properties") still reports zero offenders (`GUARD-CLEAN`) after this new step was added, confirming
  no interaction between the two guards.

Full command transcripts: `evidence/77-03-local-ci-equivalent.txt` section 0 (this plan) and
`evidence/77-01-ci-wiring.txt` (the Task-1 commit's own original proof).

## Local CI-equivalent run

**Command, run for the one real leg the matrix generates (`3.9.0`):**
```
./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=3.9.0
```
`BUILD FAILED in 1h 5m 24s` (3 failed tasks under `--continue`).

**Failure classification vs. the known pre-existing set** (76-GATE-EVIDENCE.md's "Default-leg build" table):

| failing task | failing test class(es) | disposition |
|---|---|---|
| `:kettle-runtime:compileTestScala` | n/a (3-error compile failure) | **Pre-existing**, byte-identical error text/line numbers to 76-GATE-EVIDENCE.md's record (`RuntimeTestSupport.scala`'s `Continuation` override shape) |
| `:kettle-testkit:test` | `DataObjectFixtureTest`, `RequestBodyFixtureTest` | **Pre-existing**, same 2 classes, same census (271 tests, 2 failed, 1 skipped) |
| `:kettle-gradle-plugin:test` | `KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest` | **Pre-existing/environmental**, same 3 classes (linuxX64 env-dependent measurement + 2 live-resolution stdlib-jar-hash mismatches), same census (84 tests, 3 failed, 3 skipped) |

Zero failures outside this set. Proof that none can be traced to a Phase 77 commit: `git diff --stat
f3a2ece28405084fcd0cc123e547b84478c1cc2e..HEAD -- ':!.github' ':!docs' ':!README.md' ':!.planning'` is EMPTY
(Phase 77 touched only `.github/workflows/ci.yml`, `docs/*`, `README.md`, and `.planning/*` end to end; zero
production/test source, zero `build.gradle.kts`/`settings.gradle.kts`).

`testKt19`/`testKt20` inside this SAME combined invocation: 0 failures, 0 errors, counts identical to Phase
76's own measurement (514/514, 528/528) -- no heap-pressure/task-interaction regression from running them
alongside `build` in one invocation for the first time. `kettle-compiler-plugin/build/reports/tests/
testKt19/index.html` and `testKt20/index.html` both exist, confirming the CI upload glob
(`**/build/reports/tests/**`) would pick them up.

Both showcase steps (feature-showcase, arrow-showcase), run with `--scala 3.9.0` and `JAVA_HOME_21_X64`'s
export skipped (unset locally; local `JAVA_HOME` already a real JDK 21): **PASSED**, full output in
`evidence/77-03-local-ci-equivalent.txt` section 4. These steps are unchanged by Phase 77.

No `OutOfMemory`/heap-space/daemon-crash line anywhere in the combined-invocation log or either showcase log.

`UNTRACED-NEW-FAILURES: 0`

## 429 observations

`grep -nE '429|Too Many Requests'` on the combined-invocation log and both showcase logs: **no output --
none observed in this run**, for either mechanism (nested-subprocess or ordinary-resolution). This is a
single local run at off-peak hours against a warm-ish local Gradle/Maven cache, not a statistical guarantee
that CI infrastructure (cold per-job cache, GitHub's own egress IPs, concurrent account-wide traffic) will
never see one -- the designed-in mitigation (SC1 above) exists precisely because this local absence cannot
be extrapolated to CI's own network conditions.

## Real GitHub Actions run

Plan 77-04's Task 1 (checkpoint:decision) presented the user with three options: observe the new CI design
on real GitHub Actions infrastructure via a draft-PR branch (option-b), push `master` directly (option-c), or
close the phase on the local CI-equivalent evidence above with the real run explicitly disclosed as not yet
observed (option-a). Measured inputs to that decision: `git rev-list --count origin/master..master` = 376
(local `master` 376 commits ahead of `origin/master`), and `PHASE77-LOCAL-GATE: PASS (disclosed pre-existing
failures)` from this file.

**The user chose option-a: local evidence only, no push.** No `git push`, `gh pr create`, or GitHub comment
of any kind ran. The real GitHub Actions infrastructure question -- whether a cache-cold runner hits a Maven
Central 429 on the new ordinary-resolution coordinates (`kotlin-compiler-embeddable:1.9.25`/`2.0.21`, kctfork
`0.4.1`/`0.6.0`) despite the designed-in mitigation (combined invocation, per-ref concurrency group,
`strategy.job-index` stagger; see SC1 above) -- remains genuinely unobserved. This is disclosed, not hidden:
see `evidence/77-04-real-ci-run.txt` for the full record (`REAL-CI-RUN: not observed (user chose local
evidence only)`).

## Not claimed

- **A run on real GitHub Actions infrastructure.** Everything above is a local reproduction of the exact
  commands CI will run; the user explicitly chose (Task 1, plan 77-04) to close the phase without observing
  CI itself (cold cache, GitHub's own network path, real concurrent-job scheduling) run those same commands --
  see "Real GitHub Actions run" above and `evidence/77-04-real-ci-run.txt`. This remains unobserved until the
  user next chooses to push.
- **A fix for `:kettle-gradle-plugin:test`'s nested-subprocess 429 exposure.** Named as a separate, still-
  open hazard in SC1 above; this phase's mitigation targets only the new ordinary-resolution path testKt19/
  testKt20 introduce.
- **Publishing per-Kotlin-line compiler-plugin artifacts.** Phase 76's own `deferred-items.md` item 2 (open
  user decision, no phase assigned) -- building/testing `mainKt19`/`mainKt20` inside this repo's suite does
  not mean a real consumer on Kotlin 1.9.x/2.0.x gets a matching published plugin jar.
- **A whole-workflow GREEN.** The three known pre-existing failures (`:kettle-runtime:compileTestScala`,
  `:kettle-testkit:test`, `:kettle-gradle-plugin:test`) keep the `build` job red in CI until they are fixed
  elsewhere -- unrelated to and untouched by this phase's scope.

---

PHASE77-LOCAL-GATE: PASS (disclosed pre-existing failures)

PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions run not yet observed)
