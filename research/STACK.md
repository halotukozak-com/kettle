# Stack Research

**Domain:** Kotlin compiler version matrix extension (author-side `kctfork`-driven in-process compiler-plugin
test suite) for Kettle v0.18
**Researched:** 2026-11-03
**Confidence:** HIGH for Kotlin version numbers (verified directly against Maven Central `maven-metadata.xml`
and JetBrains/kotlin's own GitHub releases page); MEDIUM-HIGH for kctfork↔Kotlin-line pairing (verified against
`zacsweers/kotlin-compile-testing`'s own GitHub release notes and Maven Central availability, but the exact
embedded-vs-overridable Kotlin patch boundary within a kctfork release is extrapolated from one proven existing
Kettle precedent, not independently re-tested for the four new lines)

## Recommended Stack

### Core Technologies — one row per new/frozen representative line

| Kotlin line | Final-patch pin (verified) | kctfork release to pair it with | Why this kctfork release |
|---|---|---|---|
| `2.1.x` | **`2.1.21`** | `0.7.0` | The only kctfork release in the 2.1 generation — its own release notes say "Update to Kotlin `2.1.0`"; the very next release (`0.8.0`) jumps straight to Kotlin 2.2.0, so `0.7.0` is both the first and last kctfork release that targets the 2.1 line at all. |
| `2.2.x` | **`2.2.21`** | `0.9.0` | `0.8.0` first bumped to Kotlin 2.2.0; `0.9.0`'s own release notes say "Requires Kotlin `2.2.20` or later" — the latest kctfork release still inside the 2.2 generation before `0.10.0` begins preparing for 2.3 (drops Kotlin 1.x/KSP1 support). |
| `2.3.x` | **`2.3.21`** | `0.12.1` | `0.12.0`'s own release notes say "Updates to Kotlin `2.3.0`" (and makes K2 the only supported frontend); `0.12.1` is a same-generation follow-up (kapt classpath fix, KSP2 memory-leak cleanup, no further Kotlin bump) immediately before `0.13.0` jumps to Kotlin 2.4.0 — same "latest-before-next-jump" pattern as the existing `1.9`/`2.0` pins below. |
| `2.4.x` | **`2.4.21`** | `0.14.0` | `0.14.0`'s own release notes say "Updates to Kotlin `2.4.20`" — it is also Kettle's existing, already-proven pin for the (now-superseded) "current line" slot, and remains the newest kctfork release on Maven Central (no release yet targets 2.5.x, consistent with 2.5.0 still being in Beta as of this research). |

**Existing pins, for pattern reference (already shipped, v0.11):** `1.9.25` pairs with kctfork `0.4.1` (whose own
release notes say "Update to Kotlin `1.9.23`" — a later patch than the one kctfork itself bundles); `2.0.21`
pairs with kctfork `0.6.0` (whose own release notes say "Update to Kotlin `2.0.21`" — an exact match). The
`1.9.25`/`0.4.1` pair is the load-bearing precedent for "override kctfork's bundled Kotlin compiler to a later
patch within the same minor line, via Gradle `resolutionStrategy`" — see Pairing Mechanism below.

### Pairing mechanism (reuse unchanged, zero new infrastructure)

Kettle already overrides kctfork's own bundled `org.jetbrains.kotlin:kotlin-compiler*`/
`kotlin-annotation-processing*` coordinate to the exact pinned patch version via a Gradle
`resolutionStrategy.eachDependency` block scoped to each line's own `mainKtNN`/`testKtNN` configurations
(`kettle-compiler-plugin/build.gradle.kts:117-140`). This is exactly how the existing `1.9.25` pin already
works against kctfork `0.4.1` (which itself only declares "Update to Kotlin 1.9.23") — real, already-proven,
not a new mechanism to design. The same block, extended with four more `mainKt2X`/`testKt2X` branches, is all
that's needed to force kctfork `0.7.0`/`0.9.0`/`0.12.1`/`0.14.0` onto `2.1.21`/`2.2.21`/`2.3.21`/`2.4.21`
respectively. `kotlin-stdlib` is deliberately never forced by this block (existing comment, unchanged
rationale) — each line's `kctforkFixtureKtNN` configuration gets its own `kotlin-stdlib`/`kotlin-reflect`
coordinate at the pinned version directly, the same pattern already used for `kctforkFixtureKt19`/
`kctforkFixtureKt20`.

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `dev.zacsweers.kctfork:core` | `0.7.0` | In-process kctfork driver for the `testKt21` task | Only on the new `mainKt21`/`testKt21` configurations |
| `dev.zacsweers.kctfork:core` | `0.9.0` | In-process kctfork driver for the `testKt22` task | Only on the new `mainKt22`/`testKt22` configurations |
| `dev.zacsweers.kctfork:core` | `0.12.1` | In-process kctfork driver for the `testKt23` task | Only on the new `mainKt23`/`testKt23` configurations |
| `dev.zacsweers.kctfork:core` | `0.14.0` | In-process kctfork driver for the new, separately-pinned `testKt24` task | This is the SAME kctfork version Kettle already depends on today for the (now-moved-on) "current line" slot — reused, not newly added, for the frozen 2.4 line |
| `org.jetbrains.kotlin:kotlin-compiler` | `2.1.21`/`2.2.21`/`2.3.21`/`2.4.21` | The real `kotlinc` forced onto each line's `mainKtNN`/`testKtNN` configurations | One per new line, via the existing `resolutionStrategy` override mechanism |
| `org.jetbrains.kotlin:kotlin-stdlib` / `kotlin-reflect` | same four versions | Each line's `kctforkFixtureKtNN` compile classpath | Mirrors `kctforkFixtureKt19`/`kctforkFixtureKt20` exactly |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| Gradle version catalog (`gradle/libs.versions.toml`) | Permanently-frozen per-line kctfork aliases | Add `kctfork-core-kt21 = { module = "dev.zacsweers.kctfork:core", version = "0.7.0" }` etc., alongside the existing `kctfork-core-kt19`/`kctfork-core-kt20` entries — per the catalog's own standing comment, these are "never bumped independently" once set |
| `gradle.properties` | Per-line Kotlin version knobs | Add `kettleKotlinLine21Version=2.1.21`, `kettleKotlinLine22Version=2.2.21`, `kettleKotlinLine23Version=2.3.21`, `kettleKotlinLine24Version=2.4.21`, mirroring the existing `kettleKotlinLine19Version`/`kettleKotlinLine20Version` keys exactly |

