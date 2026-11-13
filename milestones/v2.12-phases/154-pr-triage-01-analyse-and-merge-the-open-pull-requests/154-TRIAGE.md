# Phase 154 triage: open pull requests (analysed 2026-11-12, base master 6ca1a266)

Read-only analysis. Nothing was merged, closed, commented on, labelled or rebased. Source: `gh pr list`, `gh pr diff`, `gh api repos/<owner>/<repo>/releases`, and the pins on master in `gradle/libs.versions.toml`, `gradle.properties`, `kettle-testkit/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-sbt-plugin/`, `.github/workflows/ci.yml`.

## Headline findings

1. There are 22 open PRs: #2, #3 and #5 to #24 (there is no #4). All are Renovate, all `MERGEABLE`, all `UNSTABLE`.
2. CI evidence is thin. Every PR run was cancelled by the shared concurrency group. Only the cheap jobs finished: `resolve Scala 3 matrix` is green on all, and `lint` + `build` + `test-kt22` are green on #8. No PR has a completed 14-job run, so "CI green" has to be earned on the batch branch.
3. 11 of the 22 PRs edit exact-version probe pins in `kettle-testkit/build.gradle.kts` or `kettle-metadata-frontend/build.gradle.kts`. Those versions are deliberately frozen: the comments say "exact version the real crash was reproduced against; do NOT float it", and tests assert on the jar file names (for example `okhttp-jvm-5.5.0.jar`, `mockk-jvm-1.14.11.jar`, `exposed-core:1.6.0` in test KDoc). A Renovate bump there is a test-fixture edit, not a dependency refresh, so these PRs are not mergeable as they stand.
4. 6 PRs (#2, #12, #13, #22, #23 and in effect #15) collide with deliberate toolchain pins: the sbt plugin must compile with the Scala 2.12 that sbt 1.10.7 bundles (`kettle-sbt-plugin/build.sbt` header: "measured scalaVersion=2.12.20 under sbt.version=1.10.7"), and the kctfork lines are "permanently frozen".
5. Only 2 PRs are real merge candidates (#6 Kotest catalog, #14 Gradle wrapper). Three more (#20, #21, #24, the CI actions) belong to plan 153-02, which already owns the setup-java/checkout/setup-gradle bump.
6. Master already floats some probes unevenly (`ktorServerCoreProbe` is already 3.6.1 while `ktorClientCoreProbe` is 3.6.0), so the probe pins are not uniformly frozen. That is why one decision is surfaced to the user (section "User decisions").

## Table

Dependency kind legend: wrapper = Gradle wrapper, lib = production/test library on the build classpath, probe = exact-pin real-library fixture jar resolved but never built, action = GitHub Action, scala = Scala toolchain of the sbt plugin build, sbt = sbt version of the sbt plugin build, frozen = frozen kctfork-per-Kotlin-line pin.

"Conflicts with libs.versions.toml churn": only #6 and #15 touch `gradle/libs.versions.toml`; they edit different lines (`kotestAssertions` vs the `kctfork-core-kt19..23` rows) so they do not conflict textually, but #15 is closed anyway. All `kettle-testkit/build.gradle.kts` PRs edit different lines of one file and also merge cleanly with each other; Renovate rebases (`rebaseWhen: conflicted`) only if they collide.

| # | Title | From -> to | Kind | Files touched | Mergeable | CI (this PR's run) | Risk | Decision |
|---|-------|-----------|------|---------------|-----------|--------------------|------|----------|
| 2 | scala to v2.12.21 | 2.12.20 -> 2.12.21 | scala (sbt plugin) | `kettle-sbt-plugin/build.sbt` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: must equal the Scala bundled by sbt 1.10.7 (2.12.20); the spike verdict measured exactly that pair | Close with ignore rule |
| 3 | okhttp-jvm to v5.5.1 | 5.5.0 -> 5.5.1 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: "exact version the real crash was reproduced against"; `OkHttpConsumerProofTest` asserts `okhttp-jvm-5.5.0.jar` | Close with ignore rule |
| 5 | kotlin-logging-jvm to v8.0.7 | 8.0.4 -> 8.0.7 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: sweep pin, jar name asserted by `KotlinLoggingRealLibraryConsumerProofTest` and collision tests | Close with ignore rule |
| 6 | kotest-assertions-core to v6.2.7 | 6.2.6 -> 6.2.7 | lib (test, `kotestAssertions` in the catalog) | `gradle/libs.versions.toml` | MERGEABLE/UNSTABLE | 1 success (`resolve Scala 3 matrix`), 8 cancelled | Low: patch; notes are IntelliJ-runner, pitest and skills changes, none in assertions-core | Merge now (batch A) |
| 7 | kotest-assertions-core-jvm to v6.2.7 | 6.2.6 -> 6.2.7 | probe (`kotestAssertionsCoreProbe`) | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 1 success, 8 cancelled | Medium: the comment on the catalog entry says the probe is "independent of" the assertion dependency; `Community2AllEightCollisionTest` reads its jar | Close with ignore rule |
| 8 | ktor-client-core-jvm to v3.6.1 | 3.6.0 -> 3.6.1 | probe (two sites) | `kettle-metadata-frontend/build.gradle.kts`, `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 4 success (resolve, lint, build, test-kt22), 10 cancelled | Medium: `kmpVersionSkewProbe` is measured as a set with atomicfu 0.33.0 and serialization-core 1.11.0; bumping one member of the set invalidates the measurement | Close with ignore rule |
| 9 | mockk-jvm to v1.14.12 | 1.14.11 -> 1.14.12 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: `Community2AllEightCollisionTest` asserts `mockk-jvm-1.14.11.jar` | Close with ignore rule |
| 10 | exposed-core to v1.6.1 | 1.6.0 -> 1.6.1 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: `ExposedCoreRealLibraryConsumerProofTest` names 1.6.0 | Close with ignore rule |
| 11 | kotlinx-datetime-jvm to v0.8.0-0.6.x-compat | 0.8.0 -> 0.8.0-0.6.x-compat | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 1 success, 8 cancelled | High: this is the binary-compat publication of 0.8.0 (ships `Instant`/`Clock`, per the v0.8.0-rc02 notes); the probe was reproduced against plain 0.8.0 ("Toplevel definition" collision) and the new artifact changes the class set. Renovate suggests it because the version sorts above 0.8.0, not because it is a newer release | Close with ignore rule |
| 12 | sbt/sbt to v1.13.1 | 1.10.7 -> 1.13.1 | sbt | `kettle-sbt-plugin/project/build.properties` | MERGEABLE/UNSTABLE | 9 cancelled | High: the sbt spike test probes exactly 1.10.7; a newer 1.x changes the bundled Scala and the plugin API surface under test | Close with ignore rule |
| 13 | scala to v2.13.18 | 2.12.20 -> 2.13.18 | scala (sbt plugin) | `kettle-sbt-plugin/build.sbt` | MERGEABLE/UNSTABLE | 9 cancelled | High: an sbt 1.x plugin must be built on Scala 2.12; 2.13 will not load in sbt 1.10.7 | Close with ignore rule |
| 14 | gradle to v9.9.1 | 9.8.2 -> 9.9.1 | wrapper | `gradle/wrapper/gradle-wrapper.properties` | MERGEABLE/UNSTABLE | 9 cancelled | Low-medium: minor with Kotlin DSL compile speed-up and JUnit-platform test filtering; no hard-coded 9.8.2 anywhere outside the wrapper file (grep clean outside `.planning/`). Changes the runner's Gradle distribution on every job, so it needs a full run | Merge now (batch A) |
| 15 | kctfork core to v0.14.0 | kt19..kt23 rows -> 0.14.0 | frozen | `gradle/libs.versions.toml` | MERGEABLE/UNSTABLE | 9 cancelled | High and wrong by design: overwrites the five permanently frozen per-Kotlin-line pins (0.4.1, 0.6.0, 0.7.1, 0.9.0, 0.12.1) with 0.14.0; the file's own comment calls this a "hard compatibility cliff". Master already uses 0.14.0 for the live `kctfork` and `kt24` aliases, so nothing is left to bump | Close with ignore rule |
| 16 | http4k-core to v6.61.0.0 | 6.58.0.0 -> 6.61.0.0 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | High: 6.58.0.0 is "the exact version the real bug reproduction needs; do NOT float it"; 6.61 upgrades Kondor 3 -> 4 (possible API break) | Close with ignore rule |
| 17 | http4k-format-jackson to v6.61.0.0 | 6.58.0.0 -> 6.61.0.0 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | High: same pin as #16; `JsonCompletionConsumerProofTest` and the ModuleFacade gap tests are written against 6.58.0.0 | Close with ignore rule |
| 18 | kotlinx-serialization-core-jvm to v1.13.0 | 1.11.0 -> 1.13.0 | probe (two sites) | `kettle-metadata-frontend/build.gradle.kts`, `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: jumps two minors; 1.13.0 is built on Kotlin 2.4.10 and reverts a behaviour change from 1.12.0; the `kmpVersionSkewProbe` set is measured together | Close with ignore rule |
| 19 | kotlinx-serialization-json-jvm to v1.13.0 | 1.11.0 -> 1.13.0 | probe | `kettle-testkit/build.gradle.kts` | MERGEABLE/UNSTABLE | 9 cancelled | Medium: would diverge from the core probe if merged without #18 | Close with ignore rule |
| 20 | actions/checkout to v7 | v4 -> v7 | action | `.github/workflows/ci.yml` (8 sites) | MERGEABLE/UNSTABLE | 9 cancelled | Medium: touches the same file and the same step as plan 153-02; v7 line is at v7.0.1; the self-hosted runner needs a runner version that supports the new Node runtime | Merge after batch (fold into 153-02) |
| 21 | actions/setup-java to v6 | v4 -> v6 | action | `.github/workflows/ci.yml` (7 sites) | MERGEABLE/UNSTABLE | 9 cancelled | Medium: plan 153-02 item (4) names "setup-java v4 and Node 20 actions" as warnings to remove; v6 latest is 6.2.0 | Merge after batch (fold into 153-02) |
| 22 | sbt/sbt to v2 | 1.10.7 -> 2.0.12 | sbt | `kettle-sbt-plugin/project/build.properties` | MERGEABLE/UNSTABLE | 9 cancelled | High: sbt 2 builds on Scala 3 and a different plugin API; the plugin is written for sbt 1 and the spike tests probe 1.10.7. A real feature (sbt 2 support), not a bump | Hold for a milestone (sbt 2 support); see user decisions |
| 23 | scala to v3 | 2.12.20 -> 3.10.1 | scala (sbt plugin) | `kettle-sbt-plugin/build.sbt` | MERGEABLE/UNSTABLE | 9 cancelled | High: only valid with sbt 2; also unrelated to the Scala 3.9.0 test matrix in `gradle.properties`; does not respect `kettleScalaLtsVersion` / `kettleScalaLatestVersion` (Phase 145 legs) | Close with ignore rule |
| 24 | gradle/actions to v6 | v4 -> v6 | action | `.github/workflows/ci.yml` (7 sites) | MERGEABLE/UNSTABLE | 9 cancelled | Medium: same file as #20/#21/153-02; v6.4.1 carries a security fix for the dependency-submission action (not used here); `cache-read-only` input is used and must be re-checked against v6 | Merge after batch (fold into 153-02) |

Counts: merge now 2 (#6, #14), merge after batch 3 (#20, #21, #24), close with ignore rule 16 (#2, #3, #5, #7, #8, #9, #10, #11, #12, #13, #15, #16, #17, #18, #19, #23), hold for a milestone 1 (#22). Total 22.

## Pin check against master

| Item | Pinned on master | PR proposes | Verdict |
|------|------------------|-------------|---------|
| `kotestAssertions` (catalog) | 6.2.6 | 6.2.7 | Current, bump is valid |
| `kotestAssertionsCoreProbe` | 6.2.6 | 6.2.7 | Probe, frozen |
| Gradle wrapper | 9.8.2 | 9.9.1 | Valid |
| `kctfork` alias and `kctfork-core-kt24` | 0.14.0 | 0.14.0 | PR #15 already satisfied for those; it only rewrites frozen rows. Obsolete |
| `kettleScalaLtsVersion` / `kettleScalaLatestVersion` | 3.9.0 | #23 says "3.10.1" for the sbt plugin | Different thing, not the matrix; PR does not apply |
| sbt plugin Scala and sbt | 2.12.20 / 1.10.7 | 2.12.21, 2.13.18, 3.10.1 / 1.13.1, 2.0.12 | None compatible without changing the sbt major or the spike |
| `ktorServerCoreProbe`, `ktorServerTestHostProbe` | 3.6.1 | n/a | Already 3.6.1, so master has both 3.6.0 and 3.6.1 in use |

## Release notes read (only where they could affect Kettle)

- Kotest 6.2.7 (2026-11-11): IntelliJ runner and pitest reporting fixes, "keep the original error as the cause of a failed permutation", skills/doc updates. No assertions-core API change. Safe patch.
- Gradle 9.9.1 (2026-11-10): Kotlin DSL compile speed-up, test filtering for non-method JUnit Platform tests, wrapper settings preserved on upgrade, Problems API groups. No breaking changes listed.
- ktor 3.6.1 (2026-10-30): TCP_NODELAY, Netty delay performance, typesafe-config exception leak. Not relevant to derivation but still a probe pin.
- http4k 6.61.0.0 (2026-09-29): Gradle and Kondor v3 -> v4 ("possible API break"), a breaking change in `http4k-testing-webdriver`. 6.62 changes `Body.EMPTY` (Java only) and OpenTelemetry. Latest is 6.63.0.0-ee: the notes state Maven Central now gets roughly quarterly releases, so Renovate will keep proposing intermediate versions.
- kotlinx-serialization 1.13.0 (2026-11-11): built on Kotlin 2.4.10, rolls back the 1.12.0 exception-wrapping change, faster `JsonElement.toString`. Still a probe pin; the Kotlin line is below Kettle's 2.5.0-Beta2.
- kotlinx-datetime 0.8.0 (2026-05-07): `TimeZone` serialization deprecated, `orNull`/`parseOrNull`; `-0.6.x-compat` is the compatibility artifact for binary compat with `Instant`/`Clock`.
- gradle/actions 6.4.1 (2026-10-28): security fix limited to `dependency-submission`; 6.4.0 adds Gradle version support annotations.
- actions/checkout 7.0.1 (2026-07-20): `allow-unsafe-pr-checkout` and pull_request_target safety, argument-escaping fixes. The workflow does not use `pull_request_target`.
- actions/setup-java 6.2.0 (2026-11-04): Liberica and Zulu resolution fixes, Undici update. Temurin 21 (used here) is unaffected.
- Not read (patch bumps of probe pins that are closed regardless, or toolchain bumps that are rejected on compatibility, not on content): okhttp 5.5.1, kotlin-logging 8.0.7, mockk 1.14.12, exposed 1.6.1, Scala 2.12.21/2.13.18/3.10.1, sbt 1.13.1/2.0.12.

## Safe merge order (keeps CI green and minimises runs)

Every master push triggers a 14-job run on shared self-hosted runners, so the plan is two pushes and one rebase, not 22.

1. **Batch A (one branch, one CI run, one master push): #6 + #14.** Cherry-pick or apply both diffs on one branch off master: they touch disjoint files (`gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`). One full 14-job run on that branch, then fast-forward master. Rationale: Gradle 9.9.1 is the only change that can break the build as a whole, Kotest is a test-source dependency, and grouping them costs one run instead of two. If the run is red, bisect by dropping #14 first (the wrapper) and re-running.
2. **Batch B (rides plan 153-02): #20 + #21 + #24.** These edit the same `ci.yml` lines that 153-02 item (4) edits (setup-java, Node 20 actions) and 153-02 states it bumps setup-java/checkout/setup-gradle. Do not merge the three PRs separately: implement the bumps once in the 153-02 branch (v7 / v6 / v6, pin to latest minor if desired), run CI, merge. Renovate then closes #20, #21 and #24 itself because the files already match; if it does not, close them as superseded (with the user's approval of the text). Verify on the self-hosted runner first that the Node runtime these majors need is available (runner version).
3. **Close with ignore rule, no CI run needed:** the 16 PRs listed above, after `renovate.json` (below) is merged; ordering matters so Renovate does not re-open them. Merging the `renovate.json` change can ride with batch A to avoid an extra master push, because it does not affect CI jobs.
4. **Hold:** #22 until a milestone adds sbt 2 support (needs Scala 3 build of the plugin, new sbt API, spike updated).

## Proposed `renovate.json` additions

Existing keys stay: `extends config:recommended`, `rebaseWhen: conflicted`, `prConcurrentLimit: 3`, `prHourlyLimit: 2`.

```json
{
    "$schema": "https://docs.renovatebot.com/renovate-schema.json",
    "extends": ["config:recommended"],
    "rebaseWhen": "conflicted",
    "prConcurrentLimit": 3,
    "prHourlyLimit": 2,
    "packageRules": [
        {
            "description": "Exact-version real-library probes: each version is the one a Kettle bug was reproduced against and tests assert on jar names. Bumped by hand together with the test that names the version.",
            "matchFileNames": [
                "kettle-testkit/build.gradle.kts",
                "kettle-metadata-frontend/build.gradle.kts"
            ],
            "enabled": false
        },
        {
            "description": "kctfork per-Kotlin-line pins in the version catalog are permanently frozen (compatibility cliff); only the live alias tracks upstream.",
            "matchPackageNames": ["dev.zacsweers.kctfork:core"],
            "matchCurrentVersion": "<0.14.0",
            "enabled": false
        },
        {
            "description": "The sbt plugin is built on the Scala 2.12 that sbt 1.10.7 bundles, and the spike tests probe that exact sbt. Revisit with an sbt 2 support milestone.",
            "matchFileNames": [
                "kettle-sbt-plugin/build.sbt",
                "kettle-sbt-plugin/project/build.properties"
            ],
            "enabled": false
        },
        {
            "description": "One PR for all workflow action bumps instead of one CI run each.",
            "matchManagers": ["github-actions"],
            "groupName": "github actions"
        }
    ]
}
```

Notes on the rules:
- Rule 1 also silences `ktorServerCoreProbe`/`ktorServerTestHostProbe` (already moved to 3.6.1 by hand), `arrowCoreProbe`, `atomicfuProbe`, koin, html, moshi and the others, which is the intent: probes are refreshed in a deliberate sweep, never by a bot.
- Rule 3 stops both rejected Scala bumps and both sbt bumps. If the user prefers to keep #22 visible as a reminder, narrow the rule to `kettle-sbt-plugin/build.sbt` plus `matchUpdateTypes: ["major"]` for the sbt file instead.
- `ignorePaths` (`kettle-testkit/**`, `kettle-metadata-frontend/**`, `kettle-sbt-plugin/**`) would be a coarser alternative; the `packageRules` form keeps the reason attached to each rule.
- Optional (not in the JSON above): `"schedule": ["before 6am on monday"]` plus `"automerge": false` would cap the bot to one weekly wave and cut the number of master-triggering CI runs further.
- After the three rules, the remaining Renovate surface is the catalog (`kotestAssertions`, `junit`, `junitPlatform`, `asm`, `kotlinxCoroutinesCore`, live `kctfork`, `tastyCore`, `tastyQuery`, `kotlinMetadataJvm`), the wrapper and GitHub Actions. `tastyCore`, `tastyQuery` and `kotlinMetadataJvm` are also deliberate production pins with documented decisions; consider adding them to the ignore list once Renovate proposes them, so the next triage does not repeat this one.

## User decisions needed

1. **Probe refresh policy (affects 11 PRs).** Recommendation is "never by Renovate", because the pins record the version a bug was reproduced against and tests assert jar names. If the user instead wants the real-library sweep to track current releases, the right shape is one deliberate sweep phase that bumps all probes together and edits the asserting tests, not 11 bot PRs. Either way these PRs are closed.
2. **#22 sbt 2:** close it with the ignore rule (default in the JSON above) or keep it open as a reminder for an sbt 2 milestone.
3. **Closing the 16 PRs requires the user's go-ahead on the comment text** (never posted automatically). Suggested one-line reason per PR is the "Risk" cell of the table; Renovate will also close them itself once the ignore rules exist, which avoids posting any comment at all.
