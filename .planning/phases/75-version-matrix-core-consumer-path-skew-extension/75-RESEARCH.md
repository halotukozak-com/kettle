# Phase 75: Version Matrix Core & Consumer-Path Skew Extension - Research

**Researched:** 2026-10-08
**Domain:** Gradle/CI multi-dimension version-matrix wiring (Kotlin x Scala) + Kotlin-source forward-compatibility across Kotlin 1.9.x/2.0.x/2.4.x, for a mature Gradle multi-module Kotlin-to-Scala-3-TASTY compiler project (Kettle)
**Confidence:** MEDIUM-HIGH overall - HIGH on the mechanism/wiring work (gradle.properties/ci.yml/blanket-gate.sh/skewFixture extension, all mirroring proven patterns), MEDIUM on the full scope of the Kotlin-source forward-compatibility work, because this research found the real break surface is SIGNIFICANTLY LARGER than Phase 74's verdict measured (see Critical Finding below) and that larger surface is itself only grep-verified, not yet re-compiled

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KOTVER-01 | `gradle.properties` carries 3 named Kotlin-line properties, single-version override still works | Standard Stack + Architecture Pattern 1 - ADD two new properties, do not rename `kettleKotlinVersion` |
| KOTVER-02 | Kotlin pin bumped to current verified latest stable patch | Confirmed 2.4.20 (2026-09-07) is still current as of 2026-10-08, re-verified via WebSearch this session - see Sources. Critical sequencing risk documented in Pitfall 1 |
| KOTVER-03 | CI matrix-generation computes 3x2=6-leg Cartesian product via `include`, extends VERSCFG-01/03 zero-hardcode pattern | Architecture Pattern 1 + Code Examples - mirror `ci.yml`'s existing `matrix` job verbatim |
| KOTVER-04 | Anti-hardcode guard (VERSCFG-03) extended to every new Kotlin-version-list entry | Code Examples - extend the existing `grep` OFFENDERS check |
| KOTVER-05 | Each of 6 legs runs `build --continue` + 2 showcase runs, parameterized by `-PkotlinVersion` AND `-PscalaTestVersion`; NOT `blanket-gate.sh` | Architecture Pattern 1 - this is CI's `build` job, not the hand-run gate script |
| KOTVER-06 | Curated fixture per major construct category (data class, sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) | Don't Hand-Roll section - 5/6 categories already have a reusable `kettle-testkit` fixture; "suspend fn" is the one genuine gap, flagged as Open Question 3 |
| KSKEW-01 | `skewFixture`/`skewFixtureKt19Jar` extended from 2 to 3 real kotlinc versions via existing `JavaExec`, zero kctfork | Code Examples - exact mechanical extension pattern with file/line citations |

