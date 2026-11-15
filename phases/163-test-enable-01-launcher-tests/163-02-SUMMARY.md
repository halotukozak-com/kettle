---
phase: 163-test-enable-01-launcher-tests
plan: 02
status: complete
requirements: [TEST-ENABLE-01]
---

# 163-02 Summary

Verified 2026-11-15 against origin/main (f62c58ee1); delivered by PR #58 (merged, c6c8450ec, "test: run the sbt, Mill and scala-cli suites behind an external-launcher tag").

Done (checked with `git grep` on origin/main):
- `ExternalLauncherTagGuardTest` exists in the spike package (committed red first: 5f69b3145, then 678d4d3a4).
- 16 spike classes carry `@Tag("external-launcher")`; no `@Disabled` remains in the `kettle-gradle-plugin` spike package.
- `kettle-gradle-plugin/build.gradle.kts` excludes the tag unless `-PexternalLaunchers=true`.

Evidence per PR #58 body: guard red before the swap (2 of 3), green after; a plain run of `SpikeHarnessSmokeTest` reports "No tests found". The launcher suites themselves were not run.

Not done here (belongs to 163-03): nothing yet runs the tagged classes.
