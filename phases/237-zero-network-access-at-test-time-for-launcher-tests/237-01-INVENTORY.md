# 237-01 Inventory: network accesses at test time (launcher and build-tool suites)

Base: origin/main 72fccf201 (2026-11-20). Measurement only; nothing in the repo changed. Raw logs: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p237-01/{ci,logs}/`.

## Scope limits (read first)

- CI logs run at default Gradle log level; test stdout appears only for failing tests. A green job log therefore shows almost no download lines. "Log shows nothing" is NOT "no access" (self-hosted runners also keep warm ~/.gradle, ~/.cache/coursier, ~/.sbt).
- Offline method was run on 4 test classes plus 1 Gradle-only class, not on all ~35 launcher classes. Everything else is UNMEASURED (list at the end).
- The local machine is macOS arm64 (Homebrew sbt 1.10.7, mill 0.12.5, scala-cli 1.16.0), not the ARM64 Linux runner (scala-cli 1.19.0, /usr/local/bin wrappers). Differences are noted per row.

## CI runs used (read-only `gh run view --job ... --log`)

| What | run | job | sha | runner |
|---|---|---|---|---|
| ci.yml test-gradle-plugin (green) | run 44627184552 | 135934787531 | c47e428cedcef6cdf2bc5621cd627148d661a425 | ubuntu-1 |
| ci.yml test-gradle-plugin (green) | run 44614143115 | 135879092771 | 1320ed8da4b3892c73bfa712a58943a8c73ae397 | ubuntu-2 |
| ci.yml test-launchers (green, test task FROM-CACHE) | run 44708400098 | 136197530361 | 0391c0c531e75014415aca76cef52eb2fdf7335d | ubuntu-1 |
| ci.yml test-launchers (green) | run 44627184552 | 135934787393 | c47e428cedcef6cdf2bc5621cd627148d661a425 | ubuntu-3 |
| ci.yml showcase 3.9.0 (green) | run 44708400098 | 136197530525 | 0391c0c531e75014415aca76cef52eb2fdf7335d | ubuntu-3 |
| ci.yml showcase 3.9.0 (green) | run 44627184552 | 135934787449 | c47e428cedcef6cdf2bc5621cd627148d661a425 | ubuntu-3 |
| external-tools.yml (green, 17m) | run 44298765364 | 134782635945 | dffbfe786f3fb23887d8a26f64299295696d6260 | ubuntu-1 |
| external-tools.yml (green) | run 44287993779 / 44071181965 | 134745549009 / 133997505850 | 0140aee3.. / b344a3fa.. | |
| external-tools.yml (FAILED, evidence) | run 44719529718 | 136231412802 | 72fccf2015d23976a5f2a9519f7f650245d4e65a | |
| external-tools.yml (ok on rerun) | run 44620303145, 44508418180 | 135899857779, 135505980886 | | green job logs, no 429 line |

All logs: `COURSIER_REPOSITORIES=ivy2Local|http://127.0.0.1:8081/` and `KETTLE_MAVEN_MIRROR_URL=http://127.0.0.1:8081/` (the runner-local mirror is the MAVEN_MIRROR_URL value; JDK path `.../aarch64`, so runners are ARM64 Linux). Only ARM64 self-hosted was observed; hosted x64 was not seen in any log (every job ran on ubuntu-N).

Note on test-launchers run 44708400098: test task `FROM-CACHE` (Gradle build cache), so that job executed no launcher at all; it is no evidence about accesses.

## Access table

Columns: ID | tool | host | purpose | cached | via mirror | job | evidence | vs roadmap | closed by #252

