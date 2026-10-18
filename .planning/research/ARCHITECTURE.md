# Architecture Research

**Domain:** Real-world-library sweep test infrastructure for Kettle's `kettle-testkit` consumer-proof suite
**Researched:** 2026-10-18
**Confidence:** HIGH (all claims grounded in a direct read of the real source files named below, plus this
project's own `RETROSPECTIVE.md`/`research/PITFALLS.md` history — no claim here rests on the test files'
names alone)

## Standard Architecture

### System Overview (today, pre-v2.6)

```
┌──────────────────────────────────────────────────────────────────────────────┐
│  kettle-testkit/build.gradle.kts                                             │
│  ┌────────────────┐ ┌────────────────┐ ┌────────────────┐ ┌───────────────┐ │
│  │ arrowCoreProbe │ │ http4kProbe    │ │ okhttpProbe    │ │ atomicfuProbe │ │
│  │ (resolvable,   │ │ (resolvable,   │ │ (resolvable,   │ │  ...6 more    │ │
│  │  non-consumed  │ │  non-consumed  │ │  non-consumed  │ │  near-copies  │ │
│  │  Configuration)│ │  Configuration)│ │  Configuration)│ │               │ │
│  └───────┬────────┘ └───────┬────────┘ └───────┬────────┘ └──────┬────────┘ │
│          │ -Dkettle.arrowCore.files=...         (one -D flag per library,   │
│          │ -Dkettle.http4kJvm.files=...          all wired onto the SAME    │
│          │ -Dkettle.okhttpJvm.files=...          `:kettle-testkit:test` task)│
├──────────┴─────────────────────────────────────────────────────────────────┤
│  kettle-testkit/src/test/kotlin/.../consumer/*.kt   (ALL FLAT, NO INHERITANCE)│
│  ┌────────────────────┐ ┌─────────────────────┐ ┌──────────────────────────┐│
│  │ ArrowConsumerProof │ │ Http4kConsumerProof │ │ AtomicfuRealLibraryConsumer││
│  │ Test               │ │ Test                │ │ ProofTest  ...12 more     ││
│  │ - own files/libJar/ │ │ - own files/libJar/  │ │ - own files/libJar/       ││
│  │   siblings props   │ │   siblings props     │ │   siblings props          ││
│  │ - own derive()/     │ │ - own derive()/       │ │ - own derive()/           ││
│  │   deriveRecording() │ │   deriveRecording()   │ │   (duplicated per class)  ││
│  └──────────┬──────────┘ └──────────┬───────────┘ └─────────────┬────────────┘│
│             │  all call into shared, already-extracted utilities:            │
├─────────────┴────────────────────────────────────────────────────────────────┤
│  kettle-testkit/src/test/kotlin/.../testkit/*.kt   (the REAL shared kernel)   │
│  ConsumerJarOracle · DerivedJarResult · ScalaOracle · ClassFileFacts ·        │
│  DerivedTastyInspector · DerivedTastyLoadSweep · MemberRef · ScalaVersions    │
├────────────────────────────────────────────────────────────────────────────────┤
│  kettle-consumer (production module)                                         │
│  DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar) -- the  │
│  SAME real pipeline every real end user invokes via the Gradle artifact      │
│  transform / sbt / Mill plugins                                              │
├────────────────────────────────────────────────────────────────────────────────┤
│  Maven Central  (one HTTP(S) resolve per *Probe configuration, per full      │
│  :kettle-testkit:test invocation -- today already ~9 external library       │
│  coordinates + 3 Kotlin-compiler/stdlib lines, all on ONE task)              │
└────────────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation (measured in THIS repo) |
|-----------|----------------|------------------------|
| `<lib>Probe` Gradle `Configuration` | Resolve one real published GAV + its siblings/`kotlin-stdlib`, non-consumed, resolved-only | `configurations.create("xProbe") { isCanBeResolved = true; isCanBeConsumed = false }` + a `dependencies { "xProbe"("group:artifact:version") }` declaration — functionally a named detached-style resolve, NOT Gradle's literal `detachedConfiguration(...)` API |
| `:kettle-testkit:test` task wiring | Feed every probe's resolved file list into the JVM as one `-Dkettle.xJvm.files=<path-separated list>` system property | `inputs.files(xProbe)` + a captured `val xProbeFiles = files(xProbe)` + one line inside the single shared `CommandLineArgumentProvider` |
| Per-library `*ConsumerProofTest` class | Read its own system property, split `libJar`/siblings, call `DerivedJarAssembler.assemble`, assert diagnostics/skips, compile+run a hand-written Scala fixture | A flat, standalone Kotlin class — no shared base class, no shared interface, every method (`derive`/`deriveRecording`) copy-pasted with the library's own name substituted |
| `dev.kettle.testkit` utility layer | Genuinely shared, reused-not-copied helpers every proof class calls into | `ConsumerJarOracle` (compile/run against a `DerivedJarResult`), `ScalaOracle` (scalac invocation + matrix-leg reporting), `ClassFileFacts`/`DerivedTastyInspector`/`DerivedTastyLoadSweep` (bytecode/TASTY introspection), `MemberRef`, `ScalaVersions` |
| `DerivedJarAssembler` (`kettle-consumer`, production) | The real derivation pipeline — identical code path real end users hit via the Gradle/sbt/Mill delivery layers | `DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar): DerivedJar { jar, frontEndDiagnostics, skipped, mapperUnsupported, report }` |

## Recommended Project Structure

```
kettle-testkit/
├── build.gradle.kts
│   # ADD, do not restructure: one new `<lib>Probe` Configuration + one new
│   # -Dkettle.<lib>Jvm.files= line per v2.6 library, following the EXACT
│   # pattern arrowCoreProbe/http4kProbe/atomicfuProbe/... already establish.
│   # Group the 10+ new probe declarations under one clearly-labeled comment
│   # block ("v2.6 Community Build sweep libraries") so a future reader can
│   # tell milestone-scoped probes apart from targeted-bug-reproduction probes
│   # (arrowCoreProbe/http4kProbe/okhttpProbe exist because of a SPECIFIC bug,
│   # not a sweep) without reading every comment individually.
├── src/test/kotlin/dev/kettle/testkit/
│   ├── consumer/
│   │   ├── ArrowConsumerProofTest.kt            # existing, untouched
│   │   ├── Http4kConsumerProofTest.kt           # existing, untouched
│   │   ├── AtomicfuRealLibraryConsumerProofTest.kt       # existing precedent for THIS milestone's shape
│   │   ├── KtorClientCoreRealLibraryConsumerProofTest.kt # existing precedent
│   │   ├── SerializationCoreRealLibraryConsumerProofTest.kt # existing precedent
│   │   ├── <NewLib1>RealLibraryConsumerProofTest.kt      # v2.6: new, same shape, same naming convention
│   │   ├── <NewLib2>RealLibraryConsumerProofTest.kt      # v2.6: new, same shape
│   │   └── ... (10+ total, one file per swept library)
│   └── (shared utilities — ConsumerJarOracle, ScalaOracle, ClassFileFacts, etc. — UNCHANGED)
```

### Structure Rationale

- **One new file per library, `*RealLibraryConsumerProofTest.kt` naming:** this is not a new choice this
  milestone has to invent — it is **already the precedent `v2.1`'s KMP milestone set with three real
  libraries** (`AtomicfuRealLibraryConsumerProofTest`, `KtorClientCoreRealLibraryConsumerProofTest`,
  `SerializationCoreRealLibraryConsumerProofTest`), each a flat, independent class with its own
  `files`/`libJar`/`siblings` properties and its own private `derive(tmp)` helper — verified by direct read,
  not by name alone. v2.1 is the closest prior analog to v2.6's "sweep across N real libraries" shape (v2.1
  swept 3-5; v2.6 sweeps 10+), and it did NOT introduce a shared base class even at 3 near-identical files.
  v2.6 extending the exact same convention to 10+ is continuity, not a new decision.
- **No restructuring of `ArrowConsumerProofTest`/`Http4kConsumerProofTest`:** these two are NOT simple sweep
  proofs — they are deep, bug-specific regression suites (22 and 30+ test methods respectively, each pinned
  to a specific historical defect with its own skip-marker constants, evidence recorders, and multi-rung
  compile/execute probes). They share **zero inheritance** with each other today (confirmed by direct read:
  neither extends nor implements anything beyond JUnit defaults) and sit at a different point on the
  "depth vs breadth" spectrum than what v2.6 needs. Retrofitting them under a new shared base class to serve
  v2.6's shallower sweep need would risk real regression to two of the project's most heavily-relied-upon
  acceptance suites for a benefit v2.6 does not need from them.
- **The real shared kernel already exists and needs zero new abstraction to serve 10+ libraries:**
  `ConsumerJarOracle`, `ScalaOracle`, `ClassFileFacts`, `DerivedTastyInspector` in `dev.kettle.testkit` are
  genuinely reused (not copied) by every one of the ~15 existing consumer-proof classes today. These are
  the actual "kernel" the question asks about — not a base test class, but a shared *utility* layer invoked
  identically from independent test classes. v2.6 needs this same invocation, not a new one.

## Architectural Patterns

### Pattern 1: Per-library flat proof class, system-property-injected jar list

**What:** One `Configuration` resolves a real GAV; the Gradle test task injects its resolved file list as a
`-Dkettle.<lib>Jvm.files=<path-separated jars>` JVM system property; the test class reads it with
`System.getProperty(...) ?: error(...)`, splits off the "own" jar from the sibling/transitive jars, and
drives `DerivedJarAssembler.assemble` directly.

**When to use:** Any time a real, already-published Maven Central artifact needs to be derived and proven
end-to-end — this is the ONLY pattern this codebase uses for that job across all 15 existing files (Arrow,
http4k, http4k-format-jackson, OkHttp, kotlinx-datetime, atomicfu, kotlinx-serialization-core,
ktor-client-core).

**Trade-offs:** Pro — each class is self-contained, independently readable, independently attributable to a
pass/fail in CI/JUnit XML, and trivially greppable (`*ConsumerProofTest`). Con — the `files`/`libJar`/
`siblings`/`derive()` quad is duplicated verbatim ~15 times already; this is a KNOWN, ACCEPTED cost in this
codebase, not an oversight — no phase or retrospective entry across v1.4 through v2.5 ever flagged it as
technical debt needing a base-class extraction, despite ample opportunity (5+ milestones touching this
exact file family).

**Example (the real, measured shape — `AtomicfuRealLibraryConsumerProofTest.kt`):**
```kotlin
class AtomicfuRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.atomicfuJvm.files")
            ?: error("kettle.atomicfuJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }
    private val libJar: Path = files.singleOrNull { it.fileName.toString().startsWith("atomicfu-jvm") }
        ?: error("expected exactly one atomicfu-jvm-*.jar in the resolved file list: $files")
    private val siblings: List<Path> = files.filterNot { it == libJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar =
        DerivedJarAssembler.assemble(plainJar = libJar, classpath = siblings, workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("atomicfu-jvm-derived.jar"))
    // ...@Test methods calling ConsumerJarOracle.compileAgainst / .run
}
```

### Pattern 2: Shared utility layer, invoked not inherited

**What:** `dev.kettle.testkit.ConsumerJarOracle`/`ScalaOracle`/`ClassFileFacts`/`DerivedTastyInspector`/
`DerivedTastyLoadSweep` are plain Kotlin objects/classes each proof class calls as a library, never as a
superclass.

**When to use:** Any new cross-cutting mechanism this suite needs (e.g. a shared "assert skip set is a
disclosed-known-gap allowlist" helper, if v2.6 wants one) — add it here, as a new function/object in this
package, not as a new abstract base class.

**Trade-offs:** Pro — composition over inheritance keeps each test class's control flow linear and fully
visible in its own file (this project's own `feedback_kettle_code_style_preferences` memory explicitly
values low ceremony/low indirection). Con — none observed; this is the pattern the project has converged on
across 5+ milestones without friction.

### Pattern 3: Evidence-recording BEFORE assertion

**What:** Every bug-specific proof test (`deriveRecording`, `DataObjectEvidence.record`,
`QueryFacadeEvidence.record`) writes its full diagnostic report to an evidence file BEFORE running any
`assertTrue`/`assertEquals` — so a red run never destroys its own evidence.

**When to use:** Mandatory for `ArrowConsumerProofTest`/`Http4kConsumerProofTest`-style deep regression
suites tied to a specific historical bug. **Deliberately optional/lighter-weight for v2.6's sweep** — v2.6's
own milestone scope note says gaps get disclosed in `docs/FEATURE_PARITY.md`, not root-caused in-phase, so
the heavyweight per-bug evidence-file apparatus (`DataObjectEvidence`, `QueryFacadeEvidence`, per-phase
`evidence/` directories keyed to a phase number) is NOT needed for every one of the 10+ sweep libraries —
only `println`-level diagnostics (mirroring `AtomicfuRealLibraryConsumerProofTest`'s own lighter-weight
`println` reporting, not Arrow/http4k's `DataObjectEvidence.record` machinery) are proportionate.

## Data Flow

### Sweep Flow (per library)

```
Maven Central
    ↓ (one new "<lib>Probe" Configuration.resolve(), via ordinary Gradle dependency resolution)
<lib>Probe file list
    ↓ (CommandLineArgumentProvider -> -Dkettle.<lib>Jvm.files=...)
<Lib>RealLibraryConsumerProofTest (reads System.getProperty, splits libJar/siblings)
    ↓
DerivedJarAssembler.assemble(plainJar, classpath=siblings, ...)   [real kettle-consumer production code]
    ↓
DerivedJar { jar, frontEndDiagnostics, skipped, mapperUnsupported, report }
    ↓                                              ↓
ConsumerJarOracle.compileAgainst(...)      (assert on diagnostics/skips directly,
    [real scalac invocation via ScalaOracle]   or record as a disclosed Known gap)
    ↓
ConsumerJarOracle.run(...)   [real JVM execution of the compiled Scala fixture]
    ↓
assertEquals(expectedSmokeTestResult, actualValue)
```

### Key Data Flows

1. **Gradle resolution → system property → test class:** every one of the ~9 existing real-library probes
   already follows this exact three-hop flow; v2.6 adds 10+ more hops of the identical shape, not a new
   mechanism.
2. **Gap disclosure, not inline fix:** per the milestone's own confirmed scope, when a sweep library's
   derivation hits a real engine gap, the flow terminates in a `docs/FEATURE_PARITY.md` Known-gap entry
   (mirroring v2.4's Arrow-sweep → v2.5-fix-milestone precedent), not a `kettle-mapper`/`kettle-model` fix
   inside this milestone.

## Scaling Considerations ("10+ libraries" instead of "2-3")

| Scale | Architecture Adjustments |
|-------|--------------------------|
| 2-3 real libraries (today, pre-v2.6; Arrow/http4k/OkHttp/kotlinx-datetime + the 3 v2.1 KMP libraries) | Flat per-library files + shared utility layer, exactly as built — no scaling concern observed across 5+ milestones. |
| 10+ real libraries (v2.6's own confirmed breadth) | SAME flat-file pattern scales fine on the TEST-CODE axis (each file stays small, ~80-180 lines per the `AtomicfuRealLibraryConsumerProofTest` precedent, not the 1000+-line Arrow/http4k depth). The axis that DOES need explicit design attention is **Gradle dependency resolution volume on one task** — today's `:kettle-testkit:test` already resolves ~9 external library coordinates + 3 Kotlin-compiler/stdlib lines in ONE invocation; adding 10+ more roughly doubles-to-triples that count on the SAME task, directly multiplying the already-documented Maven Central 429 surface (see Integration Points below). |
| 20-30+ real libraries (a hypothetical future "community build v2" sweep) | At this scale the per-task resolution count would likely need splitting across multiple Gradle tasks/test tasks (e.g. a dedicated `communityBuildTest` task separate from `:kettle-testkit:test`) so a 429 hit on one library's resolution doesn't block or re-run the whole existing proof suite — not needed yet at 10+, worth flagging as the next threshold. |

### Scaling Priorities

1. **First bottleneck: Maven Central 429 risk on the shared `:kettle-testkit:test` task.** Already measured
   real and recurring at far smaller resolution counts (see Integration Points). Mitigate via the SAME
   designed-in mechanisms this project already shipped for the Kotlin-version-matrix risk (CI `concurrency`
   group + per-leg `sleep`-based stagger, Phase 77) — apply the identical pattern to the new sweep probes
   rather than inventing a new one.
2. **Second bottleneck (not yet reached): per-library failure attribution at CI-report scale.** 10+ new
   JUnit test classes is well within what this project's existing `test-reports-scala-*` artifact upload and
   per-phase `VERIFICATION.md`/`GATE-EVIDENCE.md` citation style already handles cleanly (see Recommendation
   below) — no new reporting mechanism needed at this scale.

## Anti-Patterns

### Anti-Pattern 1: Introducing a shared `RealLibraryConsumerProofTestBase` now, for this milestone

**What people might do:** Extract a new abstract base class (e.g. `RealLibraryConsumerProofTestBase(gav:
String, siblingGavs: List<String>, systemPropertyKey: String)`) that all 10+ new sweep classes (and
possibly the 3 existing v2.1 ones) extend, to eliminate the `files`/`libJar`/`siblings`/`derive()`
boilerplate quad.

**Why it's wrong here:** (1) This project had the IDENTICAL opportunity at v2.1 (3 near-identical files,
the exact trigger point this research question poses) and explicitly did NOT take it — that is evidence of
a considered convention, not an oversight nobody got to. (2) Retrofitting the base class onto the ALREADY
proven, already-shipped `ArrowConsumerProofTest`/`Http4kConsumerProofTest`/3 existing KMP sweep files risks
exactly the kind of "destabilize two proven tests for an unrelated milestone's benefit" the research question
itself warns against — any refactor of files outside v2.6's own new 10+ would need its own dedicated
regression proof, widening this milestone's blast radius for zero scope-relevant benefit. (3) The genuinely
reusable logic (`ConsumerJarOracle`, `ScalaOracle`, diagnostic shape) is ALREADY extracted, as the shared
utility layer — what remains duplicated (the `files`/`libJar`/`siblings` triad and a one-line `derive()`
wrapper) is ~15-20 lines per file, below the threshold where this codebase's own history shows it reaching
for a new abstraction.

**Do this instead:** Add 10+ new flat files following the EXACT `*RealLibraryConsumerProofTest.kt` shape
v2.1 already established, touching ZERO existing proof-test files. If the duplication genuinely becomes
unbearable at a FUTURE, larger sweep (20-30+ libraries), a base class or a small data-driven helper function
(not a JUnit base class — see Anti-Pattern 2) can be introduced then, as its own small, dedicated, clearly-
scoped refactor phase with its own regression proof — never silently bundled into a feature milestone.

### Anti-Pattern 2: A single `@ParameterizedTest`-driven class iterating all 10+ libraries

**What people might do:** One `CommunityBuildSweepTest` class with a `@ParameterizedTest` + `@MethodSource`
or `@CsvSource` listing all 10+ GAVs, each iteration doing `derive → compile → run → assert`.

**Why it's wrong here:** (1) Breaks this project's own established per-library file-to-attribution mapping:
every milestone audit/retrospective entry reviewed above cites specific CLASS NAMES
(`ArrowConsumerProofTest`, `Http4kConsumerProofTest`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`) when
reporting which real-world surface passed/failed/was pre-existing-broken — a parameterized sweep collapses
that into one class name with N sub-results, which is a real but avoidable loss of the clean 1:1
file-to-library mapping this project's own `gsd-verifier`/milestone-audit workflow already relies on when it
says things like "22/22 `ArrowConsumerProofTest` methods passing" or names `DataObjectFixtureTest`/
`RequestBodyFixtureTest` explicitly as pre-existing, unrelated failures to exclude from a gate verdict. (2)
Each library's smoke test genuinely needs a DIFFERENT Scala fixture body (different package names, different
representative API calls) — a parameterized test's shared test BODY would need its own per-library lambda/
closure anyway, which is most of the "boilerplate" a parameterization was meant to remove, for a real loss
in attribution clarity in return.

