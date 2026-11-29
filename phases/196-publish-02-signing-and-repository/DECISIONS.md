# Phase 196 decisions: upload mechanism and credentials

**Recorded:** 2026-11-29 (plan 196-02 Task 1, spike from current docs only; nothing installed outside the build, nothing uploaded)

Sources read on 2026-11-29 (Context7 MCP and the `ctx7` CLI were both unavailable in the executor session, so the
current upstream docs were fetched directly):

- Central Portal: `central.sonatype.org/publish/publish-portal-api/` (upload, status, publish, drop),
  `.../publish-portal-upload/` (bundle layout), `.../publish-portal-gradle/` (no official Gradle plugin; community list).
- nmcp: `GradleUp/nmcp` docs (`index.mdx`, `manual-configuration.mdx`) and sources at tag `v1.6.2`
  (`utils.kt`, `CentralPortalOptions.kt`, `DefaultNmcpAggregationExtension.kt`).
- vanniktech: `vanniktech/gradle-maven-publish-plugin` `docs/central.md`.
- JReleaser: `jreleaser.org/guide/latest/examples/maven/maven-central.html`.
- Gradle plugin portal: `docs.gradle.org/current/userguide/publishing_gradle_plugins.html`,
  `plugins.gradle.org/docs/publish-plugin-new` (approval rules).
- sbt: `scala-sbt.org/1.x/docs/Using-Sonatype.html`; `sbt/setup-sbt` README.
- Mill: `mill-build.org/mill/javalib/publishing.html`.

## Central Portal facts that constrain the choice

- One upload = one zip bundle in Maven repository layout (several components allowed, up to 1 GB), each file with
  `.asc`, `.md5`, `.sha1`; `maven-metadata.xml` must not be in it.
- `POST /api/v1/publisher/upload?publishingType=USER_MANAGED|AUTOMATIC`; `USER_MANAGED` (the API default) stops at
  `VALIDATED` and waits for a manual publish in the portal UI; a `VALIDATED` or `FAILED` deployment can be dropped with
  `DELETE /api/v1/publisher/deployment/<id>`. Auth is `Authorization: Bearer base64(tokenUser:tokenPassword)` from a
  portal user token.
- Sonatype ships no Gradle plugin and lists JReleaser plus community plugins (nmcp, vanniktech, and others).

## Comparison

