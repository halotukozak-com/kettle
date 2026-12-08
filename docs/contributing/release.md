# Releasing Kettle

A release is made by `.github/workflows/release.yml`; `.github/workflows/publish-dry-run.yml` rehearses the same path
with a throwaway key on pull requests and uploads nothing. The commands below are what the workflow runs, so a release
can also be made by hand.

## The release workflow

It starts when a `v*` tag is pushed, or by hand with `gh workflow run release.yml -f version=<version> -f upload=<none|central|all>`.

| Job       | What it does |
|-----------|--------------|
| `gate`    | Takes the version from the tag (or the `version` input) and requires `MAJOR.MINOR.PATCH[-prerelease]`. The commit must be on `main`, `kettleDocsReleaseVersion` must equal the version unless it is a pre-release, and, for a tag or `upload=all`, `ci.yml` must have a successful run on that commit. Reads no secret. |
| `publish` | Waits for approval of the `release` environment, then runs the commands in "Command order", uploads, and creates the GitHub release with generated notes (marked pre-release when the version has a suffix). The only job that reads a secret. |

A tag push uploads everything. A manual run does what `upload` says:

| `upload`  | Effect |
|-----------|--------|
| `none`    | Builds, signs and checks, then stops. |
| `central` | Also stages the bundle on Central. The rehearsal: run it with a pre-release such as `1.0.0-rc.1` and drop the deployment in the portal. |
| `all`     | Also publishes the Gradle plugins, which the plugin portal does at once. |

The Central deployment is of type `USER_MANAGED`, so the maintainer still publishes or drops it in the portal.

Repository secrets, all read by `publish` only:

| Secret                   | Used for                                 |
|--------------------------|------------------------------------------|
| `PGP_PRIVATE_KEY`        | ASCII-armored secret key (signing)       |
| `PGP_PASSPHRASE`         | passphrase of that key                   |
| `SONATYPE_USERNAME`      | Central Portal user token name           |
| `SONATYPE_PASSWORD`      | Central Portal user token password       |
| `GRADLE_PUBLISH_KEY`     | Gradle plugin portal key                 |
| `GRADLE_PUBLISH_SECRET`  | Gradle plugin portal secret              |

Create the `release` environment with required reviewers before the first run. `check_workflows.py` keeps the rules: no
secret outside `publish`, GitHub-hosted runners only for a job with an environment, every action pinned to a commit SHA.

## Coordinates

Group `com.halotukozak`. The version is `0.1.0-SNAPSHOT` unless `-PreleaseVersion=<MAJOR.MINOR.PATCH[-prerelease]>`
is given; a `-SNAPSHOT` release version is rejected.

The Gradle libraries are the modules listed in `publishableModules` in the root `build.gradle.kts`:

| Artifact id                | Purpose                                                                      |
|----------------------------|------------------------------------------------------------------------------|
| `kettle-model`             | Language-neutral Kotlin declaration model and the Scala 3 tree model         |
| `kettle-util`              | Shared utility types and early-return helpers                                |
| `kettle-mapper`            | Kotlin-to-Scala-3 semantic translation over the model                        |
| `kettle-tasty-emitter`     | TASTy writer and JVM class-file runtime backing                              |
| `kettle-compiler-plugin`   | Kotlin compiler plugin used on the author side                               |
| `kettle-gradle-plugin`     | Implementation of the two Gradle plugins                                     |
| `kettle-consumer`          | Derives TASTy for already-compiled Kotlin jars on a consumer classpath       |
| `kettle-metadata-frontend` | Rebuilds the model from the Kotlin metadata and bytecode of a compiled jar   |
| `kettle-consumer-support`  | Build-tool-agnostic support library for the consumer-side plugins            |
| `kettle-runtime`           | Scala-side runtime bridge for calling derived Kotlin `suspend` functions     |
| `kettle-runtime-reflect`   | Scala macro that derives a `kotlin.reflect.KType` for a Scala type (opt-in)  |

Plugins:

| Tool   | Coordinate                                                                                                      |
|--------|-----------------------------------------------------------------------------------------------------------------|
| Gradle | plugin id `com.halotukozak.kettle`, marker `com.halotukozak.kettle:com.halotukozak.kettle.gradle.plugin`        |
| Gradle | plugin id `com.halotukozak.kettle.consumer`, marker `com.halotukozak.kettle.consumer:com.halotukozak.kettle.consumer.gradle.plugin` |
| sbt    | `com.halotukozak:kettle-sbt-plugin_2.12_1.0` (sbt 1.x) and `com.halotukozak:kettle-sbt-plugin_sbt2_3` (sbt 2.x) |
| Mill   | `com.halotukozak:kettle-mill-plugin_mill1_3`                                                                    |

The sbt and Mill plugins are built by their own tools, not by Gradle (see [Architecture and modules](architecture.md)).

Not published: `kettle-testkit` (test harness), `kettle-coroutines-runtime` (tests-only, intentionally not published)
and `examples/*`.

Every Gradle publication carries the project url, the Apache-2.0 licence, the developer entry and the scm urls from the
`pom` block in the root `build.gradle.kts`; the sbt and Mill plugins set the same fields in their own build files.

## Signing

A release build applies Gradle's `signing` plugin to every publishable module and signs all publications, plugin
markers included. The key comes from two Gradle properties, supplied as environment variables:

