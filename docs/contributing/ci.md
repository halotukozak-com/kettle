# CI layout

`.github/workflows/ci.yml` runs on every push to `main`, on every pull request, on a nightly schedule (03:17 UTC) and on manual `workflow_dispatch`. One run per ref is in flight at a time (a newer push cancels the older run on pull requests and work branches; on `main` a run in progress always finishes and only the newest waiting run is kept). The Gradle JVM runs with `-Xmx4g` and no daemon (`GRADLE_OPTS`).

The repository lives at `halotukozak-com/kettle`; the self-hosted runners `ubuntu-1..4` and the repository variable
`MAVEN_MIRROR_URL` are registered on it. Every push to `main` that changes more than Markdown starts a run; it skips `test-kt` and `test-gradle-plugin`, which the nightly and manual runs cover (see Selective test execution). Pushes and pull requests that touch only `*.md` files skip the workflow; `docs/COMPATIBILITY.md` is the exception because the lint job checks it against the pinned versions.

## Scala matrix

The `matrix` job reads `kettleScalaLtsVersion` and `kettleScalaLatestVersion` from `gradle.properties` and emits the list of Scala 3 versions (a single version when they are equal, two otherwise). Every other job fans out over that list, so each job below exists once per Scala version. On a pull request every job runs the primary (LTS) leg only, so the floor and `next` legs are exercised by pushes to `main`, the nightly schedule and manual runs; those events run every leg of the jobs they run. Every suite job (`test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin`, `showcase`) uses the same leg expression, so on those events the floor, LTS and `next` legs run identical work, including the six `plugin on Kotlin <x.y>` jobs on the nightly and manual runs (a push does not run them); `test_ci_workflow_parity.py` fails when a suite job drifts. `lint` and `build` run once, on the primary leg, on every event. Legs listed in `kettleScalaNonBlockingLegs` run every job with `continue-on-error`; the list is empty today, so `next` blocks like the floor and LTS legs. Nothing in the workflow hard-codes a Kotlin or Scala version.

## Jobs

`lint` and `build` start as soon as `matrix` finishes. `build` compiles every module and test class once; `test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin` and `showcase` wait for it and for `lint` (`needs: [ matrix, build, lint ]`) and then run concurrently, restoring the compile and build-cache entries that `build` saved on main instead of recompiling the same modules. On a pull request `build` does not save the cache, so the gate only orders the jobs there. If `build` or `lint` fails, the dependent jobs are skipped. `lint` takes under a minute and runs alongside `build`, so the gate adds at most a few seconds to a green run and stops a ktlint, version-literal or compatibility-table failure from starting the long suites.

### Fail-fast

Two things stop work early. First, the `lint` and `build` gate above: a red `lint` or `build` means no suite starts. Second, on pull requests the matrices of `test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin` and `showcase` use `fail-fast`, so the first failing leg cancels the sibling legs of that job; the other suites are independent jobs and still finish. Pushes to `main`, the nightly schedule and `workflow_dispatch` are exempt: every leg runs, so every failure is seen. `lint` and `build` never fail fast. The changed-path selector skips only `test-kt` and `test-gradle-plugin` on a push; schedule and manual runs still select every job.

| job | what it runs | cache role |
|-----|--------------|------------|
| `matrix` | runs `unittest discover` over `.github/scripts`, generates the Scala version list and runs the changed-path selector | none |
| `lint` | the guard steps: no Kotlin or Scala version literal outside `gradle.properties`, `COMPATIBILITY.md` lists every tested version, the requested Scala 3 version and the requested Kotlin version are actually resolved (Gradle dependency reports); plus `Kotlin style (ktlint)`: `./gradlew ktlintCheck`, Kotlin sources checked against `.editorconfig`, run in the first leg of the lint matrix only, not per leg; and `Scala style (scalafmt)`: `./gradlew scalafmtCheck`, same single leg. No tests. | read-only |
| `build` | `./gradlew assemble testClasses` plus `testKt19Classes` to `testKt24Classes` of `:kettle-compiler-plugin`, `--continue`. A fast compile signal; no tests run. | writer on `main` (hosted runners only) |
| `plugin on Kotlin <x.y>` (job id `test-kt`; Gradle task keeps `Kt<N>`) | one leg per frozen Kotlin line (1.9, 2.0 to 2.4; `<N>` = 19 to 24): `./gradlew :kettle-compiler-plugin:testKt<N> --continue`. Runs the compiler-plugin suite against that older Kotlin compiler; CI-only, not part of `check`. | read-only |
| `test-plugin` | `./gradlew :kettle-compiler-plugin:test --continue`: the compiler-plugin suite on the default Kotlin line, the longest single task, alone on its runner. | writer on `main` (hosted runners only) |
| `test-rest` | `./gradlew build --continue -x :kettle-compiler-plugin:test -x :kettle-gradle-plugin:test`: assemble plus every other module's `test` and `check` on the default Kotlin line. | writer on `main` (hosted runners only) |
| `test-gradle-plugin` | `./gradlew :kettle-gradle-plugin:test --continue`: the sbt/Mill spike tests, runs only the primary Scala leg on pull requests and every leg on every other event; the longest single task on a cold run (about 13 minutes of summed test time). | writer on `main` (hosted runners only) |
| `test-launchers` | `./gradlew :kettle-gradle-plugin:test --continue -PexternalLaunchers=only` with the launcher paths below: only the `external-launcher` classes (about half an hour), primary Scala leg, on `vars.CI_LONG_RUNNER`. Pull requests that change `kettle-sbt-plugin`, `kettle-mill-plugin` or the prefetch inputs select it; nothing else does. | read-only |
| `showcase` | publishes the plugin modules to the job-local test repository (`build/kettle-test-repo`), then builds `examples/feature-showcase/kotlin-lib` and runs the Scala consumer with `scala-cli`. Uploads nothing. | read-only |

