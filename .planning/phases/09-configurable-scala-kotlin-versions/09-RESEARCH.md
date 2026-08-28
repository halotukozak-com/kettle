# Phase 9: Configurable Scala & Kotlin Versions - Research

**Researched:** 2026-08-28
**Domain:** Gradle build configuration (version catalogs, `plugins{}` DSL resolution timing, CI matrix generation), Scala 3 release-channel semantics
**Confidence:** HIGH (Gradle mechanics, verified against official Gradle docs via Context7, and against this repo's actual build files) / MEDIUM-HIGH (Scala `3.LTS`/`3.NEXT` negative finding, verified across multiple official sources but ultimately an absence-of-evidence conclusion)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None — this phase has no `## Decisions` (locked) section in CONTEXT.md. The phase brief and CONTEXT.md agree the
entire phase is Claude's discretion (see below); the only fixed elements are the phase's own three Success
Criteria (Scala 3 test-matrix versions configurable via a Gradle property; Kotlin compiler version configurable
via a Gradle property; the Phase 6 EXT-02 SIP-54 floor decision revisited given configurability) and the domain
boundary: "pure infrastructure: no new Kotlin-to-TASTY feature surface, no user-facing behavior — it changes how
existing, already-proven functionality is configured and tested, not what it does."

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure phase. Goal keywords ("configurable",
"not hardcoded"), success criteria (all technical: "set via a configurable Gradle property... not hardcoded in
build files"), and absence of any user-facing behavior in the phase goal all match the infrastructure-phase
pattern, so no grey-area discussion is needed. Concrete choices deferred to planning/research: which Gradle
mechanism (project property, `gradle.properties` default, version catalog entry, or a combination); whether/how to
support Scala's symbolic `3.LTS`/`3.NEXT` channels (Coursier/sbt support needs checking — flagged as "evaluate" in
the phase's own ROADMAP wording, not a commitment); and whether the EXT-02 SIP-54 floor decision changes as a
result.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

## Summary

This phase is pure Gradle/CI plumbing, not application code. The repo already has a working, precedented pattern for
making a version configurable — `scalaTestVersion` — and the job is almost entirely "read that pattern correctly,
then extend/adapt it," not "invent a new mechanism."

The one place the existing pattern **cannot** be copied verbatim is the Kotlin Gradle Plugin (`kotlin("jvm")`)
version itself, because it lives inside a `plugins{}` block, and Gradle's `plugins{}` DSL requires the version to be
a literal or a version-catalog alias — `findProperty(...)` is not allowed there (verified against official Gradle
docs). The only sanctioned way to make a Gradle **plugin** version overridable by a project property is
`pluginManagement { plugins { ... } }` in `settings.gradle.kts`, which Gradle explicitly documents as the
"manage plugin versions via properties" pattern. Version-catalog TOML entries cannot be referenced from
`pluginManagement` at all (official docs: "plugins declared in a version catalog cannot be used within settings
files or settings plugins") — this is a hard constraint, not a style choice.

For the Scala 3 symbolic channels (`3.LTS`/`3.NEXT`), extensive verification (official scala-lang.org download
page, the `scala/scala3` `RELEASES.md`, scala-cli's own `using scala` directive docs — the ecosystem tool most
likely to support such a convenience alias — and multiple targeted searches) turned up **zero evidence** that
these strings are literal, resolvable version identifiers anywhere in the Scala toolchain. They are marketing/
documentation names for two release *tracks*; the only things that resolve as Maven/Coursier/Gradle dependency
coordinates are concrete numbers (`3.3.8`, `3.8.4`). scala-cli does support symbolic `2.nightly`/`3.nightly`
strings, but that is scala-cli's own pre-resolution layer on top of Coursier, not a Coursier/Gradle-native
capability, and it does not extend to `LTS`/`NEXT`.

**Primary recommendation:** Extend the existing `findProperty("...") ?: catalog-default` idiom (already used for
`scalaTestVersion`) to the Kotlin **library** dependency version(s) verbatim. For the Kotlin **plugin** version,
add a `pluginManagement { plugins { ... } }` block to `settings.gradle.kts` reading
`providers.gradleProperty("kotlinVersion")` with a default sourced from `gradle.properties` (not from
`libs.versions.toml`, which is unreachable at that point in settings evaluation). Do not attempt to support
`3.LTS`/`3.NEXT` as literal version strings — document the negative finding and keep the CI matrix on concrete,
periodically-bumped numbers; if "track forward automatically" is still wanted, that requires a **separate**
mechanism (e.g. a scheduled workflow that queries scala-lang's release metadata and opens a PR), not a version
string trick.

## Standard Stack

No new libraries are needed. This phase only touches:

| File | Role |
|------|------|
| `gradle/libs.versions.toml` | Current single source of truth for `kotlin`, `scala3Latest`, `scala3Lts` version numbers |
| `settings.gradle.kts` | Currently has no `pluginManagement.plugins{}` block — needs one for the Kotlin plugin version override |
| `build.gradle.kts` (root) | Applies `alias(libs.plugins.kotlin.jvm) apply false` — the one `plugins{}`-block consumption site |
| `kettle-{model,mapper,tasty-emitter,compiler-plugin,gradle-plugin,testkit}/build.gradle.kts` | Each re-applies `alias(libs.plugins.kotlin.jvm)`; four of them also read `scalaTestVersion` via `findProperty` |
| `.github/workflows/ci.yml` | Hardcodes the `[ "3.3.8", "3.8.4" ]` matrix array directly in YAML (not sourced from any file) and greps `libs.versions.toml` as a drift guard |
| `gradle.properties` | Currently holds only JVM/build-performance flags; no version defaults live here yet |

**Version verification:** N/A — no new dependencies to add. If desired, confirm current numbers are still current:
```bash
grep -E '^(kotlin|scala3Latest|scala3Lts) =' gradle/libs.versions.toml
```

## Architecture Patterns

### Pattern 0: The `-PscalaTestVersion` precedent (read this before writing anything)

Confirmed by grep across the actual build files (not CI yaml), this is the exact existing shape, repeated
identically in `kettle-tasty-emitter`, `kettle-testkit`, `kettle-gradle-plugin`, `kettle-compiler-plugin`:

```kotlin
// Source: kettle-compiler-plugin/build.gradle.kts:20 (verbatim, real repo code)
val scalaTestVersion: String = (findProperty("scalaTestVersion") as String?) ?: libs.versions.scala3Latest.get()

val scalaOracle = configurations.create("scalaOracle") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
}
```

Key properties of this pattern worth preserving when extending it to Kotlin:
- It is a **plain dependency coordinate string**, built by hand — it deliberately does **not** go through a
  version-catalog `alias(...)` (aliases have their version baked in at TOML-parse time and cannot be
  overridden per-invocation).
- The fallback (`?: libs.versions.scala3Latest.get()`) still reads the catalog, so the catalog remains the
  single source of truth for the *default*, while `-P` overrides it per-build.
- It is duplicated verbatim across 4 files rather than centralized in a `buildSrc`/convention plugin — this repo
  has no `buildSrc`/precompiled-script-plugin infrastructure, so a phase that introduces one would be a much
  larger change than the phase's own goal implies. Extending this phase's Kotlin work with the same
  copy-across-files idiom is consistent with existing project style, not an anti-pattern here.

### Pattern 1: Extending the precedent to the Kotlin **library** dependencies

The `kotlin = "2.4.0"` catalog entry is consumed as a **library** version in two places outside the `plugins{}`
block, and both can follow Pattern 0 exactly:

```kotlin
// kettle-model/build.gradle.kts, kettle-gradle-plugin/build.gradle.kts (libs.kotlin.gradle.plugin.api)
// kettle-compiler-plugin/build.gradle.kts (libs.kotlin.compiler, compileOnly + testImplementation)
```

Verified consumption sites (grep, `gradle/libs.versions.toml` + all `build.gradle.kts`):

| Site | Alias used today | Role |
|------|------|------|
| `kettle-compiler-plugin/build.gradle.kts:29,34` | `libs.kotlin.compiler` (`compileOnly` + `testImplementation`) | Compiles Kettle's plugin against Kotlin's `@ExperimentalCompilerApi` SPI (`IrGenerationExtension` etc.) AND is the compiler kctfork drives in-process for acceptance tests |
| `kettle-gradle-plugin/build.gradle.kts:60,67` | `libs.kotlin.gradle.plugin.api` (`compileOnly` + `testImplementation`) | KGP's own SPI types the Gradle plugin implements against |
| `kettle-gradle-plugin/build.gradle.kts:106` | `libs.versions.kotlin.get()` → `systemProperty("kettle.kotlinVersion", ...)` | Fed into `KettleSampleProject.kt`'s generated **fixture** build (`kotlin("jvm") version "$kotlinVersion"`), a real, separate `GradleRunner`-driven build used by `KettleGradlePluginFunctionalTest` |
| Root `build.gradle.kts:2` + every subproject `build.gradle.kts` | `alias(libs.plugins.kotlin.jvm)` | The actual Gradle **plugin** that compiles every one of Kettle's own Kotlin modules |

**This is not one place — it is (at least) four conceptually distinct roles** sharing one catalog entry today,
confirming the CONTEXT.md/phase-brief's suspicion. Three of the four (library deps + the fixture-project system
property) can be made configurable by copying Pattern 0 verbatim — swap `libs.kotlin.compiler` /
`libs.kotlin.gradle.plugin.api` for a hand-built `"org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion"` coordinate
string, same as `scala3-compiler_3`. The fourth (the plugin itself) needs Pattern 2.

### Pattern 2: Making the Kotlin **Gradle plugin** version configurable (the one genuinely new mechanism)

**Verified via Context7 (official Gradle docs, `/websites/gradle_current_userguide`), two load-bearing facts:**

1. `plugins{}` block syntax constraint (`plugins_intermediate.html`): "The plugins block requires constant
   literal strings for IDs and versions." A project-property lookup (`findProperty(...)`) is not a constant
   literal and cannot be used as the `version` in any `plugins{}` block, root or subproject.
2. Version-catalog TOML entries are explicitly documented as unusable from `pluginManagement`/settings:
   "Note that plugins declared in a version catalog cannot be used within settings files or settings plugins."
   (This matches the community-documented "chicken-and-egg problem": `pluginManagement` is evaluated before the
   `libs` catalog accessor exists, because settings plugins may themselves contribute to catalogs.)

The one sanctioned override mechanism Gradle documents for exactly this situation — "manage plugin versions via
properties" — lives in `settings.gradle.kts`:

```kotlin
// Source: Gradle official docs, plugins_intermediate.html (Context7 /websites/gradle_current_userguide)
pluginManagement {
  val helloPluginVersion = providers.gradleProperty("helloPluginVersion").get()
  plugins {
    id("com.example.hello") version "${helloPluginVersion}"
  }
}
```
```properties
helloPluginVersion=1.0.0
```
```kotlin
// build.gradle.kts — no version needed here anymore, it's inherited from pluginManagement
plugins {
    id("com.example.hello")
}
```

Applied to this repo, the concrete shape is:

```kotlin
// settings.gradle.kts (NEW pluginManagement.plugins block, before repositories)
pluginManagement {
    val kotlinVersion = providers.gradleProperty("kotlinVersion").getOrElse("2.4.0") // literal default; see pitfall below
    plugins {
        id("org.jetbrains.kotlin.jvm") version kotlinVersion
    }
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
```

Root `build.gradle.kts` then changes from `alias(libs.plugins.kotlin.jvm) apply false` to
`id("org.jetbrains.kotlin.jvm") apply false` (no version — resolved from `pluginManagement`), and every
subproject's `alias(libs.plugins.kotlin.jvm)` → `id("org.jetbrains.kotlin.jvm")` (also already-version-free in
effect, since subprojects never specified a version even today — they rely on the root's applied version).
`providers.gradleProperty(...)` reads both `gradle.properties` (default) and `-P` (CLI override) transparently,
because Gradle merges CLI `-P` over `gradle.properties` before either `pluginManagement` or project scripts see it
— confirmed by the same doc snippet's use of `.get()` succeeding only because `helloPluginVersion` is defined in
`gradle.properties`.

### Recommended source-of-truth split (a real decision, not just mechanics)

Because `pluginManagement` cannot see `libs.versions.toml`, keeping the **default** Kotlin version in the TOML
while resolving the **override** in settings would need custom TOML parsing in `settings.gradle.kts` (no built-in
support — version-catalog TOML files are not general-purpose config the Settings API can read outside the
catalog machinery itself). The lower-risk path:

- Move the *override-able default* for `kotlin` (and, if the same drift concern applies, `scala3Lts`/
  `scala3Latest`) into `gradle.properties` as plain properties (e.g. `kettleKotlinVersion=2.4.0`), since
  `gradle.properties` is readable from **both** `settings.gradle.kts` (via `providers.gradleProperty`) and every
  `build.gradle.kts` (via `findProperty`) — `libs.versions.toml` is readable from neither settings scope nor,
  usefully, dynamically overridden per-invocation at all.
- `libs.versions.toml`'s `kotlin`/`scala3Latest`/`scala3Lts` entries then either get removed (if nothing else
  needs the catalog alias) or are left as a **secondary**, human-synced record — see the `tasty-core` pitfall
  below for why `scala3Latest` specifically cannot simply be deleted from the catalog.
- This mirrors, rather than replaces, the CI guard's existing "two files must agree" pattern — it just moves
  which two files must agree (`gradle.properties` ↔ `ci.yml`, instead of `libs.versions.toml` ↔ `ci.yml`).

### Recommended CI matrix evolution (research item 4)

Today `.github/workflows/ci.yml` hardcodes `scala3-version: [ "3.3.8", "3.8.4" ]` directly in YAML — **not**
sourced from `libs.versions.toml` at all — and a separate step greps `libs.versions.toml` afterward purely as a
drift assertion. Once the version numbers become properties rather than hardcoded catalog values, that grep step
becomes stale by construction (it would be asserting against a file that Success Criteria 1/2 say should no
longer be the pinned source).

Two options, in order of recommendation:

1. **Generate the matrix from the single source of truth at CI run time** (a `setup` job that reads
   `gradle.properties`, e.g. `grep '^kettleScalaLts=' gradle.properties`, and emits
   `echo "matrix=[\"$LTS\",\"$LATEST\"]" >> "$GITHUB_OUTPUT"`; the `build` job declares `needs: setup` and
   `strategy.matrix.scala3-version: ${{ fromJson(needs.setup.outputs.matrix) }}`). This is a standard, well-
   documented GitHub Actions capability (dynamic matrix via a generator job + `fromJson`). It structurally
   eliminates the "guard step" — there is nothing left to drift, because the matrix **is** the file, not a
   copy of it. This is the option most consistent with the phase's own "not hardcoded" goal, since it also
   removes the last hardcoded Scala-version literal from `ci.yml` itself.
2. **Minimal-change fallback:** keep the matrix hardcoded in YAML, but repoint the existing grep-guard step at
   wherever the new default now lives (`gradle.properties` instead of `libs.versions.toml`). Lower effort, but
   leaves exactly the same duplication/drift risk the phase is trying to remove, just relocated.

Recommend option 1 as primary; document option 2 as the fallback if option 1 proves too large for this phase's
scope during planning.

### Anti-Patterns to Avoid

- **Conflating "which Scala 3 version the test matrix targets" with "which `tasty-core` version Kettle's own
  production code compiles against."** Grep-verified: `kettle-tasty-emitter/build.gradle.kts:25` has
  `implementation(libs.tasty.core) // org.scala-lang:tasty-core_3:3.8.4` — a real, shipped compile dependency of
  Kettle's own pickler code (buffer/tag/hash primitives), pinned via the `scala3Latest` catalog key. This is a
  **different concern** from `scalaTestVersion` (which only selects the external scalac/scala-library **oracle**
  the test suite compiles/runs against). If `scala3Latest` in the catalog is repointed to become "just a
  test-matrix default" and someone later bumps the *test* property without realizing `tasty-core`'s own pinned
  version rides on the same catalog key, Kettle's production TASTY-writing code silently changes its own
  dependency version as a side effect of a CI/test change. Keep `tasty-core`'s version pin independent (its own
  catalog key, or a hardcoded value with a comment) from whatever becomes the configurable test-matrix property.
- **Assuming `3.LTS`/`3.NEXT` are drop-in replacements for real version numbers anywhere in the dependency
  resolution chain.** See Open Questions / Sources — verified negative, not just "didn't find it."
- **Decoupling the Kotlin Gradle Plugin version (which compiles Kettle's own `.kt` sources) from the
  `kotlin-compiler` library version (the actual SPI surface `kettle-compiler-plugin` implements against and
  kctfork drives) without a plan for keeping them in lockstep.** Kettle's plugin implements
  `IrGenerationExtension`/`CompilerPluginRegistrar`/`CommandLineProcessor`, APIs explicitly marked
  `@ExperimentalCompilerApi` — not source/binary-stable across Kotlin releases. If these two configurable knobs
  are allowed to diverge independently, a build can succeed at compile time against one API shape while kctfork
  (or a real consumer's kotlinc) actually loads a different compiler version at runtime. Recommend a single
  `-PkotlinVersion=...` property that drives both, rather than two independently-overridable properties, unless
  a concrete need for independent override emerges during planning.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Making a Gradle **plugin** version property-overridable | A custom `buildSrc` convention plugin, or a `resolutionStrategy.eachPlugin { useVersion(...) }` hack | `pluginManagement { plugins { id(...) version providers.gradleProperty(...) } }` in `settings.gradle.kts` | This is Gradle's own documented, sanctioned mechanism for exactly this use case (see Pattern 2) — `eachPlugin`/`useModule` is for redirecting *which artifact* a plugin ID resolves to, not for parameterizing its version by property, and is the wrong tool here |
| Generating a CI matrix from a config file | A hand-rolled `sed`/multi-line YAML-templating script, or committing a generated `ci.yml` | GitHub Actions' native generator-job + `fromJson(needs.<job>.outputs.<key>)` matrix pattern | Standard, well-documented, zero extra tooling/dependency needed |

**Key insight:** every mechanism this phase needs is already a first-class, documented feature of Gradle or
GitHub Actions — there is no library to add and no custom infrastructure to build. The work is entirely "apply
the right built-in mechanism to the right file," which also means there is very little room for a "clever"
solution to actually be the wrong one; deviating from the patterns above (e.g., trying to make the `plugins{}`
block itself read a property directly) will simply fail at Gradle's own settings/plugin-resolution phase.

## Common Pitfalls

### Pitfall 1: Trying to read `findProperty(...)` directly inside a `plugins{}` block
**What goes wrong:** Gradle throws a build-script compilation/evaluation error, or (with some syntaxes) silently
ignores the dynamic part and fails plugin resolution — because the `plugins{}` block is specially parsed/extracted
before the rest of the script executes, and requires literal or catalog-alias expressions only.
**Why it happens:** Plugin resolution has to happen before the rest of the build script (and its properties) are
even available, so Gradle restricts the DSL to what can be evaluated at that early phase.
**How to avoid:** Use `pluginManagement.plugins{}` in `settings.gradle.kts` instead (Pattern 2), never the
subproject/root `build.gradle.kts` `plugins{}` block, for anything that needs to vary by property.
**Warning signs:** Any attempt to write `id("...") version (findProperty("x") as String? ?: "...")` inside a
`plugins{}` block in a `build.gradle.kts` file.

### Pitfall 2: Assuming the version catalog TOML is reachable from `settings.gradle.kts`'s `pluginManagement`
**What goes wrong:** A `libs.versions.kotlin` (or equivalent typesafe accessor) reference inside
`pluginManagement` either fails to compile (accessor doesn't exist yet at that scope) or silently resolves
against a different, empty catalog.
**Why it happens:** Officially documented "chicken-and-egg" ordering: `pluginManagement` runs before the
`dependencyResolutionManagement`/catalog machinery is set up, because settings plugins applied via
`pluginManagement` may themselves contribute to catalogs.
**How to avoid:** Keep the default for any property consumed by `pluginManagement` in `gradle.properties`
(plain key=value, always readable), not in `libs.versions.toml`.
**Warning signs:** Any reference to `libs.*` inside the `pluginManagement{}` block.

### Pitfall 3: kctfork (`dev.zacsweers.kctfork:core`, pinned `0.13.0` in this repo) is not independently
Kotlin-version-flexible
**What goes wrong:** kctfork's own README states plainly that it "can only support one `kotlin-compiler-embeddable`
version at a time," and that any project dependency directly on `kotlin-compiler`/`kotlin-compiler-embeddable`
must match the version kctfork itself was built against, or there is a transitive dependency conflict.
**Why it happens:** kctfork wraps internal, unstable Kotlin compiler APIs directly; it is not forward/backward
compatible across arbitrary Kotlin releases the way a stable public API would be.
**How to avoid:** Making `kotlin-compiler`'s version a free-form Gradle property does **not** mean any Kotlin
version can actually be selected and still have the `kctfork`-driven acceptance tests pass — the practical range
is bounded by whatever Kotlin version `kctfork:0.13.0` itself supports. This should be documented explicitly
(e.g. a comment near the new property, or in the CI guard) as a known ceiling, not silently discovered later as a
test failure.
**Warning signs:** `testImplementation(libs.kotlin.compiler)`/kctfork-based acceptance tests failing with
classpath/`NoSuchMethodError`/internal-API-shape errors immediately after bumping `kotlinVersion`.
**Confidence:** MEDIUM — verified via kctfork's own README wording (WebSearch, not independently cross-checked
against a second source); recommend re-confirming kctfork 0.13.0's exact supported Kotlin version range from its
GitHub release notes during planning/execution if this becomes load-bearing.

### Pitfall 4: The `-PscalaTestVersion` CI "resolution assertion" step needs a Kotlin-equivalent, and needs to
target the right classpath
**What goes wrong:** `ci.yml` already has a step — "Assert the requested Scala 3 version is actually resolved" —
that greps `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=X` output.
If a Kotlin-version property is added without an equivalent assertion, a typo'd or silently-ignored property
(e.g. because a value was still hardcoded somewhere Pattern 1 missed) would pass CI without actually changing
anything.
**How to avoid:** Add the same style of assertion for whichever Gradle configuration ends up carrying the
Kotlin-compiler dependency (likely `:kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` or
a dedicated configuration mirroring `scalaOracle`), plus — since the plugin **version** itself can't be grepped
out of a dependency report the same way — a check that a real build actually picked up the overridden plugin
version (e.g. `./gradlew :kettle-model:dependencies --configuration compileClasspath -PkotlinVersion=X | grep
"kotlin-stdlib:X"`, since the KGP-jvm plugin pulls in a matching `kotlin-stdlib`).

## Code Examples

### Existing pattern to replicate (real code, `kettle-compiler-plugin/build.gradle.kts`)
```kotlin
// Source: this repo, kettle-compiler-plugin/build.gradle.kts:20,42-43
val scalaTestVersion: String = (findProperty("scalaTestVersion") as String?) ?: libs.versions.scala3Latest.get()
// ...
add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
```

### Gradle-documented pattern for the one new mechanism needed (plugin version via property)
```kotlin
// Source: Gradle official docs, plugins_intermediate.html, "Manage plugin versions via properties"
// (Context7 /websites/gradle_current_userguide)
pluginManagement {
  val helloPluginVersion = providers.gradleProperty("helloPluginVersion").get()
  plugins {
    id("com.example.hello") version "${helloPluginVersion}"
  }
}
```

### GitHub Actions dynamic matrix (standard capability, for CI matrix generation)
```yaml
# Generator job
jobs:
  setup:
    runs-on: ubuntu-latest
    outputs:
      matrix: ${{ steps.gen.outputs.matrix }}
    steps:
      - uses: actions/checkout@v4
      - id: gen
        run: |
          LTS=$(grep '^kettleScalaLts=' gradle.properties | cut -d= -f2)
          LATEST=$(grep '^kettleScalaLatest=' gradle.properties | cut -d= -f2)
          echo "matrix=[\"$LTS\",\"$LATEST\"]" >> "$GITHUB_OUTPUT"
  build:
    needs: setup
    strategy:
      matrix:
        scala3-version: ${{ fromJson(needs.setup.outputs.matrix) }}
    # ...existing steps unchanged...
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Kotlin/Scala versions hardcoded per-file (`kotlin = "2.4.0"` catalog entry consumed unconditionally; CI matrix literal in YAML) | Gradle property-driven, with `gradle.properties` as the new cross-scope (settings + project) source of truth | This phase | New Scala/Kotlin releases can be picked up via `-P` flag or a one-line `gradle.properties` edit, no `.kts`/`.yml` source edits, except for `pluginManagement`'s literal-default fallback string, which stays a small, intentional duplication |

**Deprecated/outdated:**
- Nothing in the existing stack is deprecated; this phase is additive/refactoring, not a library upgrade.

## Open Questions

1. **Does `dependencyResolutionManagement.versionCatalogs.create("libs") { from(files(...)); version(...) }`
   actually allow overriding a version on a *locally-`from(files(...))`-imported* TOML catalog, the same way
   Gradle's docs demonstrate for a *published, remote* catalog?**
   - What we know: Gradle's official docs demonstrate `version(...)` overrides after `from("com.mycompany:catalog:1.0")`
     (a remote/published catalog) and after `from(files("gradle/distribution.versions.toml"))` (a local file, in a
     different "inject shared versions" example) — both use the same `VersionCatalogBuilder` API, so the override
     mechanism is very likely to work identically for the local-file case actually in use in this repo
     (`gradle/libs.versions.toml`).
   - What's unclear: No example in the fetched docs shows both `from(files(...))` AND a subsequent `version(...)`
     override on the *same* builder in one snippet.
   - Recommendation: This is a secondary path (Pattern 2's `gradle.properties`-based approach avoids needing it
     entirely for the plugin version). Only worth testing directly if planning decides to keep
     `libs.versions.toml` as the sole source of truth rather than introducing `gradle.properties` entries — a
     five-minute experiment (`./gradlew -PkotlinVersion=X :kettle-model:dependencies` against a scratch override)
     would resolve it definitively before committing to that design.

2. **What (if anything) should happen to the EXT-02 SIP-54 floor once versions are configurable?**
   - What we know (STATE.md ~826-855, full detail read): Phase 6 measured that SIP-54 multi-source extension
     resolution landed in Scala 3.4.0 and is absent on the 3.3.x LTS line entirely (confirmed via dotty git
     history, never backported). The RESOLVED decision (2026-08-26) was to keep the 3.3.8 LTS floor and scope
     `EXT-02`'s ambiguity-free-resolution assertion to the `3.8.4`/"Next" leg only, explicitly deferring "general
     configurability... including symbolic `3.LTS`/`3.NEXT` channel aliases, which would let this gap resolve
     itself automatically once `3.LTS` naturally advances past 3.4.0" to this phase.
   - What's unclear: Given this research's negative finding on `3.LTS`/`3.NEXT` as literal resolvable strings,
     "track the LTS channel forward automatically" cannot be implemented as a version-string trick. The
     underlying want (stop hand-rolling a floor bump when Scala eventually ships an LTS line ≥ 3.4) is still
     achievable, just not via symbolic channel aliases.
   - Recommendation: With versions now Gradle-property-driven (this phase's core deliverable), "tracking the LTS
     channel forward" reduces to: whenever a human/maintainer bumps the `scala3Lts` default property to a new
     concrete number (e.g. when Scala's next LTS ships, per `RELEASES.md`, "The next Scala 3 LTS release will be
     Scala 3.9"), the property mechanism this phase builds is what makes that a one-line `gradle.properties`
     edit instead of a multi-file hunt — which is exactly what was deferred here. Whether `EXT-02`'s test-scoping
     (3.8.4-leg-only assertion) should also be revisited (e.g., made conditional on whether the *current* LTS
     floor property value is `>= 3.4.0`) is a genuine planning decision — recommend making the
     `ExtensionAmbiguityAcceptanceTest`'s LTS-leg skip an explicit, version-aware `Assumption` check
     (e.g. `assumeTrue(ltsVersionIsAtLeast(3,4))`) rather than a hardcoded "3.3.8 always skips" condition, so a
     future LTS floor bump automatically un-skips it with zero test-code changes — a concrete, testable success
     criterion for whatever plan(s) this phase produces.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 Jupiter `5.14.4` (via `org.junit.jupiter:junit-jupiter`, JUnit Platform `1.14.4`), Gradle TestKit (`gradleTestKit()`) for functional/plugin-behavior tests |
| Config file | None dedicated — `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "*VersionConfig*"` (or whatever class this phase's plans name) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` **and** `-PscalaTestVersion=3.8.4` (both matrix legs — existing project convention, per STATE.md's repeated "both legs" gate pattern), extended with `-PkotlinVersion=<value>` once that property exists |

### Phase Requirements → Test Map
Phase requirement IDs are not yet assigned (TBD during planning, per phase brief). Mapping the three named
**Success Criteria** from the phase description instead, as the closest available proxy:

| Success Criterion | Behavior | Test Type | Automated Command | File Exists? |
|--------------------|----------|-----------|--------------------|--------------|
| SC-1: Scala 3 test-matrix versions configurable via Gradle property, not hardcoded | `-PscalaTestVersion`-equivalent property genuinely changes which `scala3-compiler_3`/`scala3-library_3` gets resolved | integration (Gradle `dependencies` report assertion, mirrors existing CI step) | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=<X> \| grep -q 'scala3-compiler_3:<X>'` | ✅ pattern exists (`ci.yml`); ❌ Wave 0 — needs a matching assertion for whatever new/renamed property this phase settles on |
| SC-2: Kotlin compiler version configurable via Gradle property, not hardcoded | Overriding the property genuinely changes the resolved `kotlin-compiler`/KGP plugin version Kettle builds/tests against | integration (Gradle `dependencies` report assertion + a real GradleRunner-driven fixture build, mirroring `KettleGradlePluginFunctionalTest`) | `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath -PkotlinVersion=<X> \| grep -q 'kotlin-compiler:<X>'` | ❌ Wave 0 — no existing test asserts this; new test needed |
| SC-3: EXT-02 SIP-54 floor decision revisited given configurability | Whatever concrete change (if any) planning decides for `ExtensionAmbiguityAcceptanceTest`'s LTS-leg skip condition | unit/integration (existing test class, modified assumption) | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAmbiguityAcceptanceTest*" -PscalaTestVersion=3.3.8` | ✅ `ExtensionAmbiguityAcceptanceTest` exists (Phase 6, `kettle-compiler-plugin`) — only the skip-condition logic is in scope, not a new file |

### Sampling Rate
- **Per task commit:** targeted module test (`./gradlew :kettle-<module>:test`) plus a single-value dependency-
  resolution assertion for whichever property was just wired up.
- **Per wave merge:** `./gradlew build --continue -PscalaTestVersion=3.3.8` then `=3.8.4` (both legs) — the
  project's own established full-gate pattern (see STATE.md's repeated "both matrix legs green" gate note); once
  a Kotlin-version property exists, extend this to also pass it explicitly at least once, even if only re-passing
  the current default, to prove the plumbing doesn't silently no-op.
- **Phase gate:** Full suite green on both Scala legs, `checkModelPurity` green, before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] A dependency-resolution assertion test/CI step for the Kotlin-version property (SC-2) — no existing file
  covers this; likely lands as a new CI step (mirroring the existing "Assert the requested Scala 3 version is
  actually resolved" step) rather than a JUnit test, since it's fundamentally a Gradle-resolution-report check.
- [ ] If `pluginManagement`'s plugin-version override is added, a functional test proving the override actually
  takes effect end-to-end (e.g. extend `KettleGradlePluginFunctionalTest`'s existing `GradleRunner` fixture
  pattern, or add a standalone one) — Gradle plugin *version* resolution isn't observable from a unit test, only
  from a real build invocation.
- [ ] No new production/application test infrastructure is needed — this phase's "logic" is entirely build
  configuration, so its tests are Gradle-resolution assertions and CI steps, not new unit-test scaffolding.

## Sources

### Primary (HIGH confidence)
- Context7 `/websites/gradle_current_userguide` — `plugins_intermediate.html` topics: "Configure Plugin Resolution
  Strategy", "Manage plugin versions via properties", "Plugins block syntax constraints"; `version_catalogs.html`
  topics: "Define Shared Versions in TOML", "Declaring version catalogs programmatically", "Overwrite versions in
  an imported catalog", and the explicit statement "plugins declared in a version catalog cannot be used within
  settings files or settings plugins"
- This repo, read directly: `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts` (root),
  `kettle-{model,mapper,tasty-emitter,testkit,compiler-plugin,gradle-plugin}/build.gradle.kts`,
  `.github/workflows/ci.yml`, `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt`,
  `.planning/STATE.md` (EXT-02/SIP-54 history, lines ~826-855), `.planning/research/ARCHITECTURE.md`
  (Anti-Pattern 3: Gradle-plugin/compiler-plugin classloader boundary)
- https://www.scala-lang.org/download/ (fetched directly) — confirms `3.LTS`/`3.NEXT` are named tracks with
  concrete current numbers (3.3.8 / 3.8.4), never shown as literal version-coordinate syntax
- https://github.com/scala/scala3/blob/main/project/RELEASES.md (fetched directly) — confirms the two-track
  release model conceptually, no symbolic-version-string syntax shown; also the source for "next Scala 3 LTS
  release will be Scala 3.9"

### Secondary (MEDIUM confidence)
- https://scala-cli.virtuslab.org/docs/guides/introduction/using-directives/ (fetched directly) — confirms
  scala-cli's `using scala` directive supports `2.nightly`/`3.nightly` symbolic strings but shows no `LTS`/`NEXT`
  example; used as the strongest available "if any tool supports this, it'd be this one" check
- WebSearch on kctfork's own README/GitHub — "the library can only support one kotlin-compiler-embeddable version
  at a time" (Pitfall 3); not independently cross-checked against a second primary source

### Tertiary (LOW confidence)
- WebSearch results on GitHub Actions dynamic-matrix pattern (generator job + `fromJson(needs.*.outputs.*)`) —
  treated as HIGH confidence in practice since this is a long-standing, widely-documented GitHub Actions
  capability, but not verified against GitHub's own current docs via Context7/WebFetch in this research pass;
  recommend a quick sanity-check against `docs.github.com` during planning if this becomes a plan task.

## Metadata

**Confidence breakdown:**
- Standard stack / mechanics: HIGH — verified directly against this repo's real build files and official Gradle
  docs via Context7, not assumed from training data
- Scala `3.LTS`/`3.NEXT` negative finding: MEDIUM-HIGH — thorough multi-source check with no positive evidence
  found anywhere, but a negative claim always carries residual risk of an undiscovered corner case
- CI matrix dynamic-generation recommendation: MEDIUM — mechanically standard GitHub Actions capability, but not
  Context7/official-doc-verified in this pass (WebSearch only)
- Pitfall 3 (kctfork version ceiling): MEDIUM — single-source (WebSearch of kctfork's own README wording), not
  cross-verified against a second source or the actual 0.13.0 release notes

**Research date:** 2026-08-28
**Valid until:** 30 days (stable Gradle/Scala-toolchain mechanics; re-verify sooner if Scala or Gradle ships a
major version-catalog or plugin-resolution feature change in the interim)
