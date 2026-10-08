# Stack Research

**Domain:** CI test-matrix tooling (Gradle + GitHub Actions) for a Kotlin-compiler-plugin project
**Researched:** 2026-10-08
**Confidence:** MEDIUM-HIGH (version numbers HIGH via official sources; kctfork-per-leg requirement MEDIUM —
reasoned from kctfork's own changelog, not yet measured against a live Kettle build)

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Kotlin (line 1) | **1.9.25** | Oldest matrix leg | Final patch of the 1.9.x line (released 2024-07-19, confirmed via `kotlinlang.org/docs/releases.html`); already the exact version used by v1.2's consumer-path version-skew slice — reuse it rather than introduce a fourth, never-before-used patch |
| Kotlin (line 2) | **2.0.21** | Middle matrix leg | Final patch of the 2.0.x line (released 2024-10-10, confirmed via official release list); next line is 2.1.0, out of scope. 2.0.21 is also the exact version kctfork 0.6.0 was built/tested against — picking it (not 2.0.0 or 2.0.10) gets you the best-tested kctfork pairing for free |
| Kotlin (line 3) | **2.4.20** | Current/newest matrix leg | Latest STABLE Kotlin release as of 2026-10-08 (released 2026-09-07; verified via `github.com/JetBrains/kotlin/releases` — a `2.4.21-RC` and `2.5.0-Beta1` exist but are pre-release). Current `gradle.properties` pin is **2.4.0**, which is now two patches behind — bump it as part of this milestone, not left stale just because it still technically parses as "2.4.x" |
| `dev.zacsweers.kctfork:core` — **per-leg, not shared** | `0.4.1` (1.9.25 leg), `0.6.0` (2.0.21 leg), `0.14.0` (2.4.20 leg) | In-process compiler driver for `kettle-compiler-plugin`'s acceptance tests (the suite that actually exercises `IrGenerationExtension`/`CompilerPluginRegistrar` against a live `kotlinc`) | **This is the single biggest stack change the matrix needs and the thing most likely to be missed.** kctfork is not a thin version-agnostic shim — each kctfork release is built and tested against ONE specific Kotlin compiler version, and its own changelog records a hard compatibility cliff: kctfork **0.10.0** (2025-10-05) "**removed support for Kotlin 1.x, eliminating legacy compiler APIs like `ComponentRegistrar`**." The current repo pin, kctfork `0.13.0`, sits well past that cliff and was built against Kotlin 2.4.0 — there is no evidence it can drive a live Kotlin 1.9.25 `kotlinc` at all. Three kctfork releases map cleanly onto the three chosen lines: `0.4.1` (built against Kotlin `1.9.23`, the last Kotlin-1.x-era kctfork release — a one-patch gap to `1.9.25` that should be tried via classpath override, since 1.9.23→1.9.25 are both bugfix-only releases per Kotlin's own release notes), `0.6.0` (built against Kotlin `2.0.21` — an **exact** match), and `0.14.0` (built against Kotlin `2.4.20` — also an **exact** match, superseding the current `0.13.0`/`2.4.0` pairing). |
| Gradle | (existing, unchanged) | Build tool driving both the Kotlin-version knob and the Scala-version knob | No Gradle version change needed — the existing `providers.gradleProperty`/`-P` override mechanism (`VERSCFG-01/02`) already supports exactly this pattern; the matrix needs new property names, not a new build-tool capability |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin:kotlin-compiler` | matches each line's Kotlin version (`1.9.25`/`2.0.21`/`2.4.20`) | The `@ExperimentalCompilerApi` SPI `kettle-compiler-plugin` implements against, and the compiler kctfork drives in-process | Already the repo's existing `kettleKotlinVersion`-driven dependency (role 2 of the 4 lockstep roles documented in `gradle.properties`) — extend to 3 values, don't replace the mechanism |
| `org.jetbrains.kotlin:kotlin-gradle-plugin-api` | matches each line | SPI `kettle-gradle-plugin` implements against | Same lockstep role (role 3); must move with the other three roles per leg, exactly as `gradle.properties`' own comment already mandates |
| Kotlin Gradle Plugin (`org.jetbrains.kotlin.jvm`) | matches each line | Compiles every Kettle module itself | Role 1 of the lockstep set, declared in `settings.gradle.kts`'s `pluginManagement` block — already reads from the same property this research extends |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `scripts/blanket-gate.sh` | Local, worktree-parallel multi-leg test runner | Currently 2 legs (Scala LTS/latest), each in its own git worktree + isolated `GRADLE_USER_HOME`, run concurrently, one leg's failure cancels the other (deliberate local-fast-feedback divergence from CI's `fail-fast: false`). Extend to a **Kotlin × Scala Cartesian loop** (see Architecture note below) rather than writing a second, parallel script |
| `.github/workflows/ci.yml`'s `matrix` job | Generates the Scala-leg JSON array from `gradle.properties` at CI time (`VERSCFG-03`) | Add a second, identically-shaped job (`kotlin-matrix`) that reads three new `kettleKotlinLine*` properties the same way — do not hand-author a hardcoded 6-entry YAML matrix, which is exactly the "keep in sync" drift this project's own `VERSCFG-03` comment already rejected once for Scala |
| `.github/workflows/ci.yml`'s "Assert no version literal is hardcoded outside gradle.properties" step | Prevents silent version drift | Extend the existing `grep -rnF` offender check to include the three new Kotlin-line properties and the three kctfork-version properties, so the same discipline that already protects `kettleKotlinVersion`/`kettleScalaLtsVersion`/`kettleScalaLatestVersion` protects the new ones too |

## Installation

No new package-manager installs — this is a version-matrix/CI-wiring change, not a new-dependency change. The
only new artifact coordinates are three kctfork releases instead of one, resolved via Gradle's existing
version-catalog + `-P` override mechanism:

```toml
# gradle/libs.versions.toml — illustrative; exact property wiring is a roadmap/phase decision, not this
# research's job to prescribe down to the file diff. The key point: kctfork becomes a per-leg value, not
# a single catalog alias, because it is consumed from settings.gradle.kts-adjacent build logic that already
# reads kettleKotlinVersion-shaped Gradle properties.
# kctfork19 = "0.4.1"   (pairs with kettleKotlinLine19 = "1.9.25")
# kctfork20 = "0.6.0"   (pairs with kettleKotlinLine20 = "2.0.21")
# kctfork24 = "0.14.0"  (pairs with kettleKotlinLine24 = "2.4.20")
```

```properties
# gradle.properties — illustrative property names; mirror the EXISTING kettleScalaLtsVersion/
# kettleScalaLatestVersion naming convention, do not invent a new convention.
# kettleKotlinLine19=1.9.25
# kettleKotlinLine20=2.0.21
# kettleKotlinLine24=2.4.20
```

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|--------------|-------------|--------------------------|
| Per-leg kctfork pin (`0.4.1`/`0.6.0`/`0.14.0`) | Single kctfork version with manual `kotlin-compiler-embeddable` classpath override for all three lines | Only if a single kctfork release is later measured to genuinely drive all three Kotlin compiler versions correctly (untested — do not assume). Given kctfork's own documented 1.x/2.x compatibility cliff at `0.10.0`, this is unlikely to work for the 1.9.25 leg at all, and is the kind of "measured, not assumed" gap this project's own history (v1.2 Phase 19, v2.1's whole `expect`/`actual` milestone) consistently flags as worth spiking before committing |
| Gradle-property-driven CI matrix generation (mirroring `VERSCFG-03`) | Hardcoded 9-entry (3 Kotlin × 3 Scala, or 6-entry if truly 2 Scala legs are kept) YAML `strategy.matrix` literal | Never for this repo — `ci.yml`'s own comments already name-and-reject this exact drift risk for the Scala leg; doing it for Kotlin while keeping Scala generated would be an inconsistent, asymmetric mechanism |
| Extend `scripts/blanket-gate.sh`'s existing worktree-parallel pattern to a 3×2 (or 3×N) loop | A brand-new script/tool for the Kotlin dimension | The existing script already solves "N independent legs, each isolated in its own worktree + `GRADLE_USER_HOME`, concurrent, with cancel-on-first-failure" generically enough to extend — a second script would duplicate all of that logic for no benefit |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|--------------|
| Keeping the current single `kettleKotlinVersion=2.4.0` property and only adding a CI-level override loop around it | The property's own `gradle.properties` comment documents FOUR consumption sites that must move in lockstep (Kotlin Gradle Plugin, `kotlin-compiler`, `kotlin-gradle-plugin-api`, the `KettleSampleProject` `GradleRunner` fixture) — a CI-only override that doesn't also touch the property risks silently testing only 3 of 4 sites per leg | Three concrete, named Gradle properties (one per line), each driving all four existing consumption sites exactly the way `-PkotlinVersion` does today, just parameterized by leg instead of by a single ad hoc CLI flag |
| Reusing kctfork `0.13.0` (the current pin) for the `1.9.25` leg "because it's already in the repo" | Its own changelog states Kotlin 1.x support (`ComponentRegistrar`, the pre-`CompilerPluginRegistrar` SPI family) was removed three releases earlier, at `0.10.0` — there's no stated support claim for driving a 1.9.x compiler at all | kctfork `0.4.1`, the last release kctfork's own changelog associates with a 1.9.x Kotlin compiler |
| Bumping `kettleKotlinVersion`'s default to 2.4.20 only, without touching kctfork's pin | `kettleKotlinVersion` already overrides the live `kotlin-compiler` dependency today via classpath substitution — but kctfork `0.13.0` was built against `2.4.0`, not `2.4.20`; a silent 1-release skew has likely been tolerated via that same override mechanism, worth re-validating, not re-introducing a NEW skew as part of this milestone when an exact-match kctfork release (`0.14.0`) now exists | Bump both together: `kettleKotlinVersion`/line-3 property → `2.4.20` AND kctfork → `0.14.0` in the same change |
| A brand-new "Kotlin matrix" GitHub Actions job hand-written independently of the existing `matrix` job | Produces two different patterns for generating a version matrix from `gradle.properties` in the same workflow file, when one generic pattern already exists and works | Copy `ci.yml`'s existing `matrix` job's `id: gen` step structure (read properties → build a JSON array → `GITHUB_OUTPUT`) for the Kotlin dimension, then let `build`'s `strategy.matrix` take BOTH `scala3-version` and `kotlin-version` axes (Gradle Actions' `matrix:` block already supports multi-axis Cartesian products natively — no custom looping code needed) |

## Stack Patterns by Variant

**If the 1.9.25/kctfork-0.4.1 pairing measures NO-GO (kctfork 0.4.1 cannot load a live 1.9.25 `kotlinc` via
classpath override, only its own bundled 1.9.23):**
- Fall back to pinning that leg at exactly **1.9.23** (kctfork `0.4.1`'s own tested version) instead of 1.9.25
- Because 1.9.23→1.9.24→1.9.25 are documented bugfix-only releases (no stated API changes), so testing
  against 1.9.23 is a defensible, disclosed substitute for "the oldest realistically-consumed 1.9.x line" —
  but this must be a measured, disclosed decision (a CONTEXT.md/VERIFICATION.md note), not a silent swap,
  consistent with this project's own "measured, not assumed" discipline

**If a genuine 3×2 = 6-leg full blanket-gate wall-clock cost (see below) proves intractable in CI's
shared-runner environment:**
- Use GitHub Actions' native multi-axis `strategy.matrix` (3 Kotlin × 2 Scala = 6 parallel jobs, GitHub-hosted
  runners, not self-hosted worktree concurrency) for the CI path, and reserve `scripts/blanket-gate.sh`'s
  worktree-parallel approach for the LOCAL, hand-run milestone-end gate only
- Because CI already gets free job-level parallelism from GitHub's runner pool (as `ci.yml`'s existing 2-leg
  `fail-fast: false` matrix already proves) — there is no need to replicate `blanket-gate.sh`'s own
  worktree-isolation trick in CI, where isolation is already provided by separate VMs per matrix cell

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|------------------|-------|
| kctfork `0.4.1` | Kotlin `1.9.23` (exact, per kctfork's own release notes); `1.9.25` untested but same bugfix-only line | Verify via a real spike before committing this pairing to the roadmap — do not assume the classpath override works just because the existing `-PkotlinVersion` mechanism allows it syntactically |
| kctfork `0.6.0` | Kotlin `2.0.21` (exact) | Best-tested of the three pairings — no override needed at all |
| kctfork `0.14.0` | Kotlin `2.4.20` (exact) | Also exact; also no override needed |
| Kettle's `kettle-compiler-plugin` SPI usage | `CompilerPluginRegistrar` + `IrGenerationExtension` only (confirmed via source: `KettlePluginRegistrar.kt`, `KettleIrGenerationExtension.kt`) — NOT the legacy `ComponentRegistrar`, NOT any `FirExtension`/K2-frontend-analysis API | This is the main reason the K1→K2 frontend rewrite (stable/default since Kotlin 2.0.0) is less dangerous for Kettle than it could be: `IrGenerationExtension.generate` is explicitly documented by JetBrains as remaining the stable backend IR entry point across the K1/K2 frontend split, and the K1-vs-K2-specific compiler-plugin API split JetBrains documents (`custom-compiler-plugins.html`: "new plugins should use the K2 Compiler Plugin API; language versions below 1.9 need the K1 Compiler Plugin API") is a FRONTEND-extension-point concern (FIR analysis plugins), not a backend-IR concern. Kettle sits on the backend side of that split in all three lines. Residual risk is NOT an SPI break but a **behavioral** one: JetBrains' own K2 migration notes state the new FIR frontend fixed "long-standing bugs" that "might break code that accidentally relied on incorrect compiler behavior" upstream of the IR Kettle reads — i.e. the IR *shape* for some construct could differ subtly between the 1.9.x (K1-default) and 2.0.x+ (K2-default) legs even though the extension API itself didn't move. This is exactly the kind of thing the matrix exists to catch, not a reason to skip the 1.9.x leg. |
| `org.scala-lang:tasty-core_3` (`tastyCore`, pinned `3.8.4`) / `ch.epfl.scala:tasty-query_3` (`tastyQuery`, pinned `1.9.0`) | Unaffected by this milestone | Both are Scala-side-only production pins, orthogonal to the Kotlin-version axis; nothing here requires touching them |

## Architecture Note: Extending, Not Replacing, the Existing Matrix Mechanism

The existing Scala-only matrix has three load-bearing pieces this milestone should mirror exactly, not
reinvent:

1. **`gradle.properties` as single source of truth** (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` →
   add `kettleKotlinLine19`/`kettleKotlinLine20`/`kettleKotlinLine24`, or equivalent names — a settings-file
   AND project-file-readable location is required, exactly as the existing comment explains, because
   `settings.gradle.kts`'s `pluginManagement` block needs `providers.gradleProperty` access that a version
   catalog cannot provide).
