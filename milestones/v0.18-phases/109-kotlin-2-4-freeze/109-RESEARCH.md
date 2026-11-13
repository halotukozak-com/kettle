# Phase 109: Kotlin 2.4.x Freeze - Research

**Researched:** 2026-11-03
**Domain:** Gradle multi-version test-matrix extension — cloning an already-proven `kctfork`-driven
in-process Kotlin-compiler-plugin test configuration into its own permanently frozen, independently-selectable
Gradle task and exclusion ledger
**Confidence:** HIGH — every claim below is either read directly from this repository's own files or verified
against a real, directly-fetched artifact (Maven Central metadata/POM, or a byte-level jar-entry check of the
real `kotlin-compiler` jars). No new technology, no new mechanism, no unverified training-data claim.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KTMATRIX-01 | Kettle tests Kotlin 2.4.x as its own frozen representative line, independent of the "current line" slot, reusing the already-measured 2.4.20/kctfork-0.14.0 configuration — a `testKt24` Gradle task, a `kt24.txt` exclusion ledger, zero expected new exclusions | Pairing re-verified directly against Maven Central (2.4.21 confirmed the real final 2.4.x patch) and kctfork 0.14.0's own POM (confirmed bundles `kotlin-compiler-embeddable:2.4.20`, a 1-patch override gap to 2.4.21 — the smallest of any pairing in this milestone). Exact Gradle wiring pattern to mirror is the real `testKt19`/`testKt20`/default-`test` blocks in `kettle-compiler-plugin/build.gradle.kts`, read in full below. The one real open risk this research resolves (not covered by milestone-level research): which per-compilation opt-in annotations `mainKt24`/`testKt24` need, verified by direct jar-entry inspection (see Pitfall 1 and Code Examples). |

</phase_requirements>

## Summary

This phase is the lowest-risk phase of the v0.18 milestone: it clones a configuration this repository already
ran to green, at full-suite fidelity, moments before this session's `kettleKotlinVersion` bump moved the
"current line" from 2.4.20 to 2.5.0-Beta2. The task is almost entirely mechanical — add a `kettleKotlinLine24Version`
key, a `kctfork-core-kt24` catalog alias, a `mainKt24`/`testKt24` source-set pair (mirroring the existing
`mainKt19`/`testKt19`/`mainKt20`/`testKt20` blocks), and an empty-then-populated `kt24.txt` ledger — then run
`./gradlew :kettle-compiler-plugin:testKt24` for real and record whatever it measures.

Two things this research found that the milestone-level research did not resolve are decisive for planning:

1. **The exact final patch is `2.4.21`, not `2.4.20`.** Verified directly against Maven Central's own
   `maven-metadata.xml` (`lastUpdated: 20261021`): `2.4.21` is a full, non-prerelease release, the last entry in
   the 2.4.x line. `kctfork 0.14.0`'s own POM (fetched directly) declares a compile dependency on
   `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20` — so pinning `testKt24` at `2.4.21` is a 1-patch
   Gradle `resolutionStrategy` override, smaller than the already-proven 2-patch `1.9.23`→`1.9.25` precedent.
   This matches the roadmap's own success-criterion wording ("`2.4.21`-paired kctfork `0.14.0`") exactly — there
   is no real tension to resolve, the roadmap's own number is already correct and verified.
2. **`mainKt24`/`testKt24` need a different opt-in set than `testKt19`/`testKt20`, not the same one.** Direct
   byte-level jar inspection (downloaded `kotlin-compiler-2.4.20.jar`, `-2.4.21.jar`, and
   `-2.5.0-Beta2.jar` from Maven Central and listed their entries) confirms both
   `org.jetbrains.kotlin.config.CompilerConfiguration$Internals` and
   `org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI` exist, byte-identical, in all three jars.
   The existing code only adds the `CompilerConfiguration.Internals` opt-in to the **default** `test`
   compilation (never to `testKt19`/`testKt20`, because that marker is confirmed absent on those two older
   lines). Since the marker is genuinely **present** at `2.4.21`, `testKt24`'s compilation needs that opt-in too
   (to compile the shared `KettleTastyPipelineTest.kt`), unlike `testKt19`/`testKt20`. Copying only the
   `UnsafeDuringIrConstructionAPI` opt-in (the `testKt20` pattern) would produce a real, avoidable compile
   failure on `testKt24`. The correct model to copy is the **default `main`/`test` compilation's own opt-in
   set**, not `testKt19`'s or `testKt20`'s narrower subsets — see Code Examples below.