| ID | tool | host | purpose | cached | via mirror | job | evidence | status vs roadmap hypothesis | #252 |
|---|---|---|---|---|---|---|---|---|---|
| N-01 | Mill wrapper (`/usr/local/bin/mill`, MILL_VERSION unset) | repo1.maven.org | download `mill-dist-native-linux-aarch64-1.4.0-M3.exe` (wrapper picked a default version) | no | no (direct) | external-tools launcher suites | CI, run 44719529718 job 136231412802: `SpikeHarnessSmokeTest > the real mill launcher runs ... FAILED`, `Downloading mill 1.4.0-M3 from https://repo1.maven.org/...`, `curl: (22) ... error: 429` | CONFIRMED (launcher downloads) | likely yes, by reading `gh pr diff 252` only: `runMill` goes through `ciMirroredLauncher(...)` and the new `mill-prefetch` action exports `MILL_DOWNLOAD_PATH`; not run by me |
| N-02 | sbt launcher boot (`org.scala-sbt:sbt:1.10.7` and its closure, via coursier inside the sbt launcher) | Maven mirror (local: cache-redirector.jetbrains.com) | resolve sbt itself into a per-test `sbt.boot.directory` | NO: each test passes a fresh temp `-Dsbt.boot.directory`, `-Dsbt.ivy.home`, `COURSIER_CACHE` (ExternalLauncher.kt:109-118), so a warm cache never carries over | yes (via `-Dsbt.repository.config`, CiMirror.kt) | every Sbt* class, ScalaCliExportSbtTest, SpikeHarnessSmokeTest | offline run, smoke-offline.log: `Caught java.net.SocketException (Operation not permitted) while downloading https://cache-redirector.jetbrains.com/maven-central/org/scala-sbt/sbt/1.10.7/sbt-1.10.7.pom`; same line in scalacli-offline.log (ScalaCliExportSbtTest) | CONFIRMED (sbt) | no |
| N-03 | Mill 1.0.6 launcher script via `java.net.http.HttpClient` (`mill-dist-1.0.6-mill.sh`) | mirror host (`mavenCentralBase`) | MillPluginFixture bootstrap download | no (downloaded per call) | yes | MillPluginPurityTest (and all classes using MillPluginFixture) | warm run on main, mill-warm.log: `failed to download mill-dist 1.0.6 launcher from https://cache-redirector.jetbrains.com/maven-central/com/lihaoyi/mill-dist/1.0.6/mill-dist-1.0.6-mill.sh: HTTP 307 ... expected:<200> but was:<307>`. The mirror answers a 307 redirect (to artifacts-caching-proxy.aws.intellij.net) and HttpClient does not follow it. Both MillPluginPurityTest tests FAILED with network ON | CONFIRMED (MillPluginFixture); also a separate defect: the redirect is not followed | yes for the redirect (read in `gh pr diff 252`: `.followRedirects(HttpClient.Redirect.NORMAL)` added in two places, MillPluginFixture and MillClasspathOverrideProbeTest); the download itself stays at test time unless the prefetch path is consumed. Not run by me. |
| N-04 | Mill 1.0.6 distribution + toolchain (coursier: mill-libs_3, mill-core-eval_3, sourcecode_3, scalac-mill-moduledefs-plugin_3, mill-libs-javalib-worker_3 ...) | redirect target of mirror (artifacts-caching-proxy.aws.intellij.net; see N-03) | Mill 1.x resolving its own libs and the plugin module compileClasspath | no (per-test COURSIER_CACHE/MILL_HOME/XDG_CACHE_HOME, ExternalLauncher.kt:163-165) | yes | MillPluginPurityTest (both tests) | offline run, mill2-offline.log (warm with the mirror set to the redirect target, to get past N-03): 10 `Operation not permitted ... while downloading https://artifacts-caching-proxy.aws.intellij.net/maven-central/com/lihaoyi/...` lines, e.g. `mill-libs_3-1.0.6.pom`; both tests FAILED offline though the warm run passed (exit 0, 2 tests) | CONFIRMED (Mill plugin publish and validation resolve) | no |
| N-05 | scala-cli (`export --sbt`) | mirror | scala-cli fetching its own deps; then sbt (N-02) for the exported project | no (SCALA_CLI_HOME and COURSIER_CACHE per test) | yes | ScalaCliExportSbtTest | warm run exit 0; offline run FAILED at the sbt step (N-02 line). Whether scala-cli's own step reached the network before that is UNKNOWN: warm log was at `--info` but shows no URL line for scala-cli | PARTIAL: reaches sbt boot; scala-cli's own fetches not isolated | no |
| N-06 | scala-cli run (showcase) | 127.0.0.1:8081 (the mirror) | coursier metadata check for `org.scala-lang:scala3-library_3`; lookup of `com.example.features:feature-showcase-kotlin-lib` maven-metadata.xml, which the mirror does not have (3 `Failed to download` lines) before falling back to ivy2Local | partial (self-hosted persistent coursier cache: only `Checked` metadata lines, no artifact downloads, so artifacts were warm) | yes | showcase | CI, run 44708400098 job 136197530525: `Checked http://127.0.0.1:8081/org/scala-lang/scala3-library_3/maven-metadata.xml`, `Failed to download http://127.0.0.1:8081/com/example/features/feature-showcase-kotlin-lib/maven-metadata.xml` (same in run 44627184552 job 135934787449). The failures are tolerated by design (the artifact comes from ivy2Local) but they are real mirror requests | CONFIRMED (scala-cli, coursier through the mirror) | no |
| N-07 | Gradle (functional/TestKit, plugin resolution) | plugins.gradle.org (10 hits), services.gradle.org (1), mirror (310) | plugin portal, wrapper distribution, dependencies, observed in the networked warm-up of SpikeHarnessSmokeTest and of the Gradle-only class | yes after warm-up | portal and wrapper: no; dependencies: yes | test-gradle-plugin | warm runs only (smoke-warm.log host counts: cache-redirector 310, plugins.gradle.org 10, artifacts-caching-proxy 7, services.gradle.org 1). Offline rerun of `KettleGradlePluginFunctionalTest` with the same GRADLE_USER_HOME passed (see clean list) | PARTIAL: accesses exist but are cached once a home is warm | no |
| N-08 | Gradle wrapper of `examples/feature-showcase/kotlin-lib` | services.gradle.org | `./gradlew publishIvyPublicationToIvyLocalRepository` downloads gradle-9.6.1-bin.zip (a different version from the root wrapper 9.9.2) | partial (persistent ~/.gradle on runner) | no | showcase | read from `gradle-wrapper.properties:3`; CI log of run 44708400098 shows the wrapper step ran with `docs.gradle.org/9.6.1` and succeeded; the download itself is not visible in the log (hidden by the warm cache). NOT measured offline | not in roadmap list: NEW (suspect, log-consistent) | no |

