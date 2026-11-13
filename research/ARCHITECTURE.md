# Architecture Research

**Domain:** Gradle multi-version test-matrix integration (Kettle `kettle-compiler-plugin` Kotlin-line scaling)
**Researched:** 2026-11-03
**Confidence:** HIGH for Gradle-file wiring and CI wiring (read directly from the real files); MEDIUM for exact
kctfork↔Kotlin version pairings for 2.1/2.2/2.3 (WebFetch against the real kctfork GitHub releases page, not
Context7 — kctfork has no Context7 entry); HIGH for the 2.4.x freeze pairing (it is the value already running
in this repo today, before the `kettleKotlinVersion` bump captured in `gradle.properties`/git log); LOW for
which `compatKtNN`/`compatPre22`-style source directories each new line's `mainKtNN` will need (requires
code-level API-shape investigation per line, not resolvable from the Gradle files alone).

## Standard Architecture

### System Overview

```
┌──────────────────────────────────────────────────────────────────────────────────┐
│ gradle.properties  (single source of truth for every pinned version)             │
│   kettleKotlinLine19Version=1.9.25   kettleKotlinLine20Version=2.0.21            │
│   kettleKotlinLine21Version=<NEW>    kettleKotlinLine22Version=<NEW>             │
│   kettleKotlinLine23Version=<NEW>    kettleKotlinLine24Version=<NEW, frozen>     │
│   kettleKotlinVersion=2.5.0-Beta2        (current/default line, moving target)   │
├──────────────────────────────────────────────────────────────────────────────────┤
│ gradle/libs.versions.toml  (frozen kctfork pin PER line, never bumped alone)      │
│   kctfork-core-kt19=0.4.1   kctfork-core-kt20=0.6.0                              │
│   kctfork-core-kt21=<NEW>   kctfork-core-kt22=<NEW>                             │
│   kctfork-core-kt23=<NEW>   kctfork-core-kt24=<NEW, = today's unversioned        │
│                                                   `kctfork` alias, 0.14.0>       │
├──────────────────────────────────────────────────────────────────────────────────┤
│ kettle-compiler-plugin/build.gradle.kts                                          │
│  ┌─────────────┐ ┌─────────────┐        ┌─────────────┐  ┌─────────────┐        │
│  │ mainKt19    │ │ mainKt20    │  ...   │ mainKt23    │  │ mainKt24    │        │
│  │ (compiles   │ │ (compiles   │        │ (NEW)       │  │ (NEW,       │        │
│  │ shared      │ │ shared      │        │             │  │ freezes     │        │
│  │ src/main)   │ │ src/main)   │        │             │  │ today's     │        │
│  └──────┬──────┘ └──────┬──────┘        └──────┬──────┘  │ default     │        │
│         │ associateWith  │                      │         │ main)       │        │
│  ┌──────┴──────┐ ┌──────┴──────┐        ┌──────┴──────┐  └──────┬──────┘        │
│  │ testKt19    │ │ testKt20    │  ...   │ testKt23    │  ┌──────┴──────┐        │
│  │ (filters by │ │ (filters by │        │ (NEW)       │  │ testKt24    │        │
│  │ kt19.txt)   │ │ kt20.txt)   │        │             │  │ (NEW)       │        │
│  └─────────────┘ └─────────────┘        └─────────────┘  └─────────────┘        │
│         ▲               ▲                      ▲                 ▲              │
│         │               │                      │                 │              │
│   kotlin-line-exclusions/kt19.txt ... kt20.txt ... kt21.txt(NEW) ... kt24.txt(NEW)│
├──────────────────────────────────────────────────────────────────────────────────┤
│ tasks.register("testAllKotlinLines") { dependsOn("test","testKt19","testKt20",   │
│                                          "testKt21","testKt22","testKt23",        │
│                                          "testKt24")  }         [EXTENDED]        │
├──────────────────────────────────────────────────────────────────────────────────┤
│ .github/workflows/ci.yml                                                         │
│   "Build and test" step: ./gradlew build :kettle-compiler-plugin:testKt19        │
│     :kettle-compiler-plugin:testKt20 :kettle-compiler-plugin:testKt21 ...         │
│     :kettle-compiler-plugin:testKt24 --continue -PscalaTestVersion=...  [EXT.]    │
│   "Assert no version literal hardcoded" step: KOTLIN21/22/23/24 vars added [EXT.] │
│   "Assert compatibility table lists every tested version" step: keys added [EXT.] │
├──────────────────────────────────────────────────────────────────────────────────┤
│ docs/COMPATIBILITY.md  (table rows + "Not covered" + CI command example) [EXT.]   │
└──────────────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation (this repo's existing pattern) |
|-----------|----------------|------------------------|
| `gradle.properties` | Single source of truth for every pinned Kotlin-line version; readable from both settings scope and project scope | One `kettleKotlinLineNNVersion=<patch>` key per line, with a comment block explaining what the key does and does NOT affect (mirrors the existing `kettleKotlinLine19Version`/`kettleKotlinLine20Version` comment) |
| `gradle/libs.versions.toml` | Frozen, permanent kctfork-version-per-Kotlin-line pins, isolated from the production `kctfork` alias used by the current/default line | One `kctfork-core-ktNN = { module = "dev.zacsweers.kctfork:core", version = "<X>" }` alias per line, commented "never bumped independently" |
| `kotlin-line-exclusions/ktNN.txt` | Ledger of real, reviewed test exclusions for that line, each with a category (`API-ABSENT`/`CONSTRUCT-ABSENT`/`K1-BEHAVIOURAL`/`FIXTURE-CLASSPATH`/`CEILING`/`OTHER`) and a mandatory reason | Plain `|`-delimited text file, parsed by `readKotlinLineLedger()` in `build.gradle.kts`; starts as a header-only placeholder, is populated iteratively by actually running the suite |
| `kettle-compiler-plugin/build.gradle.kts` | Wires one `mainKtNN`/`testKtNN` source-set pair, one line-scoped `resolutionStrategy.eachDependency` force, one `kctforkFixtureKtNN` detached probe, and one `testKtNN` `Test` task per line | Mechanical copy of the existing `testKt19`/`testKt20` blocks, parameterized by line number |
| `.github/workflows/ci.yml` | Runs every `testKtNN` task on every CI build, and guards that every version literal lives only in `gradle.properties` and is reflected in `docs/COMPATIBILITY.md` | Extend the `Build and test` step's gradle invocation and both `grep`-based assertion steps |
| `docs/COMPATIBILITY.md` | User-facing record of exactly what is tested, with real (not projected) pass/exclude counts | New table row per line, "Not covered" bullet removed, CI command example updated |

## Recommended Project Structure (delta only — no new modules/directories beyond what's listed)

```
kettle-compiler-plugin/
├── build.gradle.kts                      # extended: +4 line blocks (kt21/22/23/24)
├── kotlin-line-exclusions/
│   ├── kt19.txt                          # unchanged
│   ├── kt20.txt                          # unchanged
│   ├── kt21.txt                          # NEW — starts header-only, grows via real runs
│   ├── kt22.txt                          # NEW — starts header-only, grows via real runs
│   ├── kt23.txt                          # NEW — starts header-only, grows via real runs
│   └── kt24.txt                          # NEW — starts header-only; strong prior (see below)
├── src/
│   ├── main/kotlin/                      # shared, unchanged
│   ├── compatPre22/kotlin/                # existing seam, reused by mainKt19/mainKt20 today
│   ├── compatKt19/kotlin/                 # existing, kt19-only seam
│   ├── compatKt20/kotlin/                 # existing, kt20-only seam
│   ├── compatKt24/kotlin/                 # existing, wired into the DEFAULT main today (see note below)
│   ├── compatKt21?/, compatKt22?/, compatKt23?/   # LIKELY needed, NOT yet determined (see Gaps)
│   └── test/kotlin/                      # shared, unchanged
gradle.properties                          # extended: +4 keys (kettleKotlinLineNNVersion)
gradle/libs.versions.toml                  # extended: +4 library aliases (kctfork-core-ktNN)
.github/workflows/ci.yml                   # extended: 3 existing steps touched, no new step/job
docs/COMPATIBILITY.md                      # extended: table rows + prose
```

### Structure Rationale

- No new Gradle **module** or CI **job axis** is introduced. The existing pattern deliberately scales by adding
  source sets and `Test` tasks *inside* `kettle-compiler-plugin`'s single `build.gradle.kts`, not by adding a
  Kotlin-version axis to the CI matrix (CI's only matrix axis is Scala 3 version). This was an explicit decision
  recorded in the project's own history (the now-archived `kettle-kctfork-version-pairing` skill): "Matrix-indexing
  kctfork did NOT extend the Scala CI matrix or the hand-run-only full-gate script." Extending to four more lines
  is pure repetition of that same shape, not a redesign.
- `kotlin-line-exclusions/*.txt` lives next to the module it gates (not centrally), same reasoning as the existing
  two files — the ledger is read by that module's own `build.gradle.kts` via a relative path.
- `compatKt24/kotlin` already exists and is wired into the **default** `main` source set today (`build.gradle.kts`
  lines 24-26), because `kettleKotlinVersion` (2.5.0-Beta2) is still the current/moving line and 2.4.20 was its
  immediately-preceding value. Once 2.4.x is frozen as its own `testKt24` line, this directory's role does not
  change — it stays part of shared/default `main` for as long as the current line keeps needing it; `mainKt24`
  would instead need whichever compat seam reproduces the **pre**-2.4.20-specific IR/API shape relative to the
  *current* line, the same role `compatPre22` plays for `mainKt19`/`mainKt20` today. This is a code-level
  decision, not a Gradle-wiring one — see Gaps.

## Architectural Patterns

### Pattern 1: Per-line source-set pair + line-scoped dependency force

**What:** Each tested Kotlin line gets its own `mainKtNN` + `testKtNN` Gradle source set, both compiling the
*same* shared `src/main/kotlin` / `src/test/kotlin` trees (plus that line's own compat-seam directory).
`configurations.configureEach { resolutionStrategy.eachDependency { ... useVersion(kettleKotlinLineNNVersion) } }`
forces `kotlin-compiler`/`kotlin-annotation-processing` to that line's pinned version, scoped by
**configuration-name prefix** (`mainKtNN*`/`testKtNN*`), never touching the default `main`/`test` configurations
and never using a `-PkotlinVersion` flag (the task **name** is the only selector).

**When to use:** Exactly this situation — proving the same compiled plugin bytecode tolerates several live
`kotlinc` API shapes, without maintaining N physically separate copies of the extractor source.

**Trade-offs:** Cheap to add (one more block, not a new module); but every new line multiplies
configuration-time cost (source-set creation, dependency resolution, ledger parsing) and full-local-build time
(`testAllKotlinLines` becomes 7 suites deep: default + kt19/20/21/22/23/24). Scales linearly, not cheaply.

**Example (mechanical shape to replicate per new line, abbreviated from the real kt19/kt20 blocks):**
```kotlin
val kettleKotlinLine21Version: String = findTypedProperty<String>("kettleKotlinLine21Version")
    ?: error("kettleKotlinLine21Version (gradle.properties) is not set")

val mainKt21 = sourceSets.create("mainKt21")
kotlin.sourceSets.named("mainKt21") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compat???/kotlin")) // seam TBD, see Gaps
}

val ledgerKt21 = readKotlinLineLedger("kt21")
val apiAbsentKt21 = ledgerKt21.filter { it.category == "API-ABSENT" }.map { it.target }
val runtimeExcludedKt21 = ledgerKt21.filter { it.category != "API-ABSENT" }.map { it.target }

val testKt21 = sourceSets.create("testKt21")
kotlin.sourceSets.named("testKt21") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    for (it in apiAbsentKt21) kotlin.exclude("**/$it.kt")
}
kotlin.target.compilations.named("testKt21") {
    associateWith(kotlin.target.compilations.getByName("mainKt21"))
}

