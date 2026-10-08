# Phase 75: Version Matrix Core & Consumer-Path Skew Extension - Research

**Researched:** 2026-10-08
**Domain:** Gradle build-config / CI-matrix architecture for a multi-Kotlin-version consumer-path test mechanism (no new library, no new runtime dependency — this is an architecture/wiring research task, not a library-API research task)
**Confidence:** HIGH (every claim below is grounded in this repo's own committed code, this repo's own Phase 74 measured evidence, or this repo's own `75-01` evidence — no external library claims needed verification via Context7/WebSearch for this phase's actual scope)

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| KOTVER-01 | `gradle.properties` carries `1.9.25`/`2.0.21`/current `2.4.x` as NEW additive keys driving only skew-fixture + kctfork selection | Already DONE by plan 75-01 (`kettleKotlinLine19Version`, `kettleKotlinLine20Version`, `kettleKotlinVersion` bumped to 2.4.20) — not this research's job, confirmed still valid |
| KOTVER-02 | `kettleKotlinVersion` bumped to current verified latest with kctfork in lockstep | Already DONE by plan 75-01 (2.4.0 -> 2.4.20, kctfork 0.13.0 -> 0.14.0) — confirmed still valid, not re-litigated here |
| KOTVER-03 | CI/test mechanism drives per-Kotlin-line (a) skew-fixture tests and (b) kctfork differential tests, crossed with Scala LTS/latest on the consuming side only, zero hardcoded literals | See "Architecture Patterns" > "What actually runs per Kotlin line" and "Open Questions" Q1/Q2 below — concrete answer: the Scala-crossing already happens for free via the EXISTING 2-job Scala CI matrix; only `kettle-testkit`'s own fixture build needs a third line added (this phase); the kctfork half is Phase 76's own job and needs a DIFFERENT wiring shape (separate Gradle invocations, not one shared test run) |
| KOTVER-04 | VERSCFG-03 anti-hardcode guard extended to every new Kotlin-version-list entry | See "Common Pitfalls" > "The guard does not see the new keys yet" AND a genuine, ALREADY-EXISTING hardcoded-literal violation found in `kettle-testkit/build.gradle.kts` (the `"1.9.25"` string literal at the `kotlin19Compiler`/`kotlin19Stdlib` dependency declarations) that predates this phase and must be fixed as part of closing this requirement honestly |
| KOTVER-05 | Each Kotlin line's input-side tests run via out-of-process/kctfork, explicitly NOT a `-PkotlinVersion`-parameterized full rebuild, explicitly NOT `blanket-gate.sh` | Already the existing `skewFixture`/`JavaExec` shape (KSKEW-01's own mechanism) — this phase extends the SAME shape to a third line, introducing zero new full-rebuild mechanism |
| KOTVER-06 | Curated fixture per major construct category (data class, sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) | See "Architecture Patterns" > "KOTVER-06's construct-category gap" — the EXISTING `kettle.skew.*` fixture already covers data class/enum/generic-variance/sealed hierarchy; suspend fn, value class, and KMP expect/actual are NOT yet in the skew fixture and are a real, concrete gap this phase's plan must close |
| KSKEW-01 | `skewFixture`/`skewFixtureKt19Jar` extended from 2 to 3 real kotlinc versions via existing `JavaExec`, no kctfork | See "Code Examples" — the EXACT pattern to clone for a third `skewFixtureKt20*` task/jar/dependency/test-wiring quadruple |
</phase_requirements>

## Summary

Phase 75's scope, under the 2026-10-08 architecture correction, is now genuinely small and almost entirely mechanical: **clone the existing, proven `skewFixtureKt19*` pattern in `kettle-testkit/build.gradle.kts` a second time for Kotlin `2.0.21`**, wire it into the same two permanent test classes (`SkewFixtureHygieneTest`, `VersionSkewConsumerProofTest`) that already assert against the `kt19`/`kt24` pair, and extend the construct surface of the `kettle.skew.*` fixture to cover the construct categories KOTVER-06 names that are not yet present (suspend fn, value class, KMP `expect`/`actual`). KOTVER-01/02 are already done (plan 75-01). KOTVER-05 requires no new mechanism — the out-of-process `JavaExec` shape IS the mechanism. KOTVER-03/04's "CI wiring" and "anti-hardcode guard" asks turn out to be smaller than the ROADMAP's own corrected wording implies, once you trace what the existing CI job matrix already does: the Scala-leg job matrix (`ci.yml`'s `build` job, 2 legs: LTS/latest) ALREADY runs `:kettle-testkit:test` inside each leg, and that task ALREADY builds and asserts against every skew-fixture jar as part of ONE test run — so the "Kotlin line x Scala line" crossing this phase's requirements ask for is **already structurally free** for the consumer-path-skew half: adding a third kotlinc line to `kettle-testkit` means every existing Scala-leg CI job automatically exercises all 3 Kotlin lines, with zero new CI job, zero new YAML matrix dimension, and zero extra `./gradlew build` invocation. KOTVER-04's anti-hardcode guard extension is a real, small CI script edit (add two `grep` patterns for the two new property values) — but more importantly, this research found a **genuine pre-existing hardcoded-literal violation** in `kettle-testkit/build.gradle.kts` itself: the `kotlin19Compiler`/`kotlin19Stdlib` dependency declarations hardcode the string `"1.9.25"` directly, rather than reading `kettleKotlinLine19Version` from `gradle.properties` the way `kotlinPinnedCompiler` reads `kettleKotlinVersion` two lines below it. This predates Phase 75 (it's Phase 24's own code) but KOTVER-04's "validate every new Kotlin-version-list entry" literally cannot be satisfied honestly while that hardcoded literal exists uncorrected — closing KOTVER-04 properly means fixing this drift risk, not just adding new grep patterns.