**Do this instead:** Keep per-library flat files (see Pattern 1) — JUnit/Gradle test reports then surface a
distinct, individually green/red class per library with zero extra reporting work, exactly matching how
every prior milestone's own audit already attributes results.

## Integration Points

### External Services

| Service | Integration Pattern | Notes (grounded in this project's own documented history) |
|---------|---------------------|-------|
| Maven Central | A per-library resolvable, non-consumed Gradle `Configuration` (`<lib>Probe`), resolved as part of `:kettle-testkit:test`'s configuration-time `inputs.files(...)` | **Real, documented, recurring 429 risk** — `RETROSPECTIVE.md` records the Maven Central 429 condition hitting `kettle-gradle-plugin:test`'s nested `GradleRunner` subprocess builds on **5 of 7** v2.0 closing-gate attempts (Phases 62.1/62.2/63/65/66/67; only Phase 68 passed clean first try), independently re-verified from real JUnit XML each time, not assumed. `research/PITFALLS.md` (written for the LATER v2.2 Kotlin-version-matrix milestone, but about the SAME Maven Central resolution surface) explicitly warns that "a naive 6-leg Cartesian product multiplies this project's own already-documented Maven Central 429 hazard" and recommends: (1) pre-resolve/cache coordinates ONCE rather than per-leg, (2) extend the existing worktree-parallel-leg pattern deliberately, (3) **stagger leg start times in CI**, (4) use the project's own "narrow" closing-gate verdict rule (treat 429 as environmental, re-attempt once) rather than demanding 100%-green immediately. v2.2 Phase 77 shipped exactly that: CI's own `concurrency` group (one in-flight run per ref) plus a literal per-leg `sleep $(( job-index * 45 ))` stagger step (confirmed by direct read of `.github/workflows/ci.yml`) — **no `--offline`-with-pre-warmed-cache mechanism exists today**; `gradle/actions/setup-gradle@v4`'s own GitHub Actions cache is the only caching layer currently relied on. **For v2.6:** adding 10+ new `<lib>Probe` configurations to the SAME `:kettle-testkit:test` task roughly doubles-to-triples the number of distinct external coordinate resolutions already happening on that one task (today: ~9 library coordinates + 3 Kotlin lines = already a documented-risk count at a SMALLER total) — this is a materially real, not hypothetical, increase in 429 exposure and should be designed against from the start, not discovered the expensive way a third time. |

**Recommended v2.6-specific mitigation (synthesizing the above, not inventing a new mechanism):**
1. Reuse the identical CI pattern already proven for the Kotlin-version-matrix risk — if v2.6's new probes
   add meaningful wall-clock/resolution load to `:kettle-testkit:test`, consider staggering ITS invocation
   the same way Scala legs are staggered today (`sleep`-based offset), rather than inventing a different
   mechanism.
2. Treat a 429 hit on any one of the 10+ new sweep probes with this project's own established "narrow"
   verdict rule: classify as environmental/foreign, re-attempt once (ideally after a different leg/run
   passed clean, per the v2.0 recovery pattern), never block milestone progress indefinitely on an external
   rate limit no phase can fix.
3. Pin every new sweep library's exact version literal (mirroring `arrowCoreProbe`'s `2.2.3`/`http4kProbe`'s
   `6.58.0.0` precedent) — never a floating range — so a re-resolve is byte-identical and cacheable across
   retries, not a fresh moving target.
