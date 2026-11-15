---
phase: 195-publish-01-release-version-and-artifacts
plan: 01
subsystem: release
tags: [release-version, semver, gradle]
---

# 195-01 Summary: release version from tag

`release_version.py` maps a git tag to a version with a tested, stdlib-only script, and the Gradle build accepts the result as an opt-in `-PreleaseVersion` override.

- Tests were written first (red commit), then the script. They cover accepted tags (`v1.0.0`, `v1.2.3-rc.1`), rejected tags (no `v`, `v1`, `v1.0`, leading zeros, `-SNAPSHOT`, build metadata, empty, `refs/tags/` prefix) and the CLI contract (`--is-prerelease`).
- The root `build.gradle.kts` rejects a snapshot or non-semver `releaseVersion` as a configuration error (stricter than the plan's snapshot-only guard). Without the property the version stays `0.1.0-SNAPSHOT`.
- Checked: 78 Python tests green; `properties` prints the override with the flag and the snapshot version without it; both bad values fail. No Gradle test suites were run locally; CI covers the default.
- Left for the signing/publishing plans: other hardcoded `0.1.0-SNAPSHOT` copies (sbt/Mill plugin builds, spike fixtures, examples, docs).

PR #71.