A third finding bounds this phase's own scope tightly against the milestone's generic "per-line build order":
**this phase's own three ROADMAP success criteria do not include `docs/COMPATIBILITY.md` or
`.github/workflows/ci.yml` edits** — `REQUIREMENTS.md`'s traceability table explicitly assigns KTMATRIX-06
(CI gates + `testAllKotlinLines`), KTMATRIX-07 (`docs/COMPATIBILITY.md` table), and KTMATRIX-09 (the current-line
kctfork/Kotlin skew disclosure) to **Phase 113**, batched together for all four new/frozen lines at once. This
phase should land `testKt24` + `kt24.txt` and a real measured run, and stop there — not touch `ci.yml` or
`docs/COMPATIBILITY.md`, even though the generic milestone-level `ARCHITECTURE.md` build order describes
wiring CI/docs per-line. See Open Questions for the one discretionary call this leaves (whether to extend the
local-only `testAllKotlinLines` aggregate now or leave that to Phase 113 too).

**Primary recommendation:** Clone the `testKt19`/`testKt20` Gradle-wiring shape exactly (new `kettleKotlinLine24Version=2.4.21`
property, new `kctfork-core-kt24=0.14.0` catalog alias, new `mainKt24`/`testKt24` source sets reusing
`src/compatKt24/kotlin` — already on disk — not `src/compatPre22/kotlin`), but give `testKt24`'s compilation
**both** of the default test compilation's opt-ins (`UnsafeDuringIrConstructionAPI` AND
`CompilerConfiguration.Internals`), run it for real, and stop at `kt24.txt` — defer every CI/docs edit to
Phase 113.

## Standard Stack

### Core

| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|---------------|
| `org.jetbrains.kotlin:kotlin-compiler` (forced via `resolutionStrategy`) | `2.4.21` | The real `kotlinc` forced onto `mainKt24`/`testKt24`'s own configurations | Verified final, non-prerelease patch of the 2.4.x line (Maven Central `maven-metadata.xml`, `lastUpdated: 20261021085504`); matches the roadmap's own success-criterion wording verbatim |
| `dev.zacsweers.kctfork:core` | `0.14.0` | In-process kctfork driver for `testKt24` | Already Kettle's own production dependency today (unversioned `kctfork` catalog alias) — reused as a NEW, separately-named, permanently-frozen `kctfork-core-kt24` alias at the identical value, so a future bump of the unversioned `kctfork` alias (for the current line) cannot silently move `testKt24`'s pin too |

**Installation (exact values to add, verified):**
```properties
# gradle.properties — alongside kettleKotlinLine19Version/kettleKotlinLine20Version
kettleKotlinLine24Version=2.4.21
```
```kotlin
// gradle/libs.versions.toml [libraries] — alongside kctfork-core-kt19/kctfork-core-kt20
kctfork-core-kt24 = { module = "dev.zacsweers.kctfork:core", version = "0.14.0" }
```

**Version verification (performed live, 2026-11-03):**
- `curl https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml` — confirms the
  2.4.x line's 16 published versions end at `2.4.21` (full release, not `-RC`/`-Beta`), `lastUpdated 20261021085504`;
  the catalog's overall `<latest>`/`<release>` is `2.5.0-Beta2`, outside the 2.4.x line, consistent with this
  repo's own already-bumped `kettleKotlinVersion`.
- `curl https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.14.0/core-0.14.0.pom` — confirms the ONE
  compiler dependency kctfork `0.14.0` declares is
  `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20` (compile scope), not `2.4.21` and not plain
  `kotlin-compiler`. The existing `resolutionStrategy.eachDependency` predicate in `build.gradle.kts`
  (`requested.name.startsWith("kotlin-compiler")`) already matches `kotlin-compiler-embeddable` too (the string
  starts with `"kotlin-compiler"`), so the existing override mechanism needs no change to also catch this
  artifact — confirmed by reading the predicate, not assumed.

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| Pin `testKt24` at `2.4.21` | Pin at `2.4.20` exactly (byte-identical to what the "current line" slot last measured before the bump) | Rejected: `2.4.20` is stale the moment a newer, final, non-prerelease `2.4.x` patch (`2.4.21`) exists on Maven Central — this would repeat exactly the kind of staleness Phase 108 just fixed in docs, and contradicts the roadmap's own success-criterion wording. The 1-patch gap to `2.4.21` is smaller than the already-proven 2-patch `1.9.23`→`1.9.25` override, so there is no real compatibility risk being traded away. |
| Reuse the existing unversioned `kctfork` catalog alias for `testKt24Implementation` | A new, separately-named `kctfork-core-kt24` alias at the same `0.14.0` value | The whole point of "frozen" is independence from the current line's own future kctfork bumps; reusing the shared alias would silently re-couple `testKt24` to whatever the current line's `kctfork` alias becomes later, defeating success criterion 3 ("independently selectable"). |