**Primary recommendation:** Treat this phase as "extend an existing, proven 2-line mechanism to 3 lines + fill a construct-coverage gap + fix one pre-existing hardcode + extend one CI assertion script" — NOT as any kind of new CI job matrix, new Gradle task type, or new library integration. No Context7/WebSearch research was needed for library APIs; the entire research surface is this repo's own prior art.

## Architecture Patterns

### What actually runs per Kotlin line (answers ROADMAP's own "6-leg" open question)

Tracing the real wiring, not the ROADMAP's narrative:

1. **CI today** (`.github/workflows/ci.yml`) has exactly ONE job matrix dimension: Scala (`matrix.scala3-version`, generated from `kettleScalaLtsVersion`/`kettleScalaLatestVersion`, currently both `3.9.0` so effectively 1 distinct value but structurally 2 legs). Each of those 2 jobs runs `./gradlew build --continue -PscalaTestVersion=<leg>`, which builds EVERY module once (with Kettle's own single current Kotlin pin) and runs EVERY module's `test` task, including `:kettle-testkit:test`.
2. `:kettle-testkit:test` ALREADY, in a single task execution, (a) builds `skewFixtureJar` (ordinary KGP build, current pin) AND `skewFixtureKt19Jar` (a second, REAL kotlinc 1.9.25 invoked via `JavaExec` as a task dependency) as inputs, then (b) runs `SkewFixtureHygieneTest` and `VersionSkewConsumerProofTest`, which assert against BOTH jars in the SAME JVM test process, using the test task's own `scalaOracle` (i.e. that Scala CI job's `matrix.scala3-version`) to compile/execute the Scala consumer.
3. **Consequence:** the "Kotlin line x Scala line" crossing for the consumer-path-skew half is not a thing Phase 75 needs to BUILD — it already exists, for free, as a side effect of (a) the existing Scala-only CI job matrix and (b) `:kettle-testkit:test` already building/asserting multiple kotlinc-produced jars inside one task run. Adding a third line (`2.0.21`) means: add a third `skewFixtureKt20*` task/jar/config pair (mirroring the existing `kt19` quadruple exactly) and extend the two test classes to also assert against it. Nothing in `ci.yml` needs to change for this half at all — no new job, no new matrix array entry.
4. **The kctfork/compiler-plugin differential-test half (KPLUG, Phase 76) is structurally DIFFERENT and genuinely needs separate Gradle invocations.** Unlike the `JavaExec`-based skew mechanism (where each kotlinc version runs in its OWN forked JVM with its OWN classpath, so 3 lines can coexist inside one `:kettle-testkit:test` run with zero collision), kctfork's `kotlin-compiler-embeddable`/`kotlin-compiler` coordinate is a normal Gradle dependency resolved onto `:kettle-compiler-plugin`'s own `testRuntimeClasspath` at BUILD time — exactly ONE version can be on that classpath per Gradle invocation (Phase 74's own cross-major control measured this directly: forcing a mismatched kctfork/compiler pairing throws a hard `NoSuchMethodError` before any Kettle logic runs). So Phase 76's differential-test matrix will need `./gradlew :kettle-compiler-plugin:test -PkotlinVersion=<line> -PscalaTestVersion=<scala-leg>`-shaped invocations, ONE per Kotlin line, each a SEPARATE Gradle invocation — mirroring the EXISTING `-PscalaTestVersion` override pattern this repo already uses for the Scala dimension, extended with an analogous `-PkotlinVersion`-driven kctfork-coordinate selection. This is explicitly Phase 76's own wiring to design (KPLUG-01), not Phase 75's — but Phase 75's own KOTVER-03 CI-wiring work should NOT try to force this shape into the SAME mechanism as the skew-fixture half; they are genuinely two different shapes (one-run-covers-all-lines vs. one-run-per-line), and conflating them is exactly the kind of scope confusion the 2026-10-08 correction already had to walk back once.
5. **Net new CI cost of this phase's own scope:** zero new jobs, zero new full-repo rebuilds. The only new network/compute cost is resolving one more small coordinate pair (`kotlin-compiler-embeddable:2.0.21` + `kotlin-stdlib:2.0.21`, two jars) once per existing Scala-leg job — negligible next to a full `./gradlew build`. This directly answers the ROADMAP's own Maven-Central-429-risk open question: the corrected model's Phase 75 scope adds essentially no new 429 surface (a handful of small artifact resolutions, not a sixth full dependency-graph resolution); whatever 429 risk exists at full-matrix scale is Phase 76's/Phase 77's concern (kctfork's per-line `kotlin-compiler-embeddable`, a much larger artifact, resolved in separate invocations), not this phase's.

