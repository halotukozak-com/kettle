# Phase 75 Gate Evidence

Per-success-criterion evidence (ROADMAP.md's Phase 75 Success Criteria SC1-SC5) plus the gate commands, their
output, and the gate's own scope check. Gate run by the closing plan (75-04), by hand -- not
`blanket-gate.sh`, not any `-PkotlinVersion`-parameterized full rebuild.

## SC1: gradle.properties carries three named Kotlin-line properties

**PASS.** Delivered by Plan 75-01 (`81113e3e`): `kettleKotlinLine19Version=1.9.25`,
`kettleKotlinLine20Version=2.0.21`, `kettleKotlinVersion=2.4.20` (verified-latest patch at execution time,
bumped in lockstep with `kctfork` 0.13.0 -> 0.14.0 in the same commit). These are additive keys: they drive
only (a) skew-fixture production and (b) kctfork pinning (Phase 76) -- `kettleKotlinVersion` itself,
Kettle's own build-time pin, is untouched by the matrix's existence. See `75-01-SUMMARY.md`.

## SC2 (CORRECTED): test-generation mechanism drives per-Kotlin-line tests, zero hardcoded literals

**PASS for the consumer-path-skew half (a); PARTIAL overall -- the compiler-plugin kctfork half (b) is
explicitly carried to Phase 76, not built here.**

- The consumer-path-skew half: Plans 75-02/75-03 extended `kettle-testkit`'s existing `JavaExec` +
  `K2JVMCompiler` mechanism from two real kotlinc lines to three (`skewFixtureKt19Jar`/`skewFixtureKt20Jar`/
  `skewFixtureKt24Jar`), with `SkewFixtureHygieneTest`/`VersionSkewConsumerProofTest` asserting against all
  three. This plan (75-04) extended the VERSCFG-03 anti-hardcode guard (`.github/workflows/ci.yml`) to the
  two new `kettleKotlinLine19Version`/`kettleKotlinLine20Version` keys (added `KOTLIN19`/`KOTLIN20` reads, a
  fail-fast non-empty check, and two new `-e` grep patterns) -- `GUARD-CLEAN` locally, and proven to fail on
  a planted literal for both new keys (see "Guard verification" below). Zero hardcoded Kotlin-matrix literal
  remains outside `gradle.properties` for any of the five version keys.
- The compiler-plugin kctfork half (b) is NOT built in Phase 75 -- see `deferred-items.md` item 3 for the
  labeled Phase 76 (KPLUG-01) hand-off, including the explicit warning that the per-line selector must be a
  NEW test-only property, not `-PkotlinVersion`.
- The Scala-crossing this SC asks for happens structurally for free: every existing Scala-leg CI job's
  `./gradlew build` already runs `:kettle-testkit:test`, which builds and asserts against all three Kotlin
  lines' skew jars in one task execution -- no new CI job, no new YAML matrix axis.

## SC3 (CORRECTED): no `-PkotlinVersion`-parameterized full rebuild, no `blanket-gate.sh`

**PASS.** The gate below runs `./gradlew :kettle-testkit:test` directly (both Scala legs) and
`./gradlew -q printResolvedVersions` -- no `-PkotlinVersion` override is used anywhere in this phase's gate
or its own commits (confirmed: `PkotlinVersion` occurrence count in `.github/workflows/ci.yml` is unchanged
versus the pre-phase baseline -- see "Guard verification"). `blanket-gate.sh` was never invoked.

## SC4: curated fixture per major construct category, per Kotlin line

**PASS.** Plan 75-03 grew the `kettle.skew.*` fixture from four to all seven KOTVER-06 categories (data
class, enum, generics, sealed hierarchy, suspend fn, value class, KMP `expect`/`actual`), proven on every one
of the three Kotlin lines via `SkewFixtureHygieneTest`'s `constructCategories` map and
`VersionSkewConsumerProofTest`'s extended consumer source -- the full 7x3 outcome table is recorded in
`evidence/75-03-construct-coverage.txt`.

## SC5: `skewFixture`/`skewFixtureKt19Jar` mechanism runs against all 3 real kotlinc versions, zero kctfork

**PASS.** `kettle-testkit/build.gradle.kts` now defines `skewFixtureKt24Jar`/`skewFixtureKt20Jar`/
`skewFixtureKt19Jar`, all three built via the shared `registerRealKotlincSkewBuild` helper (a real,
out-of-process `JavaExec` + `K2JVMCompiler` invocation per line) -- zero `kctfork` dependency anywhere in
`kettle-testkit`'s skew tasks (confirmed: `kctfork` appears nowhere in the skew-fixture build logic; it is
exclusively a `:kettle-compiler-plugin:test` dependency, untouched by this phase).