tasks.register<Test>("testKt21") {
    testClassesDirs = sourceSets["testKt21"].output.classesDirs
    classpath = sourceSets["testKt21"].runtimeClasspath
    configureKettlePluginTest()
    filter { for (it in runtimeExcludedKt21) excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.')) }
    // + kctforkFixtureKt21 jvm-arg wiring, mirroring testKt19/testKt20
}
```

### Pattern 2: Ledger-file-first, empty-then-populated

**What:** `readKotlinLineLedger("ktNN")` unconditionally reads `kotlin-line-exclusions/ktNN.txt` at
**configuration time** via `providers.fileContents(...).asText.get()`. If `build.gradle.kts` references a line
whose ledger file does not exist on disk, Gradle configuration fails outright — before any test ever runs. This
means the file's existence (even empty/header-only) is a **hard prerequisite** for the task to be defined at
all, not an optional artifact produced later.

**When to use:** Every new line, in this exact order: (1) create the file with only the header comment and zero
entries, (2) wire the source sets/task referencing that empty file, (3) run the task for real, (4) edit the
*same* file in place as real compile/runtime failures are discovered, (5) re-run until green or fully justified.

**Trade-offs:** None really — this is the only viable order given `readKotlinLineLedger`'s unconditional read;
the alternative (making the read optional/defaulting to "no exclusions" when the file is absent) would be a
behavior change to shared code (`readKotlinLineLedger`), out of scope for "extend, don't redesign."

### Pattern 3: Reuse a just-verified pairing when a line is "frozen" off the current line

**What:** When `kettleKotlinVersion` moves forward (here: 2.4.20 → 2.5.0-Beta2, already committed in
`gradle.properties`/git history), the value it just moved off of becomes the natural next frozen line. Because
that value was, until the moment of the bump, the **default `test` task's own pin** — fully exercised by every
CI run with the exclusion count `docs/COMPATIBILITY.md` already records today ("full suite (601), nothing
excluded") — its `kettleKotlinLineNNVersion` and paired `kctfork-core-ktNN` values are already known with HIGH
confidence (`2.4.20` / `0.14.0`, the plugin's own pre-bump `kctfork`/`kettleKotlinVersion` values), and its
`ktNN.txt` ledger has a strong prior of staying empty, unlike a genuinely new line.

**When to use:** Any time the current line advances past a value that was previously the default `test` pin
itself (this is exactly what "a newly-frozen separate 2.4.x line" in this milestone's brief refers to). Do this
freeze in the **same change** that bumps `kettleKotlinVersion` off that value, so there is never a window where
that exact, previously-fully-tested configuration stops being tested at all.

**Trade-off:** Still requires actually running `testKt24` once wired, since `kettle-compiler-plugin`'s own
`src/main`/`src/test` could in principle have already started relying on something `kettleKotlinVersion`'s new
value (2.5.0-Beta2) added and 2.4.20 lacks — the empty ledger is a strong prior, not a certainty.

## Data Flow (build order — the literal sequencing the question asks for)

### Per-line build order (kt21/kt22/kt23, genuinely new lines)

```
1. Resolve kctfork↔Kotlin pairing (research step, no files touched)
        ↓
2. gradle.properties: add kettleKotlinLineNNVersion=<patch>
   gradle/libs.versions.toml: add kctfork-core-ktNN alias
        ↓  (pure data — safe, does not affect any task yet)
3. kotlin-line-exclusions/ktNN.txt: create, header-only, ZERO entries
        ↓  (file must exist before step 4 can configure successfully)
4. build.gradle.kts: add mainKtNN/testKtNN source sets, resolutionStrategy
   force, kctforkFixtureKtNN probe, dependencies, and the testKtNN Test
   task — all referencing the EMPTY ledger from step 3
        ↓  (`:kettle-compiler-plugin:testKtNN` now exists and is invocable)
5. Run `./gradlew :kettle-compiler-plugin:testKtNN` for REAL, for the
   first time. Iterate:
     - compile failures → add API-ABSENT entries (excludes the .kt file
       from the testKtNN source set itself)
     - runtime failures → add CONSTRUCT-ABSENT / K1-BEHAVIOURAL /
       FIXTURE-CLASSPATH / CEILING / OTHER entries, each with a reviewed,
       non-Kettle-bug reason
     - re-run after every ledger edit, until green or fully justified
   (step 3's placeholder and step 5's final file are the SAME file,
   edited in place — not two separate artifacts)
        ↓
6. testAllKotlinLines.dependsOn(...) += "testKtNN"
        ↓
7. .github/workflows/ci.yml:
     - "Build and test" step command += :kettle-compiler-plugin:testKtNN
     - "Assert no version literal hardcoded" step += KOTLINNN var,
       added to both the existence-check loop and the grep offenders list
     - "Assert compatibility table lists every tested version" step's
       `for k in ...` loop += kettleKotlinLineNNVersion
        ↓
8. docs/COMPATIBILITY.md: new table row with the REAL counts from step 5/7's
   green run, remove the line from "Not covered", update the CI command
   example and the testAllKotlinLines suite count
```

### Per-line build order (kt24, the freeze-off-current-line special case)

```
1. Pairing already known: kettleKotlinLine24Version=2.4.20,
   kctfork-core-kt24 = 0.14.0 (today's unversioned `kettleKotlinVersion`/
   `kctfork` alias values, captured in the SAME change that bumps
   kettleKotlinVersion forward to 2.5.0-Beta2's successor)
        ↓
2-4. Identical mechanical steps to the generic flow above, but ktNN.txt
     starts with a strong (not certain) prior of staying empty, since this
     exact pin passed the full 601-test suite with zero exclusions as the
     DEFAULT `test` task immediately before the freeze
        ↓
5. Still run testKt24 for real at least once post-freeze — do not assume
   the empty ledger without one confirming CI run
        ↓
6-8. Same as the generic flow
```

### Key ordering constraints

1. **Ledger file existence precedes task definition precedes ledger population.** The empty file is not
   optional scaffolding — `readKotlinLineLedger` fails configuration without it.
2. **CI wiring precedes nothing upstream of it** — the three `ci.yml` edits (build command, two assertion
   steps) can only be made meaningfully after the local `testKtNN` task is green, since the assertion steps
   would otherwise fail CI on a line still mid-exclusion-discovery.
3. **Docs come last** — `docs/COMPATIBILITY.md`'s own CI-enforced invariant ("every cell above is a real test
   run on every CI build, not a claim read off release notes") means the table can only be written from a
   result that has actually been observed, which requires steps 1-7 to have already happened.
4. **`testAllKotlinLines` and `ci.yml`'s build command update independently** — nothing requires one before
   the other; both simply need the `testKtNN` task (step 4) to already exist and be runnable.

## Scaling Considerations

| Scale | Architecture Adjustments |
|-------|--------------------------|
| 3 lines (today: default+kt19+kt20) | Current shape, no changes needed |
| 7 lines (this milestone: default+kt19+kt20+kt21+kt22+kt23+kt24) | Same shape, repeated 4 more times; `testAllKotlinLines` and the CI `Build and test` step both grow linearly; full local build time roughly doubles (3→7 suites) |
| Beyond ~7-8 lines | Worth reconsidering whether every line still needs a FULL separate `mainKtNN`/`testKtNN` pair vs. consolidating older, long-stable lines (e.g. collapsing kt19+kt20 behind a lighter smoke-only check) — not needed yet, flagged only because the per-line boilerplate in `build.gradle.kts` is already ~60 lines/line and is purely additive today |

### Scaling Priorities

1. **First bottleneck:** Local full-build wall-clock time (`testAllKotlinLines` running 7 full kctfork-driven
   suites back to back, each spinning up an in-process `kotlinc`). Mitigate by keeping `testAllKotlinLines` out
   of `check` (already the case) and relying on CI's `--continue` + per-job Scala-version parallelism rather
   than Kotlin-line parallelism.
2. **Second bottleneck:** Ledger-maintenance burden — 7 lines' worth of `kotlin-line-exclusions/*.txt` to keep
   accurate as `src/main/kotlin`/`src/test/kotlin` evolve. No new mechanism needed yet; this is inherent to the
   pattern and already true at 2 lines today.

## Anti-Patterns

### Anti-Pattern 1: Adding a Kotlin-line axis to the CI matrix

**What people do:** Instinctively reach for a `strategy.matrix` axis (`kotlin-line: [19, 20, 21, 22, 23, 24]`)
alongside the existing Scala-version axis, since that is the conventional way to scale a test matrix in GitHub
Actions.
**Why it's wrong:** This repo already explicitly rejected that shape (documented in the archived
`kettle-kctfork-version-pairing` skill) — a Kotlin-line axis would multiply job count by the Scala axis for no
benefit, since every Kotlin line already runs inside every Scala-version job today via plain task names on the
command line.
**Do this instead:** Keep the single `build` job per Scala version; extend its one `./gradlew ... --continue`
command with the new task names.

### Anti-Pattern 2: Selecting a line via `-PkotlinVersion` instead of a task name

**What people do:** Try to parameterize which line runs via a Gradle property flag, since that is how the
*current* line (`kettleKotlinVersion`/`-PkotlinVersion`) is selected.
**Why it's wrong:** `-PkotlinVersion` is reserved exclusively for overriding the single current/default
line's own build-time pin; every comment in `build.gradle.kts` touching `kettleKotlinLineNNVersion` explicitly
calls out "never selected with `-PkotlinVersion`" — conflating the two would let a stray flag silently change
which compiler the *default* `main`/`test` build against, defeating the whole point of pinning historical lines.
**Do this instead:** Each line is selected purely by which **task name** (`testKt21`, etc.) is invoked; the
version is baked into that task's own source-set dependency declarations.

### Anti-Pattern 3: Hand-writing exclusion entries before the task can run

**What people do:** Try to anticipate exclusions up front (e.g., copy kt20's `ArrowEither*`/context-parameter
`CONSTRUCT-ABSENT` entries onto kt21/kt22 "since they're probably still true") without ever running `testKtNN`.
**Why it's wrong:** Entries must reflect an actually-observed compile or runtime failure on that specific line
with that specific paired kctfork version — kt21/22/23 sit on the *other side* of several of kt20's documented
absences (e.g. `ExperimentalExtendedContracts` and `context(...)` parameters both landed in Kotlin 2.2, so they
are very likely **present**, not absent, starting at kt22), so copying kt20's ledger forward would silently
assert false things and could hide real newly-introduced gaps instead of surfacing them.
**Do this instead:** Start every new `ktNN.txt` empty; populate only from a real, current run's actual failures.

## Integration Points

### External Dependency: kctfork (`dev.zacsweers.kctfork:core`)

| Line | Kotlin version (needs confirmation of exact final patch) | kctfork pairing | Confidence |
|------|------------------------------------------------------------|------------------|------------|
| 2.1.x | final patch TBD (2.1.0 confirmed to exist; later 2.1.x patches not checked) | kctfork `0.7.0` is the first release built against Kotlin 2.1.0; `0.7.1`'s changelog separately mentions a dependency bump to `2.1.10` but its release notes don't state a Kotlin-version requirement as plainly as 0.6.0/0.9.0/0.12.0/0.14.0 do | MEDIUM — verify against kctfork's own `gradle.properties`/changelog for the exact release, same method the archived `kettle-kctfork-version-pairing` skill used for kt19/kt20/current |
| 2.2.x | likely `2.2.20` (repo's own "final patch of the minor line" convention) | kctfork `0.9.0` states verbatim "requires 2.2.20 or later" | MEDIUM-HIGH |
| 2.3.x | likely `2.3.0`-line final patch (not checked beyond `.0`) | kctfork `0.12.0` is pinned to Kotlin `2.3.0` exactly; no later kctfork release targets a later 2.3.x patch specifically (`0.13.0` already moved to targeting `2.4.0`) | MEDIUM |
| 2.4.x (frozen) | `2.4.20` — this repo's own pre-bump `kettleKotlinVersion` value | kctfork `0.14.0` — this repo's own pre-bump unversioned `kctfork` alias value, "full suite (601), nothing excluded" per `docs/COMPATIBILITY.md` | HIGH — already running in this repo today |

Source: WebFetch against `https://github.com/zacsweers/kotlin-compile-testing/releases` (no Context7 entry
exists for kctfork). Kctfork has a documented hard compatibility cliff at `0.10.0` (2025-10-05, dropped Kotlin
1.x `ComponentRegistrar` support) — irrelevant to 2.1+ lines since they are already all-K2, but worth noting the
tool's own version history is not strictly monotonic with Kotlin-version coverage (e.g. `0.12.1` is a bugfix
release with no stated Kotlin-version change). Treat every pairing above as a starting hypothesis to confirm
against kctfork's real release notes before pinning in `gradle.properties`/`libs.versions.toml`, exactly as the
archived skill did for the three pairings already in production.

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `gradle.properties` ↔ `build.gradle.kts` | `findTypedProperty<String>("kettleKotlinLineNNVersion")` | Settings-scope-readable property, read identically to the existing two lines |
| `gradle/libs.versions.toml` ↔ `build.gradle.kts` | `libs.kctfork.core.ktNN` (auto-generated accessor from the TOML alias) | Catalog aliases are resolved at TOML-parse time, which is exactly why the Kotlin-line versions themselves live in `gradle.properties` instead (need `-P` override capability that catalog entries can't offer) — this asymmetry is deliberate and documented in `libs.versions.toml`'s own header comment |
| `kotlin-line-exclusions/ktNN.txt` ↔ `build.gradle.kts` | `providers.fileContents(...).asText.get()` inside `readKotlinLineLedger("ktNN")` | Configuration-cache-safe; unconditional read, so file must exist (even empty) before the build can configure |
| `build.gradle.kts`'s `testKtNN` task ↔ `.github/workflows/ci.yml` | Task name passed literally on the `./gradlew ...` command line in the "Build and test" step | No GitHub Actions-level coupling beyond the literal string; CI's two `grep`-based assertion steps separately guard that `gradle.properties` stays the only place version literals live and that `docs/COMPATIBILITY.md` mentions every one |
| `docs/COMPATIBILITY.md` ↔ CI | CI's "Assert the compatibility table lists every tested version" step `grep`s the doc for each `gradle.properties` value | This is an enforced (not just conventional) coupling — forgetting to update the doc fails CI, which also means the doc update (build-order step 8) must happen before/alongside merging the CI assertion-step extension in step 7, or the extended assertion will fail on the as-yet-unupdated doc |

## Gaps to Address (flagged for phase-specific research, not resolved here)

- **Compat-seam source directories per new line.** `mainKt19`/`mainKt20` both reuse `src/compatPre22/kotlin`
  plus their own `compatKt19`/`compatKt20` directories; the per-compilation opt-ins
  (`UnsafeDuringIrConstructionAPI`, `CompilerConfiguration.Internals`) are applied selectively based on which
  API shape each line's real `kotlin-compiler` jar exposes. Which of `compatPre22`, a new `compatKt21`,
  `compatKt22`, `compatKt23`, or none at all each new `mainKtNN` needs cannot be determined from the Gradle
  files alone — it requires compiling `src/main/kotlin` against each new line's real `kotlin-compiler` jar and
  observing what breaks, the same empirical process the ledger files themselves use. This is almost certainly
  this milestone's single largest source of real engineering work, not the Gradle wiring itself.
- **Exact final-patch Kotlin versions for 2.1.x/2.2.x/2.3.x** and their precise kctfork pairing releases need
  confirming against kctfork's own changelog/build file (not just release-notes prose), per the table above.
- **`docs/version-configuration.md`** is cross-referenced by `docs/COMPATIBILITY.md` ("see
  `version-configuration.md` for the full knob-by-knob breakdown") but was not in this research's read list —
  it likely also needs a new-keys update and should be checked during implementation.
- **The archived `kettle-kctfork-version-pairing` skill** (`.claude/skills/.archive/kettle-kctfork-version-pairing/SKILL.md`)
  documents exactly the kt19/kt20/current pairing decisions this milestone needs to replicate for four more
  lines; refreshing it (or writing its successor) with the new pairings/cliffs found is recommended so this
  knowledge doesn't live only in `gradle.properties` comments.

## Sources

- `kettle-compiler-plugin/build.gradle.kts` (read directly — the real testKt19/testKt20 wiring)
- `gradle.properties` (read directly — the real version-pin keys and their rationale comments)
- `gradle/libs.versions.toml` (read directly — the real kctfork catalog aliases)
- `docs/COMPATIBILITY.md` (read directly — the tested-combinations table and "How CI runs the matrix" section)
- `.github/workflows/ci.yml` (read directly — the real CI job, build command, and both grep-based assertion steps)
- `.claude/skills/.archive/kettle-kctfork-version-pairing/SKILL.md` (read directly — this repo's own prior-art
  record of the kt19/kt20/current kctfork pairing decisions and the "hard compatibility cliff" finding)
- `kettle-compiler-plugin/kotlin-line-exclusions/kt20.txt` (read directly — real ledger entry shape/categories)
- https://github.com/zacsweers/kotlin-compile-testing/releases (WebFetch, MEDIUM confidence — kctfork release
  history and stated Kotlin-version requirements per release, 0.7.0 through 0.14.0)
- Git history of this repo (`gradle.properties`'s `kettleKotlinVersion=2.5.0-Beta2` plus recent commit
  `5b4be526 chore: bump kotlin-metadata-jvm to 2.5.0-Beta2 to match kettleKotlinVersion`), confirming the 2.4.x
  freeze is reusing a value this exact repo validated at full-suite, zero-exclusion fidelity moments ago

---
*Architecture research for: Kettle Kotlin version-matrix extension (v0.18), Gradle/CI integration of
testKt21/testKt22/testKt23/testKt24*
*Researched: 2026-11-03*