Every Gradle test invocation passes `--continue` (one failing module does not hide the others) and `-PscalaTestVersion=<ver>`.

Gradle caching: the self-hosted runners keep a persistent `~/.gradle` with the local build cache, so setup-gradle's Actions cache is switched off there (`cache-disabled: runner.environment == 'self-hosted'`); measured 2026-11-13 it never restored or saved on these runners. Cacheable tasks are served from the local build cache, shared by the runners on one machine: `:kettle-compiler-plugin:test` and the `testKt<NN>` tasks are, and their cache keys do not depend on the checkout path (fixture directories use relative, jars name-only path sensitivity), so an entry stored by one runner serves the others. This pays off on a re-run of an identical tree (rerun of failed jobs, the push after a merge of an unchanged pull request head); a change to compiler-plugin sources still re-executes them. A hit shows as `FROM-CACHE` in the Gradle log. `:kettle-gradle-plugin:test` is not relied on for hits: it shells out to the sbt, Mill and scala-cli launchers and the dependency mirror, which Gradle cannot see, so a hit could hide a real failure. The configuration cache is not reused between jobs (the checkout clean removes `.gradle/configuration-cache`); it saves only a few seconds per job. On a GitHub-hosted runner the Actions cache is on again and the writer jobs are `build`, `test-plugin` and `test-rest` on `main`.

## Runner pool and queue control

The four self-hosted runners `ubuntu-1..4` share one machine. They are split by label, in addition to the implicit `self-hosted`: `ubuntu-1` and `ubuntu-2` carry `ci-long`, `ubuntu-4` carries `ci-fast`, and `ubuntu-3` carries both, so it serves the short and the long pool. The short jobs (`matrix`, `lint`, `build`) take their runner from the repository variable `CI_FAST_RUNNER`, the jobs that run a test suite (`test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin`, `showcase`) from `CI_LONG_RUNNER`. A new job is classed by whether it runs a test suite: if it does, it is long.

Both variables default to `self-hosted` (`runs-on: ${{ vars.CI_FAST_RUNNER || 'self-hosted' }}`), so with no variable set the workflow behaves exactly as before, and it still works on a fork or a fresh runner. Apply the labels to the runners first, then set the variables, so no job ever asks for a label that no runner carries:

```
gh variable set CI_FAST_RUNNER --body ci-fast
gh variable set CI_LONG_RUNNER --body ci-long
```

To roll back, `gh variable delete CI_FAST_RUNNER` and `gh variable delete CI_LONG_RUNNER`.

`test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin` and `showcase` set `max-parallel: 2` on their matrices. This bounds the legs of one job only; it does not cap how many runners different jobs or different runs occupy together. Its use is that the short `test-kt` legs hand runners to the suites queued behind them.

Concurrency allows one run per ref and event kind (the nightly `schedule` run has its own group, so a push run never replaces a pending nightly): a newer push cancels the run in progress on every ref except `main`, where a run in progress finishes and only the newest waiting run is kept.

Queue wait is measured as `created_at` to `started_at` of each job from `gh api repos/halotukozak-com/kettle/actions/runs/<id>/jobs`. Such samples are small and overlap each other, so they indicate, not benchmark.

### Self-hosted runner notes

- **Visible note.** The `matrix` job prints a notice and a step summary line on every self-hosted run saying the results are not from the clean GitHub-hosted Linux image: the machine keeps a persistent `~/.gradle`, local build cache and installed launchers that a fresh hosted image does not have.
- **Maven mirror.** The `maven-mirror` composite action installs a Gradle init script that resolves from a Maven Central mirror first, because Maven Central answers HTTP 429 to rate-limited runner addresses and all runners share one. The default is JetBrains' caching proxy. The repository variable `MAVEN_MIRROR_URL` points it at another Maven Central mirror, and the value `off` disables it. Artifacts of the project's own groups are never taken from the mirror.
- **Capacity.** One Gradle job runs with `-Xmx4g` and `workers.max=4`, and the runners share one machine, so memory and cores bound the concurrency, not the number of registered runners.
- **Gradle home.** The persistent `~/.gradle` and local build cache are shared by all runners; who cleans them and when is to be confirmed by the owner.
- **Cost metric.** Self-hosted minutes are not billed, so the figure that matters is the wall-clock time of a run, not job minutes.
- **Trust boundary.** CI runs repository code on the owner's machine. The runners must never serve a public repository or run pull requests from forks. The repository is private; that it stays private is to be confirmed by the owner.