4. A genuine `--offline`-with-pre-warmed-cache mode is NOT yet part of this project's mitigation toolkit;
   if 10+ new probes measurably increase 429 frequency beyond what staggering/retry absorbs, that would be
   the first concrete motivation to build one — worth flagging as a candidate follow-up, not a v2.6
   prerequisite, since the magnitude of the risk at exactly 10+ (vs. the already-tolerated ~9) is not yet
   measured.

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `kettle-testkit` test classes ↔ `kettle-consumer` (`DerivedJarAssembler`) | Direct function call (`DerivedJarAssembler.assemble(...)`), same production entry point the Gradle artifact transform / sbt / Mill plugins use | Already proven byte-identical-behavior across all 15 existing proof classes — v2.6 needs zero new wiring here, only new call sites. |
| `kettle-testkit` test classes ↔ `dev.kettle.testkit` utility layer | Direct function call (`ConsumerJarOracle.compileAgainst`/`.run`, `ScalaOracle.scalaVersion`, `ClassFileFacts.read`) | Genuinely shared, not duplicated — the real reusable kernel; v2.6 should call into this layer exactly as every existing class does, adding nothing new unless a genuinely new cross-cutting need emerges (none identified in this research). |
| `build.gradle.kts` ↔ `:kettle-testkit:test` task | `inputs.files(<lib>Probe)` + one `-Dkettle.<lib>Jvm.files=...` line per library, all inside the ONE shared `CommandLineArgumentProvider` lambda | Mechanically repetitive by design (15 near-identical blocks already) — v2.6 adds 10+ more following the identical shape; no new Gradle mechanism needed, only volume. |