**Critical cross-cutting finding (not a named requirement, but blocks KOTVER-05/KOTVER-06's "6 legs genuinely run" premise):** the Kotlin-source forward-compatibility break Phase 74 measured as "2 files in `kettle-util`" is, per this research's direct source inspection, at minimum 3 production modules deep (`kettle-util`, `kettle-mapper`, `kettle-metadata-frontend` for `context(...)`; `kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-testkit` for `$$"..."`) - see Critical Pitfall 1. This is squarely Phase 75's own scope per the ROADMAP's "Phase 74 finding" paragraph (module-graph Kotlin-source issues, not kctfork/compiler-plugin-IR issues), but the planner needs to size it correctly, not assume Phase 74's 2-file characterization.
</phase_requirements>

## Summary

Phase 75 is two genuinely different-weight pieces of work wearing one phase name. The **matrix-mechanism half** (KOTVER-01/03/04/05 and KSKEW-01) is low-risk, mechanical, and has a proven pattern to copy verbatim: `gradle.properties` already carries this exact "named key + `-P` override" shape for the Scala dimension (`kettleScalaLtsVersion`/`kettleScalaLatestVersion`), `ci.yml`'s `matrix` job already generates a JSON array from `gradle.properties` for GitHub Actions' native multi-axis Cartesian product, and `kettle-testkit`'s `skewFixtureKt19Jar` task is a complete, working template for a third `JavaExec`-driven kotlinc invocation. None of this needs new Gradle capability or new design - it needs the Scala-dimension pattern copy-pasted and re-parameterized for Kotlin, which this project has already done once successfully (this IS the second time, not the first).

The **Kotlin-source forward-compatibility half** (the ROADMAP's own "Phase 74 finding" paragraph, which names `kettle-util`/`kettle-model`-test/`kettle-testkit` as needing "per-leg source variants or module exclusion") is where this research found a materially different, larger picture than Phase 74 measured. Phase 74's own census could only see as far as the FIRST failure in the dependency graph - `kettle-util`'s `context(...)` syntax error blocked `compileKotlin` before Gradle ever reached `kettle-mapper`, `kettle-tasty-emitter`, or `kettle-metadata-frontend`, so those modules' OWN, INDEPENDENT uses of the same 2.1+/2.2+-only syntax were invisible to that census ("NOT-REACHED" is not "clean"). Direct source inspection in this research pass (`grep -rn "context("` / `grep -rn '\$\$"'` across the whole repo, filtering out comments and false positives) found: `kettle-mapper/KotlinToScala3Mapper.kt` independently declares and uses `context(...)` 19 times as its own internal source-location-threading idiom; `kettle-metadata-frontend` independently declares `context(location: KSourceLocation, scope: TypeParameterScope)` across 5 production files (`MetadataClassExtractor.kt`, `MetadataModuleExtractor.kt`, `MetadataMemberExtractor.kt`, `MetadataTypeMapper.kt`, `MetadataDiagnostics.kt`) as the SAME idiom, mirrored independently; and `$$"..."` multi-dollar interpolation is used in PRODUCTION code (not just tests) in `kettle-mapper` (`CaseClassSynthesis.kt`, `EnumSynthesis.kt`, `KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`) and `kettle-tasty-emitter` (`RuntimeBackingSpec.kt`'s actual Scala-operator-name-mangling table, `DefaultForwarderRuntimeBacking.kt`, `ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt`, `EnumRuntimeBacking.kt`), plus dozens of test files across nearly every module. This means Phase 76's clean separation ("this track touches neither kctfork nor kettle-compiler-plugin's src/main") still holds, but Phase 75's own module-graph-compatibility job is bigger than "fix 2 files in kettle-util" - see Critical Pitfall 1 for the full, concrete breakdown and a recommended fix strategy per construct.

The good news: the two constructs have very different fix costs. The `$$"..."` multi-dollar interpolation break has a clean, mechanical, zero-risk, version-independent fix (rewrite to the long-standing `\$` escape in ordinary strings and `${'$'}` in raw triple-quoted strings - both have worked on every Kotlin version since 1.0), so it needs NO per-version source variant at all. The `context(...)` parameter break has no equally clean drop-in replacement (the pre-2.2 world has no "stable, named context parameter" syntax at all), so the real decision is explicit-parameter-threading rewrite (one implementation, works on all 3 lines, but a real signature-level rewrite across ~7 files) vs. permanent per-Kotlin-major source-variant duplication (the IrModuleExtractor-style Phase-76 approach, but for files updated far more often than a stable compiler-plugin IR-reading seam) - this research recommends the rewrite, with the per-major-variant option documented as the fallback.

**Primary recommendation:** Treat Phase 75 as three sequenced pieces of work, not one: (1) a cheap, mechanical, repo-wide `$$"..."` -> `\$`/`${'$'}` rewrite with a real re-compile to confirm it closes that entire category on 1.9.25/2.0.21 (no source variant needed, ever); (2) a `context(...)`-to-explicit-parameter rewrite scoped to the 3 production modules measured above, ALSO with a real re-compile to confirm no further graph nodes are hiding behind these two; (3) only once (1)+(2) are confirmed clean, build the matrix mechanism (gradle.properties/ci.yml/blanket-gate.sh/skewFixture) around the now-known-compiling module graph. Doing the matrix mechanism BEFORE confirming (1)+(2) risks discovering yet another hidden NOT-REACHED module the same way Phase 74 discovered 3 and this research discovered 2 more behind them.

## Standard Stack

### Core

| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|---------------|
| Kotlin line 1 | `1.9.25` | Oldest matrix leg (final 1.9.x patch) | Already Phase 24's own `skewFixtureKt19Jar` target - reuse, don't introduce a 4th value |
| Kotlin line 2 | `2.0.21` | Middle matrix leg (final 2.0.x patch) | Confirmed via Phase 74's own forced-coordinate measurement; the exact K2-stable-era patch already spiked |
| Kotlin line 3 (current pin) | `2.4.20` | Current/newest matrix leg | **Re-verified this session via WebSearch (2026-10-08): still the latest stable Kotlin release** (JetBrains blog "kotlin-2-4-20-released", Sept 2026); current `gradle.properties` pin is `2.4.0`, two patches behind - bump as part of KOTVER-02 |
| Gradle | unchanged (9.6.1) | Build tool | No version change needed; `-P`/`providers.gradleProperty` mechanism already supports this pattern (VERSCFG-01/02) |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21` | pinned | The REAL second/third kotlinc `JavaExec` invokes for `skewFixtureKt20Jar` (KSKEW-01) | Resolved as a plain Maven coordinate exactly like the existing `kotlin19Compiler` configuration - zero kctfork involvement |
| `org.jetbrains.kotlin:kotlin-stdlib:2.0.21` | pinned | Matching stdlib for the `-no-stdlib -classpath` `K2JVMCompiler` invocation | Same pattern as `kotlin19Stdlib` |

### Version Verification (this session, re-verified per the template's own instruction)

- **Kotlin 2.4.20**: confirmed current stable as of 2026-10-08 via WebSearch against `kotlinlang.org/docs/releases.html` and JetBrains' own blog post "Kotlin 2.4.20 Released" (September 2026). No newer stable release found; `2.4.21-RC`/beyond would be pre-release if they exist. **Do not trust this document past today without re-checking** - KOTVER-02 explicitly requires re-verification at execution time.
- **kctfork 0.14.0 <-> Kotlin 2.4.20**: independently verified this session via a direct `core-0.14.0.pom` fetch from Maven Central (`repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.14.0/core-0.14.0.pom`) - confirms BOTH `kotlin-compiler-embeddable:2.4.20` and `kotlin-stdlib:2.4.20` as exact-match transitive dependencies, byte-level, not changelog-summarized. **This is Phase 76's (KPLUG-01's) pairing to apply, but Phase 75 needs to know about it** - see Critical Pitfall 2 (the "two-knob lockstep" sequencing risk).

### Alternatives Considered

| Recommended | Alternative | Tradeoff |
|---|---|---|
| ADD 2 new `gradle.properties` keys (`kettleKotlinLine19Version`, `kettleKotlinLine20Version`), keep `kettleKotlinVersion` as the existing current/latest-line knob | Rename `kettleKotlinVersion` to a 3-key scheme with a new "current" name | Keeping the existing property name preserves every existing `-PkotlinVersion` call site (CI steps, docs, scripts) unchanged - strictly lower-risk, satisfies KOTVER-01's "single-version override still works for everyday local builds" literally |
| Rewrite `context(...)`/`$$"..."` production usages to version-independent syntax | Per-Kotlin-major source variants (mirroring Phase 76's planned `IrModuleExtractor` approach) | Source variants mean PERMANENT dual-maintenance of `kettle-mapper`'s/`kettle-metadata-frontend`'s most actively-changed files, forever, for every future change - a materially worse ongoing tax than a one-time rewrite, given these modules change far more often than the IR-reading seam Phase 76 is forking |

## Architecture Patterns

### Recommended Sequencing (the one real structural decision this phase needs)

```
Wave A: $$ -> \$/${'$'} rewrite (repo-wide, mechanical)              -- no version gating, ever
Wave B: context(...) -> explicit-parameter rewrite (3 modules)        -- no version gating, ever
Wave C: confirm via a real -PkotlinVersion=1.9.25/2.0.21 compile      -- re-run Phase 74's own 74-02 census
         sweep that NOTHING ELSE is hiding behind A+B                 -- (same command, same worktree pattern)
Wave D: gradle.properties 3-key matrix + ci.yml 2D matrix + anti-     -- now built on a KNOWN-compiling graph
         hardcode guard extension (KOTVER-01/02/03/04)
Wave E: blanket-gate.sh N-leg generalization (mentioned by KOTVER-05  -- explicitly NOT in CI scope per
         only to say it STAYS out of CI scope)                        -- KOTVER-05's own wording
Wave F: skewFixture extended to kt20 (KSKEW-01) + KOTVER-06 fixture   -- independent of A-E, can run in parallel
         curation
```

Waves A-C are NOT currently named as their own requirement in REQUIREMENTS.md - they are the necessary, unavoidable precondition work underneath KOTVER-05's "each of the 6 legs runs" claim and the ROADMAP's own "Phase 74 finding" paragraph for this phase. Flag this explicitly to the user/planner: either fold A-C into Phase 75's plan count honestly (consistent with the project's own 2026-10-08 "don't silently drop scope" decision precedent on Phases 76/77), or treat this research's finding as cause to re-scope Phase 75 in the next `/gsd:discuss-phase`/`/gsd:plan-phase` pass.

### Pattern 1: Gradle-property-driven single-invocation leg selection (existing, proven - KOTVER-01/03/04/05)

**What:** Every cross-cutting version dimension lives in `gradle.properties` as named keys; `-P<name>=<X>` overrides one invocation; CI's `matrix` job reads the properties and emits a JSON array for `strategy.matrix`; nothing is matrixed inside a single `./gradlew` call.

**Example - the exact shape to add to `gradle.properties`** (mirrors the existing `kettleScalaLtsVersion`/`kettleScalaLatestVersion` precedent at lines 19-20):
```properties
# VERSCFG-0X: the Kotlin version matrix. Mirrors VERSCFG-01's Scala pattern exactly - two ADDITIONAL
# named keys for the older matrix legs; kettleKotlinVersion itself remains the single current/latest-line
# knob every existing -PkotlinVersion call site already reads (no rename, no call-site churn).
kettleKotlinLine19Version=1.9.25
kettleKotlinLine20Version=2.0.21
kettleKotlinVersion=2.4.20
```

**Example - `ci.yml`'s existing `matrix` job (lines 15-39), extended with a second, parallel job:**
```yaml
# Source: .github/workflows/ci.yml lines 15-39 (existing Scala job, read in full this session)
kotlin-matrix:
  name: resolve Kotlin matrix
  runs-on: ubuntu-latest
  outputs:
    kotlin-versions: ${{ steps.gen.outputs.kotlin-versions }}
  steps:
    - uses: actions/checkout@v4
    - id: gen
      run: |
        set -euo pipefail
        L19=$(grep -E '^kettleKotlinLine19Version=' gradle.properties | cut -d= -f2)
        L20=$(grep -E '^kettleKotlinLine20Version=' gradle.properties | cut -d= -f2)
        CUR=$(grep -E '^kettleKotlinVersion=' gradle.properties | cut -d= -f2)
        echo "kotlin-versions=[\"$L19\",\"$L20\",\"$CUR\"]" >> "$GITHUB_OUTPUT"
```
Then `build`'s `strategy.matrix` gains a second array key (`kotlin-version: ${{ fromJson(needs.kotlin-matrix.outputs.kotlin-versions) }}`) alongside the existing `scala3-version` key - GitHub Actions computes the full Cartesian product natively, no custom loop needed. Every existing `-PscalaTestVersion=${{ matrix.scala3-version }}` call site in the `build` job (the "Assert resolved" steps, "Build and test", both showcase steps) gains a sibling `-PkotlinVersion=${{ matrix.kotlin-version }}`.

**Example - extending the anti-hardcode guard (KOTVER-04), `ci.yml` lines 70-84, read in full this session:**
```bash
# Add L19/L20 to the existing KOTLIN/LTS/LATEST greps (same OFFENDERS pattern, same exception list)
L19=$(grep -E '^kettleKotlinLine19Version=' gradle.properties | cut -d= -f2)
L20=$(grep -E '^kettleKotlinLine20Version=' gradle.properties | cut -d= -f2)
OFFENDERS=$(grep -rnF -e "$KOTLIN" -e "$LTS" -e "$LATEST" -e "$L19" -e "$L20" ...)
```

### Pattern 2: Direct CLI-compiler JavaExec invocation (existing, proven - KSKEW-01)

**What:** `kettle-testkit/build.gradle.kts` already has a COMPLETE working template at lines 416-483 (`kotlin19Compiler`/`kotlin19Stdlib` configurations, `skewFixtureKt19Classes` `JavaExec` task, `skewFixtureKt19Jar` task). Read in full this session - this is the exact pattern to copy for the `2.0.21` leg.

**Example - the exact new blocks KSKEW-01 needs (mirrors lines 416-483 verbatim, s/19/20/, s/1.9.25/2.0.21/, s/1.9/2.0/ in `-language-version`/`-api-version`):**
```kotlin
// Source: kettle-testkit/build.gradle.kts lines 416-483 (existing kt19 block, read in full this session)
val kotlin20Compiler = configurations.create("kotlin20Compiler") { isCanBeResolved = true; isCanBeConsumed = false }
val kotlin20Stdlib = configurations.create("kotlin20Stdlib") {
    isCanBeResolved = true; isCanBeConsumed = false; isTransitive = false
}
val skewFixtureKt20ClassesDir = layout.buildDirectory.dir("skew-kt20/classes")
val skewFixtureKt20Classes = tasks.register<JavaExec>("skewFixtureKt20Classes") {
    // identical shape to skewFixtureKt19Classes, args: "-language-version","2.0","-api-version","2.0"
}
val skewFixtureKt20Jar = tasks.register<Jar>("skewFixtureKt20Jar") { /* identical shape */ }
```
```kotlin
// dependencies block addition, mirrors line 933-934:
"kotlin20Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21")
"kotlin20Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
```
Then wire `skewFixtureKt20Jar` into `tasks.test`'s `inputs.files(...)` and the `jvmArgumentProviders` `CommandLineArgumentProvider` block (mirrors lines 993/1031/1092-1093 exactly) as `-Dkettle.skewFixture.kt20.jar=...`.

**Consumer tests to extend (both already exist, both are straightforward mirrors, read in full this session):**
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` - add `kt20JarPath`, add `"kt20" to kt20JarPath` into every existing `listOf("kt24" to ..., "kt19" to ...)` iteration, add a `kt20Mv.first() == 2 && kt20Mv[1] == 0` assertion mirroring the existing `kt19Mv` assertion.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` - add `kt20Jar`, add a `proveConsumedOrCleanlySkipped(kt20Jar, "kt20", tmp, listOf("-Werror"))` `@Test`, mirroring the existing `kt19Jar` test at lines 196-201.

### Anti-Pattern to Avoid

**Building the matrix mechanism (Wave D/E above) before confirming the module graph actually compiles on all 3 lines.** This is the EXACT anti-pattern the project's own `.planning/research/ARCHITECTURE.md` (milestone-level research) already named as Anti-Pattern 3, and Phase 74 already paid the cost of skipping it once (discovering 3 breaks it hadn't planned for). This research pass found Phase 74's own census was ITSELF incomplete for the same structural reason (first failure masks everything behind it) - the same anti-pattern, one layer deeper. Don't repeat it a third time: re-run a `compileKotlin compileTestKotlin --continue -PkotlinVersion=X` sweep (mirroring `evidence/74-02-module-graph-lockstep.txt`'s own method) AFTER the context(...)/$$ rewrites, before trusting that the graph is clean.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| A second CI matrix-generation mechanism | A hand-written, Kotlin-specific YAML generator or a custom cross-product script | GitHub Actions' native multi-key `strategy.matrix` (already computes the Cartesian product when `ci.yml`'s `build` job's matrix block has 2 array keys) | Already proven in this exact repo's own `STACK.md`/`ARCHITECTURE.md` passes; zero custom code needed |
| A 6th/7th plain-kotlinc fixture source set for KOTVER-06's construct categories | New `sourceSets.create(...)` blocks for data class/sealed/generics/value class/expect-actual | REUSE existing `kettle-testkit` fixtures: `dataEnumSealedFixture` (data class + sealed + enum), `coreFixture`/`reachFixture` (generics), `reachFixture`'s `InnerAndValue.kt` (value class), `actualTypeAliasFixture`/`actualMonoAliasFixture` (KMP expect/actual) | Confirmed present via direct directory listing this session (`kettle-testkit/src/*Fixture*`) - 5 of 6 KOTVER-06 categories already have a committed, working, plain-kotlinc fixture + consumer-path test. Only "suspend fn" has no plain-kotlinc/metadata-frontend-path fixture today (all existing suspend tests are kctfork-driven, inside `kettle-compiler-plugin`) - see Open Question 3. |
| A workaround/facade for `$$"..."` multi-dollar interpolation (e.g. a per-Kotlin-major string-builder helper) | Any kind of version-conditional string construction | The plain, pre-existing Kotlin escape sequences: `\$` inside ordinary `"..."` strings, `${'$'}` inside raw `"""..."""` strings - BOTH have worked unchanged on every Kotlin release since 1.0, so the fix removes the version-dependency entirely rather than working around it | Confirmed by Kotlin language semantics (string escape rules are not a recent addition); this is a correctness-preserving, zero-functional-change rewrite, not a shim |

**Key insight:** the single biggest risk in this phase is NOT the matrix mechanism (that's a proven copy-paste) - it's under-scoping the Kotlin-source-compatibility work because Phase 74's own measurement could only see as far as the first blocker in each dependency chain. Treat "how many modules actually need a fix" as itself an open, re-measurable question, not a fact already closed by `74-VERDICT.md`.

## Common Pitfalls

### Pitfall 1: Phase 74's "2-file" characterization of the `context(...)`/`$$` breaks is a FLOOR, not the full extent

**What goes wrong:** Planning Phase 75's work as "fix `kettle-util`'s 2 files + `kettle-model`-test + `kettle-testkit`-main's `$$` usage" (the literal ROADMAP wording) and discovering mid-implementation that `kettle-mapper` and `kettle-metadata-frontend` ALSO fail to compile on 1.9.25/2.0.21, for the same reasons, independently.

**Why it happens:** Gradle's dependency-ordered task graph means `kettle-util:compileKotlin` fails FIRST (it's the root of the main-sourceSet graph), so Phase 74's own census recorded every downstream module as `NOT-REACHED` - which Phase 74's own verdict correctly describes as "we don't know," not "these are clean." This research's direct `grep -rn "context("`/`grep -rn '\$\$"'` sweep (filtering real syntax from comments/mentions, verified file-by-file) found:
- `context(...)` PRODUCTION usage, independent of `kettle-util`: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (19 occurrences, both declarations like `context(location: KSourceLocation)` and call-site provisions like `context(decl.location) { ... }`), and FIVE files in `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/`: `MetadataClassExtractor.kt`, `MetadataModuleExtractor.kt`, `MetadataMemberExtractor.kt`, `MetadataTypeMapper.kt` (7 occurrences), `MetadataDiagnostics.kt` - all using 1-2 named context parameters (`context(location: KSourceLocation, scope: TypeParameterScope)`) as the module's own internal source-location/type-scope threading idiom, structurally identical to `kettle-mapper`'s but a SEPARATE, independent implementation.
- `$$"..."` PRODUCTION usage beyond the 2 files Phase 74 named: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/{CaseClassSynthesis,EnumSynthesis,KotlinToScala3Mapper,Scala3TypeMapping}.kt`, and `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/{RuntimeBackingSpec,DefaultForwarderRuntimeBacking,ClassFileEditor,ModuleFacadeRuntimeBacking,EnumRuntimeBacking}.kt` - the last group includes `RuntimeBackingSpec.kt`'s actual Scala-operator-name-mangling table (`'~' to $$"$tilde"`, etc.), genuine production logic, not a test fixture.
- `$$"..."` TEST-only usage is even larger: dozens of occurrences across `kettle-tasty-emitter`'s test suite (`RuntimeBackingSpecTest.kt` alone has ~35), `kettle-compiler-plugin`'s test suite (raw triple-quoted Kotlin-source-fixture strings in `SuspendClassMemberRuntimeRoundTripTest.kt`/`SuspendOverloadRuntimeRoundTripTest.kt`/etc.), `kettle-mapper`-test, `kettle-gradle-plugin`-test.
Confirmed via `kettle-mapper`'s own project dependency on `kettle-util` (`implementation(project(":kettle-util"))`, per `ARCHITECTURE.md`'s already-verified dependency list) and `kettle-metadata-frontend`'s own dependency on `kettle-util` too - both are DOWNSTREAM of `kettle-util` in the graph (so were masked), AND independently use the same syntax themselves (so fixing `kettle-util` alone would not unblock them).

**How to avoid:** Do not scope Phase 75's plans from `74-VERDICT.md`'s module list alone. After any `kettle-util`-level fix/workaround, immediately re-run a real `-PkotlinVersion=1.9.25`/`=2.0.21` `compileKotlin compileTestKotlin --continue` sweep across every module (mirroring `evidence/74-02-module-graph-lockstep.txt`'s own exact method - same flags, same worktree isolation) BEFORE finalizing which modules need the `context(...)`/`$$` fix. Treat the grep findings above as a confirmed FLOOR (every file named above WILL need touching) but not a verified CEILING (there may be modules this grep-only pass still can't see, e.g. anything currently gated behind `kettle-mapper`'s own failure the way `kettle-mapper` was gated behind `kettle-util`'s).

**Warning signs:** Any plan that budgets exactly "2 files" or "3 modules" for this work without a fresh compile-sweep checkpoint between the `kettle-util` fix and the rest.

### Pitfall 2: Bumping `kettleKotlinVersion` to `2.4.20` (KOTVER-02) without ALSO bumping kctfork re-breaks the existing two-knob lockstep invariant

**What goes wrong:** KOTVER-02 is explicitly Phase 75's requirement (bump `kettleKotlinVersion` default to `2.4.20`); kctfork's version-catalog bump to `0.14.0` is explicitly KPLUG-01, Phase 76's requirement. If Phase 75 bumps `kettleKotlinVersion` alone, EVERY default build from that point forward (not just the new matrix legs - the EXISTING, everyday `kettle-compiler-plugin` test suite) compiles its `@ExperimentalCompilerApi` SPI against `kotlin-compiler:2.4.20` while kctfork `0.13.0` still transitively drives an in-process `kotlin-compiler-embeddable:2.4.0` at runtime - reintroducing, on the project's OWN "current" leg, exactly the "two knobs silently drift apart" risk `gradle.properties`' own VERSCFG-02 comment and `ARCHITECTURE.md`'s Anti-Pattern 1 already name as the project's highest-risk coupling.

**Why it happens:** Requirements were split across phases (KOTVER-02 in 75, KPLUG-01 in 76) along a reasonable "matrix infra vs. compiler-plugin multi-version support" boundary, but the SHARED default/current-leg pin doesn't respect that boundary - it's one invariant spanning both phases' nominal scope.

**How to avoid:** Bump `gradle/libs.versions.toml`'s `kctfork` entry to `0.14.0` in the SAME commit/plan that bumps `kettleKotlinVersion` to `2.4.20` within Phase 75 - this is a small, single-line, already-byte-verified-safe change (see Standard Stack's POM verification above), clearly distinct from KPLUG-01's larger "matrix-indexed, per-line" mapping work which still belongs to Phase 76. Verify with `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath -PkotlinVersion=2.4.20 | grep kotlin-compiler-embeddable` resolving to `2.4.20`, mirroring `ci.yml`'s own existing "Assert the requested Kotlin version is actually resolved" step.

**Warning signs:** A Phase 75 plan that edits `gradle.properties`'s `kettleKotlinVersion` value without touching `gradle/libs.versions.toml` in the same plan.

### Pitfall 3: `kettle-gradle-plugin`'s Gradle-9.6.1-API-ceiling is NOT Phase 75's problem, but WILL make the new legs red

**What goes wrong:** Confusing "Phase 75 must fix the 1.9.x/2.0.x legs" with "Phase 75 must make the 1.9.x/2.0.x legs fully green." `kettle-gradle-plugin` cannot compile against Gradle 9.6.1 under KGP 1.9.25/2.0.21 regardless of Kettle's own source (Gradle's own `gradle-api-*.jar` ships `.kotlin_module` metadata newer than those KGP lines' bundled compiler can read) - this is explicitly routed to Phase 77 by the ROADMAP and the 2026-10-08 user decision (investigate a per-leg Gradle-version-pinning workaround there first; only fall back to a disclosed exclusion if none exists).

**How to avoid:** Phase 75's `build --continue` runs on the 1.9.x/2.0.x legs are EXPECTED to still show `kettle-gradle-plugin` red (and, until Phase 76 lands, the whole compiler-plugin/kctfork-driven test suite red/skipped too) - KOTVER-05's own wording is "runs... parameterized by," not "passes." KGATE-01 ("runs green") is explicitly Phase 77's job, gated on Phase 76. Don't let Phase 75 silently try to also fix the Gradle-API ceiling - that's out of this phase's named scope and already has an owner.

**Warning signs:** A Phase 75 plan whose success criteria claim a fully green `build --continue` on the 1.9.x/2.0.x legs.

### Pitfall 4: Raw triple-quoted strings need `${'$'}`, not `\$` - a blind find-and-replace across the `$$"..."` occurrences will break raw-string fixtures

**What goes wrong:** Sed-replacing every `$$"` with a plain `"` and every literal `$` inside with `\$` will silently corrupt the large raw-string (`$$"""..."""`) Kotlin-source-fixture blocks in `kettle-compiler-plugin`'s test suite (`SuspendClassMemberRuntimeRoundTripTest.kt` and siblings have ~10+ such blocks each), because Kotlin's raw strings (`"""..."""`) do NOT process backslash escapes at all - `\$` inside a raw string is two literal characters, not an escape.

**Why it happens:** Multi-dollar interpolation (`$$"""..."""`) was specifically invented for this exact scenario (literal dollar signs inside large raw/triple-quoted blocks, where the pre-2.1 workaround was always `${'$'}`, never `\$`).

**How to avoid:** Any mechanical rewrite script MUST branch on whether the string is `$$"..."` (ordinary, quote-delimited) vs. `$$"""..."""` (raw, triple-quote-delimited) and apply `\$` only to the former, `${'$'}` only to the latter. Confirm with a real compile on `2.4.20` (not just 1.9.25/2.0.21) after the rewrite, since this is also the kind of change that's easy to get subtly wrong in a way that still compiles but changes string CONTENT (e.g., accidentally eating a real `${...}` interpolation).

**Warning signs:** Any rewrite plan that doesn't explicitly distinguish the two string-literal kinds.

## Code Examples

### The exact `$$` -> `\$` rewrite, ordinary strings (zero functional change, verified against Kotlin's own escape-sequence semantics)

```kotlin
// BEFORE (2.1+-only, breaks on 1.9.25/2.0.21):
assertEquals($$"kettle/emitted/Pair$.class", unit.moduleClassPath)
// AFTER (works on every Kotlin version since 1.0):
assertEquals("kettle/emitted/Pair\$.class", unit.moduleClassPath)
```

### The exact `$$` -> `${'$'}` rewrite, raw triple-quoted strings

```kotlin
// BEFORE:
val src = $$"""
    class Foo { val x = Bar${'$'}Baz }  // hypothetical literal-dollar content
"""
// AFTER:
val src = """
    class Foo { val x = Bar${'$'}Baz }
"""
```

### `context(...)` -> explicit parameter, the mechanical shape (kettle-util's `BreakContext`, single context parameter)

```kotlin
// Source: kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt (read in full this session)
// BEFORE:
context(_: BreakContext)
fun assume(pred: Boolean) { ... }
// AFTER (works on every Kotlin version; BreakContext becomes an explicit receiver):
fun BreakContext.assume(pred: Boolean) { ... }
// Call sites inside a `context(BreakContext()) { ... }` block become `with(BreakContext()) { ... }`
// or the block itself becomes an extension lambda (`BreakContext.() -> T` replacing
// `context(BreakContext) () -> T`), since there is exactly ONE context parameter per function here.
```
Note: `kettle-metadata-frontend`'s multi-parameter case (`context(location: KSourceLocation, scope: TypeParameterScope)`) needs TWO values threaded, which an extension-receiver rewrite can't do directly (Kotlin has only one receiver pre-2.2) - that case needs either an explicit two-parameter function signature or a small wrapper data class bundling both, threaded as one ordinary parameter. Budget this as a slightly larger rewrite than `kettle-util`'s single-context-parameter case.

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---|---|---|---|
| Single `kettleKotlinVersion` knob, never matrixed | 3 named Kotlin-line keys + CI 2D matrix | This phase (KOTVER-01/03) | Mirrors the Scala dimension's own, already-proven shape |
| `kctfork 0.13.0` (current pin) | `kctfork 0.14.0` (exact match for `2.4.20`) | Should land alongside KOTVER-02 (Pitfall 2) though nominally a Phase 76 (KPLUG-01) deliverable | Prevents the two-knob lockstep invariant from silently breaking on the "current" leg |
| 2-version `skewFixture`/`skewFixtureKt19Jar` | 3-version, adds `skewFixtureKt20Jar` | This phase (KSKEW-01) | Mechanical extension of a fully proven pattern |

**Deprecated/outdated:** none specific to this phase - everything here is additive to proven patterns, not a migration away from something.

## Open Questions

1. **How large is the TRUE module-graph break surface, beyond this research's grep-only sweep?**
   - What we know: `kettle-util` (2 files), `kettle-mapper` (1 file, `context`), `kettle-mapper`+`kettle-tasty-emitter` (multiple files, `$$`), `kettle-metadata-frontend` (5 files, `context`; 1 file, `$$`) all have REAL, confirmed (via direct source read) occurrences of the version-gated syntax.
   - What's unclear: whether fixing all of these is SUFFICIENT to reach a clean compile on 1.9.25/2.0.21, or whether yet another module is hiding behind this second layer (exactly as this layer was hiding behind `kettle-util`).
   - Recommendation: re-run Phase 74's own `74-02`-style census (full `compileKotlin compileTestKotlin --continue -PkotlinVersion=X` sweep, `evidence/`-style machine-readable output) immediately after the rewrites, before declaring the module-graph-compatibility work done.

2. **Rewrite vs. per-major source variant for `context(...)` - is this Phase 75's call to make, or does it need a `/gsd:discuss-phase` decision first?**
   - What we know: the rewrite is a one-time cost with no ongoing maintenance tax; the source-variant approach matches what Phase 76 is independently doing for `IrModuleExtractor.kt`, but `kettle-mapper`/`kettle-metadata-frontend` are far larger, more frequently-changed files than that IR-reading seam.
   - What's unclear: whether the user/team has a style preference for keeping `context(...)` on the "current" 2.4.x line going forward (which the rewrite would remove entirely, even for 2.4.x) vs. not caring either way.
   - Recommendation: this research recommends the rewrite (removes the dependency entirely, lower long-term cost) but flags it as a real design choice worth a quick confirm, not a foregone conclusion this research can finalize alone.

3. **KOTVER-06's "suspend fn" construct category has no existing plain-kotlinc/metadata-frontend-path fixture today.**
   - What we know: `data class`/`sealed hierarchy`/`generics`/`value class`/`KMP expect-actual` all have an existing, working `kettle-testkit` fixture + consumer-path test (confirmed via directory listing this session). Every existing suspend-fn test lives inside `kettle-compiler-plugin`'s own kctfork-driven suite, which won't run on the 1.9.x/2.0.x legs until Phase 76 lands.
   - What's unclear: whether KOTVER-06 intends "suspend fn" to be covered via a NEW plain-kotlinc testkit fixture (buildable now, consumer-path only) or whether it's acceptable for that one category to stay kctfork-only and therefore effectively deferred to Phase 76/77's leg-completion.
   - Recommendation: flag for the user/planner; if a new fixture is wanted, it's a small, mechanical addition (one more `sourceSets.create(...)` + `Jar` task pair, mirroring the 15+ existing ones in `kettle-testkit/build.gradle.kts`), not a research gap.

## Validation Architecture

### Test Framework

| Property | Value |
|---|---|
| Framework | JUnit 5 (`org.junit.jupiter`, `junit.platform.launcher`), via Gradle's `useJUnitPlatform()` |
| Config file | none dedicated - configured per-module in each `build.gradle.kts`'s `tasks.test { useJUnitPlatform() }` block |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*SkewFixtureHygieneTest*" -PkotlinVersion=<line>` |
| Full suite command | `./gradlew build --continue -PkotlinVersion=<line> -PscalaTestVersion=<leg>` |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| KOTVER-01 | 3 named properties resolve correctly, single override still works | smoke (Gradle property assertion) | `./gradlew -q printResolvedVersions -PkotlinVersion=1.9.25` | ✅ existing `printResolvedVersions` task, extend its output |
| KOTVER-02 | Current pin bumped, kctfork lockstep preserved | smoke | `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath \| grep kotlin-compiler-embeddable:2.4.20` | ✅ mirrors existing `ci.yml` step |
| KOTVER-03/04 | 6-leg Cartesian product generated, anti-hardcode guard extended | integration (CI-only, bash) | the `ci.yml` `kotlin-matrix` job + extended OFFENDERS grep | ❌ Wave D, new |
| KOTVER-05 | Each leg runs `build --continue` + showcases | integration | `./gradlew build --continue -PkotlinVersion=<line> -PscalaTestVersion=<leg>` | ✅ existing `build` job, extend matrix dims |
| KOTVER-06 | Curated fixture per construct category | unit/acceptance, per fixture | `./gradlew :kettle-testkit:test --tests "*<Category>*"` | ✅ 5/6 exist; "suspend fn" ❌ (Open Question 3) |
| KSKEW-01 | 3rd real kotlinc skew leg | unit (hygiene) + acceptance (consumer proof) | `./gradlew :kettle-testkit:test --tests "*SkewFixture*"` | ❌ `kt20` variant, new; `kt19`/`kt24` variants ✅ existing |

### Sampling Rate

- **Per task commit:** targeted `--tests` run for the touched fixture/module
- **Per wave merge:** `./gradlew build --continue -PkotlinVersion=<line>` for the touched line(s)
- **Phase gate:** full 6-leg matrix (once built) green on the mechanism (KOTVER-05's own "runs," not "passes," per Pitfall 3) before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] A re-run of Phase 74's `74-02`-style module-graph compile census (new evidence file), AFTER the `$$`/`context(...)` rewrites, BEFORE the matrix-mechanism waves - this is the single most important gap, see Pitfall 1 and Open Question 1.
- [ ] `skewFixtureKt20Classes`/`skewFixtureKt20Jar` tasks in `kettle-testkit/build.gradle.kts` - do not exist yet, mirror lines 416-483 exactly.
- [ ] A plain-kotlinc "suspend fn" fixture in `kettle-testkit`, if Open Question 3 resolves toward building one.
- [ ] `ci.yml`'s `kotlin-matrix` job - does not exist yet.

## Sources

### Primary (HIGH confidence)

- Direct repo-source reads (this session): `gradle.properties`, `.github/workflows/ci.yml` (full file), `scripts/blanket-gate.sh` (full file), `kettle-testkit/build.gradle.kts` (full file, 1139 lines), `kettle-util/src/main/kotlin/dev/kettle/util/{Nullable,Reason}.kt` (full files), `settings.gradle.kts`, `docs/version-configuration.md`, `gradle/libs.versions.toml`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/{SkewFixtureHygieneTest,consumer/VersionSkewConsumerProofTest}.kt` (full files)
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md` and `evidence/74-02-module-graph-lockstep.txt` - Phase 74's own measured module-graph census (72-cell table), read in full
- Direct, byte-level `core-0.14.0.pom` fetch from Maven Central this session - confirms kctfork `0.14.0` <-> Kotlin `2.4.20` exact-match pairing (both `kotlin-compiler-embeddable` and `kotlin-stdlib`)
- A full-repo `grep -rn "context("` / `grep -rn '\$\$"'` sweep this session, with every match individually inspected to distinguish genuine syntax from comments/doc-mentions - the basis for Critical Pitfall 1

### Secondary (MEDIUM confidence)

- WebSearch this session re-confirming Kotlin `2.4.20` as current stable (JetBrains blog, `kotlinlang.org/docs/releases.html` reference) as of 2026-10-08
- `.planning/research/{SUMMARY,STACK,ARCHITECTURE}.md` (milestone-level research, 2026-10-08) - architecture/pattern-level findings, largely confirmed still accurate by this phase-level pass, with the one correction being the module-graph break-surface size (Critical Pitfall 1)
- `.claude/skills/kettle-kctfork-version-pairing/SKILL.md`, `kettle-kotlin-version-matrix-cartesian/SKILL.md` - project-memory-level confirmation of the same kctfork mapping and Cartesian-product requirement

### Tertiary (LOW confidence, needs validation)

- The exact count/extent of modules affected beyond the 2-layer-deep grep sweep this research performed - genuinely unmeasured until a real compile sweep runs (Open Question 1)
- Whether `kettle-mapper`'s/`kettle-metadata-frontend`'s context-parameter rewrite can be done with zero behavioral change via simple extension-receiver/explicit-parameter threading, or whether some call site relies on context-parameter-specific resolution semantics (e.g. ambient lookup across a deeply nested call chain) that an explicit parameter can't replicate as cleanly - worth a small spike on `kettle-util`'s 2 files first (lowest risk, smallest blast radius) before committing the same strategy to the larger modules

## Metadata

**Confidence breakdown:**
- Standard stack / matrix mechanism: HIGH - every piece has a working, read-in-full precedent in this exact repo
- Architecture (sequencing, Pattern 1/2): HIGH - directly copies proven code, cited by file/line
- Pitfalls 2/3/4: HIGH - directly verified via POM fetch, ROADMAP text, and Kotlin string-escape semantics respectively
- Pitfall 1 (break-surface size): MEDIUM - HIGH confidence the named files genuinely contain the syntax (direct source read), MEDIUM confidence this is the COMPLETE list (grep-only, no fresh compile attempted this session)

**Research date:** 2026-10-08
**Valid until:** re-verify Kotlin/kctfork current-version claims (KOTVER-02) at execution time if this phase is planned/executed more than ~7 days after this date; the mechanism-level findings are stable (~30 days)