### Scheduler decision

Whether to adopt actions-runner-controller or another autoscaler was considered. Inputs: three runners on one machine, 70 to 89 percent utilised, no job priority in Actions, and runner groups unavailable on the Free plan. Outcome: not worth it now. actions-runner-controller needs a Kubernetes cluster that does not exist, and the machine, not the runner count, is the capacity limit: an autoscaler would add pods onto the same cores and the shared `~/.gradle`. Revisit if a second machine or a hosted pool is added, or if the p90 queue wait of short jobs stays above two minutes after the label split. No scheduler is implemented.

### Build-tool launchers

The `kettle-gradle-plugin` test classes tagged `external-launcher` shell out to a real sbt, Mill and scala-cli. They are left out of a plain `:kettle-gradle-plugin:test` and run with `-PexternalLaunchers=true`. A launcher that is missing or not executable fails those tests; they are never skipped.

| tool | path | version on the runners |
|------|------|------------------------|
| sbt | `/usr/local/bin/sbt` (link to `/opt/sbt-1.10.7/bin/sbt`) | script 1.10.7 |
| Mill | `/usr/local/bin/mill` (wrapper script) | 0.12.5, selected with `MILL_VERSION=0.12.5`; the tests assume this version |
| scala-cli | `/usr/local/bin/scala-cli` | 1.19.0 |

The runners are ARM64 Linux with OpenJDK 21. Every runner that can receive a long job (`ci-long`) must carry the three launchers at these paths; `ubuntu-1..4` share one machine, so one set of files serves all four. Nothing in CI installs them: whoever maintains the runner machine installs them by hand and updates this table when a version changes. The first sbt or Mill start downloads its toolchain from Maven Central and can hit HTTP 429 from the shared address, so warm each launcher once after installing it, through the Maven mirror if one is set. The Kotlin/Native probe is separate and needs no launcher.

#### sbt closure seed

The sbt launcher classes resolve `org.scala-sbt:sbt` and everything their builds depend on into a fresh boot directory and coursier cache per test, so a warm cache on the runner removes nothing. Instead, the `sbt-prefetch` composite action downloads the pinned closure once into a Maven-layout directory and exports it as `KETTLE_MAVEN_SEED_REPO`. When the variable is set, `ExternalLauncher.runSbt` copies that directory into the run's own coursier cache, under the directory coursier uses for the configured mirror, and sets `COURSIER_MODE=offline` for sbt. sbt then finds every file in its cache and opens no socket for resolution; a file the seed lacks fails the resolution instead of being downloaded. The action runs before Gradle starts in `test-launchers` and in the External tools workflow; it needs the network once, as a setup step. Reading the seed in place through a `file://` repository does not work for every test: coursier does not cache files it reads from a `file://` repository, and the shadow-repository and hostile-neighbour probes assert that the isolated cache is not empty.

The pin file is `.github/tool-pins/sbt.tsv`: one row per file (relative Maven path, architecture, sha256) under a mandatory provenance header. The prefetch fails the step on a missing file, an unreachable URL or a sha256 mismatch, requests each file once and never retries; files restored from the Actions cache are verified again. The cache key has no restore keys, so a partial restore is never accepted. In GitHub Actions a launcher test that finds `KETTLE_MAVEN_SEED_REPO` unset fails with a message naming the variable; locally, without the variable, the tests keep resolving through the mirror. The header states where the digests came from: `mirror-served, NOT independent` means Maven Central was not reachable when the file was written (it answers HTTP 429 to shared addresses), so the digests detect a later change of the mirror's content but not a tampered first download.

To refresh the manifest after the tests start needing other artifacts, record the relative paths of the new files, then run `python3 -I .github/scripts/prefetch_pins.py refresh --paths <list> --mirror <mirror url> [--mirror-only] --out .github/tool-pins/sbt.tsv`. Without `--mirror-only` the command also downloads every file from Maven Central, compares it with the mirror and checks Central's published `.sha1`; if Central is unreachable it fails and writes nothing. It is a maintainer command and never runs in CI. A pull request that changes the action, the pins or the prefetch scripts selects `test-launchers`.

#### Mill distribution and toolchain seed

The Mill launcher classes need three things from the network: the `mill-dist-1.1.10-mill.sh` launcher script, the Mill distribution that script downloads, and the Mill 1.1.10 toolchain (`mill-libs` and the libraries a plugin build resolves). The `mill-prefetch` composite action fetches all three into the same Maven-layout directory the sbt action fills, so one `KETTLE_MAVEN_SEED_REPO` serves both tools, and it verifies every file against a committed sha256: `.github/tool-pins/mill-dist.tsv` (the launcher script and the distribution, `mill-dist-1.1.10.exe`, the JVM assembly) and `.github/tool-pins/mill.tsv` (the toolchain). The action runs no Mill; the wrapper installed on the runner is never asked to download anything.