## Answers to the Research Questions

**(1) What do `ArrowConsumerProofTest`/`Http4kConsumerProofTest` actually share?** Verified by direct read:
**zero class-level inheritance or interface** between them — each is a flat, standalone class. What they
(and all 13 other `*ConsumerProofTest`/`*RealLibraryConsumerProofTest` classes) genuinely share is the
`dev.kettle.testkit` utility layer (`ConsumerJarOracle`, `ScalaOracle`, `ClassFileFacts`,
`DerivedTastyInspector`, `DerivedTastyLoadSweep`, `MemberRef`) plus the identical Gradle wiring convention
(`<lib>Probe` Configuration → `inputs.files` → one `-D` system property). What's duplicated between them
(and across all 15 files) is the small `files`/`libJar`/`siblings`-reading triad and a one-line
`derive()`/`deriveRecording()` wrapper — roughly 15-30 lines per file. **A third near-copy would duplicate
that same small triad a third (really, a 13th-through-23rd) time — which is exactly what this project
already chose to do at v2.1 with 3 libraries, deliberately, rather than extracting a base class.**

**(2) Is a NEW shared base-fixture class worth introducing specifically for v2.6?** **No.** The precedent is
unambiguous: this project already faced this exact decision at v2.1 (3 near-identical new files) and did not
introduce one. Introducing one now, specifically because the count grew from 3 to 10+, would be a reasonable
engineering instinct in the abstract, but this project's own observed convention (confirmed across 5+
milestones of retrospective entries) consistently favors flat, independently-attributable files over shared
test-class inheritance, reserving genuine abstraction for the UTILITY layer (which already exists and needs
no changes). Introducing a base class now would ALSO carry real risk to the two most heavily-relied-upon
existing proof suites (Arrow/http4k) if any retrofit touched them, for a benefit neither needs. If a shape
is wanted, the safe-and-sufficient version is a **small, non-base-class helper function** (e.g. a
`realLibraryDerive(systemPropertyKey: String, ownJarPrefix: String, tmp: Path): DerivedJarAssembler.DerivedJar`
free function in the EXISTING `dev.kettle.testkit` utility layer, called by, not extended by, each new sweep
class) — composition, not inheritance, consistent with Pattern 2 above and this project's own documented
code-style preference for low ceremony.