### The `skewFixture` pattern to clone (KSKEW-01's exact mechanism)

`kettle-testkit/build.gradle.kts` (lines ~385-484, ~930-934, ~992-993, ~1030-1031, ~1090-1093) implements the CVALID-02 mechanism as a repeatable quadruple per Kotlin line:

1. A `Configuration` pair (`kotlin19Compiler`/`kotlin19Stdlib`, `isCanBeResolved = true`) resolving a REAL `kotlin-compiler-embeddable`/`kotlin-stdlib` coordinate — **currently hardcoded as the literal string `"1.9.25"`** in the `dependencies {}` block (see Pitfall below), NOT read from `kettleKotlinLine19Version`.
2. A `JavaExec` task (`skewFixtureKt19Classes`) that runs `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` (the stable CLI entry point, confirmed in the repo's own comment to be stable across every Kotlin version — i.e. the SAME `mainClass` works for a `2.0.21` invocation too) with `-no-stdlib -classpath <kotlin20Stdlib path> -jvm-target 1.8 -language-version 2.0 -api-version 2.0 <skewFixture src dir>` writing to a dedicated output dir.
3. A `Jar` task (`skewFixtureKt19Jar`) packaging that output dir, plus a `skewFixtureKt19Elements` outgoing configuration.
4. Wiring into `tasks.test`: `inputs.files(skewFixtureKt19Jar)` and a `jvmArgumentProviders` system-property line (`-Dkettle.skewFixture.kt19.jar=<path>`).

Cloning this for `2.0.21` is a strict copy-paste-and-rename exercise (`kotlin20Compiler`/`kotlin20Stdlib`/`skewFixtureKt20Classes`/`skewFixtureKt20Jar`/`-Dkettle.skewFixture.kt20.jar`), with TWO corrections vs. the existing `kt19` code to make this phase's own KOTVER-04 honest:
- Read the coordinate from `kettleKotlinLine20Version` (a `providers.gradleProperty(...)`-backed val, exactly like `kettlePinnedKotlinVersion` at line ~28 already does for the current pin), not a hardcoded literal — and FIX the existing `kt19` declaration to do the same from `kettleKotlinLine19Version`, closing the pre-existing drift risk.
- `-language-version 2.0 -api-version 2.0` (not `1.9`) for the new task, confirmed against `K2JVMCompiler`'s own stable flag shape (unchanged across versions per the existing code comment).

### The two permanent test classes to extend

`SkewFixtureHygieneTest` and `VersionSkewConsumerProofTest` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/{,consumer/}`) currently hardcode a PAIRWISE (`kt24` vs. `kt19`) comparison shape throughout (e.g. `listOf("kt24" to kt24JarPath, "kt19" to kt19JarPath).forEach { ... }`, and individual `@Test` methods per jar). Extending to 3 lines is additive within the SAME pattern — add a `kt20Jar` system-property read, add it to the existing `listOf(...)` iterations (already loop-shaped, not truly pairwise despite the comment saying "both legs" — the loop body is per-jar, so a third entry is a 1-line addition in 3 of the 4 hygiene-test methods), and add one new `@Test` method mirroring the existing `kt19`-specific ones (`-Ycheck:all`, "the real kotlinc route was used") for `kt20`. The one place genuine pairwise hardcoding exists is `the two builds carry genuinely different @Metadata mv arrays` (asserts exactly 2 jars, `kt24Mv.first()==2`/`kt19Mv.first()==1`) — this needs restructuring to assert 3 mutually-distinct `mv` majors, not just 2.

**Verify at execution time, don't assume:** this research did not run a real `kotlinc 2.0.21` to confirm its exact `@Metadata` `mv` stamp. Phase 74's own evidence (`74-VERDICT.md` SC2) establishes that `2.0.21`'s own stdlib-metadata-read ceiling sits in the `"2.0.0"`-`"2.1.0"` range (distinct from `1.9.25`'s narrower `"1.9.0"` ceiling and the current pin's `2.4.x`), which is strong indirect evidence `2.0.21` stamps an `mv` starting with major `2` (same major as the current `2.4.20` pin) — meaning the hygiene test's existing `kt24Mv.first() == 2` assertion will almost certainly ALSO hold for a `kt20` jar, so the three-way mv-major assertion likely needs to become "majors are {1, 2, 2}" (1.9.25 unique, 2.0.21 and 2.4.20 sharing major 2) rather than "three mutually distinct majors" — a planning assumption to state explicitly and verify with a real `kotlinc 2.0.21` run in Task 1 of whichever plan implements this, exactly as 75-01 re-verified its own Kotlin/kctfork pairing live rather than trusting a document.

### KOTVER-06's construct-category gap

The EXISTING `kettle.skew.*` fixture (`kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt`) covers: a data class (`Pair2`), an enum (`Season`), a generic class with declaration-site variance (`Box<out T>`), and a nested sealed hierarchy (`Node`/`Node.A`/`Node.B`). KOTVER-06 names six categories: data class, sealed hierarchy, generics, suspend fn, value class, KMP `expect`/`actual`. Three of six are present; **suspend fn, value class, and KMP `expect`/`actual` are genuinely absent from the skew-fixture surface today** and must be added as new declarations in `SkewSurface.kt` (or a sibling file in the same source set) for KOTVER-06 to be honestly satisfied for the consumer-path-skew mechanism specifically. Note KOTVER-06 is phrased as "each Kotlin line's test coverage," not "the skew fixture alone" — the compiler-plugin's own existing acceptance-test fixtures (`kettle-testkit`'s many other `*Fixture` source sets: `dataEnumSealedFixture`, `extContextFixture`, etc.) already cover suspend fn/value class/KMP constructs for the CURRENT pin via Phase 49-55/17/70-73's own work — but those fixtures are built ONLY by the current pin's KGP, never by an alternate real kotlinc, so they don't exercise "does a DIFFERENT kotlinc's metadata encoding of this construct still derive correctly" the way the skew fixture's whole point is to test. Closing KOTVER-06 fully therefore means growing the skew-fixture's OWN construct surface (the thing actually compiled by 3 different real kotlinc binaries), not just pointing at the pre-existing per-construct fixtures built by the single current pin.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Running a second/third real `kotlinc` out-of-process to produce a differently-versioned jar | A new compiler-invocation abstraction, a new Docker/toolchain-switching mechanism | The EXISTING `JavaExec` + `K2JVMCompiler` + resolved `kotlin-compiler-embeddable`/`kotlin-stdlib` Configuration pattern (lines ~413-467) | Already proven correct by CVALID-02/Phase 24 and re-confirmed working by 75-01's default-leg build; `K2JVMCompiler`'s CLI surface is stable across versions per the repo's own comment, so the SAME mainClass/arg shape works for any target line |
| Asserting "two kotlinc builds differ" | A new metadata-diffing library or hand-rolled class-file parser | The existing ASM `ClassReader`/`ClassNode`/`AnnotationNode` + `@kotlin.Metadata` `mv`-field read already in `SkewFixtureHygieneTest`/`VersionSkewConsumerProofTest` | Already written, already asm-dependency-backed (no new dependency), already proven to read `mv` correctly for 2 real kotlinc majors |
| Gating which CI jobs a Kotlin line's tests run in | A new CI job-matrix YAML dimension for "Kotlin line" | The EXISTING Scala-only job matrix, unchanged — the Kotlin-line crossing happens automatically inside `:kettle-testkit:test` | See "Architecture Patterns" above: building a new YAML matrix dimension for this would literally resurrect the "6-leg full-rebuild" anti-pattern the 2026-10-08 correction already reverted once |
| Checking "no new Kotlin-version literal snuck in outside gradle.properties" | A new linter/static-analysis tool | The EXISTING `grep`-based CI step (`ci.yml` lines 70-84) extended with 2 more `-e` patterns for the 2 new property values | Zero new tooling; the mechanism already exists and is exactly shaped for this extension |

**Key insight:** every mechanism this phase needs already exists in this repo, proven working on at least one real kotlinc pairing. The entire job is disciplined cloning plus closing one honest pre-existing gap (the hardcoded `"1.9.25"` literal) — inventing anything new here would be a regression in design discipline relative to what Phase 24/75-01 already established.

## Common Pitfalls

### Pitfall 1: Treating the superseded project skills as current guidance
**What goes wrong:** `.claude/skills/kettle-kotlin-version-matrix-cartesian/SKILL.md` still describes the OLD, superseded model verbatim ("3 Kotlin lines x 2 Scala legs = 6 total legs, each running a curated representative test package" — i.e. the exact "rebuild everything 6 times" framing the user corrected on 2026-10-08). `.claude/skills/kettle-measurement-spike-scope-invisibility/SKILL.md` also still cites Phase 75's own now-REVERTED `context(...)`/`$$` rewrite work as a positive example.
**Why it happens:** these skill files were authored before today's architecture correction and were not updated when `ROADMAP.md`/`REQUIREMENTS.md`/`STATE.md` were.
**How to avoid:** do not plan Phase 75 (or describe its scope to anyone) using either skill's current wording as ground truth. This RESEARCH.md's "Architecture Patterns" section above is the corrected replacement content. Flagging this explicitly for the planner/user: both skill files should probably be corrected or retired as a follow-up — `kettle-kotlin-version-matrix-cartesian` in particular actively contradicts the now-authoritative ROADMAP/REQUIREMENTS wording and could mislead a future session that reads skills before `ROADMAP.md`.
**Warning signs:** any plan or discussion that reintroduces "6 CI jobs," "rebuild Kettle's own modules under `-PkotlinVersion=1.9.25`," or treats Phase 74's SC3 module-graph findings (`kettle-util`/`kettle-model`/`kettle-testkit`/`kettle-gradle-plugin` failing under KGP 1.9.25/2.0.21) as action items for Phase 75/77 — all three are explicitly closed as "informational only" by `74-VERDICT.md`'s own Addendum and `ROADMAP.md`'s Phase 75/77 correction notes.

### Pitfall 2: The pre-existing hardcoded `"1.9.25"` literal silently drifting from `gradle.properties`
**What goes wrong:** `kettle-testkit/build.gradle.kts`'s `kotlin19Compiler`/`kotlin19Stdlib` dependency declarations hardcode the string `"1.9.25"` directly (two call sites in the `dependencies {}` block), completely independent of the `kettleKotlinLine19Version=1.9.25` property 75-01 added to `gradle.properties`. Today the two values happen to agree. If a future bump changes `kettleKotlinLine19Version` in `gradle.properties` without also editing this file (an easy mistake — `gradle.properties` is supposed to be the single source of truth per every VERSCFG-0x comment in this repo), the skew fixture would silently keep compiling against the OLD `1.9.25` coordinate while every other consumer of `kettleKotlinLine19Version` moved on, and nothing would fail loudly (the CI "assert no hardcoded Kotlin/Scala literal" step does not currently check this value at all — see Pitfall 3).
**Why it happens:** this code predates the three-key matrix (it's Phase 24-era, written when `1.9.25` was just "the second kotlinc," not a named matrix-leg property) and was never revisited when 75-01 introduced the named property.
**How to avoid:** wire `kotlin19Compiler`/`kotlin19Stdlib` (and the new `kotlin20Compiler`/`kotlin20Stdlib`) through a `providers.gradleProperty("kettleKotlinLine19Version")`-backed val, exactly mirroring `kettlePinnedKotlinVersion`'s existing pattern two lines below it in the same file.
**Warning signs:** `grep -n '"1\.9\.25"' kettle-testkit/build.gradle.kts` currently returns a hit inside a dependency-coordinate string — that grep returning anything after this phase closes is the detection signal.

### Pitfall 3: VERSCFG-03's CI guard does not see the new matrix-leg properties yet
**What goes wrong:** `ci.yml`'s "Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties" step (lines 70-84) only extracts `kettleKotlinVersion`/`kettleScalaLtsVersion`/`kettleScalaLatestVersion` and greps for THOSE three values. It has no awareness of `kettleKotlinLine19Version`/`kettleKotlinLine20Version` at all — so Pitfall 2's hardcoded `"1.9.25"` literal is INVISIBLE to the existing guard (it only becomes visible by coincidence, because `"1.9.25"` happens to also be the CURRENT value of a property the guard doesn't check, not because the guard is actually checking the right thing).
**Why it happens:** the guard was written for the 2-key (Kotlin + 2xScala) model and was not touched by 75-01 (75-01's own scope was `gradle.properties`/`libs.versions.toml`/`build.gradle.kts`'s `printResolvedVersions`/docs — not `ci.yml`).
**How to avoid:** extend the guard's `KOTLIN=`/grep-pattern construction to also read and check `kettleKotlinLine19Version`/`kettleKotlinLine20Version`, satisfying KOTVER-04 literally ("validate every new Kotlin-version-list entry, not just the original scalar").
**Warning signs:** the guard step passing green while a hardcoded `1.9.25`/`2.0.21` literal sits uncaught elsewhere in the repo (exactly Pitfall 2's finding) is the live symptom today.

### Pitfall 4: Assuming `K2JVMCompiler`'s flag shape is 100% version-invariant without checking
**What goes wrong:** the existing `kt19` task comment states the CLI entry point is "stable across every Kotlin version," which Phase 74's own measurements indirectly support (the `-language-version`/`-api-version`/`-classpath`/`-no-stdlib`/`-d` flags all appear in Phase 74's evidence commands for both `1.9.25` and `2.0.21` without incident). But this phase should still smoke-test the literal `2.0.21` `JavaExec` invocation for real before trusting it blindly, exactly as every other plan in this milestone insists on live measurement over inherited assumption.
**How to avoid:** Task 1 of whichever plan implements the `kt20` extension should run the new `JavaExec` task standalone first (`./gradlew :kettle-testkit:skewFixtureKt20Classes`) and inspect its output before wiring it into the permanent test suite, mirroring 75-01's own "re-verify at execution time" discipline.
**Warning signs:** a `JavaExec` failure citing an unrecognized flag, or a jar that doesn't carry the expected `@Metadata` `mv` major.

## Code Examples

### The existing `kt19` quadruple (pattern to clone for `kt20`)

```kotlin
// Source: kettle-testkit/build.gradle.kts (lines ~413-484, current repo state)
val kotlin19Compiler =
    configurations.create("kotlin19Compiler") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val kotlin19Stdlib =
    configurations.create("kotlin19Stdlib") {
        isCanBeResolved = true
        isCanBeConsumed = false
        isTransitive = false
    }

val skewFixtureKt19Classes =
    tasks.register<JavaExec>("skewFixtureKt19Classes") {
        // ... inputs.dir(srcDir), inputs.files(kotlin19Compiler/kotlin19Stdlib) ...
        classpath(kotlin19Compiler)
        mainClass.set("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
        timeout.set(Duration.ofSeconds(180))
        doFirst {
            setArgs(listOf(
                "-d", dir.absolutePath, "-no-stdlib",
                "-classpath", kt19Stdlib.asPath,
                "-jvm-target", "1.8",
                "-language-version", "1.9", "-api-version", "1.9",
                srcDir.absolutePath,
            ))
        }
    }

// dependencies {} block -- CURRENTLY A HARDCODED LITERAL, must become property-driven for KOTVER-04:
// "kotlin19Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.25")
// "kotlin19Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:1.9.25")
```

**Corrected shape to write for BOTH `kt19` (fixed) and the new `kt20`:**

```kotlin
// Mirrors kettlePinnedKotlinVersion's own existing pattern (line ~28 of the same file).
val kettleKotlinLine19Version: String =
    (findProperty("kettleKotlinLine19Version") as String?)
        ?: error("kettleKotlinLine19Version (gradle.properties) is not set")
val kettleKotlinLine20Version: String =
    (findProperty("kettleKotlinLine20Version") as String?)
        ?: error("kettleKotlinLine20Version (gradle.properties) is not set")

// dependencies {}:
"kotlin19Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine19Version")
"kotlin19Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine19Version")
"kotlin20Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine20Version")
"kotlin20Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine20Version")
```

### VERSCFG-03 guard extension (KOTVER-04)

```yaml
# Source: .github/workflows/ci.yml lines 70-84, current repo state -- extend the KOTLIN set:
KOTLIN=$(grep -E '^kettleKotlinVersion=' gradle.properties | cut -d= -f2)
KOTLIN19=$(grep -E '^kettleKotlinLine19Version=' gradle.properties | cut -d= -f2)
KOTLIN20=$(grep -E '^kettleKotlinLine20Version=' gradle.properties | cut -d= -f2)
LTS=$(grep -E '^kettleScalaLtsVersion=' gradle.properties | cut -d= -f2)
LATEST=$(grep -E '^kettleScalaLatestVersion=' gradle.properties | cut -d= -f2)
OFFENDERS=$(grep -rnF -e "$KOTLIN" -e "$KOTLIN19" -e "$KOTLIN20" -e "$LTS" -e "$LATEST" \
  settings.gradle.kts build.gradle.kts gradle/libs.versions.toml \
  .github/workflows/ci.yml kettle-*/build.gradle.kts \
  | grep -v '^gradle/libs.versions.toml:.*\(tastyCore\|kotlinMetadataJvm\|tastyQuery\)' || true)
