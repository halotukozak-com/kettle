---
phase: 237-zero-network-access-at-test-time-for-launcher-tests
plan: 05
subsystem: ci
tags: [gradle, wrapper, plugin-portal, prefetch, sha256, offline]
requirements-completed: []
completed: 2026-11-22
---

# Phase 237 Plan 05: Gradle wrapper checksums and plugin seed Summary

PR: https://github.com/halotukozak-com/kettle/pull/268 (branch `ci/gradle-wrapper-plugin-offline-seed`, base 89a371a63), head c004a9358. Not merged.

## Measurements (macOS arm64, fresh GRADLE_USER_HOME, fresh TestKit dir)
- Recording run, 13 GradleRunner classes, 39 tests, networked: hosts seen: cache-redirector.jetbrains.com (310 requests), plugins.gradle.org (10), artifacts-caching-proxy.aws.intellij.net (7, mirror redirect), services.gradle.org (1, wrapper). api.foojay.io: 0 contacts (resolver does not call it at configuration time in these builds). No test uses withGradleVersion; TestKit reused the running distribution.
- Closure: 407 files from the first run; only 4 are not on the Maven Central mirror (foojay-resolver 1.0.0 and the convention plugin marker, served by the plugin portal). ConsumerTransformCachingTest uses a fresh TestKit dir per scenario and needs Scala 3.3.8 libraries the first recording missed: +156 files, 559 total.
- Wrapper: root 9.9.2 sha 971fcd71..., showcase 9.6.1 sha 9c0f7fae...; each equal on services.gradle.org `.sha256`, gradle.org/release-checksums and a shasum of the downloaded zip. Wrong value: wrapper fails "Verification of Gradle distribution failed" (Expected 000.., Actual 971f..). Tampered zip kept in the Gradle home with the unpacked dir removed: same failure before unpacking. An already unpacked distribution is trusted.
- Provenance: gradle-plugins.tsv plugin-portal-direct, sha1 matched 4/4. gradle-libs.tsv mirror-served, NOT independent (repo1 and portal 429; JetBrains mirror vs Google Maven Central mirror identical, Google sha1 matched for all rows).

## Failing first
CiMirrorTest: 4 of 33 failed (NotImplementedError) before gradleSeedInitArgs was implemented; 33 pass after. Python 218 OK. ktlintCheck passes (one trailing comma fixed).

## Offline result (sandbox-exec, curl to repo1 rc=7, --offline, GITHUB_ACTIONS=true, seed verified from manifests)
Final: 13 classes, 39 tests, 0 failures. Earlier runs: Gradle rejects project/buildscript repositories next to exclusive content in settings (seed script no longer adds buildscript repos; seed script replaces the mirror script for nested builds); missing project-level seed repository (added in afterEvaluate); missing Scala 3.3.8 closure (added).

## Deviations
- Seed is a `file://` exclusive repository (Gradle reads it fine, nothing written), not a coursier copy; the seed init script replaces the mirror init script for nested builds when a seed exists.
- The wrapper dists are not cached by the action (plan optional); each runner downloads and verifies.

## Unmeasured
Showcase kotlin-lib publish offline; Linux network block; x64; Central-independent digests; N-08 networked line for the showcase wrapper only inferred (checksum run for root).
