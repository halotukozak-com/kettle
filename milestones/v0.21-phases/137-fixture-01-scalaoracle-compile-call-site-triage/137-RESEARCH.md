# Phase 137: FIXTURE-01 — ScalaOracle.compile Call-Site Triage - Research

**Researched:** 2026-11-07
**Domain:** Kettle test-suite archaeology (Kotlin/JUnit5 test call-site classification, no production code)
**Confidence:** HIGH (every claim below is a direct measurement against this repo's current `master` tree, not training-data recall)

## Summary

The repo-wide grep is re-run verbatim in this research pass and the previously-reported figures are
**confirmed exactly**: `grep -rn "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/'` returns
**292 matches across 127 files**. No correction needed to FIXTURE-01's stated scope.

The decisive finding is architectural, not just a head-count: the 292 sites split into (at least) **four
structurally different "shapes"**, only one of which the repo's existing folder-fixture families
(`ConsumerFixture`, `TastyDumpFixture`, `ScalaExecFixture`) can express today. The single largest cluster —
`kettle-compiler-plugin`, 81 files / ~165 of the 292 sites (56%) — derives its "library" from an **inline
Kotlin source string compiled live through the real Kettle compiler-plugin pipeline**
(`KettleEmittedClasspath.from`/`.fromFiles`, or `ArrowEmittedClasspath` for the one real-library variant),
never from a Gradle-resolved pre-built jar. `ConsumerFixture`'s `setup.properties` `library=` key only
resolves a Gradle-resolved `kettle.<lib>.jar`/`.files` system property — it has **no mechanism to express
"derive this literal `.kt` source through the compiler plugin."** Migrating this cluster is not a drop-in
fixture-folder exercise like the already-completed `kettle-testkit/consumer` migrations; it needs either a
**new fixture family** built first, or a large fraction reclassified as (b)/(c). The second-largest cluster
— `kettle-tasty-emitter`, 36 files / ~96 sites — is dominated by tests whose "dependency" is a **hand-built
typed `Scala3ClassDef`/`Scala3SourceUnit` Kotlin model object**, pickled directly via `Scala3TreePickler`/
`TastyFileWriter`, which the project's own `kettle-test-authoring` skill already rules out of folder-fixture
migration by name ("Typed model inputs stay in Kotlin, not declarative folders"). A third, small but
important sub-cluster is **fixture-runner plumbing itself** (`TastyDumpFixture.kt`, `ScalaExecFixture.kt`,
`ConsumerJarOracle.kt`) — these ARE the implementation of the already-existing folder pattern; their own
`ScalaOracle.compile(` call sites are not migration targets at all, and double-counting them would inflate
FIXTURE-02's real scope.

**Primary recommendation:** FIXTURE-01's plan should NOT attempt to hand-classify 292 individual call sites
one at a time. It should (1) mechanically partition all 127 files into the ~4-6 structural clusters named
below using targeted greps (near-total coverage, verified below), (2) hand-read only the handful of files
each grep cluster doesn't cleanly catch, and (3) produce the triage document at **file granularity with a
per-cluster rule**, flagging the handful of files that mix shapes (e.g. one file with both a
consumer-compile-run test and a diagnostics-only test) for per-method sub-notes rather than forcing a single
file-level verdict where it would be dishonest.

## User Constraints

No `CONTEXT.md` exists for this phase (`.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/`
contains no `*-CONTEXT.md` file) — nothing to copy verbatim. The binding constraints are the ones already
locked in `.planning/REQUIREMENTS.md`'s Thread C (FIXTURE-01/02/03) and the milestone's "Added 2026-11-07,
user-initiated mid-scoping" framing: measure the real scope first, migrate only what genuinely fits, name
every exception explicitly. This phase (137) is scoped to **triage only — zero file edits, zero test
changes.** That is independently reinforced by this task's own standing constraint: never invoke a
`gsd-tools.cjs` write subcommand, and never modify a test file while researching.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| FIXTURE-01 | Every one of the 292 `ScalaOracle.compile(` call sites triaged into (a) folder-migration-suited, (b) ad-hoc probe kept as-is with a named reason, or (c) already folder-based/miscounted — written as a triage document, per-file counts, zero sites unclassified. | This document's "Confirmed Count", "Structural Clusters", and "Triage Methodology" sections give the planner the exact grep commands, the real per-file counts, the architectural reasons several large clusters are NOT a clean (a), and a concrete worked classification for ~20 sampled files spanning every cluster — enough to write a plan that mechanically classifies the remaining files without re-deriving this analysis from scratch. |

Only FIXTURE-01 is in scope for phase 137 per `.planning/REQUIREMENTS.md`'s traceability table (FIXTURE-02
and FIXTURE-03 are phase 140).
</phase_requirements>