```

Note: once `kotlin19Compiler`/`kotlin20Compiler` read from the properties (as shown above) instead of hardcoding, this guard will naturally find ZERO offenders for the new keys — the guard extension and the hardcode fix are two halves of the same KOTVER-04 closure, not independent work items.

## State of the Art

| Old (superseded 2026-10-08) model | Corrected model | When changed | Impact |
|--------------|------------------|---------------|--------|
| Kettle's own module graph rebuilt under `-PkotlinVersion=1.9.25`/`2.0.21` (a full `./gradlew build` per Kotlin line) | Kettle's own modules build ONCE, always with the current pin; only out-of-process `kotlinc` (skew fixtures) and in-process kctfork (compiler-plugin differential tests) vary per line | 2026-10-08, user-identified mid-Phase-75 | `kettle-util`'s `context(...)`/`kettle-model`'s `$$` rewrites (plans 75-02/75-03) were real work done for nothing and reverted; Phase 74's SC3 module-graph-census finding is now informational only |
| ROADMAP's "6-leg Cartesian CI job matrix" (`include` list crossing 3 Kotlin x 2 Scala) | 2 existing Scala-leg CI jobs, unchanged; Kotlin-line crossing happens automatically inside `:kettle-testkit:test` for the skew half; Phase 76's kctfork half needs separate per-line invocations WITHIN each existing job, not new jobs | 2026-10-08 (this research, tracing the actual CI code) | Net new CI job count for this phase: 0. Maven Central 429 risk is much lower than the original "6x full rebuild" framing implied |
| `kettle-kotlin-version-matrix-cartesian` SKILL.md's "6 total legs, each running a curated representative test package" | Superseded by the above — the skill file itself was not updated and should be treated as stale, not authoritative | 2026-10-08 | Risk of a future session re-introducing the reverted model if it trusts the skill over `ROADMAP.md`/`REQUIREMENTS.md` |

**Deprecated/outdated:**
- The entire `75-02`..`75-09` plan set under `superseded-2026-10-08/` — kept for history only, explicitly not a planning basis (confirmed by that directory's own `README.md`).
- `.claude/skills/kettle-kotlin-version-matrix-cartesian/SKILL.md` and `.claude/skills/kettle-measurement-spike-scope-invisibility/SKILL.md` — both describe the pre-correction model; flagged here for the user/planner's awareness, not fixed by this research (out of this researcher's scope to edit skill files).

## Open Questions

1. **Does Kotlin `2.0.21` genuinely stamp a distinct `@Metadata` `mv` major from the current `2.4.20` pin, or does it collide with it (both major `2`)?**
   - What we know: Phase 74 measured `2.0.21`'s stdlib-metadata-read ceiling as `"2.0.0"`-`"2.1.0"` (distinct from `1.9.25`'s `"1.9.0"` ceiling) — strongly suggesting `mv` major `2`, same as the current pin's major.
   - What's unclear: the exact `mv` triple `2.0.21` stamps was never directly measured by any committed evidence file in this repo.
   - Recommendation: the implementing plan's Task 1 should run the real `2.0.21` `JavaExec` standalone and read the resulting `@Metadata` `mv` via the SAME ASM-based technique `SkewFixtureHygieneTest` already uses, BEFORE writing the permanent three-way assertion, and adjust the "mutually distinct majors" assertion to whatever is actually true (likely "majors are {1, 2, 2} with 2.0.21 and 2.4.20 sharing major 2 but differing minor/patch").

2. **Does Phase 76's kctfork-driven differential-test CI wiring belong in `ci.yml` at all during Phase 75, or should Phase 75 leave it entirely untouched?**
   - What we know: ROADMAP explicitly scopes KPLUG-01 (kctfork matrix-indexing) to Phase 76, and Phase 76 is gated on Phase 74's NO-GO verdict plus a new, unmeasured classpath/stdlib-ceiling fix — none of which Phase 75 owns or can resolve.
   - What's unclear: whether KOTVER-03's "CI/test mechanism drives... (b) the compiler-plugin's kctfork-driven differential tests" wording obligates Phase 75 to at least SCAFFOLD the CI wiring shape (e.g., a `-PkotlinVersion`-driven invocation pattern) even before Phase 76 makes the underlying tests pass.
   - Recommendation: Phase 75's own plan should scope KOTVER-03 to ONLY the consumer-path-skew half (fully deliverable today) and explicitly document (not implement) the kctfork-invocation shape as a note/stub for Phase 76 to pick up — consistent with `kettle-compiler-plugin:compileKotlin` currently NOT EVEN COMPILING on the default leg (75-01's own confirmed blocker), which makes any kctfork-side CI wiring untestable right now regardless of phase boundaries.

3. **Should the pre-existing `kotlin19Compiler`/`kotlin19Stdlib` hardcoded-literal fix (Pitfall 2) be done IN Phase 75, or logged as a separate deferred item?**
   - What we know: it is a real, concrete, honest KOTVER-04 gap (the anti-hardcode guard cannot be said to "validate every new Kotlin-version-list entry" while a literal silently duplicates one of those entries elsewhere).
   - What's unclear: whether fixing it counts as "widening scope" the way 75-01's own task text explicitly forbade for `kettle-compiler-plugin/src/main` edits — but this fix is to `kettle-testkit/build.gradle.kts`'s OWN build-config (the exact file/module this phase's KSKEW-01 work already touches), not a different module's production source, so it reads as in-scope rather than scope-creep.
   - Recommendation: fix it in this phase, in the same commit/plan that adds the `kt20` quadruple — touching the same lines for the same reason (reading from `gradle.properties` instead of a literal) is the natural single edit, not two separate changes.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter` 5.14.4) via Gradle's `useJUnitPlatform()` |