## Architecture Patterns

### Recommended source-set shape (mirrors `mainKt20`/`testKt20` exactly, NOT `mainKt19`/`testKt19`)

```
kettle-compiler-plugin/
├── build.gradle.kts                 # + kettleKotlinLine24Version read, mainKt24/testKt24 source sets,
│                                     #   resolutionStrategy branch, dependencies, testKt24 Test task
├── kotlin-line-exclusions/
│   └── kt24.txt                     # NEW — header-only first, populated from the real run
├── src/
│   ├── main/kotlin/                 # shared, unchanged
│   ├── compatKt24/kotlin/           # ALREADY ON DISK (RegistrarCompat.kt, MessageCollectorCompat.kt,
│   │                                 #   ir/IrCompat.kt) — already part of the default `main` source set
│   │                                 #   today (build.gradle.kts:24-26); mainKt24 reuses this SAME directory,
│   │                                 #   not compatPre22 (2.4.x is well past the pre-2.2 compat threshold)
│   └── test/kotlin/                 # shared, unchanged
```

`src/compatPre22/kotlin` is NOT needed for `mainKt24` — that directory exists only for `mainKt19`/`mainKt20`
(lines before the Kotlin 2.2 IR-API threshold). `mainKt24` should look exactly like the default `main` source
set looked immediately before this session's bump: `src/main/kotlin` + `src/compatKt24/kotlin`, nothing else
(`build.gradle.kts:24-26`, read directly).

### Pattern: per-compilation opt-ins — copy the DEFAULT test compilation's set, not testKt20's

