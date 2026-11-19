# 170-03 Summary: publishing coordinates page

Status: DONE except Mill verification. PR #226 open (non-draft), docs only.

- Commit f7933ee96, branch `docs/publishing-coordinates`: new `docs/contributing/publishing.md`, one index line in `docs/README.md`, one link sentence in `docs/contributing/modules.md`.
- CI: no workflow ran (docs-only path selector); only CodeRabbit reported.
- Gradle: ten per-module `publishToMavenLocal` runs into a scratch repository, all BUILD SUCCESSFUL, 12 POMs (10 libraries, 2 plugin markers). sbt: `publish` into a scratch dir gave `kettle-sbt-plugin_2.12_1.0`. Scratch comparison page vs real: missing=0 unexpected=0 (Gradle 12/12, sbt 1/1).
- Mill NOT verified: Maven Central returned HTTP 429 for the 1.0.6 launcher for about 15 minutes; `kettle-mill-plugin_mill1_3` is read from build.mill only and the page says so. The "Check it locally" section still lists a Mill `pom` command that was never run.
- Deviation: plugin marker POMs do carry name and description (plan assumed not); the sbt recipe uses `publish`, not `makePom` (unsuffixed artifactId).
- Open items on the page: whether `kettle-coroutines-runtime` should be published, Maven Central namespace, signing key, release version scheme, public repository url.