2. **`ci.yml`'s `matrix` job pattern** (read properties → emit a JSON array → `GITHUB_OUTPUT`) — add a
   second such job for the Kotlin dimension, then let the `build` job's `strategy.matrix` take both axes
   (GitHub Actions computes the full Cartesian product automatically when a matrix block has two array keys
   — no custom cross-product code needed).
3. **`scripts/blanket-gate.sh`'s worktree-per-leg isolation** — generalize from a fixed `lts`/`latest` pair
   to a loop over `N` legs (`3 Kotlin × 2 Scala = 6`), each still getting its own git worktree + isolated
   `GRADLE_USER_HOME`, still launched concurrently, still polling via the existing `.status` file convention.
   The `KETTLE_GATE_MAX_WORKERS` env var already exists specifically to let per-leg Gradle worker counts
   shrink as leg count grows — reuse it rather than inventing a new throttle.

The one **genuinely new** mechanism this milestone needs beyond "mirror the Scala pattern" is the
**per-Kotlin-line kctfork pin** above — Scala's own matrix has no analogous problem because `tastyQuery`
(the Scala-side library with a similar "must track the newest matrix leg" constraint, per Phase 35-02) is a
single shared pin across both Scala legs, not a per-leg pin. kctfork is different because its own upstream
compatibility promise is narrower (one Kotlin compiler generation per kctfork release, with a documented
hard 1.x/2.x cliff) than tasty-query's (which tracks "the newest TASTY format version," a monotonic,
backward-compatible contract). Plan for THREE kctfork coordinates, not one.