## Confirmed Count (re-measured, not trusted from the milestone doc)

```bash
grep -rn "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/' | wc -l   # 292
grep -rln "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/' | wc -l  # 127
```

Both numbers match the milestone's stated 292/127 exactly. **Confirmed, no correction.**

### Per-module file breakdown (files containing at least one call site)

| Module | Files | Share |
|--------|-------|-------|
| `kettle-compiler-plugin` | 81 | 64% |
| `kettle-tasty-emitter` | 36 | 28% |
| `kettle-testkit` | 8 | 6% |
| `kettle-gradle-plugin` | 1 | <1% |
| `.planning` (historical evidence, not live code) | 1 | <1% |

### Top-count files (for scale — see full list reproduced by the command above; not re-pasted here to avoid
a second stale snapshot going out of date)

The three highest-count files are `ValueClassAcceptanceTest.kt` (20, kettle-compiler-plugin),
`SealedShapeAcceptanceTest.kt` (8, kettle-tasty-emitter), `NestedSealedExhaustivenessAcceptanceTest.kt` (8,
kettle-tasty-emitter). The distribution has a long tail: 60+ of the 127 files have only 1 or 2 call sites.

## Structural Clusters (the real triage axis)

Per-file counts answer "how big" but not "does it fit a folder." The load-bearing distinction is **what the
"dependency"/"library" side of the compile actually is** — that determines which existing fixture family (if
any) could express it. Five structural clusters were identified and each is mechanically detectable:

### Cluster 1 — `KettleEmittedClasspath`/`ArrowEmittedClasspath`-derived (kettle-compiler-plugin's dominant shape)

```bash
grep -rl "KettleEmittedClasspath\.\(from\|fromFiles\)\|ArrowEmittedClasspath" --include="*.kt" kettle-compiler-plugin/src/test | wc -l
# 85 files
```

**Shape:** a Kotlin source fixture is an inline triple-quoted `const val ..._FIXTURE` string, derived
through the REAL kctfork + Kettle-plugin pipeline in-process (`KettleEmittedClasspath.from`/`.fromFiles`),
producing a classes directory; a Scala consumer source (also an inline triple-quoted string) is then
compiled with `ScalaOracle.compile` against that directory and, usually, executed on a real JVM via
`ScalaOracle.invokeObjectMethod`. 80 of the 81 `kettle-compiler-plugin` files that call
`ScalaOracle.compile(` directly use this helper (verified: `comm -23` between the two file-lists leaves
exactly one exception, `InterfaceDelegationMetadataPathAcceptanceTest.kt` — see Cluster 2).

**Why it does NOT fit `ConsumerFixture` today:** `ConsumerFixture`'s `setup.properties` `library=` key
resolves only a Gradle-already-built `kettle.<lib>.jar`/`.files` system property (confirmed by reading
`ConsumerFixture.kt`, 376 lines, zero references to `.kt` source or to `KettleCompilation`/
`KettleEmittedClasspath`). There is no folder-fixture mechanism anywhere in the repo that takes a literal
`.kt` string and derives it through the compiler-plugin path. **This is new infrastructure FIXTURE-02 would
need to build, not an existing family these 85 files can drop into.**

**Est. share of the 292:** roughly 165 of 292 sites (the 85 files average ~2 sites/file; several
single-digit-count files, several like `ValueClassAcceptanceTest.kt` at 20).

### Cluster 2 — `DerivedJarAssembler`-from-inline-source (consumer-side path, built ad hoc per test)

**Shape:** `InterfaceDelegationMetadataPathAcceptanceTest.kt` is the one `kettle-compiler-plugin` exception
to Cluster 1: it compiles the inline Kotlin fixture to a plain jar (`compilePlainFixtureJar`), runs the real
production `DerivedJarAssembler.assemble` over it (the actual consumer-side/plain-jar path, not the
compiler-plugin path), then `ScalaOracle.compile`s a Scala consumer against the derived jar. Architecturally
closer to `TastyDumpFixture`'s `KOTLIN_DERIVED` `sourceKind` (which also calls `DerivedJarAssembler.assemble`)
but still starts from an inline fixture, not a Gradle-resolved `library=` key — same "no literal-Kotlin-input
folder family exists" gap as Cluster 1. **Additional complication seen on direct read:** several of this
file's own `@Test` methods assert only on `derive(tmp).frontEndDiagnostics`/`.skipped` with **no
`ScalaOracle.compile` call in that method at all** — a reminder that "this file has N `ScalaOracle.compile(`
occurrences" is not the same claim as "this file has N migratable tests"; some tests in a file touching
`ScalaOracle.compile` don't call it themselves.