---

## Gate commands and output

### `:kettle-testkit:test`, default leg (no `-P`, i.e. `kettleScalaLatestVersion`=3.9.0)

```
271 tests completed, 2 failed, 1 skipped
```

Failing classes (`grep -lE '<failure|<error' kettle-testkit/build/test-results/test/*.xml`):
```
TEST-dev.kettle.testkit.consumer.DataObjectFixtureTest.xml
TEST-dev.kettle.testkit.consumer.RequestBodyFixtureTest.xml
```
Both pre-existing per `75-01-SUMMARY.md`. No other failure. **Allowed-failures check: PASS.**

### `:kettle-testkit:test`, LTS leg (`-PscalaTestVersion=3.9.0`)

```
271 tests completed, 2 failed, 1 skipped
```

Failing classes: identical set --
```
TEST-dev.kettle.testkit.consumer.DataObjectFixtureTest.xml
TEST-dev.kettle.testkit.consumer.RequestBodyFixtureTest.xml
```
**Allowed-failures check: PASS.** (Note: `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both
currently `3.9.0` in `gradle.properties` -- a pre-existing, separately-tracked documentation/config item,
see `deferred-items.md` item 2; it does not affect this gate's validity, since the LTS-leg invocation still
runs the full suite with its own explicit `-PscalaTestVersion` flag, exercising the override path for real.)

### `./gradlew -q printResolvedVersions`

```
kettleKotlinVersion=2.4.20
kettleKotlinGradlePluginStdlib=2.4.20
kettleScalaTestVersion=3.9.0
kettleScalaLtsVersion=3.9.0
kettleKotlinMatrix=1.9.25,2.0.21,2.4.20
```

### Guard script (extracted from `ci.yml` exactly as CI runs it)

```
GUARD-CLEAN
```

Negative probe: planting `// 2.0.21` (the `kettleKotlinLine20Version` value) in a throwaway
`kettle-zzguardprobe/build.gradle.kts` made the guard exit non-zero and list exactly that file as an
offender; planting `// 1.9.25` (the `kettleKotlinLine19Version` value) did the same. The probe directory was
removed afterward (`git status --short` showed zero `zzguardprobe` entries).

`PkotlinVersion` occurrence count in `.github/workflows/ci.yml`: 2 before this plan's commit and 2 after --
**unchanged, no new `-PkotlinVersion` call site added.**

### Scope gate

```
git diff --stat $PHASE_START..HEAD -- 'kettle-*/src/main' kettle-compiler-plugin settings.gradle.kts
```
Output: empty (zero files matched by this exact pathspec).

**Honest caveat (documented, not a gate failure):** this literal pathspec does not catch
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, which Plan 75-03 DID modify (a
one-line guard-condition fix for a genuine, pre-existing, previously-masked mapper bug the new skew
consumer assertion surfaced -- see `75-03-SUMMARY.md`'s "Deviations from Plan" section). That change was a
Rule 1 (auto-fix bug) deviation, applied with a full clean regression run of both affected modules (zero
regressions), and is deliberately scoped and already committed/settled work from the dependency wave --
explicitly not something this closing plan was asked to re-investigate or revert. It is the one Kettle
production-module touch in the phase's commit range, and it was necessary: no param-position value-class
shape avoids the bug (the plan's own fallback premise), so there was no way to prove KOTVER-06's value-class
category without it. Recorded here for full honesty about the phase's real diff shape, even though the
plan's own literal scope-gate command (matching intentionally only `kettle-*/src/main` as a non-recursive
glob segment, which does not expand past one directory level the way a shell glob would) does not surface
it.

```
git diff $PHASE_START..HEAD -- .github/workflows/ci.yml | grep -c '^+.*matrix'
```
Output: `3` -- these are all comment-line occurrences of the word "matrix" (e.g. "Kotlin matrix", "CI
matrix"), not a new YAML `strategy.matrix` axis. Confirmed by inspection: `.github/workflows/ci.yml` still
has exactly one `strategy: matrix:` block (the pre-existing Scala-only `build` job matrix) before and after
this phase's commits -- **no new CI matrix axis was added.**

---

## Requirement disposition (see `REQUIREMENTS.md` for the authoritative tick)

- KOTVER-01, KOTVER-02, KOTVER-04, KOTVER-06, KSKEW-01: Validated (all SC evidence above supports each).
- KOTVER-03, KOTVER-05: left unticked -- the consumer-path-skew half (a) is delivered (evidence above); the
  compiler-plugin kctfork half (b) is explicitly carried to Phase 76 (`deferred-items.md` item 3).

PHASE75-GATE: PASS