The tests use the seed in three places. `MillPluginFixture` and `MillClasspathOverrideProbeTest` read the launcher script from the seed instead of downloading it, and fail naming the file if the seed lacks it. `ExternalLauncher.millProcessBuilder` points `MILL_FINAL_DOWNLOAD_FOLDER` (read by the Mill 1.1 script) and `MILL_DOWNLOAD_PATH` (read by the older script installed on the runner) at a directory built from the seed's distributions, so either launcher script finds the distribution and does not download it, and copies the toolchain into the run's own coursier cache with `COURSIER_MODE=offline`, as for sbt. The distribution is the JVM assembly (`.mill-version` is `1.1.10-jvm` everywhere), which is the same file for every architecture, so its rows say `any`; a pin for a native, architecture-specific file would need one row per architecture, and a manifest with no row for the runner's architecture fails the step naming it. A launcher run in a directory without a `.mill-version` would make the wrapper pick and download a default Mill version, so the tests write one before the first launcher call. They also write `.mill-jvm-version` with `system` (and `kettle-mill-plugin` commits one), so Mill runs on the runner's JDK; without it Mill 1.1 resolves a JDK through coursier's JVM index and downloads it, which the seed does not hold. For the same reason `kettle-mill-plugin/build.mill` sets no `jvmVersion` and targets Java 17 with `-java-output-version`.

The provenance header of each file says where its digests came from; see the sbt section for what `mirror-served, NOT independent` means. Refresh the files with the command above, `--out` pointing at the Mill manifest. The cache key of the action includes both manifests, so a changed pin never restores an old seed.

#### scala-cli and Bloop seed

`ScalaCliDerivedJarProbeTest` starts scala-cli, which resolves the Scala compiler of the run's Scala leg and, for the BSP session, starts a Bloop server and downloads `bloop-frontend_2.12` with about sixty other artifacts. Against a slow mirror that stalled `build/initialize` for ten minutes. The `scala-cli-prefetch` composite action fetches the closure into the same Maven-layout directory the other two actions fill and verifies it against `.github/tool-pins/scala-cli.tsv`. The test passes its coursier environment through `ciSeededCoursierEnv`: the seed is copied into the run's own cache and `COURSIER_MODE=offline` is set for every scala-cli call and for the BSP server, so a file the seed lacks fails the resolution instead of being downloaded.