**What:** `kettle-compiler-plugin/build.gradle.kts` currently applies two different opt-in sets depending on
which Kotlin line a compilation targets:
- Default `main`/`test` (today: `kettleKotlinVersion=2.5.0-Beta2`) gets **both**
  `org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI` (lines 33-37, 38-48) **and**
  `org.jetbrains.kotlin.config.CompilerConfiguration.Internals` (lines 38-48, test only — gates
  `KettleTastyPipelineTest.kt`'s direct `CompilerConfiguration()` no-arg constructor call).
- `mainKt20`/`testKt20` get **only** `UnsafeDuringIrConstructionAPI` (lines 107-111, 239-243) — the existing
  comment states `CompilerConfiguration.Internals` "does not exist at all on kettleKotlinLine19Version/
  kettleKotlinLine20Version (confirmed via jar listing)".
- `mainKt19`/`testKt19` get **neither** opt-in (the marker symbol itself is absent on `1.9.25`).

**Measured for this phase (jar-entry listing, not training data):** both markers exist, byte-identical class
size, across `kotlin-compiler-2.4.20.jar`, `-2.4.21.jar`, and `-2.5.0-Beta2.jar`:
```
org/jetbrains/kotlin/config/CompilerConfiguration$Internals.class   — 961 bytes in all three jars
org/jetbrains/kotlin/ir/symbols/UnsafeDuringIrConstructionAPI.class — 846 bytes in all three jars
```

**Conclusion / what to implement:** `mainKt24` needs `UnsafeDuringIrConstructionAPI` (mirrors `mainKt20`).
`testKt24` needs **both** `UnsafeDuringIrConstructionAPI` **and** `CompilerConfiguration.Internals` (mirrors the
default `test` compilation, NOT `testKt20`). Omitting the second opt-in on `testKt24` would produce a real,
avoidable "opt-in is required" compile diagnostic the first time `./gradlew testKt24` is run, which could be
mis-filed as a genuine `API-ABSENT` exclusion-ledger entry when it is really a missed opt-in copy.

```kotlin
// kettle-compiler-plugin/build.gradle.kts — pattern to add, mirroring the mainKt20/testKt20 blocks at
// lines 105-111 and 237-243, but with BOTH opt-ins (matching the default test compilation at lines 38-48)
kotlin.target.compilations.named("mainKt24") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}
kotlin.target.compilations.named("testKt24") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
        compilerOptions.optIn.add("org.jetbrains.kotlin.config.CompilerConfiguration.Internals")
    }
}
```

### Pattern: Gradle wiring to mirror verbatim (source: `kettle-compiler-plugin/build.gradle.kts`, read in full)

The exact per-line shape already exists three times (default `test`, `testKt19`, `testKt20`); `testKt24` is a
fourth, structurally identical copy:

1. Read `kettleKotlinLine24Version` via `findTypedProperty<String>` (mirrors lines 61-64).
2. `sourceSets.create("mainKt24")`; `kotlin.sourceSets.named("mainKt24") { kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatKt24/kotlin")) }`; `mainKt24.resources.setSrcDirs(listOf("src/main/resources"))` (mirrors lines 93-103, with the compat seam swapped).
3. Extend the `configurations.configureEach { ... }` block (lines 117-140) with a `mainKt24`/`testKt24` branch forcing `kotlin-compiler`/`kotlin-annotation-processing` to `kettleKotlinLine24Version`.
4. `readKotlinLineLedger("kt24")` (mirrors lines 201-206) — **requires `kotlin-line-exclusions/kt24.txt` to already exist on disk**, even empty, before this line can evaluate (Gradle configuration-time, unconditional read — see Pitfall 2).
5. `sourceSets.create("testKt24")`; wire it to `src/test/kotlin` with `API-ABSENT` source exclusions; `associateWith(mainKt24)` (mirrors lines 210-235).
6. `dependencies { "mainKt24CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine24Version"); kettlePluginMainDeps("mainKt24Implementation"); "testKt24Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine24Version"); "testKt24Implementation"(libs.kctfork.core.kt24); kettlePluginTestDeps("testKt24Implementation", "testKt24RuntimeOnly") }` (mirrors lines 249-265).
7. New `kctforkFixtureKt24 = detachedJarProbe("kctforkFixtureKt24")`, fed `kotlin-stdlib:2.4.21` + `kotlin-reflect:2.4.21` (mirrors lines 83-84, 270-273).
8. `tasks.register<Test>("testKt24") { ... }` (mirrors lines 356-381/385-408 exactly, including the `kctforkFixtureKt24Files` jvm-arg-provider capture for configuration-cache safety).

No new mechanism is required anywhere in this list — every step is a parameterized repeat of an existing,
working block.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|--------------|-----|
| Selecting which Kotlin line a build/test targets | A `-PkotlinVersion`-style flag for the new line | Task name only (`testKt24`), exactly like `testKt19`/`testKt20` | `-PkotlinVersion` is reserved exclusively for the current/default line's own single build-time pin (explicit repo convention, every existing comment says so); conflating the two would let a stray flag change what the DEFAULT build compiles against |
| Forcing kctfork's bundled compiler to the pinned patch | A new dependency-substitution rule, a new Gradle configuration mechanism, or a BOM | The existing `configurations.configureEach { resolutionStrategy.eachDependency { ... } }` block, extended with one more `mainKt24`/`testKt24` name-prefix branch | Already proven across 3 existing lines, including a LARGER 2-patch gap (`1.9.23`→`1.9.25`); `testKt24`'s own gap is only 1 patch, smaller than any existing precedent |
| Populating `kt24.txt` | Copying `kt19.txt`/`kt20.txt` entries forward, or writing speculative exclusions before running the suite | Start header-only; run `./gradlew :kettle-compiler-plugin:testKt24 --rerun`; add only real, observed failures | `readKotlinLineLedger` is a hard, unconditional, configuration-time read — the file must exist, but its CONTENT must come only from a real run (Pattern 2, ARCHITECTURE.md; Anti-Pattern 3, ARCHITECTURE.md) |

**Key insight:** Nothing in this phase needs new Gradle machinery. The entire job is "copy an existing block
four more times with four more parameter values," plus one real-run confirmation. Any new abstraction
(a shared parametrized helper) is explicitly deferred to Phase 110 (KTMATRIX-05) — do not refactor the
hand-duplicated shape in this phase; add the fourth copy in the existing hand-duplicated style so Phase 110 has
all four shapes to generalize from.

## Common Pitfalls

### Pitfall 1: Copying `testKt20`'s narrower opt-in set instead of the default test compilation's wider one

**What goes wrong:** `./gradlew testKt24` fails to compile `src/test/kotlin/.../KettleTastyPipelineTest.kt`
with an opt-in-required diagnostic on `CompilerConfiguration()`'s no-arg constructor.
**Why it happens:** `testKt20` (an OLDER line) genuinely lacks the `CompilerConfiguration.Internals` marker, so
its own opt-in list correctly omits it — but `testKt24` genuinely HAS the marker (confirmed by jar-entry
listing above), so omitting the opt-in is a real miss, not a correct mirror.
**How to avoid:** Add BOTH `UnsafeDuringIrConstructionAPI` and `CompilerConfiguration.Internals` to the
`testKt24` compilation, matching the default `test` compilation's own opt-in set (see Code Examples).
**Warning signs:** A compile error (not a runtime test failure) naming `CompilerConfiguration` and an opt-in
requirement, the first time `testKt24` is configured/run.

### Pitfall 2: Forgetting `kotlin-line-exclusions/kt24.txt` must exist, even empty, BEFORE `build.gradle.kts` references it

**What goes wrong:** Gradle configuration fails outright (not a test failure — the whole build cannot configure)
the moment `readKotlinLineLedger("kt24")` is added to `build.gradle.kts` if the file does not yet exist on disk.
**Why it happens:** `providers.fileContents(...).asText.get()` is an unconditional, configuration-time read with
no "file absent → empty list" fallback built into the shared helper.
**How to avoid:** Create `kotlin-line-exclusions/kt24.txt` (header comment only, copy the header format from
`kt19.txt`/`kt20.txt`, zero entries) in the SAME commit/step as wiring `mainKt24`/`testKt24`, never after.
**Warning signs:** A Gradle configuration-phase error (not a test-execution error) the first time the new block
is added.

### Pitfall 3: The `kettle-testkit` module's existing `Kt24`/`kt24` identifiers mean something DIFFERENT and are now STALE

**What goes wrong:** Confusing `kettle-testkit`'s own `skewFixtureKt24Jar`/`kt24Jar`/`"Kt24"` label (in
`kettle-testkit/build.gradle.kts:489-490`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt`,
`.../consumer/VersionSkewConsumerProofTest.kt`) with this phase's new, differently-scoped `testKt24`/`mainKt24`
identifiers in `kettle-compiler-plugin`.
**Why it happens:** `kettle-testkit`'s `"Kt24"` label is bound to `kettlePinnedKotlinVersion`
(`kettle-testkit/build.gradle.kts:35-37`, literally `= kettleKotlinVersion`), i.e. the CURRENT, MOVING line —
**today that resolves to `2.5.0-Beta2`, NOT 2.4.x at all.** The name was given when the current line genuinely
was in the 2.4.x family and was never renamed when `kettleKotlinVersion` moved on. This is a real, pre-existing,
out-of-scope naming-staleness bug (same shape as what Phase 108 fixed for version literals, but for an
identifier) — confirmed by reading `kettle-testkit/build.gradle.kts:35-37` and `:489-490` directly.
**How to avoid:** Do not rename `kettle-testkit`'s `Kt24` identifiers in this phase (different module, out of
this phase's own scope and success criteria). Do flag this clearly in the plan/summary so a future reader does
not assume `kettle-testkit`'s `"kt24"` string means "frozen Kotlin 2.4.x" — it does not, as of this session.
Consider naming it as a new deferred item (parallel to Phase 108's `deferred-items.md`) rather than fixing it
here.
**Warning signs:** Any grep for `kt24`/`Kt24` across the repo during this phase will surface BOTH the new,
correct `kettle-compiler-plugin` identifiers AND the old, stale `kettle-testkit` ones — read the surrounding
context (which `gradle.properties` key each one actually resolves) before treating a match as this phase's own
work.

### Pitfall 4: Assuming "zero new exclusions" means "no real run needed"

**What goes wrong:** Skipping the actual `./gradlew testKt24` invocation and writing `kt24.txt` as
permanently-empty on the strength of the "already proven" framing alone.
**Why it happens:** The phase description's own framing ("already-measured, already-passing configuration")
is about `2.4.20` exactly, not `2.4.21` — the two differ by one real patch release, and kctfork's own driver
is being pointed at a Kotlin patch it does not literally bundle (a 1-patch override, not a 0-patch exact match).
**How to avoid:** Run the suite for real after wiring, exactly as ROADMAP success criterion 1 requires
("passing with zero new exclusions beyond what the pre-existing configuration already showed" — an empirical
claim, not an assumed one). Budget real wall-clock time for this (see Validation Architecture below).
**Warning signs:** A `kt24.txt` with zero entries but no corresponding fresh JUnit XML / console log to cite as
evidence.

## Code Examples

### Reading the pinned line version (verified pattern, `build.gradle.kts:61-64`)
```kotlin
val kettleKotlinLine24Version: String = findTypedProperty<String>("kettleKotlinLine24Version")
    ?: error("kettleKotlinLine24Version (gradle.properties) is not set")
```

### Source-set wiring (verified pattern, `build.gradle.kts:93-103`, compat seam swapped to `compatKt24`)
```kotlin
val mainKt24 = sourceSets.create("mainKt24")
kotlin.sourceSets.named("mainKt24") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatKt24/kotlin"))
}
mainKt24.resources.setSrcDirs(listOf("src/main/resources"))
```

### Dependency-version force (verified pattern, `build.gradle.kts:117-140`, new branch)
```kotlin
configurations.configureEach {
    // ... existing kt19/kt20 branches unchanged ...
    if (name.startsWith("mainKt24") || name.startsWith("testKt24")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" &&
                (requested.name.startsWith("kotlin-compiler") ||
                    requested.name.startsWith("kotlin-annotation-processing"))
            ) {
                useVersion(kettleKotlinLine24Version)
                because("kettle-compiler-plugin mainKt24/testKt24 line pin")
            }
        }
    }
}
```

### Test task registration (verified pattern, `build.gradle.kts:385-408`)
```kotlin
tasks.register<Test>("testKt24") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine24Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt24"].output.classesDirs
    classpath = sourceSets["testKt24"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        for (it in runtimeExcludedKt24) {
            excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.'))
        }
    }
    val kctforkFixtureKt24Files = files(kctforkFixtureKt24)
    inputs.files(kctforkFixtureKt24).withPropertyName("kctforkFixtureKt24Classpath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val stdlibJar = kctforkFixtureKt24Files.single { it.name.startsWith("kotlin-stdlib-") }
            val reflectJar = kctforkFixtureKt24Files.single { it.name.startsWith("kotlin-reflect-") }
            listOf(
                "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
            )
        },
    )
}
```

### `kt24.txt` initial (header-only) content, mirroring `kt19.txt`/`kt20.txt`'s real header verbatim
```
# One entry per line: <TestClassSimpleName or TestClassSimpleName#method> | <CATEGORY> | <reason>
# CATEGORY: API-ABSENT (excluded from the source set, Kotlin file never compiled on this line),
# CONSTRUCT-ABSENT, K1-BEHAVIOURAL, FIXTURE-CLASSPATH, CEILING, OTHER (excluded via test filter).
# Every entry must carry a reason -- no silent exclusions.
```
(No entries below the header until the real run names a genuine failure.)

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---------------|-------------------|---------------|--------|
| `2.4.20` as the "latest 2.4.x" reference (pre-Phase-108 docs, and the milestone-level ARCHITECTURE.md table) | `2.4.21` is the real, verified latest 2.4.x patch | `2.4.21` released 2026-10-08 per JetBrains' own GitHub releases page (cited in milestone STACK.md); re-confirmed here directly against Maven Central `maven-metadata.xml` (`lastUpdated 20261021085504`) | This phase's own pin must be `2.4.21`, matching the roadmap's already-correct success-criterion wording — no correction needed to the roadmap itself, only to not accidentally regress to `2.4.20` out of habit from the milestone-level docs |
| `compatKt24` framed only as "the directory 2.4.20 needed" | `compatKt24` is still part of the DEFAULT `main` today (`kettleKotlinVersion=2.5.0-Beta2`), unrelated to whether `mainKt24` (the new frozen task) exists | Confirmed by reading `build.gradle.kts:24-26` directly — `compatKt24` is not retired by this phase, it is dual-purposed (used by both the moving current line and, after this phase, the new frozen `mainKt24`) | No risk of accidentally removing `compatKt24` while "freezing" 2.4.x — it stays wired into default `main` exactly as before |

## Open Questions

1. **Should `testAllKotlinLines` be extended to include `testKt24` in this phase, or deferred to Phase 113?**
   - What we know: `testAllKotlinLines` today depends on `"test", "testKt19", "testKt20"` (`build.gradle.kts:413-417`).
     `REQUIREMENTS.md`'s traceability table maps KTMATRIX-06 ("`testAllKotlinLines` runs all six line suites
     together") to Phase 113, and this phase's own 3 ROADMAP success criteria say nothing about
     `testAllKotlinLines`.
   - What's unclear: Whether "all six" is a strict single-phase deliverable (Phase 113 only) or whether
     incrementally adding each new task as it lands (the way `testKt19`/`testKt20` were both added when THEY
     landed) is expected and harmless.
   - Recommendation: Leave `testAllKotlinLines` untouched in this phase (add only `testKt24` the Gradle task,
     not the aggregate). This keeps the phase's own diff strictly scoped to its 3 stated success criteria and
     avoids any ambiguity about whether KTMATRIX-06 was partially satisfied early. Low cost either way — flag
     for the plan checker to confirm against the literal ROADMAP wording at plan-review time.
2. **Exact wall-clock cost of the real `testKt24` run.** The `kettle-gradle-build-hygiene` skill notes
   single-module Gradle test runs "can take minutes" and that a full `./gradlew build --continue` gate takes
   50-60+ minutes; `testKt24` alone (one `Test` task, not a full-module gate) should be much cheaper, but no
   historical timing for an ISOLATED `testKtNN`-style task run exists in this repo's own skill notes. Budget a
   background-launched run with bounded polling (`grep -n '^BUILD' LOG` at 15s+ intervals) per that skill, and
   do not assume it is fast just because the configuration is "already proven."

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` set per `configureKettlePluginTest()`) |
| Quick run command | `./gradlew :kettle-compiler-plugin:testKt24 --tests 'SomeSpecificTest' --rerun` (once the task exists) |
| Full suite command | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` (run in background per `kettle-gradle-build-hygiene`, poll `grep -n '^BUILD' LOG`) |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| KTMATRIX-01 | `testKt24` compiles and runs the full shared `src/test/kotlin` suite against Kotlin `2.4.21` paired with kctfork `0.14.0`, with zero (or fully-justified) exclusions | integration (whole-suite Gradle `Test` task, in-process kctfork compiler, real JVM) | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` | ❌ Wave 0 — the task itself does not exist yet; must be created as this phase's own deliverable before it can be run |