| Config file | Per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate JUnit config file |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*SkewFixtureHygieneTest*" --tests "*VersionSkewConsumerProofTest*"` |
| Full suite command | `./gradlew :kettle-testkit:test` (builds all fixture jars including the new `kt20` jar as a task dependency) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| KSKEW-01 | 3rd kotlinc (2.0.21) produces a genuinely different `@Metadata mv`, hygiene-clean jar | unit | `./gradlew :kettle-testkit:test --tests "*SkewFixtureHygieneTest*"` | ❌ Wave 0 (needs the new `kt20Jar` property + assertions added to the existing file) |
| KSKEW-01 | The 2.0.21-built skew jar is consumed correctly (or cleanly skipped) by a real Scala 3 consumer, both Scala legs | integration | `./gradlew :kettle-testkit:test --tests "*VersionSkewConsumerProofTest*" -PscalaTestVersion=<leg>` | ❌ Wave 0 (needs a new `kt20`-specific `@Test` method mirroring the existing `kt19` ones) |
| KOTVER-04 | No Kotlin-matrix-leg version literal is hardcoded outside `gradle.properties` | smoke (CI script) | `grep`-based CI step in `.github/workflows/ci.yml` | ❌ Wave 0 (guard needs 2 new `-e` patterns; the `kotlin19Compiler` hardcode needs fixing first or the guard will correctly start failing) |
| KOTVER-06 | Skew fixture covers suspend fn / value class / KMP expect-actual, not just data class/enum/generics/sealed | unit | New assertions inside `SkewFixtureHygieneTest`/`VersionSkewConsumerProofTest` reading the extended `SkewSurface.kt` | ❌ Wave 0 (new Kotlin source declarations + new test assertions) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-testkit:test --tests "*Skew*"` (fast, isolated to the touched module/tests)
- **Per wave merge:** `./gradlew :kettle-testkit:test` (full module, all fixtures, both Scala legs via `-PscalaTestVersion`)
- **Phase gate:** full `./gradlew build --continue` on the default leg is ALREADY known-red (75-01's own confirmed `kettle-compiler-plugin:compileKotlin` bump-regression, unrelated to this phase) — the phase's own gate evidence should scope its "green" claim to `:kettle-testkit:test` and the modules this phase actually touches, explicitly disclosing the pre-existing unrelated red, exactly as 75-01 already did.

### Wave 0 Gaps
- [ ] `kt20Jar`-related assertions in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` — covers KSKEW-01
- [ ] A new `kt20`-specific `@Test` in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` — covers KSKEW-01
- [ ] New suspend-fn/value-class/expect-actual declarations in `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt` (or a sibling file) plus matching assertions — covers KOTVER-06
- [ ] Two new `-e` patterns in `.github/workflows/ci.yml`'s hardcode-literal guard step — covers KOTVER-04
- [ ] `kotlin19Compiler`/`kotlin19Stdlib` (and new `kotlin20Compiler`/`kotlin20Stdlib`) reading from `gradle.properties` properties instead of a literal — covers KOTVER-04 honestly

## Sources

### Primary (HIGH confidence — this repo's own committed code/evidence, read directly)
- `.planning/REQUIREMENTS.md` (KOTVER-01..06, KSKEW-01, and the 2026-10-08 architecture-correction note under the KOTVER heading)
- `.planning/ROADMAP.md` (Phase 75's full section, including its struck-through/corrected Success Criteria 2/3)
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md` (including its `## Addendum`)
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/75-01-SUMMARY.md` and `evidence/75-01-kotlin-bump.txt`
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/superseded-2026-10-08/README.md`
- `.planning/STATE.md` (frontmatter `status:` block and the Phase 75/74 narrative entries dated 2026-10-08)
- `kettle-testkit/build.gradle.kts` (the full `skewFixture`/`skewFixtureKt19*` mechanism, lines ~385-484, ~930-934, ~992-993, ~1030-1031, ~1090-1093)
- `kettle-testkit/src/skewFixture/kotlin/kettle/skew/SkewSurface.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt`
- `.github/workflows/ci.yml` (the `matrix`/`build` jobs and the VERSCFG-03 hardcode-literal guard step)
- `gradle.properties` and `gradle/libs.versions.toml` (current post-75-01 state)
- `kettle-compiler-plugin/build.gradle.kts` (confirms the compiler-plugin's own tests DO use `scalaOracle`/`scalaTestVersion`, establishing that Phase 76's kctfork differential tests are already structurally crossed with the Scala dimension via the existing job-per-Scala-leg CI shape)

