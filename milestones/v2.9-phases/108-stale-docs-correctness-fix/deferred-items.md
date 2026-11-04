# Phase 108 Deferred Items

## 1. Pre-existing "no hardcoded version literal" CI-gate offender in gradle/libs.versions.toml

**Found during:** Plan 108-01, Task 3, Step D (local CI-gate reproduction).

**What:** Reproducing `.github/workflows/ci.yml`'s "Assert no Kotlin or Scala 3 version literal is hardcoded
outside gradle.properties" gate locally fails with one offender:

```
gradle/libs.versions.toml:48:# Bumped 2.4.0 -> 2.5.0-Beta2 to track kettleKotlinVersion's own bump to 2.5.0-Beta2: that bump moved
```

Line 48 is prose inside the `kotlinMetadataJvm` catalog entry's own explanatory comment block. The gate's
exclusion pattern (`grep -v '^gradle/libs.versions.toml:.*\(tastyCore\|kotlinMetadataJvm\|tastyQuery\)'`) only
matches lines that literally contain the key name `kotlinMetadataJvm`, `tastyCore`, or `tastyQuery` — this
particular comment line precedes the `kotlinMetadataJvm = "2.5.0-Beta2"` line and does not itself contain any
of those three key-name strings, so it is not filtered and the gate's `OFFENDERS` grep matches it.

**Out of scope for this plan:** `gradle/libs.versions.toml` is not in this plan's `files_modified` list, this
plan forbids running `./gradlew`, and the objective explicitly scopes this plan to value-only doc edits. This
is a pre-existing condition, not something Phase 108's docs edits caused.

**Confirmed pre-existing:** reproduced the gate against `a76b41e0` (the commit immediately before Phase 108's
work began) — the offending comment text at `gradle/libs.versions.toml` lines 44-49 is byte-for-byte identical
there (verified via `git show a76b41e0:gradle/libs.versions.toml`). The line was introduced by commit
`5b4be526` ("chore: bump kotlin-metadata-jvm to 2.5.0-Beta2 to match kettleKotlinVersion"), well before this
phase.

**Not fixed. Logged only.** A real fix (reword the comment, or widen the gate's exclusion regex to anchor on
the catalog entry rather than the single line) is a build-file/CI-config change, outside this docs-only plan's
scope guard.