**(3) Does 10+ new coordinates materially raise the Maven Central 429 risk, and what should v2.6's
architecture account for?** **Yes, materially** — see Integration Points above for the full grounded
history. The mitigation this milestone's architecture should design in from the start is NOT a new
mechanism: reuse the already-shipped CI `concurrency` group + per-leg stagger pattern (Phase 77), pin every
new library's version literal, and apply this project's own established "narrow" (environmental,
re-attempt-once) closing-gate verdict rule rather than demanding an immediate 100%-green gate across 10+ new
external resolutions. A genuine pre-warmed-cache `--offline` mode is a reasonable escalation if staggering
and retry prove insufficient once measured, but is not yet part of this project's toolkit and should not be
built speculatively.

**(4) Per-library files, or data-driven/parameterized across fewer files?** **Per-library files**,
recommended without reservation. This project's own `gsd-verifier`/milestone-audit workflow and every
retrospective entry reviewed above attribute pass/fail by CLASS NAME, not by sub-case within a parameterized
run — a parameterized design would be a real, avoidable regression in that attribution clarity, for a
boilerplate saving (the `files`/`libJar`/`siblings` triad) that is already small and that this project has
twice (implicitly, at v2.1, and explicitly, by never flagging it as debt since) judged not worth trading
away. The tradeoff is explicit: parameterization reduces ~15-30 duplicated lines per added file at the cost
of collapsing N independent, individually-citable JUnit classes into sub-results of one class — given this
project's heavy reliance on exact class-name citation in its own audit/retrospective prose, the attribution
cost outweighs the boilerplate saving at this milestone's scale (10+, not 100+).

