---
phase: 162-ci-speed-01-ordering-caches-sharding-flakes
plan: 02
requirements: [CI-SPEED-01]
completed: 2026-11-15
---

# 162-02 Summary: relocatable compiler-plugin cache keys

## Delivered

- Diagnosis from Gradle's cache-key debug output is recorded in `162-RESULT.md`: fixture source directories and probe jars of the `testKt<NN>` tasks were tracked with absolute path sensitivity, so each runner workspace computed a different build cache key.
- Fix in `kettle-compiler-plugin/build.gradle.kts`: relative path sensitivity for the fixture directories, name-only for the probe jars; `docs/contributing/ci.md` updated.
- Measured locally with two worktrees of one commit at different paths: 4 key inputs differed before; after, the `testKt24` key is identical, and a run in one worktree makes the other report `:kettle-compiler-plugin:testKt24 FROM-CACHE`. A source change still changes the key.
- Merged to `main` as PR #106.

## Not covered

- `:kettle-gradle-plugin:test` stays uncached on purpose (it shells out to sbt, Mill, scala-cli and the mirror, and 12 key lines differ).
- Persistent configuration cache not added (checkout clean deletes it; the gain is 1.5 to 8 s per job and cannot be verified without CI).
- Hit rate from a CI run is CI-PENDING in `162-RESULT.md`.