### Sampling Rate

- **Per task commit:** After wiring (gradle.properties key, catalog alias, source sets, task registration,
  header-only `kt24.txt`), run `./gradlew :kettle-compiler-plugin:testKt24 --rerun` once to get the FIRST real
  signal — expect either a clean pass or a short, specific list of compile/runtime failures to classify into
  `kt24.txt`.
- **Per wave merge / phase gate:** Re-run `./gradlew :kettle-compiler-plugin:testKt24 --rerun` fresh (no
  up-to-date caching) as the final gate before closing the phase, citing the JUnit XML pass/exclude counts in
  the closing summary (per `kettle-gradle-build-hygiene`'s standing rule to confirm counts from
  `build/test-results`, not console output alone).
- **Phase gate:** `testKt24` green (or every exclusion in `kt24.txt` carrying a real, reviewed, non-Kettle-bug
  reason) before `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] `gradle.properties` — add `kettleKotlinLine24Version=2.4.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt24 = { module = "dev.zacsweers.kctfork:core", version = "0.14.0" }`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt` — create, header-only, zero entries (must exist
      before `build.gradle.kts` can reference it — hard Gradle configuration-time prerequisite, see Pitfall 2)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add the `mainKt24`/`testKt24` source sets, the
      `resolutionStrategy` branch, the `kctforkFixtureKt24` detached probe, the dependency declarations, and the
      `testKt24` `Test` task registration with BOTH per-compilation opt-ins on `testKt24` (see Pitfall 1 /
      Code Examples)