### Secondary (MEDIUM confidence)
- None required — no external library/API claims were load-bearing for this phase's scope.

### Tertiary (LOW confidence, flagged for validation)
- The exact `@Metadata mv` triple Kotlin `2.0.21` stamps (inferred from Phase 74's stdlib-metadata-ceiling range, not directly measured) — see Open Question 1.
- `.claude/skills/kettle-kotlin-version-matrix-cartesian/SKILL.md` and `.claude/skills/kettle-measurement-spike-scope-invisibility/SKILL.md` content is EXPLICITLY treated as stale/superseded by this research, not as a source — flagged here only as a warning, not used as evidence anywhere above.

## Metadata

**Confidence breakdown:**
- Architecture (what runs per Kotlin line, CI wiring shape): HIGH — derived directly from reading the actual `ci.yml` and `kettle-testkit/build.gradle.kts` code, cross-checked against Phase 74's real measured evidence, not from any document's narrative claims.
- Construct-coverage gap (KOTVER-06): HIGH — direct `find`/`cat` of the actual `SkewSurface.kt` fixture source, compared literally against the six named categories.
- Hardcoded-literal finding (Pitfall 2): HIGH — confirmed via direct `grep`/read of the dependency-declaration lines.
- Exact Kotlin 2.0.21 metadata-version stamp: LOW — inferred, not measured; flagged as Open Question 1 for the implementing plan's own Task 1 to verify live.

**Research date:** 2026-10-08
**Valid until:** This research is tied to the CURRENT repo state (post-75-01 commit `fdc25e48` and the architecture-correction commits `ac4f3e28`/`67b041ad`). Valid until the next Kotlin/kctfork bump or any further ROADMAP/REQUIREMENTS correction to Phase 75's scope — re-verify the gradle.properties/libs.versions.toml state before executing a plan based on this document if significant time has passed.