### Cluster 3 — hand-built `Scala3*` model object, pickled directly (kettle-tasty-emitter's dominant shape)

```bash
grep -rl "writeUnits(\|Scala3TreePickler\|TastyFileWriter" --include="*.kt" kettle-tasty-emitter/src/test | wc -l
```

**Shape:** the test builds a `Scala3ClassDef`/`Scala3SourceUnit`/`Scala3EnumRoot`/etc. Kotlin **typed model
object** directly (no Kotlin source text anywhere), pickles it via `Scala3TreePickler`/`TastyFileWriter` to
real `.tasty`+`.class` bytes, then `ScalaOracle.compile`s a Scala consumer source against that output to
prove the pickled shape round-trips through real dotc (and, for the `*ShapeAcceptanceTest`/`*GroundTruthTest`
families, that semantics like exhaustiveness checking are genuinely live). Confirmed on 9 files via the
`writeUnits(` helper name (each file re-implements its own private copy — itself a latent, out-of-scope
dedup candidate) and on several more (`EnumShapeAcceptanceTest`, `ClassShapeAcceptanceTest`,
`ObjectShapeAcceptanceTest`, `NestedSealedExhaustivenessAcceptanceTest`, …) via direct `Scala3*` imports with
no `writeUnits` helper but the same hand-built-then-pickled idiom.

**Why it does NOT fit any folder family, per the project's own skill:**
`.claude/skills/kettle-test-authoring/SKILL.md`'s "Typed model inputs stay in Kotlin, not declarative
folders" section is explicit and directly on point: *"A fixture family earns its keep only when real tooling
reads the input as foreign text... It does not reach typed model objects, which were never strings. Do not
move them into `key=value` files."* `TastyDumpFixture`'s own `SourceKind` enum (read directly) only supports
`SCALA` (compile real `.scala` text) or `KOTLIN_DERIVED` (Gradle-resolved jar) — there is no third
`sourceKind` for "hand-built Kotlin model, pickled directly," and building one would contradict the skill's
own stated rule rather than extend it. **This cluster should be classified (b) with that skill section cited
verbatim as the reason**, not treated as a migration backlog.

### Cluster 4 — pure ground-truth: real `.scala` text compiled directly by dotc, no Kotlin/Kettle involved

**Shape:** `ArrowShapeGroundTruthTest.kt`, `GenericTypeAliasGroundTruthTest.kt`, `TastyGroundTruthTest.kt`
(and likely several `*GroundTruthTest` siblings) call `ScalaOracle.compile` on plain Scala source (sometimes
mimicking a real library's TASTY shape) and decode the output with `AstDecoder`/`TastyDump` to establish
ground truth about what dotc itself emits — no Kettle derivation at either end. **This is exactly the shape
`TastyDumpFixture`'s `SourceKind.SCALA` and `ScalaExecFixture` already support today** (69 and 7 existing
folders respectively prove the pattern is live and in active use). `ArrowShapeGroundTruthTest.kt`'s own KDoc
already documents that one of its own measurements was migrated out to a `tastyDumpFixtures/` folder
(`scala-applied-generic-signature-param`) — direct evidence this cluster is the realistic (a) candidate
within `kettle-tasty-emitter`, and that partial migration of a single file (leaving some methods inline, some
in folders) is already an accepted, precedented shape in this repo.

### Cluster 5 — fixture-runner plumbing (not test call sites to migrate at all)