Rows measured by an offline-run failure: N-02, N-04 (and N-03 by a networked failure). Rows measured from CI log lines: N-01, N-06 (plus N-07 host counts only from local warm-ups).

Roadmap hypothesis verdicts:
- sbt: CONFIRMED (N-02).
- Mill plugin publish and validation: CONFIRMED (N-04). `mill-libs` etc., not a plugin-publish line specifically; the publish step itself was not isolated.
- scala-cli export --mill: ABSENT / UNMEASURED (only export --sbt measured).
- MillPluginFixture and MillClasspathOverrideProbeTest launcher downloads: MillPluginFixture CONFIRMED (N-03); MillClasspathOverrideProbeTest UNMEASURED (same HttpClient pattern at MillClasspathOverrideProbeTest.kt:245-247, not run).
- coursier through COURSIER_MIRRORS: CONFIRMED indirectly (N-04, N-05, N-06 all go through the mirror), no dedicated row.
- GitHub releases lookups: ABSENT. No `github.com/.../releases`, `api.github.com` or `githubusercontent` hit in any CI log (only the checkout fetch) and none in test sources. Disproved for tests as far as measured.

## Offline method

No system-wide change, nothing installed.

- Worktree: `git worktree add --detach <scratchpad>/p237-01/wt origin/main` (removed at the end).
- Isolated homes (all under the scratchpad): `GRADLE_USER_HOME=.../home/gradle`, `COURSIER_CACHE=.../home/csr`, `XDG_CACHE_HOME=.../home/xdg`, `MILL_DOWNLOAD_PATH=.../home/milldl`. `KETTLE_MAVEN_MIRROR_URL` and `COURSIER_REPOSITORIES` pointed at `https://cache-redirector.jetbrains.com/maven-central` (the runners' default), `KETTLE_MAVEN_MIRROR_INIT_SCRIPT` at the repo's `mirror.init.gradle` copied into the isolated GRADLE_USER_HOME/init.d. JDK 21 Homebrew.
- Command (one Gradle at a time, `--no-daemon`): `./gradlew --no-daemon :kettle-gradle-plugin:test --rerun --tests '<class>' -PexternalLaunchers=true -PsbtLauncher=/opt/homebrew/bin/sbt -PmillLauncher=/opt/homebrew/bin/mill -PscalaCliLauncher=/opt/homebrew/bin/scala-cli --info`. `--rerun` is required: the first offline attempt ran with the test task UP-TO-DATE, so no test executed; that log is kept as `smoke-offline-INVALID-uptodate.log` and was discarded.
- Block: option (ii), macOS `sandbox-exec -f block.sb <command>` wrapping the whole Gradle command (children inherit it). Profile:
  ```
  (version 1)
  (allow default)
  (deny network-outbound (remote ip))
  (allow network-outbound (remote ip "localhost:*"))
  ```
  This is a kernel-level (Seatbelt) block, stronger than a proxy setting. The first draft allowed `127.0.0.1:*` and was rejected by sandbox-exec (`host must be * or localhost`), so only `localhost:*` is allowed.
- Negative control: outside the block `curl -sS --max-time 8 -o /dev/null -w '%{http_code}' https://repo1.maven.org/maven2/` -> `429` (reachable; note Central rate-limits this IP too). Inside the block (same command under sandbox-exec): `curl: (7) Failed to connect to repo1.maven.org port 443 after 4 ms: Couldn't connect to server`, rc=7. Loopback inside the block: a local python http.server on 127.0.0.1:18765 answered `200`. Java reports the block as `SocketException (Operation not permitted)`.
- Each suite: networked warm-up (log `<suite>-warm.log`), then the same command under the block with the same homes (`<suite>-offline.log`).
- Cache limitation found: tests pass per-test temp isolation dirs (`ExternalLauncher.isolationRoot`, sbt.boot.directory, COURSIER_CACHE, MILL_HOME, XDG_CACHE_HOME, SCALA_CLI_HOME), so the shared homes warm only Gradle, never the tools' own caches. A prefetch step therefore must provide something the tests copy or read (a launcher path, a repository mirror dir), not just a warmed cache directory.
- Mill suite needed a deviation to get past N-03 on main: the warm-up ran with `KETTLE_MAVEN_MIRROR_URL` set to the mirror's redirect target (`https://artifacts-caching-proxy.aws.intellij.net/maven-central`), env only, no code change. Iteration count per suite: Mill 2 (main failed at N-03; env override reached the end); sbt/scala-cli 1 (first failure N-02 aborts the test, anything behind it is NOT-REACHED).

## Clean suites (offline) and suites with failures

| suite | warm-up | offline |
|---|---|---|
| SpikeHarnessSmokeTest (4 tests) | exit 0 | 1 of 4 failed: sbt boot (N-02); the other 3, incl. the real mill 0.12.5 `--version` test with the Homebrew launcher, passed offline (Homebrew mill has the dist locally; the runner's wrapper did not, see N-01) |
| MillPluginPurityTest (2) | main: FAILED online (N-03); with redirect-target mirror: exit 0 | both FAILED (N-04) |
| ScalaCliExportSbtTest (1) | exit 0 | FAILED (N-02), later steps NOT-REACHED |
| KettleGradlePluginFunctionalTest | exit 0 | exit 0, passes offline with warm Gradle home: clean (this one class only; other Gradle-only classes unmeasured) |

## UNMEASURED suspects (found by grep over sources and workflows; not run)

- MillClasspathOverrideProbeTest.kt:245-247 HttpClient to `mavenCentralBase/com/lihaoyi/mill-dist/<v>/...` (same shape as N-03; its fallback to 0.12.5 on download failure, lines 64-79, is itself a tolerance of network failure).
- All other Sbt*, Mill*, ScalaCli*, ShadowMavenRepoProbeTest, KettleDoctorCrossToolTest classes: not run offline; expected to inherit N-02/N-04 from the shared helpers.
- `scala-cli export --mill` (ScalaCliExportMillTest).
- N-08 (examples wrapper download).
- `.github/scripts/arrow_modules.py:13` (`https://repo1.maven.org/maven2/io/arrow-kt`) and `.github/scripts/scala_legs.py:12-16` (maven-metadata fetches from Central, Google mirror and repo.scala-lang.org nightlies): used by the `matrix` job, not by test jobs; not measured.
- Arrow acceptance tests (`ArrowTransformAcceptanceTest` etc.) resolve arrow artifacts through Gradle; passed online in CI, unmeasured offline.
- Kotlin/Native probe (`-PkmpNativeProbe`): off, not measured.
- No GitHub-release lookups found in any source file grep (`gh release`, `api.github`, `githubusercontent`: no hits in tests or workflows).
