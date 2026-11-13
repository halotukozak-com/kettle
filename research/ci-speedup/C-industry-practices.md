# C - Industry practices for faster Gradle/GitHub Actions CI, applied to Kettle

Date: 2026-11-13. Sources: Context7 (/gradle/test-retry-gradle-plugin, /websites/gradle_current_userguide), WebFetch of gradle/actions docs, Gradle build-cache and GitHub concurrency docs, WebSearch. Items marked [UNVERIFIED] come from background knowledge or one weak source.

Repo observations (read-only grep): `gradle.properties` has `org.gradle.configuration-cache=true`; ci.yml uses `gradle/actions/setup-gradle@v5` with `cache-read-only: ${{ github.ref != 'refs/heads/main' }}` for writer jobs and `true` for others. No retry plugin, no maxParallelForks, no `--build-cache` flag found in gradle.properties or build-logic. Docs say the examples use `@v6`; Kettle is on `@v5` (check the release notes before bumping).

Saving classes: small <10%, medium 10-30%, large >30% of wall-clock or runner-minutes.

## 1. Affected-module / selective execution

What: map changed files to Gradle projects, run tests only for them plus dependents.
Tools:
- Dropbox AffectedModuleDetector (plugin `com.dropbox.affectedmoduledetector`, https://github.com/dropbox/AffectedModuleDetector, https://plugins.gradle.org/plugin/com.dropbox.affectedmoduledetector). Verified from search: reads git diff, includes dependents by default, has `pathsAffectingAllModules`, `excludedModules`, generated `runAffectedUnitTests`; needs care with detached HEAD / merge-base on CI. AndroidX has its own in-tree equivalent (AffectedModuleDetector originated there) [UNVERIFIED details].
- dorny/paths-filter or tj-actions/changed-files at workflow level: coarse (per directory), no dependency graph, you hand-maintain the mapping. Note tj-actions/changed-files had a supply-chain compromise in March 2025 (CVE-2025-30066) [UNVERIFIED here, widely reported]; pin by SHA or prefer plain `git diff --name-only` in a shell step.
- Gradle itself: no native "affected" selection. `--dry-run` only lists tasks. Build cache plus up-to-date checks give an automatic form of selectivity (unchanged inputs = FROM-CACHE), see section 2.
- Nx-style tools (Nx, Bazel): need a second build graph; not worth it for a pure Gradle repo.
Kettle fit: the 12 modules are likely tightly coupled (core model feeds the compiler plugin feeds every test line), so a change to the core touches nearly everything; affected-module saves little there. It helps for docs-only, a single leaf module, or Scala-only edits. Real risk: nested sbt/Mill/Gradle builds consume the plugin jar through non-declared paths, so the dependency graph under-reports affected tests.
Risks: missed regressions through undeclared dependencies (fixtures, version catalog, build-logic, CI yml). Standard nets: run-everything path list (`gradle/**`, `build-logic/**`, `libs.versions.toml`, `.github/**`, `settings.gradle.kts`), full run on main and nightly, merge-base diff not HEAD~1.
Saving: medium for typical PRs, ~0 for core changes. Complexity: medium. Verdict: MAYBE, only a coarse path-based form (docs-only and fixtures-only skip, plus run-everything list). Skip the AffectedModuleDetector plugin: with a compiler plugin at the root of the graph the gain is low and the false-negative risk (nested builds) is real.

## 2. Build cache, remote cache, setup-gradle, configuration cache

setup-gradle (https://github.com/gradle/actions/blob/main/docs/setup-gradle.md, fetched): "Enhanced" caching (proprietary gradle-actions-caching, free for public repos, "Free Preview" for private) caches `caches/` incl. `modules-2`, `transforms-3`, `build-cache-1`, wrapper; deduplicates. "Basic" is MIT, one entry, no restore keys, no cleanup. Default: only default-branch jobs write; `cache-read-only`, `cache-write-only` (enhanced), `cache-cleanup: on-success|always|never`. Keys: OS + job ID + matrix hash + workflow + SHA, restore falls back to same branch then main. Docs warn writes evict older entries (GitHub's 10 GB repo cache limit [UNVERIFIED number]). Risk for Kettle: the licensing for private repos is "Free Preview" and could change; verify before relying on it, and watch cache eviction with 22 jobs each with distinct keys.
Build cache (https://docs.gradle.org/current/userguide/build_cache.html): `Test` is a cacheable built-in task; key = task type/classpath, declared inputs, output names. Remote cache push should be CI-only. `build-cache-1` inside Gradle User Home is already captured by setup-gradle, so a local build cache (`org.gradle.caching=true`) gets restored across runs on a shared-GHUH basis at no extra infra. No remote cache node is possible without Develocity/Gradle Enterprise or a self-hosted `build-cache-node` (free Docker image from Gradle, [UNVERIFIED] licensing nuance); three self-hosted runners could host one on a LAN, a real option.
Are Kettle tests cacheable? Pure kctfork in-process tests: yes if inputs are fully declared (test classes, runtime classpath, fixtures dirs as `@InputDirectory`-like via `inputs.dir`). Nested sbt/Mill/Gradle tests: poor candidates. They resolve dependencies from the network/Maven caches, read the home dir and invoke external tools, so declared inputs under-describe the real inputs, giving false cache hits (wrong) or never hitting (useless). Use `outputs.cacheIf { false }` / `doNotCacheIf` for those, cache the rest. Verified: Gradle requires complete input/output declaration or "incorrect cache hits".
Configuration cache: already on. Medium-small gain per job (configuration phase of 12 modules), restored from setup-gradle's entry when encryption key set.
Saving: large for repeat runs where a module's test inputs are unchanged (e.g. a PR touching one Scala leg does not rerun kctfork tests of all six Kotlin lines if the plugin jar and test classes are unchanged); but the plugin jar changes almost every PR, which invalidates all downstream tests. Cost: low to turn on, medium to audit inputs. Risk: false hits if inputs undeclared. Verdict: MAYBE/ADOPT in a pilot: enable `org.gradle.caching=true` for compile tasks (almost free, safe), keep `Test` tasks uncached for nested-build tasks. Do not cache nested-build Test tasks.

## 3. Sharding, parallel forks, Develocity

- Sharding across jobs: split by test class lists per runner (matrix of N shards, each passes `--tests` filters or a generated list); gains linear in shards but only if runner capacity is free: Kettle has 3 runners and ~22 jobs, so extra shards just queue. Saving: small to medium (wall-clock only for the 13-min kettle-gradle-plugin job: split into 2-3 shards cuts the critical path but not total runner-minutes, which is the real bottleneck). Verdict: MAYBE for kettle-gradle-plugin only, after queue pressure is measured.
- `maxParallelForks` (Gradle docs, verified: use about half the cores; tests must be isolated; shared state causes flakes): for kctfork tests, in-process compiles are CPU/memory heavy (each fork runs a kotlinc) so RAM per fork matters. Nested builds sharing `~/.gradle`, ports, or temp dirs are shared-state hazards. Saving: medium if runners have spare cores while Gradle runs with one test JVM; zero if the 3 runners already run concurrent jobs on the same host. Verdict: MAYBE, measure CPU utilisation during the 13-min job first.
- `forkEvery`: forking is expensive (docs), use only to contain leaks (compiler-plugin tests that leak classloaders). Skip unless memory problem.
- JUnit 5 parallel (`junit.jupiter.execution.parallel.enabled`): shares one JVM, so global state in kotlinc, system properties and static caches in Kettle's emitter will race. Skip.
- Develocity Test Distribution / Predictive Test Selection (https://docs.gradle.com/develocity/predictive-test-selection): need a Develocity server and licence, custom enterprise pricing, free instances only for sponsored open-source; I found no confirmed free tier for private repos. PTS may need to be enabled by support. Test Distribution requires remote agents. Verdict: SKIP (cost, private repo).
- Gradle-native alternative: none for free. Verdict above stands.

## 4. Retry for flakes

test-retry-gradle-plugin (https://github.com/gradle/test-retry-gradle-plugin, docs via Context7; version not verified, check plugins.gradle.org). Verified config: `retry { maxRetries; maxFailures; failOnPassedAfterRetry; failOnSkippedAfterRetry; filter { includeClasses/excludeClasses/annotations } }`. Default 0 retries. `maxFailures` stops retrying when a round has too many failures (guards against hiding a real breakage). `failOnPassedAfterRetry = true` keeps the build red when a test only passed on retry: that does not hide flakes but also does not save time; it is a detector. Hidden-flake pattern: `maxRetries=2, failOnPassedAfterRetry=false` only for the nested-build classes (network/resolver flakiness), via filter, and log retried tests in the job summary; keep kctfork tests deterministic with no retry. Saving: small (avoids reruns of a whole 13-min job on flake; whole-job re-run is the real cost). Cost: low. Risk: low if scoped and reported. Verdict: ADOPT, scoped to nested-build tests, `maxFailures` set, flaky list reviewed. Note retries run in a fresh JVM fork and re-run only failed tests, so they are cheap compared with `gh run rerun`.

## 5. Matrix reduction

- One canonical leg per PR, full matrix on main/nightly/label: the biggest lever. Kettle's six Kotlin lines x three Scala legs are the main job multiplier. PR: newest Kotlin line (+ oldest 1.9 as the compatibility floor?) and one Scala leg; main push: all; nightly (scala-nightly.yml already exists): all; label `ci:full` on a PR (labels are settable) triggers the full matrix via `pull_request: types: [labeled]` plus `if: contains(labels...)`. Risk: a line-specific regression lands and is found after merge on main; mitigate by running full matrix on main and making a failure there loud (revert fast). Saving: large (maybe 50%+ of runner-minutes). Cost: low. Verdict: ADOPT, it is the top slice; choose the canonical legs from historical failure data (which lines ever failed alone).
- `fail-fast: true` (default for matrices): cancels sibling legs on first failure, saves runner-minutes on red PRs; with only 3 runners it frees them sooner. Verdict: ADOPT for PR runs; keep false on main/nightly to see all failures.
- `max-parallel`: with 3 runners GitHub just queues, but capping a matrix (e.g. 2) stops one run from starving another run's `build` job. Verdict: MAYBE.

## 6. Self-hosted runner queue control

Facts (verified at https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/control-workflow-concurrency): no job priority exists; waiting runs are FIFO, not guaranteed; `concurrency` allows one running + one pending per group, a new pending replaces the old; `cancel-in-progress: true` cancels the running one; `queue: max` (up to 100 pending) exists, not combinable with cancel-in-progress.
Techniques:
- `concurrency: group: ci-${{ github.ref }}, cancel-in-progress: ${{ github.ref != 'refs/heads/main' }}`: kills superseded PR runs, so 3 runners are not wasted on stale commits. Saving: large on busy days, small otherwise. Cost: trivial. ADOPT (check whether already present in ci.yml).
- Labels: use separate labels (e.g. `heavy` for kettle-gradle-plugin, `light` for the rest) to reserve a runner for the critical path; with 3 runners this is a manual priority substitute: runner 1 gets `heavy`+`light`, runners 2-3 `light`. MAYBE, needs measurement; wrongly done it idles a runner.
- Ephemeral runners / actions-runner-controller (ARC) / autoscaling: ARC needs Kubernetes; ephemeral gives clean state (good for hermeticity, bad for Gradle caches unless a persistent GHUH volume). Repo-level runners on the free plan are supported; runner groups are not. Adding capacity (a 4th runner) is the direct fix for queueing and costs hardware only. Verdict: SKIP ARC (overhead for 3 hosts); consider more runners, and keep persistent `~/.gradle` on runners (it makes setup-gradle restore trivial) [UNVERIFIED interplay]. Self-hosted caveat: persistent disks need cleanup, setup-gradle `cache-cleanup` is relevant only for GHA cache.
- Order of the DAG: `build` gates the rest, so its duration is on every run's critical path; shorten it (cache, only compile + lint) and let long jobs start right after it. ADOPT as measurement-driven step.

## 7. Workflow-level tricks

- Docs-only skip: `paths-ignore` or an in-workflow filter job. Pitfall (GitHub behaviour, doc page URL I tried 404; behaviour is well known [UNVERIFIED link]): a workflow skipped by path filter leaves its required checks "Pending", blocking merge once protection exists. Kettle is on the free plan, private: no rulesets, and branch protection with required checks on private repos is not available on free either [UNVERIFIED current plan rules]; so the pitfall is dormant now but will bite if the repo upgrades or goes public. Safe design now: always trigger the workflow, run a cheap `changes` job (git diff or paths-filter), gate heavy jobs with `if:`, and add a final `ci-ok` aggregator job with `if: always()` that fails when any `needs` result is `failure` or `cancelled` and treats `skipped` as ok; make only `ci-ok` required. Saving: medium on docs/planning-only PRs (note .planning is a separate worktree, so many commits there may not hit this repo at all). Cost: low. ADOPT (aggregator now, skip logic with it).
- workflow_call reuse: reduces YAML duplication (22 jobs), not run time. A reusable workflow for "Kotlin line N test" avoids copy-paste. Saving: none on time; maintainability only. MAYBE/skip unless ci.yml is being rewritten anyway. Pitfall: nested-workflow limits and `secrets: inherit`.
- Merge queue: needs the `merge_group` trigger, rulesets/branch protection; unavailable on the free private plan [UNVERIFIED]. SKIP.
- Other: shallow clone (`fetch-depth: 1`; but affected-detection needs history), `timeout-minutes`, skipping Dependabot (already declined), upload fewer artifacts, `actions/cache` for the non-Gradle things the nested sbt/Mill builds download (coursier, ivy, mill) since nested builds download compilers every run: MEDIUM saving for the slowest job; persistent runner disks make this nearly free (shared coursier/ivy dirs on the host). MAYBE/ADOPT, measure first.

## 8. Measuring

- Develocity Build Scan: `com.gradle.develocity` plugin with `termsOfUseUrl` publishes to scans.gradle.com for free (public scans only; contents are visible to anyone with the link; do not use for a private repo with sensitive paths) [UNVERIFIED terms detail]. setup-gradle outputs `build-scan-url` (verified). SKIP for privacy unless scan contents are acceptable.
- setup-gradle job summary (verified: `add-job-summary: always|never|on-failure`, optional PR comment) lists tasks, cache hits and timings, free and private: ADOPT (check it is not disabled).
- `gh` data: `gh run list --json databaseId,conclusion,createdAt,updatedAt,workflowName` and `gh run view <id> --json jobs` (startedAt/completedAt per job and step) give queue time (job createdAt vs startedAt) and run time; or `gh api repos/{o}/{r}/actions/runs/{id}/timing`. Compute: p50/p90 total duration, per-job duration, queue wait, runner-minutes, flake reruns. ADOPT as step zero: nothing below should be chosen without queue-vs-run split, because with 3 runners and 22 jobs queue wait may dominate.
- Gradle profile: `--scan` unavailable without publish; `--profile` produces a local HTML report; Gradle Profiler (Context7 /gradle/gradle-profiler) is for local benchmarking, overkill.

## Verdict table

| Technique | Saving | Cost | Risk | Verdict |
|---|---|---|---|---|
| Measure queue vs run time (gh) | enabler | low | none | adopt first |
| concurrency cancel-in-progress on PRs | large | trivial | low | adopt |
| Canonical PR leg, full on main/nightly/label | large | low | medium (late detection) | adopt |
| fail-fast on PR matrix | small-medium | trivial | low | adopt |
| Docs-only skip + ci-ok aggregator | medium | low | low | adopt |
| Retry plugin scoped to nested-build tests | small | low | low | adopt |
| Compile-task build cache (`org.gradle.caching`) | medium | low | low | adopt |
| Persistent coursier/ivy/mill dirs for nested builds | medium | low | low | maybe, measure |
| Test-task caching for kctfork tests | medium | medium | medium | maybe (pilot) |
| Shard kettle-gradle-plugin | medium wall, 0 minutes | medium | low | maybe |
| maxParallelForks | medium or 0 | low | medium (shared state) | maybe |
| Runner labels heavy/light, max-parallel | small | low | low | maybe |
| Path-based coarse selective run | medium | medium | medium | maybe |
| AffectedModuleDetector plugin | small for Kettle | medium | medium-high | skip |
| Develocity TD/PTS | large | high ($) | low | skip |
| JUnit5 in-JVM parallel | medium | medium | high | skip |
| ARC / autoscaling | medium | high | low | skip (add a 4th runner instead) |
| Merge queue / workflow_call reuse | none on time | medium | low | skip |
| Build scans to scans.gradle.com | insight | low | privacy | skip |

## Recommended slice order
1. Measurement script + baseline (gh run/job data; queue vs run).
2. `concurrency` cancel-in-progress for non-main, `fail-fast` on PR matrices, `ci-ok` aggregator job.
3. Matrix reduction: canonical legs on PRs, full on main/nightly/`ci:full` label (pick legs from failure history).
4. Docs/planning-only skip with run-everything path list.
5. `org.gradle.caching` for compile tasks; audit; then pilot caching kctfork `Test` tasks; keep nested-build tests uncacheable.
6. Test-retry plugin scoped to nested-build tests with maxFailures and a retry report.
7. Nested-build dependency caches (coursier/ivy/mill) on runner disks.
8. Only if still queue/critical-path bound: shard kettle-gradle-plugin, maxParallelForks trial, heavy/light labels, 4th runner.

Unverified or open: exact test-retry plugin version; setup-gradle v6 changes vs v5; whether ci.yml already has `concurrency`; free-plan availability of required checks on private repos; Develocity pricing (no public price found).