| Gradle property              | Environment variable                            | Value                                  |
|------------------------------|-------------------------------------------------|----------------------------------------|
| `signingInMemoryKey`         | `ORG_GRADLE_PROJECT_signingInMemoryKey`         | ASCII-armored secret key               |
| `signingInMemoryKeyPassword` | `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword` | passphrase of that key                 |

- A release build without either property still configures, but every sign task fails naming the missing property.
- A snapshot build does not apply the signing plugin and signs nothing, even if a key is in the environment.
- The sbt and Mill plugin builds sign a release with the same two variables.
- The public half of the key must be on a keyserver Maven Central reads; the build does not publish it.

## Upload guards

An upload runs only when all three hold; otherwise the task is skipped and prints
`Remote upload skipped, missing: <guards>`:

1. `-PreleaseVersion` is set (without it the remote tasks do not exist),
2. `-Pkettle.publish.remote=true` (only the literal `true` counts),
3. every credential of the target is non-blank.

| Target                | Credentials (Gradle property or environment variable)                              | Task                                      |
|-----------------------|------------------------------------------------------------------------------------|-------------------------------------------|
| Maven Central         | `mavenCentralUsername`, `mavenCentralPassword` (`ORG_GRADLE_PROJECT_` prefix)      | `nmcpPublishAggregationToCentralPortal`   |
| Gradle plugin portal  | `gradle.publish.key`, `gradle.publish.secret` (`GRADLE_PUBLISH_KEY`, `GRADLE_PUBLISH_SECRET`) | `:kettle-gradle-plugin:publishPlugins` |

The Central upload goes through [nmcp](https://github.com/GradleUp/nmcp). It bundles every Gradle publication plus the
sbt and Mill release directories into one deployment of type `USER_MANAGED`: the portal validates it, and the
maintainer publishes or drops it in the portal. `:kettle-gradle-plugin:publishPlugins --validate-only` uploads nothing
and needs no flag, but it does contact the portal and so needs the real key and secret.

## Publication checks

`.github/scripts/check_publication.py` checks a Maven-layout repository: every artifact has a jar, sources jar,
javadoc jar and POM, valid `.md5` and `.sha1` checksums, and every file is named after its artifact id and version.
`--require-signatures` demands a `.asc` per file, `--verify-gpg` verifies each with gpg, `--require-artifact` demands
that an artifact exists in the same versions as the others, and `--docs <file>` demands that the file names every
artifact as `group:artifact`. `publish-dry-run.yml` runs it with `--require-signatures --verify-gpg` and both sbt
artifacts required, builds `nmcpZipAggregation`, and checks the bundle holds all three plugin directories.

## Command order

The Gradle build writes into `build/kettle-test-repo`; the sbt and Mill plugins publish into the same directory and
`nmcpZipAggregation` picks their release directories up from there, so they go first. Set the signing variables, then:

```
./gradlew -PreleaseVersion=<version> $(for m in model util mapper tasty-emitter compiler-plugin gradle-plugin consumer \
  metadata-frontend consumer-support runtime runtime-reflect; do echo ":kettle-$m:publishAllPublicationsToKettleTestRepoRepository"; done)
(cd kettle-sbt-plugin && sbt -DreleaseVersion=<version> publish)
(cd kettle-sbt-plugin && SBT_GLOBAL_SERVER_DIR=/tmp/sbt2/srv sbt -Dsbt.version=2.0.4 -Dsbt.global.base=/tmp/sbt2/g \
  -DreleaseVersion=<version> publish)
(cd kettle-mill-plugin && <mill launcher> --no-daemon -DreleaseVersion=<version> publishM2Local --m2RepoPath ../build/kettle-test-repo)
python3 -I .github/scripts/check_publication.py --repo build/kettle-test-repo --group com.halotukozak \
  --require-signatures --verify-gpg --require-artifact kettle-sbt-plugin_2.12_1.0 --require-artifact kettle-sbt-plugin_sbt2_3
./gradlew -PreleaseVersion=<version> nmcpZipAggregation
./gradlew -PreleaseVersion=<version> -Pkettle.publish.remote=true nmcpPublishAggregationToCentralPortal
./gradlew -PreleaseVersion=<version> -Pkettle.publish.remote=true :kettle-gradle-plugin:publishPlugins
```

The sbt 2.x launch needs its own global base and a short `SBT_GLOBAL_SERVER_DIR` (socket path length limit). The Mill launcher is a
self-bootstrapping Mill 1.1.10, pinned in `.github/tool-pins/mill-dist.tsv`.

## Release checklist

1. Choose the version `X.Y.Z[-prerelease]`.
2. Set `kettleDocsReleaseVersion` in `gradle.properties` to it. `site/scripts/docs-release-pin.test.mjs` requires every
   Kettle coordinate in `README.md`, `docs/guide/usage.md`, `docs/guide/runtime.md` and `docs/guide/features.md` to
   equal it; update those snippets and run `npm test` in `site/`.
3. Merge to `main` with CI and the publishing dry run green.
4. Push the tag `v<version>` on that commit and approve the `release` environment. The workflow uploads to Central and
   the plugin portal and creates the GitHub release; publish the validated deployment in the Central Publisher Portal.
5. Publish the docs site (build it in `site/` with `npm run build`), so the docs and the release appear together.