## Realistic CI Wall-Clock Cost of the Full 3×2 = 6-Leg Matrix

No direct measurement exists yet (this milestone hasn't started), so this is a reasoned estimate from the
project's own existing 2-leg numbers, not a new measurement — flag accordingly:

- The existing 2-leg (Scala-only) `ci.yml` `build` job already runs, per leg: a full `./gradlew build
  --continue`, plus two real scala-cli showcase builds (`feature-showcase`, `arrow-showcase`), each
  publishing 5 modules to a local Ivy/Maven test repo first. `blanket-gate.sh`'s own doc comments describe
  the equivalent local gate as "8 literal `./gradlew` module commands... copy-pasted out of a plan document"
  historically, consolidated to one root `check` per leg (Phase 44, `SPEED-01/02`) — i.e. this project has
  already measured and cut its 2-leg cost once.
- GitHub Actions' native `strategy.matrix` parallelizes across *separate runner VMs*, so going from 2 legs to
  6 legs does not multiply wall-clock time 3× on GitHub-hosted infra **as long as the account's concurrent-job
  quota has room for 6 simultaneous jobs** (free/standard tiers commonly cap concurrent jobs well above 6, but
  this should be confirmed against the actual GitHub plan/org settings, not assumed) — the wall-clock cost of
  the SLOWEST single leg becomes the new total, not the sum of all six.
  Confidence: LOW-MEDIUM (GitHub's own concurrency-limit documentation is account-tier-specific and wasn't
  checked here).
- The 1.9.25 leg should be **faster** than the 2.4.20 leg per-invocation (K1 frontend is widely reported as
  having lower compile-time overhead than K2 in small-to-medium modules, though K2 claims better overall
  throughput on large codebases) — this is a training-data-level claim, LOW confidence, worth a real
  measurement rather than assuming either direction once the matrix exists.
- The genuinely new risk is **not per-leg wall-clock** but **total job count against the free-tier/org
  concurrent-job ceiling**: 6 legs is 3× today's job count, and `ci.yml` also runs 2 separate scala-cli
  showcase builds per leg today — if those carry over per Kotlin line too, that's 6 legs × (1 full build + 2
  showcase builds) = 18 total steps-groups, not 6. Recommend scoping the showcase-build steps to run on ONE
  representative Kotlin line only (e.g. the 2.4.20/current-pin leg) rather than all three, since those
  showcases exercise real published-library consumption (Arrow, feature-showcase) and are not specifically
  about compiler-version skew — this is a roadmap/phase scoping decision, not something this research should
  force, but it's the concrete lever to keep the matrix tractable if 6 full legs proves too slow or too
  quota-hungry.