- [ ] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure is already fully in place and
      proven by the three existing legs (default `test`, `testKt19`, `testKt20`)

## Sources

### Primary (HIGH confidence)

- `kettle-compiler-plugin/build.gradle.kts` (read in full, this session) — the real, current `testKt19`/`testKt20`/
  default-`test` wiring this phase clones, including the exact per-compilation opt-in blocks (lines 24-27, 33-48,
  93-140, 201-276, 350-417)
- `gradle.properties` (read in full) — the real `kettleKotlinLine19Version`/`kettleKotlinLine20Version`/
  `kettleKotlinVersion` keys and their rationale comments
- `gradle/libs.versions.toml` (read in full) — the real `kctfork-core-kt19`/`kctfork-core-kt20` catalog aliases
  and the unversioned `kctfork = "0.14.0"` top-level pin
- `docs/COMPATIBILITY.md` (read in full) — confirms the current-line row already reads `2.5.0-Beta2`/kctfork
  `0.14.0` post-Phase-108, and that `2.4.x` deliberately has no table row yet
- `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`, `kt20.txt` (read in full) — real ledger format,
  categories, and the `K1-BEHAVIOURAL` ground-truth-test entries that reference "the current 2.4.20 compiler"
  explicitly (these three entries are excluded on BOTH kt19 and kt20 today because they assert whatever the
  CURRENT line's own behavior is — relevant context, not something this phase needs to touch)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt` (read in
  full) — confirms this ground-truth test calls `KettleCompilation.compile(...)` directly (not via kctfork) and
  its hardcoded expectations were measured against "the pinned kotlinc 2.4.0" per its own KDoc; a 2.4.21 run is
  expected, not confirmed, to reproduce the same bytecode shape (same minor line, unstable SPI area)