## Sources

- Direct source reads (HIGH confidence, primary evidence):
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`,
  `Http4kConsumerProofTest.kt`, `AtomicfuRealLibraryConsumerProofTest.kt` (full files read; confirmed zero
  shared base class, confirmed the `files`/`libJar`/`siblings`/`derive()` duplication pattern, confirmed the
  `*RealLibraryConsumerProofTest` naming precedent already set at v2.1)
  `kettle-testkit/build.gradle.kts` (full file read; confirmed the `<lib>Probe` Configuration +
  `inputs.files` + single shared `CommandLineArgumentProvider` wiring pattern, confirmed zero
  `detachedConfiguration`/offline/retry mitigation exists in Gradle today)
  `.github/workflows/ci.yml` (full file read; confirmed the real, shipped `concurrency` group + per-leg
  `sleep`-based stagger mitigation, Phase 77)
- `.planning/PROJECT.md` (HIGH confidence, primary first-party evidence): full milestone history through
  v2.5, confirming v2.1's real-library-sweep precedent, v2.4→v2.5's "measure first, fix second" precedent
  this milestone explicitly continues, and the current v2.6 scope note (Maven-Central-popularity selection,
  10+ libraries, real-scalac-compile + real-JVM-smoke-test bar, disclose-don't-fix gap handling)
- `.planning/RETROSPECTIVE.md` (HIGH confidence, primary first-party evidence): the v2.0 Maven Central 429
  history (5 of 7 closing-gate attempts hit it), the established "narrow vs strict" verdict-rule precedent,
  per-milestone summary table entries citing exact class names (`ArrowConsumerProofTest`,
  `DataObjectFixtureTest`, `RequestBodyFixtureTest`, etc.) as the project's own standing attribution
  convention
- `.planning/research/PITFALLS.md` (HIGH confidence, primary first-party evidence, written for the v2.2
  Kotlin-version-matrix milestone but directly applicable to the same Maven Central resolution surface):
  Pitfall 5's full risk analysis and recommended mitigation list (pre-resolve/cache once, stagger leg
  starts, narrow verdict rule), later confirmed SHIPPED in `.github/workflows/ci.yml`

---
*Architecture research for: Kettle v2.6 Community Build — 10+-library consumer-proof sweep test infrastructure*
*Researched: 2026-10-18*