## Sources

- `kotlinlang.org/docs/releases.html` (official Kotlin release history) — confirmed 1.9.x line ends at
  `1.9.25` (2024-07-19) and 2.0.x line ends at `2.0.21` (2024-10-10). HIGH confidence.
- `github.com/JetBrains/kotlin/releases` — confirmed `2.4.20` (2026-09-07) is the latest STABLE Kotlin
  release as of 2026-10-08 (`2.4.21-RC`/`2.5.0-Beta1` exist but are pre-release). HIGH confidence.
- `github.com/zacsweers/kotlin-compile-testing` CHANGELOG — confirmed kctfork `0.4.1` (2024-03-25, Kotlin
  `1.9.23`, final Kotlin-1.x-era release), `0.6.0` (2024-11-11, Kotlin `2.0.21`), `0.10.0` (2025-10-05,
  "Remove support for Kotlin 1.x... Only Kotlin 2.x is supported now," eliminating `ComponentRegistrar`),
  `0.14.0` (2026-09-15, Kotlin `2.4.20`). MEDIUM-HIGH confidence (WebFetch-summarized changelog content, not
  a byte-level diff of the CHANGELOG.md — worth a direct read before committing the exact kctfork coordinates
  to a roadmap phase).
- `kotlinlang.org/docs/whatsnew20.html` + `kotl.in/k2-kotlin-2-0` (JetBrains K2-stable announcement) —
  confirmed `IrGenerationExtension::generate` remains the documented stable backend IR entry point across the
  K1/K2 frontend split, and that the K1-vs-K2 Compiler Plugin API split documented at
  `kotlinlang.org/docs/custom-compiler-plugins.html` applies to frontend (FIR) plugin authors, not backend-IR
  plugin authors. MEDIUM confidence (reasoned from official docs' stated scope, not independently verified by
  compiling Kettle against a live K1 vs. K2 frontend in this research pass).
- Repo inspection (ground truth, not web research): `gradle.properties` (`kettleKotlinVersion`'s 4
  lockstep-consumption-site comment, `kctfork = "0.13.0"` / `kotlinMetadataJvm = "2.4.0"` pins in
  `gradle/libs.versions.toml`), `settings.gradle.kts` (`pluginManagement` Kotlin Gradle Plugin version
  wiring), `scripts/blanket-gate.sh` (existing 2-leg worktree-parallel mechanism), `.github/workflows/ci.yml`
  (existing `VERSCFG-03` generated-matrix pattern, hardcode-guard step), and
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/{KettlePluginRegistrar,
  KettleIrGenerationExtension}.kt` (confirms Kettle implements `CompilerPluginRegistrar` +
  `IrGenerationExtension`, not legacy `ComponentRegistrar` or any FIR/K2-frontend extension). HIGH confidence
  — direct source reads, not inference.

---
*Stack research for: Kettle v2.2 Kotlin Version Matrix*
*Researched: 2026-10-08*