`kettle-tasty-emitter/.../fixture/TastyDumpFixture.kt` (1 occurrence), `.../fixture/ScalaExecFixture.kt` (1),
and `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (2, in `src/main`, not
`src/test` — it is a thin production-code wrapper (`fun compile(...) = ScalaOracle.compile(...)`) used by
many already-migrated `ConsumerFixture`-era tests). These four occurrences across three files **are the
implementation of the already-existing folder-fixture mechanism itself.** They are category (c) by
definition — "already folder-based" infrastructure — and must not be counted toward FIXTURE-02's migration
workload; miscounting them would overstate the remaining backlog by a small but real amount.

### Cluster 6 — historical/dead, not live test source

`.planning/milestones/v0.9-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt` is the sole
`.planning`-directory hit. Its own first KDoc line states: *"TEMPORARY RESEARCH SPIKE for Phase 63... Not a
permanent fixture -- deleted after evidence capture."* It is historical phase-evidence, not live test code,
and was apparently never actually deleted (a harmless residual). Category (c)/excluded, not a migration
target, and arguably worth a one-line note to the FIXTURE-03 phase that it's safe to delete — but that's
FIXTURE-03's call, not this phase's.

## Sampled File Classifications (worked examples spanning all clusters)

| File | Module | Calls | Cluster | Verdict |
|------|--------|-------|---------|---------|
| `ValueClassAcceptanceTest.kt` | compiler-plugin | 20 | 1 | Largest file in the repo; Cluster-1 shape throughout (`KettleEmittedClasspath.from` + inline Scala consumer). Blocked on new infra, not a direct (a). |
| `ArrowEitherAcceptanceTest.kt` | compiler-plugin | 7 | 1 (via `ArrowEmittedClasspath`) | Same shape as Cluster 1, specialized to the real `arrow-core` dependency through the compiler-plugin path (not the consumer-side path `arrow-core`'s already-migrated `ConsumerFixture` folders use). |
| `UnsupportedFeatureSkipAcceptanceTest.kt` | compiler-plugin | 1 | 1 | Cluster-1 shape; only one of its 3 `@Test`s calls `ScalaOracle.compile` directly, the other two assert on `out.kettleWarnings`/`out.attribution` only. |
| `InterfaceDelegationMetadataPathAcceptanceTest.kt` | compiler-plugin | 1 (helper, called from 10 test methods) | 2 | Mixed: most methods are consumer-compile-run; 2 methods assert only on diagnostics with no compile call in that method. Needs per-method, not per-file, notation. |
| `SealedShapeAcceptanceTest.kt` | tasty-emitter | 8 | 3 | Hand-built `Scala3Trait`/`Scala3CaseClass` dependency, pickled via `writeUnits`; per the skill, stays Kotlin (b). |
| `NestedSealedExhaustivenessAcceptanceTest.kt` | tasty-emitter | 8 | 3 | Same shape as above, no `writeUnits` helper name but identical hand-built-model idiom. (b). |
| `EnumShapeAcceptanceTest.kt`, `ClassShapeAcceptanceTest.kt`, `ObjectShapeAcceptanceTest.kt` | tasty-emitter | 5/4/4 | 3 | Same hand-built-model idiom via direct `Scala3*` construction, no shared helper name. (b). |
| `ArrowShapeGroundTruthTest.kt` | tasty-emitter | 2 | 4 | Plain-Scala ground truth, already partially migrated to `tastyDumpFixtures/`. Remaining measurements are a realistic (a) candidate using the EXISTING `SourceKind.SCALA` mechanism — no new infra needed. |
| `GenericTypeAliasGroundTruthTest.kt`, `TastyGroundTruthTest.kt` | tasty-emitter | 2/3 | 4 | Same as above — likely (a), existing `TastyDumpFixture` mechanism already fits. |
| `MinimalClassRoundTripTest.kt` | tasty-emitter | 5 | mixed 3/4 | Uses a hand-emitted `MinimalClassDef`/`emitter.writeTo` (closer to Cluster 3's "typed model, stays Kotlin") but the dependency is deliberately malformed (filename/class-name mismatch) to probe a specific resolution edge case — likely (b), an ad-hoc probe with no natural folder shape regardless of cluster. |
| `ScalaOracleSmokeTest.kt` | testkit | 2 | ad hoc | Tests `ScalaOracle` itself (version resolution, error reporting) — testing the ORACLE, not a consumer. (b), no folder shape fits "testing the test helper." |
| `ClassFileFactsTest.kt` | testkit | 2 | ad hoc | Explicitly named in the skill itself: *"Tests that query compiler-internal facts without a whole-dump golden (ClassFileFacts) stay Kotlin."* (b), with an authoritative, pre-existing citation. |
| `RealCompilerRoundTripTest.kt` | testkit | 5 | ad hoc / near-miss-4 | Pure-Scala two-stage (fixture + consumer) round trip with a shared `ConsumerFixtures` source constant across 3 test methods (success, exhaustive-match pair, type-error). Closest shape is `ScalaExecFixture`, but that family supports exactly one `.scala` file per folder with one entry point — this needs a multi-variant/negative-control shape `ScalaExecFixture` doesn't have yet. Flag as a possible (a) IF `ScalaExecFixture` is extended, else (b). |
| `ScalaConsumerDependencyTest.kt` | gradle-plugin | 3 | unique (c)-adjacent | The file's own KDoc states it is "the only test in the repository that puts a real, Gradle-built, packaged JAR on a real `scalac` classpath" — a deliberately one-off integration test (builds its own jar via `GradleRunner` inside the test, not via a resolved fixture property). No existing or sensible new folder family fits a test whose whole point is exercising the Gradle task wiring itself. (b), explicitly named as unique. |
| `TastyDumpFixture.kt`, `ScalaExecFixture.kt` | tasty-emitter | 1 each | 5 | Fixture-runner plumbing, not a test call site. (c) — exclude from migration count entirely. |
| `ConsumerJarOracle.kt` | testkit (`src/main`) | 2 | 5 | Production-code wrapper around `ScalaOracle.compile`, used by many already-migrated tests. (c). |
| `63-00-Spike.kt` | `.planning` evidence | 3 | 6 | Dead/historical phase-evidence file, not live test source. (c), out of scope entirely. |

## Existing Migration Precedent (git log — a real worked example, not a hypothetical)

There is extensive, directly-relevant precedent in THIS repo's own git history — the planner for FIXTURE-02
(phase 140) should be pointed at these commits rather than inventing a migration approach from scratch:

```
3911efcf test(testkit): add folder-per-test consumer fixture framework, migrate 8 probes
1cd61033 test(testkit): migrate 2 more fixtures, prove the compile-error expect path
10225903 test(testkit): add expect=runtime-error, migrate HtmlStringOverloadProbe, mark as the preferred shape
5366644c test(testkit): migrate 38 real-library consumer fixtures to the folder-per-test format
8a95b955 test(testkit): add optional description field to consumer fixture setup.properties
fe61a453 fix(testkit): ConsumerFixtureRunner also resolves a singular kettle.<library>.jar property
99bad327 test(testkit): migrate DataEnumSealedProofTest's 8 round-trip methods to ConsumerFixture folders
66cf5ced test(testkit): migrate CoreSurfaceProofTest's 7 round-trip methods to ConsumerFixture folders
383ff9d0 test(testkit): migrate ExtensionContextParamProofTest's 5 round-trip methods to ConsumerFixture folders
89f1ebbd test(testkit): migrate KotlinxHtmlRealLibraryConsumerProofTest's 4 round-trip methods to ConsumerFixture folders
c05d7a81 test(testkit): migrate NestedPlainAccessorConsumerProofTest's whole file to a ConsumerFixture folder
17bbdbde test(testkit): migrate YcheckProbeTest's whole file to a ConsumerFixture folder
f810ab72 test(testkit): migrate DataObjectFixtureTest's 2 round-trip methods to ConsumerFixture folders
29c14fa5 test(testkit): migrate MirrorFormalValidationTest's 2 round-trip methods to ConsumerFixture folders
809e8597 feat(testkit): extend ConsumerFixture with two-stage derive, migrate 4 ArrowConsumerProofTest methods
09f2516d test(consumerFixtures): tag disclosed known-gap fixtures with knownGap metadata
a47e8531 test(consumerFixtures): generalize secondaryLibrary to a chained list, require description
2e3f8cb2 test(tasty-emitter): add TastyDumpFixture, a folder-per-test TASTY-structure harness
6058d4f1 / 07b3cf4a / 2dd90e1f / f55fb646  test(tasty-emitter): migrate N ground-truth TASTY fixtures (batches 1-4)
996dd5fb test(tasty-emitter): add ScalaExecFixture for pure-Scala execution ground truth
```

Each of these follows exactly the discipline `kettle-test-authoring` names: migrate a batch, commit with its
validation count (e.g. "migrate 38 real-library consumer fixtures"), delete the original `@Test` only once
green. Confirmed by direct read: `ArrowConsumerProofTest.kt` (originally one of the largest consumer-proof
files) now has **zero** `ScalaOracle.compile(` occurrences — fully migrated, which is why it doesn't appear
in the 127-file list at all despite being a real-library Arrow consumer test; its migrated folders
(`arrow-either-swap`, `arrow-either-parsepositive-exhaustive-match`, etc.) are visible today under
`consumerFixtures/`.

**A cautionary counter-precedent also exists and must be surfaced to the planner:**

```
62282ed0 revert(kettle-tasty-emitter): drop RuntimeBackingSpecFixture, restore hand-written tests
```

This reverted an EARLIER attempt (`abb7b9ab`) to fixture-ize 3 tests whose real input was a typed Kotlin
model object (`KClassDecl`, `Scala3DefDef`) — the commit message states plainly: *"Encoding that as flat
`.properties` strings forced a hand-rolled recursive-descent type-ref parser just to decode back into the
same typed object a few lines of direct construction gives for free -- net increase in complexity, not a
reduction."* This is the exact failure mode Cluster 3 above would repeat if FIXTURE-02 tried to force
`kettle-tasty-emitter`'s hand-built-`Scala3*`-model tests into a folder family. It is strong, repo-native
evidence for classifying Cluster 3 as (b), not a cautious-but-still-(a) candidate.

**Existing fixture-folder inventory** (baseline scale for comparison): 102 `consumerFixtures/` folders, 69
`tastyDumpFixtures/` folders, 7 `scalaExecFixtures/` folders — 178 total already-migrated folder fixtures.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Counting/listing the 292 call sites | A custom AST-walking script | `grep -rn "ScalaOracle\.compile(" --include="*.kt" . \| grep -v '/build/'` | Already exact, already verified twice (milestone doc + this research pass) against the same command; a fancier script adds risk of miscounting without adding information. |
| Detecting which files use the compiler-plugin-derivation shape | Manual file-by-file reading of all 81 files | `grep -rl "KettleEmittedClasspath\.\(from\|fromFiles\)\|ArrowEmittedClasspath" --include="*.kt" kettle-compiler-plugin/src/test` | Verified above to cover 85 of 86 candidate files in one shot; only 1 exception needed a manual read. |
| Detecting the hand-built-model shape in kettle-tasty-emitter | Manual reading of all 36 files | `grep -rl "writeUnits(\|Scala3TreePickler\|TastyFileWriter" --include="*.kt" kettle-tasty-emitter/src/test`, cross-checked against direct `Scala3*` imports for files the helper-name grep misses | Catches the majority mechanically; the residual files (those using the idiom without a shared helper name) are few enough to hand-verify in the plan's own triage pass. |

**Key insight:** the 292-count is a correct raw measurement, but it conflates at least four genuinely
different test shapes, three of which the existing folder-fixture families cannot express today without new
infrastructure or without contradicting the project's own stated skill rule. A plan that tries to triage
"292 call sites" one at a time will waste nearly all its effort re-deriving the cluster boundaries this
research pass already found. A plan that triages "6 structural clusters, confirmed by grep, with named
file-level exceptions" is the same work, done once, correctly.

## Common Pitfalls

### Pitfall 1: Counting a file's `ScalaOracle.compile(` occurrences as its migratable-test count
**What goes wrong:** A file with N occurrences is assumed to have N migratable consumer-proof tests.
**Why it happens:** The grep counts call sites, not test methods, and not every method that interacts with
a derived classpath calls `ScalaOracle.compile` itself (some only assert on diagnostics/warnings from a
shared `derive()`/fixture helper).
**How to avoid:** Confirmed directly on `UnsupportedFeatureSkipAcceptanceTest.kt` (1 occurrence, 3 test
methods, only 1 calls it) and `InterfaceDelegationMetadataPathAcceptanceTest.kt` (1 occurrence via a shared
helper, called from most but not all of its 10+ test methods). Triage at the file level for the written
document (per FIXTURE-01's own required shape — "per-file counts"), but note in the same row when a file's
tests are known to be mixed-shape, so FIXTURE-02's batching doesn't assume uniformity.

### Pitfall 2: Treating "uses `ScalaOracle.compile`" as "fits `ConsumerFixture`"
**What goes wrong:** Assuming every call site that compiles a Scala consumer against *some* derived output
is interchangeable with the already-migrated `kettle-testkit/consumer` tests, which do fit `ConsumerFixture`
because their "library" is always a Gradle-resolved real/synthetic jar.
**Why it happens:** `ScalaOracle.compile`'s signature is the same in every call site; the difference is
entirely in how the CLASSPATH it compiles against was produced, which is invisible from the grep alone.
**How to avoid:** Classify by the dependency-production mechanism (Clusters 1-6 above), not by the mere
presence of the call. This is precisely what the `kettle-test-authoring` skill's own line says: *"Choose the
fixture family by the input's shape, never by the test's name or directory."*

### Pitfall 3: Assuming a bigger existing fixture-folder count (178 total) means the pattern generalizes to everything left
**What goes wrong:** Reading "178 fixtures already migrated, 292 sites left" as "just do the same thing 292
more times."
**Why it happens:** The 178 already-migrated fixtures came almost entirely from `kettle-testkit` (the
consumer-side/plain-jar path) and `kettle-tasty-emitter`'s pure ground-truth tests (Cluster 4) — exactly the
shapes the existing families were BUILT for. None of the 178 came from `kettle-compiler-plugin` (Cluster 1),
which is 56% of the remaining raw count.
**How to avoid:** State the cluster-to-family fit explicitly in the triage document, and let FIXTURE-02's
own plan decide whether building new infrastructure for Cluster 1 is worth it versus classifying most of it
(b) with a named reason ("no compiler-plugin-derivation folder family exists; building one risks repeating
the `RuntimeBackingSpecFixture` revert's mistake of forcing a typed/generative input into flat text").

## Triage Methodology (concrete, executable — what Phase 137's own plan should run)

1. **Re-run the authoritative list** (don't trust any cached count, including this document's):
   ```bash
   grep -rn "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/' > all_sites.txt
   grep -rln "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/' | sort > all_files.txt
   ```
2. **Partition files by cluster, mechanically, in this order** (each step removes its matches from the
   remaining pool so nothing is double-classified):
   - Cluster 6 (dead/historical): any path under `.planning/`. → category (c), named reason "historical
     phase-evidence file, not live test source."
   - Cluster 5 (fixture-runner plumbing): `grep -l` for files under `*/fixture/` dirs or `src/main` (not
     `src/test`) that define a `ScalaOracle.compile` wrapper rather than consuming it as a test. → category
     (c), named reason "implements an existing folder-fixture family; not a migration target."
   - Cluster 1 (compiler-plugin-derived): `grep -rl "KettleEmittedClasspath\.\(from\|fromFiles\)\|ArrowEmittedClasspath"`.
     → tentatively (b) pending a FIXTURE-02 infra decision; named reason "no compiler-plugin-derivation
     folder family exists today; see 137-RESEARCH.md Cluster 1."
   - Cluster 2 (`DerivedJarAssembler`-from-inline-source): `grep -rl "compilePlainFixtureJar\|DerivedJarAssembler.assemble"`
     among files NOT already in Cluster 1. → same tentative (b), named reason citing Cluster 2.
   - Cluster 3 (hand-built `Scala3*` model): `grep -rl "writeUnits(\|Scala3TreePickler\|TastyFileWriter"` plus
     a manual scan of the remaining `kettle-tasty-emitter` files for direct `Scala3ClassDef`/`Scala3SourceUnit`
     construction with no shared helper name. → (b), named reason citing the skill's "Typed model inputs stay
     in Kotlin" section verbatim.
   - Cluster 4 (pure ground truth, plain Scala, no Kotlin involved): remaining `kettle-tasty-emitter` files
     that import `AstDecoder`/`TastyDump` and compile real `.scala` text with no `Scala3*` model construction
     and no `KettleEmittedClasspath`. → (a), named reason "fits `TastyDumpFixture`'s existing `SourceKind.SCALA`
     or `ScalaExecFixture` today, no new infra needed."
   - Everything else (the ad-hoc/unique residue — `ScalaOracleSmokeTest`, `ClassFileFactsTest`,
     `RealCompilerRoundTripTest`, `ScalaConsumerDependencyTest`, etc.): hand-read each (there are roughly 10-15
     of these across `kettle-testkit` and `kettle-gradle-plugin`) and classify individually per the worked
     examples in this document's sample table.
3. **For every file landing in more than one grep bucket, or where a bucket's match doesn't look right on a
   spot read, open the file and classify by hand** — the sample table above already did this for ~20 files;
   the remaining ~100 should mostly confirm their bucket's default verdict rather than need fresh analysis.
4. **Write the triage document with one row per file**: path, call-site count, cluster, verdict (a/b/c),
   one-line reason. For files with known mixed-shape tests (Pitfall 1), add a short sub-note rather than
   forcing a single misleading verdict.
5. **Verify completeness mechanically**: the triage document's row count must equal 127 (the file count),
   and the sum of its per-file call-site counts must equal 292. A script or even a spreadsheet-style check is
   fine — this is the "zero sites left unclassified" bar FIXTURE-01 sets, and it's checkable by arithmetic,
   not judgment.

## Validation Architecture

This phase produces a **document**, not code — there is no `src/main` or `src/test` change, and
`FIXTURE-01`'s own "requirement" is itself a completeness/arithmetic check on the triage document, not a
compiled test. The table below adapts the usual shape to that reality.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None — this phase writes a markdown triage document, no JUnit/Gradle test is added or run |
| Config file | n/a |
| Quick run command | `grep -rn "ScalaOracle\.compile(" --include="*.kt" . \| grep -v '/build/' \| wc -l` (must read 292) |
| Full suite command | Same command, plus `grep -rln ... \| wc -l` (must read 127), plus a row-count/sum check against the written triage document |

### Phase Requirements → Verification Map
| Req ID | Behavior | Verification Type | Command | Exists? |
|--------|----------|--------------------|---------|---------|
| FIXTURE-01 | Every one of the 292 call sites across 127 files is classified (a)/(b)/(c) with a named reason; nothing unclassified | arithmetic/completeness check on the written document | Compare the triage document's file-row count to `grep -rln ... \| wc -l` (127) and its summed per-file call counts to `grep -rn ... \| wc -l` (292) | ❌ — the triage document itself is Wave 0's deliverable; the check is a diff/awk one-liner run against it once written |

### Sampling Rate
- **Per task commit:** re-run the two `grep`/`wc -l` commands above against the current tree; they must
  still read 292/127 (the repo's test files should not change mid-phase, since this phase makes no code
  edits).
- **Per wave merge / phase gate:** run the completeness check against the finished triage document before
  `/gsd:verify-work` — row count 127, summed call-site count 292, zero rows with an empty/missing verdict.

### Wave 0 Gaps
None — this phase needs no new test infrastructure. The "test" is the triage document's own internal
arithmetic consistency, checkable with `awk`/`grep` once the document exists; no fixture, framework, or
config file needs to be added first.

## Sources

### Primary (HIGH confidence — direct repo measurement, this research pass)
- `grep -rn "ScalaOracle\.compile(" --include="*.kt" . | grep -v '/build/'` — re-run live, 292 matches, 127 files, exactly matching the milestone's stated figures.
- Direct `Read` of `kettle-testkit/src/test/resources/consumerFixtures/README.md` — the `ConsumerFixture` folder contract, confirmed `library=` only resolves Gradle properties.
- Direct `Read` of `kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt` (376 lines) — confirmed no `.kt`/raw-Kotlin-source support exists.
- Direct `Read` of `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/TastyDumpFixture.kt` and `ScalaExecFixture.kt` — confirmed `SourceKind` is `SCALA`/`KOTLIN_DERIVED` only, no third kind for hand-built models.
- Direct `Read` of 20 sampled test files spanning `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-testkit`, `kettle-gradle-plugin`, and the `.planning` historical evidence file — see the Sampled File Classifications table.
- `.claude/skills/kettle-test-authoring/SKILL.md` — "Typed model inputs stay in Kotlin, not declarative folders" and "Consumer fixture folders: real Scala files, not Kotlin strings" sections, read in full.
- `git log --oneline --all | grep -i fixture` and the targeted `git show`/`git log -1 --format=%B` on commits `62282ed0` (the `RuntimeBackingSpecFixture` revert) and `809e8597` (an `ArrowConsumerProofTest` migration) — direct evidence of both successful precedent and a cautionary counter-precedent.
- `.planning/REQUIREMENTS.md` — FIXTURE-01/02/03 requirement text and traceability table (phase 137 = FIXTURE-01 only).

### Secondary / Tertiary
None used — every claim in this document traces to a command or file read performed during this research
pass, not to recollection or web search. This domain (this specific repo's own test suite) has no external
source; Context7/WebSearch do not apply.

## Metadata

**Confidence breakdown:**
- Raw count (292/127): HIGH — re-measured verbatim, matches the milestone doc exactly.
- Cluster boundaries (1-6) and their grep-detectability: HIGH for Clusters 1, 3, 5, 6 (each confirmed by both a grep and direct reads of multiple files); MEDIUM-HIGH for Cluster 4 (confirmed on 3 files; likely generalizes across the remaining `*GroundTruthTest` files but not individually verified for every one); MEDIUM for Cluster 2 (confirmed on its single known member; may have unseen siblings the grep in the methodology section will surface).
- Fit-to-existing-fixture-family claims: HIGH — based on direct reads of `ConsumerFixture.kt`, `TastyDumpFixture.kt`, `ScalaExecFixture.kt`'s actual parsing code, not assumption.
- Migration-precedent commits: HIGH — read directly via `git log`/`git show`, not recalled.

**Research date:** 2026-11-07
**Valid until:** This research measures the CURRENT state of a fast-moving test suite the milestone itself
is actively mutating (v0.21's own COMMUNITY2/INVARIANT/DEDUP threads touch overlapping test files). Re-run
the Confirmed Count greps immediately before FIXTURE-01's plan executes, and again before FIXTURE-02 (phase
140) starts, rather than trusting this document's numbers past the phase that consumes it.