## Installation

```kotlin
// gradle/libs.versions.toml — new aliases alongside the existing kt19/kt20 ones
kctfork-core-kt21 = { module = "dev.zacsweers.kctfork:core", version = "0.7.0" }
kctfork-core-kt22 = { module = "dev.zacsweers.kctfork:core", version = "0.9.0" }
kctfork-core-kt23 = { module = "dev.zacsweers.kctfork:core", version = "0.12.1" }
kctfork-core-kt24 = { module = "dev.zacsweers.kctfork:core", version = "0.14.0" }
```

```properties
# gradle.properties — new line pins alongside kettleKotlinLine19Version/kettleKotlinLine20Version
kettleKotlinLine21Version=2.1.21
kettleKotlinLine22Version=2.2.21
kettleKotlinLine23Version=2.3.21
kettleKotlinLine24Version=2.4.21
```

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| kctfork `0.7.0` for the 2.1 line | A hypothetical later kctfork release force-overridden across the 2.1→2.2 compiler-API boundary | Never for this milestone — the project's own documented "hard compatibility cliff" finding (K1-vs-K2 and removed-option API breaks between kctfork generations) means crossing a kctfork generation boundary is exactly the failure mode the per-line pinning exists to avoid. Stay inside the generation that explicitly targets the line. |
| Patch-level override via `resolutionStrategy` | Waiting for a kctfork release that exactly matches each final patch (`2.1.21`/`2.2.21`/`2.3.21`) | Only if the patch-level override is measured to fail for one of these four lines during the milestone's own spike phase — no evidence of that from research; the existing `1.9.25`/kctfork-`0.4.1` pin is real, shipped proof the override already works across a two-patch gap (`1.9.23`→`1.9.25`) |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| kctfork `0.10.0`/`0.10.1`/`0.11.0`/`0.11.1` as the "official" 2.3.x pairing | Their own release notes are ambiguous about whether the embedded Kotlin compiler had actually moved to 2.3.0 yet (`0.10.1`/`0.11.0` still reference `KSP 2.2.20-2.0.4`/`KSP 2.3.0` without an explicit compiler-bump statement) — `0.12.0` is the first release whose own notes unambiguously state "Updates to Kotlin 2.3.0" | `0.12.1` (the latest same-generation release before `0.13.0`'s jump to Kotlin 2.4.0) |
| Assuming a newer kctfork version always means newer Kotlin support | Explicitly false here: kctfork `0.14.0` (the newest release on Maven Central as of this research) targets Kotlin `2.4.20`, NOT the `2.5.0-Beta2` Kettle's own build now uses for the "current line" — no kctfork release yet targets 2.5.x at all | Nothing to substitute — this is a real, already-existing gap in the "current line" slot's own pairing (see Gaps below), separate from and not fixed by this milestone's 2.1-2.4 work |
| `2.4.20` as the 2.4.x representative pin | Stale — `2.4.21` (a full, non-prerelease release, 2026-10-08, confirmed via JetBrains/kotlin's own GitHub releases page, marked "Latest" among 2.4.x tags) superseded it before this milestone started; `docs/PROJECT.md`/`gradle.properties` already note `2.4.20` as the pre-this-session reference that needs correcting | `2.4.21` |

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `dev.zacsweers.kctfork:core:0.7.0` | `org.jetbrains.kotlin:kotlin-compiler:2.1.21` (forced) | Same generation as kctfork's own bundled `2.1.0`; override spans 2 patches, same shape as the proven `1.9.23`→`1.9.25` precedent |
| `dev.zacsweers.kctfork:core:0.9.0` | `org.jetbrains.kotlin:kotlin-compiler:2.2.21` (forced) | kctfork's own release notes already say "2.2.20 or later", so this override is the smallest patch-distance of the four new pairs |
| `dev.zacsweers.kctfork:core:0.12.1` | `org.jetbrains.kotlin:kotlin-compiler:2.3.21` (forced) | Override spans from kctfork's own bundled `2.3.0` to `2.3.21` (3 patches) |
| `dev.zacsweers.kctfork:core:0.14.0` | `org.jetbrains.kotlin:kotlin-compiler:2.4.21` (forced) | Override spans from kctfork's own bundled `2.4.20` to `2.4.21` (1 patch) — smallest absolute version string distance, but note this is the SAME kctfork release Kettle's "current line" slot used before this session bumped `kettleKotlinVersion` to `2.5.0-Beta2`, so it is already proven at `2.4.20` exactly in this repository's own CI history |

## Gaps to Address (flagged per milestone's quality gate — none forced)

- **No usable kctfork pairing exists for Kotlin 2.5.x at all, as of this research (2026-11-03).** This is
  outside the four lines this milestone targets (2.1/2.2/2.3/2.4), but it is directly adjacent and worth
  surfacing: Kettle's own `kettleKotlinVersion` (the "current line") is already `2.5.0-Beta2`
  (`gradle.properties`), while the newest kctfork release on Maven Central (`0.14.0`) still only declares
  "Updates to Kotlin 2.4.20." No kctfork release targeting 2.5.x was found on Maven Central or in
  `zacsweers/kotlin-compile-testing`'s GitHub releases. Until a `0.15.0`+ kctfork release ships for 2.5.x
  (or Kotlin 2.5.0 goes stable and a kctfork release follows), the "current line" author-side suite is
  running a `2.5.0-Beta2` compiler-plugin SPI surface against a kctfork build whose own documented target is
  one line behind it — a real, pre-existing mismatch this research found but which this milestone's own scope
  (freezing 2.1.x-2.4.x) does not require fixing. Flagging for the roadmap to decide whether it needs its own
  phase or an explicit out-of-scope note.
- **No gap found among the four in-scope lines.** Contrary to the milestone's own framing (which anticipated
  a possible "no usable kctfork pairing" line), every one of 2.1.x/2.2.x/2.3.x/2.4.x has at least one real,
  Maven-Central-published kctfork release that explicitly targets that Kotlin minor line. All four are in
  scope.