- `kettle-testkit/build.gradle.kts` (targeted read, lines 30-44, 384-490, 987-990) and
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` /
  `.../consumer/VersionSkewConsumerProofTest.kt` (grep + targeted read) — confirms the real, STALE `"Kt24"`
  identifier collision described in Pitfall 3
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kettle-gsd-phase-workflow/SKILL.md`
  (read in full) — background-gate polling discipline, fresh-run discipline, phase-scope-narrowing discipline
- `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, `.planning/ROADMAP.md` (Phase 108/109/110 sections, read
  directly) — exact success criteria and requirement-to-phase traceability used to bound this phase's scope
- `.planning/phases/108-stale-docs-correctness-fix/108-01-SUMMARY.md`,
  `.planning/phases/108-stale-docs-correctness-fix/deferred-items.md` (read in full) — confirms the
  `gradle/libs.versions.toml:48` CI-gate offender is pre-existing, unrelated to Phase 109, and already flagged
  for Phase 113
- Maven Central `maven-metadata.xml` for `org.jetbrains.kotlin:kotlin-compiler` (fetched live, 2026-11-03) —
  confirms `2.4.21` is the real final 2.4.x patch
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.14.0/core-0.14.0.pom` (fetched live, 2026-11-03)
  — confirms the exact bundled `kotlin-compiler-embeddable:2.4.20` dependency