| Criterion | nmcp (`com.gradleup.nmcp`, 1.6.2) | vanniktech (`com.vanniktech.maven.publish`, 0.37.0) | JReleaser (`org.jreleaser`, 1.27.0) | Hand-built zip + `curl` to the API |
|---|---|---|---|---|
| `USER_MANAGED` staging | yes, `publishingType = "USER_MANAGED"` | yes, `publishToMavenCentral(automaticRelease = false)` (default) | yes, `releaseRepository = false` | yes, query parameter |
| Drop a deployment | portal UI or API (no task) | portal UI or API (no task) | portal UI or API | `curl -X DELETE` (own code) |
| Multi-module bundle with checksums | yes: one aggregation zip of every module, md5/sha1 added, `maven-metadata` stripped; `nmcpZipAggregation` builds it locally without uploading | yes, but per its own publication model | yes, from a staging directory; computes checksums and can sign itself | own code: walk the tree, write md5/sha1, zip |
| Works with the existing publications (`maven` + `pluginMaven` + markers, sources/javadoc jars, POM block, signing helper) | yes: "does not create publications or apply `maven-publish`", it collects the existing ones | no: it creates and configures publications, sources/javadoc jars, POM and signing itself; the current root-build wiring and the signing helper would be replaced or fight it | yes, after `publish` into a local staging repository | yes, from `publishToMavenLocal`-style output |
| Build dependency | one Gradle plugin, classloader-isolated, configuration-cache and isolated-projects compatible | one Gradle plugin that owns the whole publishing setup | JReleaser Gradle plugin with a large dependency tree and its own config model (release, announce, GitHub token) | none in the build; workflow code to maintain |
| Maintenance signal (2026-11-29) | release v1.6.2 on 2026-08-31; used by Apollo Kotlin, Koin, Kotest | release 0.37.0 on 2026-06-21; most stars, very active | release v1.27.0 on 2026-10-31; active | n/a: we own it |
| Precedent in the organization | none | proven: `halotukozak-com/sure` (`.github/workflows/cd.yml`) releases a Gradle project with `./gradlew publishAndReleaseToMavenCentral` (i.e. `AUTOMATIC`), env `ORG_GRADLE_PROJECT_mavenCentralUsername` <- `SONATYPE_USERNAME`, `..._mavenCentralPassword` <- `SONATYPE_PASSWORD`, `..._signingInMemoryKey` <- `PGP_PRIVATE_KEY`, `..._signingInMemoryKeyPassword` <- `PGP_PASSPHRASE`, `..._signingInMemoryKeyId` <- `SIGNING_KEY_ID` (that secret is scoped to `sure` only) | none (siblings on Mill use Mill's own client) | `made` posts a hand-made bundle for Scala.js |
| Credentials interface | two `Property<String>` set by the build, so any names; we read Gradle properties `mavenCentralUsername` / `mavenCentralPassword` | fixed Gradle properties `mavenCentralUsername` / `mavenCentralPassword` | env `JRELEASER_MAVENCENTRAL_USERNAME` / `JRELEASER_MAVENCENTRAL_PASSWORD` | anything |

## Decision: nmcp (`com.gradleup.nmcp` + `com.gradleup.nmcp.aggregation`, 1.6.2)

Reasons:

1. It uploads exactly the publications the build already makes and checks (`maven`, `pluginMaven`, the two plugin
   markers, sources and javadoc jars, POM metadata, `.asc` files from the signing helper), so the root build's
   publishing block and the signing helper stay the single source of truth. vanniktech would take that over.
2. One aggregation zip for all eleven libraries and the plugin markers is one Central deployment; with
   `USER_MANAGED` a rehearsal stops at `VALIDATED` and can be dropped, which is the guard against an irreversible
   rehearsal release.
3. `nmcpZipAggregation` builds the bundle locally without any network access, so the release workflow's dry run can
   inspect the exact zip that would be uploaded.
4. A single, small, classloader-isolated plugin; no JReleaser config model, no hand-written HTTP client, checksums
   and metadata stripping done for us.

Weighing the organization's proven path (vanniktech in `sure`): it is the strongest argument for vanniktech, since
the secret mapping and the upload are already known to work for this organization's namespace. It was still not
chosen, because in Kettle it would have to own publications that the root build already defines and that the
signing helper already signs (eleven libraries with a derived-stdlib classifier jar in `kettle-runtime`, plus the
`java-gradle-plugin` publications and markers of `kettle-gradle-plugin`); `sure` started from vanniktech, Kettle did
not. What is taken over from the precedent is everything that does not depend on the plugin: the Gradle property and
environment variable names are the same as in `sure` (`mavenCentralUsername`, `mavenCentralPassword`,
`signingInMemoryKey`, `signingInMemoryKeyPassword`), so the release workflow maps the same four organization
secrets in the same way. `signingInMemoryKeyId` / `SIGNING_KEY_ID` is not needed: the signing helper calls
`useInMemoryPgpKeys(key, password)`, which signs with the key's primary signing key, and that secret is scoped to
`sure` only anyway. Unlike `sure`, Kettle stays `USER_MANAGED` (`sure` releases `AUTOMATIC`). If nmcp ever fails in
the staged rehearsal, vanniktech is the fallback with no change to secrets or variable names.

Wiring rules (implemented in Task 3):

- The nmcp plugins are applied only when `-PreleaseVersion` is set; snapshot builds do not have the tasks.
- `publishingType = "USER_MANAGED"`, `publishingTimeout = 0` (do not wait for publishing). Switching to `AUTOMATIC`
  is a later, explicit decision of the release workflow, not a default.
- Every nmcp task that talks to the portal (`nmcpPublishAggregationToCentralPortal`,
  `nmcpPublishAggregationToCentralPortalSnapshots`, `nmcpPublishDeployment`) runs only when all three guards hold:
  release version, `-Pkettle.publish.remote=true`, and non-blank `mavenCentralUsername` and
  `mavenCentralPassword`; otherwise it is skipped with a message naming the missing guards.

## Gradle plugin portal

`com.gradle.plugin-publish` 2.2.1 on `kettle-gradle-plugin`, applied only for a release version, `website` and
`vcsUrl` from the POM url constant, tags per plugin. Credentials: Gradle properties `gradle.publish.key` /
`gradle.publish.secret` or the environment variables `GRADLE_PUBLISH_KEY` / `GRADLE_PUBLISH_SECRET` (read natively
by the plugin). `publishPlugins` uploads only with the same three guards; `publishPlugins --validate-only` is not an
upload and is allowed without the flag. The portal has no staging and accepts final versions only (rehearsal
pre-releases would be public and permanent), so rehearsals use `--validate-only` only. The portal requires a manual
approval of the first version and proof of ownership of the `com.halotukozak` namespace (a DNS TXT record on the
domain, or a corporate account); that is part of user action 3 below.

## Credentials: names the user creates

The organization `halotukozak-com` already holds the Actions secrets `SONATYPE_USERNAME`, `SONATYPE_PASSWORD`
(Central Portal user token), `PGP_PRIVATE_KEY` and `PGP_PASSPHRASE`, visible to all its repositories and used by the
sibling repositories (`alpaca`, `commons`, `mrpc`, `regex`). No new secret names are invented for them; if they do
not reach this private repository (to be tested in the release workflow phase), the same names are created as
environment secrets instead. Only the plugin portal pair is new and does not exist yet. The release workflow maps
each secret to the process environment variable the build reads; no value is ever written to a file, a log or a
command line.

| GitHub secret | Process environment variable | Read by | Content |
|---|---|---|---|
| `PGP_PRIVATE_KEY` | `ORG_GRADLE_PROJECT_signingInMemoryKey` | signing helper (Gradle property `signingInMemoryKey`) | ASCII-armored secret key |
| `PGP_PASSPHRASE` | `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword` | signing helper (`signingInMemoryKeyPassword`) | key passphrase |
| `SONATYPE_USERNAME` | `ORG_GRADLE_PROJECT_mavenCentralUsername` | nmcp aggregation (`mavenCentralUsername`) | Central Portal user-token name |
| `SONATYPE_PASSWORD` | `ORG_GRADLE_PROJECT_mavenCentralPassword` | nmcp aggregation (`mavenCentralPassword`) | Central Portal user-token password |
| `GRADLE_PUBLISH_KEY` (org secret, scoped to kettle) | `GRADLE_PUBLISH_KEY` (or `ORG_GRADLE_PROJECT_gradle.publish.key`) | `com.gradle.plugin-publish`, Gradle property `gradle.publish.key` | plugin portal API key |
| `GRADLE_PUBLISH_SECRET` (does not exist yet) | `GRADLE_PUBLISH_SECRET` (or `ORG_GRADLE_PROJECT_gradle.publish.secret`) | `com.gradle.plugin-publish`, Gradle property `gradle.publish.secret` | plugin portal API secret |

The plan text named the signing secrets `SIGNING_KEY` / `SIGNING_KEY_PASSWORD`; the organization already holds
`PGP_PRIVATE_KEY` / `PGP_PASSPHRASE` for the same purpose, so reusing those names avoids a second copy of the key.

## sbt and Mill plugins (in scope, user decision 2026-11-14; implementation is plan 196-03)

Recorded for 196-03 and 197-02. The table is the plan as of 196-02. The implemented state is in the subsection below it,
which replaces the version property and the Mill launcher row.

| | sbt plugin (`kettle-sbt-plugin_2.12_1.0`) | Mill plugin (`kettle-mill-plugin_mill1_3`) |
|---|---|---|
| Upload path (primary) | the same nmcp Central deployment and token: the sbt build publishes the signed artifacts into a local Maven-layout staging directory (`publishTo` a file repository, as it already does for `kettle-test-repo`), and the root Gradle build adds that directory to the nmcp aggregation zip, so one `USER_MANAGED` deployment carries the whole release | the same: a signed Maven-layout publish into a local staging directory, added to the same nmcp aggregation zip |
| Fallback if the shared zip proves unworkable in 196-03 | sbt's built-in Central client: needs sbt >= 1.11 (`ThisBuild / publishTo := localStaging.value`, `sonaUpload` = upload without release, i.e. `USER_MANAGED`); reads `SONATYPE_USERNAME` / `SONATYPE_PASSWORD` from the environment; signing via `sbt-pgp`. The build is on sbt 1.10.7, so this needs a bump | `mill.javalib.SonatypeCentralPublishModule/publishAll --shouldRelease false` (upload, manual publish = `USER_MANAGED`); reads `MILL_SONATYPE_USERNAME`, `MILL_SONATYPE_PASSWORD`, `MILL_PGP_SECRET_BASE64` (base64 of the armored key, built at run time and masked, as in the sibling repositories), `MILL_PGP_PASSPHRASE`, all mapped from the same four GitHub secrets |
| Credentials | the same `SONATYPE_*` and `PGP_*` secrets; no new ones | the same; no new ones |
| Launcher on a GitHub-hosted runner | `sbt/setup-sbt@v1` (latest v1.5.16, 2026-11-24), pinned by commit SHA in the workflow, after `actions/setup-java` Temurin 21; the launcher then honours `project/build.properties` (`sbt.version=1.10.7`) | the self-bootstrapping launcher of the version in `.mill-version` (`1.0.6-jvm`): `com/lihaoyi/mill-dist/1.0.6/mill-dist-1.0.6-mill.sh` from Maven Central (present, HTTP 200 through the Central mirror), checked against a pinned sha256 before use; the Homebrew `mill` does not bootstrap other versions |
| Remote guards | the same three: `-Dkettle.release.version`, credentials, `-Dkettle.publish.remote=true` | the same three |

Both stay conditional on the launcher working on a GitHub-hosted runner (proved by a job step in 197-02); if it
does not, that plugin's remote publication moves to Deferred with the reason.

### Implemented in 196-03 (2026-11-29, PR #351): primary path, no fallback needed

- **Upload path:** the shared nmcp bundle works. In a release build `nmcpZipAggregation` also takes
  `com/halotukozak/kettle-sbt-plugin_2.12_1.0/<v>/` and `com/halotukozak/kettle-mill-plugin_mill1_3/<v>/` from
  `build/kettle-test-repo` (`tasks.named<Zip>("nmcpZipAggregation") { from(kettleTestRepoDir) { include(...) } }`).
  The rehearsal bundle had 356 files and both plugin trees in it. The upload task and its three guards did not
  change, so the sbt/Mill builds have no remote repository, upload task or credential of their own. The fallback
  rows above (sbt `sonaUpload` after a bump to sbt 1.11 or later, Mill `SonatypeCentralPublishModule`) are not
  used.
- **Property names (deviation from the table):**
  - The release version is `-DreleaseVersion` (the same name as Gradle's `-PreleaseVersion`), not
    `-Dkettle.release.version`.
  - The remote flag stays Gradle-only (`-Pkettle.publish.remote=true`), because the upload is the Gradle task.
- **Signing:**
  - Done in memory with BouncyCastle `bcpg-jdk18on` 1.87: in the sbt meta-build (`project/plugins.sbt` +
    `project/KettleRelease.scala`) and in the Mill meta-build (`//| mvnDeps` + `object KettleRelease` in
    `build.mill`).
  - Both read `ORG_GRADLE_PROJECT_signingInMemoryKey` / `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`, so the
    release workflow maps `PGP_PRIVATE_KEY` / `PGP_PASSPHRASE` once for all three builds.
  - Neither `sbt-pgp` (it needs a gpg binary and keyring) nor Mill's `MILL_PGP_SECRET_BASE64` is used.
- **Layout fixes needed for Central:**
  - The sbt release sets `sbtPluginPublishLegacyMavenStyle := false`, so the version directory has no unsuffixed
    `kettle-sbt-plugin-<v>.*` files.
  - The Mill release adds `.md5`/`.sha1` through `extraPublish`, because `publishM2Local` writes no checksums.
- **Launchers for 197-02:**
  - sbt: `sbt/setup-sbt` pinned by SHA, after Temurin 21. It honours `sbt.version=1.10.7`.
  - Mill: `.mill-version` is now `1.1.10-jvm` (PR #345), and `.mill-jvm-version` is `system`. Use
    `com/lihaoyi/mill-dist/1.1.10/mill-dist-1.1.10-mill.sh`, checked against
    `.github/tool-pins/mill-dist.tsv` (sha256 `63538d1c...a561`). The script then downloads
    `mill-dist-1.1.10.exe` from `repo1.maven.org`, which already has a pin (`8103208a...a5f4`); prefetch it into
    `MILL_FINAL_DOWNLOAD_FOLDER` with `.github/actions/mill-prefetch` to avoid Central 429s.
  - Set `COURSIER_REPOSITORIES` to the Central mirror for the daemon resolution. Locally, Central answered 429
    and resolution went through `cache-redirector.jetbrains.com/maven-central`.
- **Release order in the workflow:**
  1. Gradle: publish `kettle-util` and `kettle-consumer-support` to `kettleTestRepo`.
  2. `sbt -DreleaseVersion=<v> publish`.
  3. `mill --no-daemon -DreleaseVersion=<v> publishM2Local --m2RepoPath ../build/kettle-test-repo`.
  4. `./gradlew -PreleaseVersion=<v> nmcpZipAggregation`, then the guarded upload.

## User actions (plan 196-02 Task 2, checkpoint; no agent performs any of them)

| # | Action | State (2026-11-29) |
|---|---|---|
| 1 | Make sure the namespace `com.halotukozak` is usable for Kettle in the Central Publisher Portal | done (confirmed by the user: another organization project already publishes under it) |
| 2 | Central Portal user token | present as org secrets (`SONATYPE_USERNAME`, `SONATYPE_PASSWORD`, visible to all repositories of the organization); that they reach this private repository is tested by the release workflow |
| 3 | Create the Gradle plugin portal account, API key and secret (`GRADLE_PUBLISH_KEY` / `GRADLE_PUBLISH_SECRET`), and be ready to prove `com.halotukozak` ownership for the first approval | done 2026-11-29: `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET` exist as organization secrets scoped to `kettle`; `com.halotukozak` ownership approval happens on the first upload |
| 4 | Release signing key, public part on a keyserver Central reads | present as org secrets (`PGP_PRIVATE_KEY`, `PGP_PASSPHRASE`); publication of the public key to a keyserver not verified |
| 5 | Switch on GitHub private vulnerability reporting in the repository settings | open |

Secrets are never asked for or pasted in chat; the user stores them as GitHub secrets (plan 197-03). Reply per action
`done` or `still open`.