- **Patch-level override has only ONE proven precedent (`1.9.23`→`1.9.25`, a 2-patch gap).** The 2.3.x pairing
  proposed here (`0.12.1`'s bundled `2.3.0` → forced `2.3.21`, a 3-patch gap) is the largest override distance
  attempted so far. Recommend the milestone's own first phase include a real measured spike (matching this
  project's standing "measure before designing" discipline) confirming each of the four new overrides actually
  compiles and runs before building exclusion lists on top of them — not assumed to work by analogy alone.

## Sources

- Maven Central `maven-metadata.xml` for `org.jetbrains.kotlin:kotlin-compiler`
  (https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml) — HIGH confidence,
  full real version list fetched directly; confirmed `2.1.21`/`2.2.21`/`2.3.21`/`2.4.21` are each the last
  non-prerelease version published in their minor line, and `2.5.0-Beta2` is the newest overall (matching
  Kettle's own already-bumped `kettleKotlinVersion`, cross-confirming the fetch is current).
- Maven Central `maven-metadata.xml` for `dev.zacsweers.kctfork:core`
  (https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/maven-metadata.xml) — HIGH confidence; confirmed
  `0.14.0` is the newest published release and that `0.7.0`/`0.9.0`/`0.12.1` are all real, published versions.
- `zacsweers/kotlin-compile-testing` GitHub releases page
  (https://github.com/zacsweers/kotlin-compile-testing/releases) — MEDIUM-HIGH confidence (official release
  notes, not a search index); used to read each release's own stated Kotlin-compiler target.
- `JetBrains/kotlin` GitHub releases page (https://github.com/JetBrains/kotlin/releases) — HIGH confidence;
  confirmed `v2.4.21` (2026-10-08) is a full release marked "Latest" among 2.4.x tags, and `v2.5.0-Beta2`
  (2026-10-21) is marked pre-release — directly dating the 2.4.x freeze point this milestone targets.
- `kettle-compiler-plugin/build.gradle.kts:113-140` (this repository) — the existing, already-shipped
  `resolutionStrategy.eachDependency` override mechanism this research's recommendation reuses unchanged.
- `gradle/libs.versions.toml`, `gradle.properties`, `docs/COMPATIBILITY.md` (this repository) — existing
  `1.9.25`/kctfork-`0.4.1` and `2.0.21`/kctfork-`0.6.0` pins, used as the load-bearing precedent for the
  patch-override pattern recommended above.

---
*Stack research for: Kettle v0.18 Kotlin Version Matrix Extension (kctfork pairing for 2.1.x/2.2.x/2.3.x/2.4.x)*
*Researched: 2026-11-03*