The pins cover scala-cli 1.19.0 (the version installed on the runner; its Bloop is 2.1.3) and Scala 3.9.0, the only leg the launcher job and the nightly run. The header lines `# scala-cli:`, `# bloop:` and `# scala:` record what the digests belong to; a test reads the Scala versions from `gradle.properties` and the scala-cli version from the workflows, so bumping any of them without refreshing the pins fails. The rows were recorded by running scala-cli against an empty coursier cache and listing the files it fetched; every file is architecture-neutral, so each row says `any`. `maven-metadata.xml` files are not pinned because the repository rewrites them in place; scala-cli resolves without them in offline mode. Coursier stores a `+` in a version directory (Bloop's `directory-watcher`, for example) as `%2B`, and the seed copy does the same.

Network access the test still has besides this seed: the nested Gradle build that resolves the Kettle tool classpath goes through the Gradle mirror, and scala-cli itself may contact GitHub to check whether a newer release exists. Neither downloads a tool or a library the probe uses.

#### Gradle wrapper checksums and plugin seed

Both Gradle wrappers (the root build and `examples/feature-showcase/kotlin-lib`) carry `distributionSha256Sum`, so the wrapper refuses a distribution zip that does not match. The values are the ones the Gradle project publishes next to each zip (`gradle-<version>-bin.zip.sha256` on services.gradle.org) and on <https://gradle.org/release-checksums/>; both sources were compared and the zip was hashed once. The distribution is a JVM zip, so one value serves every architecture. Bumping a wrapper version without the matching checksum fails the helper tests. The wrapper itself keeps `retries=0`.

The nested TestKit builds (the sample projects of the Gradle plugin tests) declare the plugin portal and Maven Central. A TestKit build has its own Gradle user home, so a warm runner home does not help them. The `gradle-prefetch` composite action fetches their closure into the shared Maven-layout seed directory and verifies every file against a committed sha256: `.github/tool-pins/gradle-libs.tsv` (served by the Maven Central mirror) and `.github/tool-pins/gradle-plugins.tsv` (the foojay resolver, which only the plugin portal serves). It also runs `./gradlew --version` in both wrapper directories, which downloads and verifies the two distributions.

`ciMirrorArgs` passes `.github/actions/gradle-prefetch/seed.init.gradle` to every nested build. The script adds the seed as an exclusive repository for every group the tests do not publish themselves, in plugin management, dependency resolution and project repositories, so a plugin or library missing from the seed fails the nested build instead of falling through to the portal or the mirror. In GitHub Actions a missing `KETTLE_MAVEN_SEED_REPO` or `KETTLE_GRADLE_SEED_INIT_SCRIPT` fails with a message naming the variable. Builds the runner starts itself (the root build, the showcase) never see the script.

The manifests were recorded by running the thirteen Gradle plugin test classes that use `GradleRunner` against an empty TestKit directory and listing the files its cache fetched. To refresh them after a plugin or Kotlin version change, run the same classes against an empty TestKit directory (`-Dorg.gradle.testkit.dir=<dir>`), list the files below `<dir>/caches/modules-2/files-2.1` as Maven paths, drop the groups the tests publish themselves, and run `prefetch_pins.py refresh --paths <list> --mirror <url> --out <manifest>`; files the mirror does not serve go to the plugins manifest with `--mirror https://plugins.gradle.org/m2`. `gradle-libs.tsv` says `mirror-served, NOT independent`: Maven Central answered HTTP 429 when it was written, so two mirrors were compared instead.

### External tools workflow

`.github/workflows/external-tools.yml` runs the `external-launcher` classes (about half an hour, serial) on `vars.CI_LONG_RUNNER`, nightly at 02:41 UTC and on demand: `gh workflow run external-tools.yml`. It first checks the three launchers at the paths above and names every missing one before Gradle starts, then runs `./gradlew :kettle-gradle-plugin:test --continue -PexternalLaunchers=true` with the launcher overrides. The `test-gradle-plugin` job and a plain test run exclude the tag; `-PexternalLaunchers=only` runs just the tagged classes, which the pull-request `test-launchers` job uses when a pull request changes `kettle-sbt-plugin` or `kettle-mill-plugin`. A nightly failure shows in the Actions tab under the workflow `External tools`; the report artifact is `reports-external-tools`. Locally, run the same Gradle command; add `-PsbtLauncher`, `-PmillLauncher` and `-PscalaCliLauncher` when the launchers are not under `/opt/homebrew/bin`.

The workflow is triggered only by `schedule` and `workflow_dispatch`, never by a pull request.

#### Kotlin/Native probe

The probe runs only with `-PkmpNativeProbe=true`. It needs a host Kotlin/Native supports (x86_64 Linux, macOS or Windows). The workflow adds the flag when the dispatch input `native-probe` is true or the repository variable `KMP_NATIVE_PROBE` is `true`. It stays off on the current ARM64 Linux runners.

### Network blocked during the launcher suites

The launcher suites run with outbound network access blocked, so a test that still downloads something fails instead of passing on a warm network. The job has two phases. The first has the network: the prefetch actions fill the seed, the `Prepare the offline run` step builds the test classes and publishes the plugin modules to the test repository the nested builds resolve from. The second runs the test task through `.github/scripts/run_without_network.sh` with `--offline`, after every setup step has finished.

The script blocks outbound traffic and keeps loopback working. On macOS it uses `sandbox-exec` (measured locally). On Linux it creates a network namespace through passwordless sudo (`sudo -n unshare -n`), brings loopback up as root with `ip link set lo up`, then drops back to the calling user with `setpriv` and runs the command with the original environment. Unprivileged user namespaces (`unshare -rn`) are not usable on the runners: Ubuntu 24.04 restricts them with AppArmor (`apparmor_restrict_unprivileged_userns=1`), and neither `bwrap` nor `docker` is installed there. The Linux path was written from that probe of a runner and is verified only by the CI run of the pull request that added it. Inside the block and before the command starts, a self-check requires that `repo1.maven.org` and `1.1.1.1` on port 443 are unreachable and that a loopback connection works. If either does not hold, or if `sudo`, `unshare`, `ip`, `setpriv` or `sandbox-exec` is missing or not permitted, the script fails with an error naming the problem and does not run the command. There is no retry and no fallback to running unblocked, and the status of the command is passed through. The runner-local Maven mirror on loopback is not reachable inside a Linux namespace; the suites pass on the seeds alone.

To run the gate locally on macOS: `.github/scripts/run_without_network.sh ./gradlew --offline :kettle-gradle-plugin:test -PexternalLaunchers=only`, after a networked `./gradlew :kettle-gradle-plugin:testClasses` and the `publishAllPublicationsToKettleTestRepoRepository` tasks of `kettle-gradle-plugin/build.gradle.kts`.

Exceptions, all named here:

- `ScalaCliExportMillTest`: `scala-cli export --mill` downloads the generic `mill` and `mill.bat` launcher pair (version-pinned URLs under `https://github.com/com-lihaoyi/mill/raw/<version>/`) itself and cannot be pointed at a local copy. The class is left out of the blocked step with `-PexcludeTests=<class>` and runs in its own step in the same job, with the network allowed, so it still runs on every gated run.
- The Kotlin/Native probe downloads its toolchain, so in `external-tools.yml` it runs as its own step with the network allowed, only when the probe is switched on.
- The `test-gradle-plugin` job is not gated.

There is no skip, disabled test, assumption or retry. A download that fails in a setup step is a loud failure by design. `scala_legs.py` runs in the `matrix` job and the nightly Scala workflow, before and outside the test jobs; `arrow_modules.py` is not run by any workflow or build task. Neither is part of the gate.

## Publishing dry run

`.github/workflows/community.yml` builds real Kotlin libraries from source with Kettle's Gradle plugin applied, one matrix job per directory under `community/` on `vars.CI_LONG_RUNNER`. It runs nightly at 03:17 UTC, on demand (`gh workflow run community.yml -f library=arrow-core`), and on a pull request that changes `community/` or the workflow, where it builds only the libraries the pull request touches. A library passes when its build succeeds, Kettle prints no message about a declaration it could not derive, and a Scala consumer compiles with `-Werror` and runs. The engine's own pull-request jobs never select it. The build log of a failing library is in the job output. See `community/README.md` for adding a library.

`.github/workflows/publish-dry-run.yml` rehearses the publishing path on every pull request that touches the build scripts, the plugin builds, the helper scripts, the tool pins or the workflow itself (and on demand through `workflow_dispatch`). It runs on `ubuntu-latest`, never on a self-hosted runner, with `permissions: contents: read`, and it reads no repository or organization secret: the signing key is a throwaway key generated inside the job, masked in the log and gone with the runner.

The job publishes all eleven Gradle modules and then the sbt (1 and 2) and Mill plugins into one scratch repository (`build/kettle-test-repo`) with a rehearsal release version (`0.0.0-dryrun.<run number>`), and runs `check_publication.py --require-signatures --verify-gpg` on it, which also requires both sbt artifacts. It then builds the Central bundle (`nmcpZipAggregation`) and checks that all three plugin trees (`_2.12_1.0`, `_sbt2_3`, `_mill1_3`) are in it, runs the helper script tests and runs `check_workflows.py`. The Gradle plugin portal validation is not part of it: `publishPlugins --validate-only` asks the portal and answers `Unauthorized!` to a placeholder key. No remote flag and no credential is passed, so every upload task stays skipped and nothing leaves the runner.

The sbt launcher comes from `sbt/setup-sbt`; the Mill launcher is the pinned `mill-dist-1.1.10-mill.sh` script, with the distribution prefetched and verified against `.github/tool-pins/mill-dist.tsv`. Both run here on a clean GitHub-hosted image, which is the proof that the plugins can be published from a hosted runner.

`.github/scripts/check_workflows.py` enforces the runner and secret rules for every workflow it is given: a job that reads a secret or names an environment must not run on a self-hosted runner, `pull_request_target` is not allowed, and only a job named `publish` may read a secret. For the files named with `--publishing`, every `uses:` must be pinned to a 40-character commit SHA and the workflow needs a top-level `permissions:` block. `ci.yml` and `scala-nightly.yml` are not in that list, so only the first three rules apply to them.

## Selective test execution

On a pull request the `matrix` job runs `.github/scripts/select_tests.py` on the files the pull request changes (`git diff --name-only <base>...<head>`) and exposes one flag per job (`run-build`, `run-test-kt`, `run-test-plugin`, `run-test-rest`, `run-test-gradle-plugin`, `run-showcase`, `run-test-launchers`) plus a `reason`. A job whose flag is false is skipped, which shows as skipped and never as failed. `lint` always runs. `build` runs when any test job or `showcase` is selected. A selected job therefore never depends on a skipped `build`.

Pull requests narrow by changed path. A push to `main` runs every job on every Scala leg except `test-kt` (the six `plugin on Kotlin` jobs) and `test-gradle-plugin`, whatever the paths; this keeps the two long runners free for the rest of the push run. The nightly schedule and `workflow_dispatch` run every job on every Scala leg, so a regression in an older Kotlin line or in the sbt/Mill/Gradle plugin tests that lands on `main` shows up the next day at the latest; run them on demand with `gh workflow run ci.yml`. `build` still compiles every `testKt<N>Classes` on a push. The deferred groups live in `PUSH_DEFERRED` in `select_tests.py`. A git or script failure in the selector fails the `matrix` job instead of guessing.

The selector runs everything when:

- a path touches build scripts or their inputs: `buildSrc/`, `gradle/` (including `libs.versions.toml`), `gradle.properties` (version pins), `settings.gradle.kts`, `build.gradle.kts`, any `kettle-*/build.gradle.kts`, `.github/`, `scripts/` or `kettle-util`;
- a path is read by the build: `LICENSE*` and `NOTICE` (packaged into every jar), `.editorconfig` (ktlint), `.scalafmt.conf` (scalafmt) or `config/**` (detekt and ktlint configuration);
- a path matches no rule, including any new top-level directory or new `kettle-*` module;
- the changed path list is empty.

Rule families, first match wins per path and the selections of all changed paths are unioned. `lint` is always selected and is left out of the table.

| paths | jobs selected |
|-------|---------------|
| `docs/**`, root `*.md`, `renovate.json`, `.gitignore` | none |
| `examples/**` | `showcase` |
| `kettle-testkit/src/main`, `src/testFixtures`, `src/*Fixture*` | `test-plugin`, `test-kt`, `test-rest`, `test-gradle-plugin` |
| `kettle-testkit/src/test` | `test-rest` |
| `src/test` of `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-consumer` | `test-rest` |
| rest of `kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-consumer` | every test job and `showcase` |
| `kettle-consumer-support` | `test-rest`, `test-gradle-plugin`, `showcase` |
| `kettle-compiler-plugin/src/test` | `test-plugin`, `test-kt` |
| rest of `kettle-compiler-plugin` | `test-plugin`, `test-kt`, `test-gradle-plugin`, `showcase` |
| `kettle-gradle-plugin/src/main` | `test-gradle-plugin`, `showcase` |
| rest of `kettle-gradle-plugin` | `test-gradle-plugin` |
| `kettle-sbt-plugin`, `kettle-mill-plugin` | `test-gradle-plugin`, `test-launchers` |
| `kettle-runtime`, `kettle-runtime-reflect` | `test-plugin`, `test-kt`, `test-rest` |
| `kettle-coroutines-runtime` | `test-rest` |

`test-launchers` is selected only by those two rows and by the prefetch inputs (`.github/actions/*-prefetch/`, `.github/tool-pins/`, `.github/scripts/prefetch_pins.py` and its test). The rules that select everything (build scripts, other `.github/` files, an unmapped path) leave it out, and so do push, schedule and manual runs, which leave the launcher classes to `external-tools.yml`.

Markdown under a module (test resources, fixture READMEs) is not lint-only, because tests read it; it falls to its module's row, and a markdown file outside every rule selects everything.

Preview a decision locally:

```
python3 -I .github/scripts/select_tests.py --event pull_request --git-range origin/main...HEAD
```

To add a module, remember that its paths select everything until a rule names them. Add the rule to `RULES` in `select_tests.py` and a row to `test_select_tests.py`. The tests also recompute, from the `project(":kettle-...")` production dependencies in each `kettle-*/build.gradle.kts`, which jobs a change to each module reaches and fail when a rule omits one. Dependencies declared through `project(mapOf(...))` (testkit fixture jars) are not visible to that check; the explicit rows cover them.

The nightly run is the safety net. A red nightly next to green pull requests means a rule is too narrow: fix the rule table first, then the failure.

If branch protection is ever enabled, require one job that always runs (`lint`), never a job from a matrix. Skipped matrix jobs appear under their unexpanded names, so a required matrix check would stay Expected forever.

## Manual Scala nightly run

`.github/workflows/scala-nightly.yml` is started by hand only (`gh workflow run scala-nightly.yml -f line=all`; `line` is one of `3.3-nightly`, `3.9-nightly`, `3-nightly`, `all`). It is not part of `ci.yml`, has no automatic trigger and never gates anything. The nightly schedule of `ci.yml` is a different run: the full suite on the default Kotlin and frozen lines, not the Scala nightlies.

- The `resolve` job asks `scala_legs.py resolve nightly-3.3 | nightly-3.9 | nightly-main` for the newest matching version in the `repo.scala-lang.org` `maven-nightlies` metadata (3.3.x, 3.9.x and the main line). A line that does not resolve is omitted with a warning; no resolved line fails the job.
- The `suite` job runs `./gradlew test --continue -PscalaTestVersion=<resolved> -PkettleScalaNightlyRepo=true` per line, with `continue-on-error`, and writes the failing-test summary to the job summary. It does not run the `testKt<N>` tasks or the showcase.
- `-PkettleScalaNightlyRepo=true` enables the nightly repository for the root build only. Nested fixture builds that declare their own repositories cannot resolve a nightly; those failures are expected infrastructure failures and show up as such in the run summary.
- The run is early warning only. No table in README, `COMPATIBILITY.md` or `feature-parity.md` may cite a nightly or `3-next` result as support.

## Test reports

CI uploads no test reports. The repository's artifact storage quota is exhausted and every upload failed with `Artifact storage quota has been hit`, so all `actions/upload-artifact` steps and the `collect-reports` job that merged them were removed; they can be restored from the history of `ci.yml`, `external-tools.yml` and `scala-nightly.yml` once the quota allows it. The failing tests of a run are in the Gradle output of the job that ran them (`--continue` prints every failure), and `scala-nightly.yml` also writes a failing-test list to its job summary. Run `./gradlew <task>` locally for the HTML report under `build/reports/tests`.

### Skipped-test counter

Each suite job (`test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin`, `test-launchers`) runs `.github/scripts/skipped_tests.py` over its own workspace after the tests, even when they failed, and writes a table to the job summary. Each distinct class and test name is counted once, with every Gradle test task it was skipped on. A skip is `by-design` when its message starts with `not applicable on` (version-gated fixtures carry their `skipReason` there) and `unexplained` otherwise; only `unexplained` has a zero target. The step never fails the run; `--fail-on-unexplained` and `--json` exist for a later gate. There is no cross-job total while reports are not uploaded.

## Adding a task

A Gradle task that runs tests belongs in exactly one job: either `test-rest` (through `build`/`check`), `test-plugin` (the compiler-plugin default-line `test` task) or its own leg like `test-kt`. A task that runs in two jobs is paid for twice.

## Kotlin style (ktlint)

`./gradlew ktlintCheck` checks Kotlin style and `./gradlew ktlintFormat` rewrites sources in place. Neither is part of `check` (that would run ktlint in every Scala leg of `test-rest`); the `lint` job is the only CI caller. Both need only the pinned ktlint CLI, currently `2.0.0-ALPHA-4` (version in `gradle/libs.versions.toml`, task classes in `buildSrc/src/main/kotlin/KettleKtlint.kt`). It is a pre-release because 2.0 is the first line that parses the newest Kotlin syntax the sources use. The CLI comes from the GitHub release asset, not Maven Central: Central rate-limits the shared CI runner IP and lags behind pre-releases. `.editorconfig` is the single rule source.

Scope: tracked `.kt` files under module and `buildSrc` sources and `examples`. Excluded:

- `src/test/resources` fixture sources: they are compiler input, tests compare against `expected.*` files beside them.
- `*.gradle.kts`, disabled in `.editorconfig`.

A file ktlint cannot parse fails `ktlintCheck` with ktlint's own parser error naming the file.

Scala sources: `./gradlew scalafmtCheck` checks and `./gradlew scalafmtFormat` rewrites the hand-written `.scala` files against `.scalafmt.conf`, which also pins the scalafmt version (the CLI is resolved from Maven Central; task classes in `buildSrc/src/main/kotlin/KettleScalafmt.kt`). `src/test/resources` fixtures and expected outputs, tool directories and build output are excluded. The `lint` job runs `scalafmtCheck` once, beside ktlint.

Suppression policy: use `@Suppress("ktlint:standard:<rule>")` on the narrowest declaration. Never disable a rule in `.editorconfig` to reduce counts.

Every `@Suppress`, `@file:Suppress` and `@nowarn` needs a comment with the reason, on its line or directly above it. `.github/scripts/check_suppress_justification.py` enforces this in the `lint` job, and `.github/suppress-budget.txt` is a ceiling that only goes down (it must equal the real count). Compiler input under test resources is listed with a reason in `.github/suppress-allowlist.txt` instead.

### Baseline

There is no baseline: `config/ktlint/baseline.xml` is absent and every file is clean. `./gradlew ktlintBaseline` regenerates a baseline if one is ever needed again.

### IDE

`.idea` is not tracked, so nothing can be committed there. `.editorconfig` carries `ktlint_official` and the `ij_kotlin_*` keys IntelliJ honours. IntelliJ's own Kotlin formatter with the `Default` code style is a different formatter from ktlint, so turn Kotlin format-on-save and reformat-on-commit off, or format with the ktlint plugin's action or `./gradlew ktlintFormat`. This guidance was not verified in an IDE.

## Conventions (detekt)

The `detekt` job runs `./gradlew detektMain detektTest detektTestFixtures detektRedPathCheck` once, beside `lint`. detekt runs with type resolution and only the rules in `config/detekt/detekt.yml`; formatting stays with ktlint. The rules:

- no `!!` (`UnsafeCallOnNullableType`), in test code too;
- no `java.util.zip.ZipFile` import or constructor call outside the `ZipFile` wrapper in `kettle-util`;
- no `shouldBe` / `shouldNotBe` import: use `shouldEqual` / `shouldNotEqual`;
- no planning identifiers or plan numbers in comments, and no `KNOWN-GAP` comment beyond the baselined ones;
- no `requireNotNull`: model the type so null cannot occur. A call that validates input at a boundary carries `@Suppress("ForbiddenMethodCall")` with a comment saying why, like any other suppress;
- in `main` sources only, no function above 14 cyclomatic complexity, 15 cognitive complexity or 80 lines (`CyclomaticComplexMethod`, `CognitiveComplexMethod`, `LongMethod`); long acceptance tests are exempt;
- no `UnusedParameter`, `MayBeConstant`, `UnnecessaryAny`, `UseSumOfInsteadOfFlatMapSize` or `UseEmptyCounterpart`.

Run it locally with the same four tasks. Pre-existing violations live in `<module>/detekt-baseline-<sourceSet>.xml`. When you fix one, delete its `<ID>` entry (or regenerate with `./gradlew detektBaselineMain detektBaselineTest detektBaselineTestFixtures`); never add a new violation to a baseline. Editing a baselined comment changes its entry, so the comment then counts as new.

`check_detekt_ratchet.py` runs after detekt in the same job and compares the number of baseline entries per source set and rule with `config/detekt/ratchet.json`. It fails when a count rises or a baseline appears that the file does not list, and also when a count falls without the file following: after fixing a baselined finding, delete its `<ID>` and lower the number (or remove the rule) in `ratchet.json` in the same change. Raising a number needs the baseline to grow too, which shows up as a visible two-file diff in review. Rules deliberately left off, such as the unused-import and unused-private-member rules (ktlint owns imports; the type-resolved analyzer misreports used members), documentation rules and `UseRequireNotNull` (contradicts the `requireNotNull` ban), are not a gap to fill.

`detektRedPathCheck` analyses `config/detekt/fixtures/RedPath.kt`, which contains a known violation, and fails unless detekt reports it, so a rule that silently stops firing fails CI. `RuntimeBackingSpecCodecParse.kt` is excluded because the detekt analyzer crashes on its Kotlin syntax; the other conventions (`else -> error` on closed hierarchies, raw `String` names, `as?`, `continue`, ASM access flags) stay review-only.

## Draft pull requests

Draft pull requests run no CI: the `matrix` and `lint` jobs skip them and every other job depends on `matrix`. Marking the pull request ready for review starts the run. Push, schedule and manual runs are unaffected.
