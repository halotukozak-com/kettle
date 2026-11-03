# Phase 109 Deferred Items

## 1. `kettle-testkit` `Kt24` identifiers are bound to the moving current line, not this phase's frozen line

**Found during:** Plan 109-01, Task 3 (read-first pass over `kettle-testkit/build.gradle.kts`).

**What:** `kettle-testkit/build.gradle.kts` already has its own pre-existing `skewFixtureKt24Jar` /
`kt24Jar` / `"Kt24"` identifiers (for example `registerRealKotlincSkewBuild("Kt24", kotlinPinnedCompiler,
kotlinPinnedStdlib, kettlePinnedKotlinVersion, ...)`). `kettlePinnedKotlinVersion` resolves
`findTypedProperty<String>("kettleKotlinVersion")` — the MOVING "current line" slot (today `2.5.0-Beta2`),
not this phase's new, permanently FROZEN `kettleKotlinLine24Version` (`2.4.21`).

**Why this matters:** the `"Kt24"` string in these two modules now means two different things:
- `kettle-testkit`'s `skewFixtureKt24Jar`/`kt24Jar` — a stale name bound to whatever `kettleKotlinVersion`
  is today (coincidentally "24" referred to Kotlin 2.4 when that identifier was first named; it tracks
  the moving pin, currently 2.5.0-Beta2, and will drift further as `kettleKotlinVersion` moves again).
- `kettle-compiler-plugin`'s new `testKt24`/`mainKt24` (this plan) — permanently pinned to
  `kettleKotlinLine24Version=2.4.21`, independent of `kettleKotlinVersion`.

**Out of scope for this plan:** `kettle-testkit/build.gradle.kts` is not in this plan's `files_modified`
list and its own scope guard explicitly forbids touching it. Renaming the stale `kettle-testkit`
identifiers (to something like `kt-current` or similar) is a naming-hygiene fix for a different phase, not
this frozen-line plan.

**Not fixed. Logged only.** Must not be confused with this phase's new, permanently frozen
`testKt24`/`mainKt24` identifiers in `kettle-compiler-plugin/build.gradle.kts`.

## 2. Left for the CI + docs wrap-up phase (Phase 113)

**What's untouched here by design**, per this plan's own scope guard:
- `testAllKotlinLines` still depends only on `test`, `testKt19`, `testKt20` — its `dependsOn(...)` list and
  its comment (still describing the three pre-existing lines) are byte-identical to before this plan. It
  does not yet include `testKt24`.
- The root `build.gradle.kts`'s `printResolvedVersions` task and its `kettleKotlinMatrix` output label omit
  the new 2.4.x line entirely.
- `.github/workflows/ci.yml`'s "no hardcoded version literal outside gradle.properties" grep gate does not
  yet reference `kettleKotlinLine24Version`, and its "compatibility table lists every tested version" gate
  does not yet require a 2.4.x row.
- `docs/COMPATIBILITY.md` has no row for the new frozen `testKt24` line (`2.4.21`/kctfork `0.14.0`) — its
  table still only lists `1.9.25`/`2.0.21`/the current line.

All four items are explicitly named as KTMATRIX-06/07/09's own scope (Phase 113, "CI + Docs Wrap-Up"), not
this plan's — `109-01-PLAN.md`'s own SCOPE GUARD forbids editing any of `docs/COMPATIBILITY.md`,
`.github/workflows/ci.yml`, the `testAllKotlinLines` task block, or the root `build.gradle.kts` in this
plan.