- Direct jar-entry listings of `kotlin-compiler-2.4.20.jar`, `-2.4.21.jar`, `-2.5.0-Beta2.jar` (downloaded live
  from Maven Central, 2026-11-03, `unzip -l`) — confirms byte-identical presence of
  `CompilerConfiguration$Internals.class` (961 bytes in all three) and `UnsafeDuringIrConstructionAPI.class`
  (846 bytes in all three), the basis for Pitfall 1 / the Code Examples opt-in set

### Secondary (MEDIUM confidence)

- `.planning/research/SUMMARY.md`, `STACK.md`, `ARCHITECTURE.md` (milestone-level, read in full) — the
  kctfork↔Kotlin pairing table and generic per-line build order; re-verified (not merely trusted) against the
  live Maven Central/jar sources above where this phase's own scope touches them

### Tertiary (LOW confidence)

- None used for this phase's load-bearing claims — every claim above traces to a primary source.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — version numbers and the kctfork↔Kotlin pairing re-verified live against Maven Central,
  not merely carried over from milestone-level research
- Architecture: HIGH — every Gradle pattern is a direct read of this repo's own existing, working code; the one
  genuinely new finding (opt-in set) is verified by direct jar-entry inspection, not inferred
- Pitfalls: HIGH for the opt-in and ledger-file-existence pitfalls (both independently verified this session);
  MEDIUM for whether the `AbstractMemberDefaultGroundTruthTest`-style ground-truth tests reproduce byte-identical
  output at `2.4.21` vs. the originally-measured `2.4.20` (same minor line, high prior, but not independently
  re-measured by running the compiler — only confirmed by this phase's own real `testKt24` run)

**Research date:** 2026-11-03
**Valid until:** Treat Kotlin/kctfork version facts as valid for this phase's own execution window only — Kotlin
ships continuously and Maven Central's `2.4.x` line could in principle gain a later patch before this phase
executes; re-run the `maven-metadata.xml` check at implementation time if more than a few days elapse.

---
*Research completed: 2026-11-03*
*Ready for planning: yes*
