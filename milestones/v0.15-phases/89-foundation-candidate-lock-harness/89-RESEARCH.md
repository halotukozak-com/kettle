# Phase 89: Foundation, Candidate Lock & Harness - Research

> **Superseded by measurement (2026-10-18, at planning):** this file says `kotlinx-coroutines-core-jvm:1.11.0` is
> "already in `kettle-testkit/build.gradle.kts`". It is not. `kettle-testkit` has no coroutines probe, and the only
> repo pin is `gradle/libs.versions.toml` `kotlinxCoroutinesCore = "1.8.0"` (used by `kettle-coroutines-runtime`).
> Plan 89-01 adds a new `kotlinxCoroutinesCoreProbe` pinned to `1.11.0` (current Central release). Phase 92 owns
> reconciling the two pins. The plan objectives, not this file, are what executors follow.

**Researched:** 2026-10-18
**Domain:** Locking a 10-library real-world Kotlin/JVM sweep candidate list (with correct Maven Central
coordinates) and a shared per-library acceptance template/harness mechanism, before any sweep-wave phase
(90-92) starts
**Confidence:** HIGH overall. Every version/coordinate claim below was re-verified directly against
`repo1.maven.org`'s own `maven-metadata.xml` and real POM/Gradle-module files during this research pass (not
carried over from the milestone-level `STACK.md`, which is now measurably stale on 3 of 8 candidates). The
harness mechanics are HIGH confidence (direct source read of `kettle-testkit/build.gradle.kts`,
`AtomicfuRealLibraryConsumerProofTest.kt`, `DerivedJarAssembler.kt`, `KotlinJarClassifier.kt`,
`.github/workflows/ci.yml`). Koin's non-reified fallback entry point is HIGH confidence (measured via
`javap -p` against the real, exact pinned `koin-core-jvm-4.2.2.jar`, not a secondary source).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY-01 | Final 10-library candidate list locked, cross-checked against every library Kettle has already real-library-validated, each candidate resolving to its correct `-jvm`/variant-selected Maven Central artifact via a real resolution check | "Verified Candidate List & Coordinates" section below gives the exact, re-verified GAV + version + transitive-classpath manifest for all 10 candidates, corrects 3 stale STACK.md versions, and cross-checks against the already-covered-seven list |
| COMMUNITY-02 | One shared per-library acceptance template locked (floor + construct-category scaling + 4-way failure taxonomy), Maven Central 429 mitigation reused verbatim, Rule-1/Rule-3 override confirmed in place | "Locked Acceptance Template" and "429 Mitigation Reuse" and "Rule-1/Rule-3 Override" sections below confirm each is already fully specified (the 429 mitigation and the Rule-1/Rule-3 override are already written into ROADMAP.md's v0.15 overview, verified by direct read); the template answers the two concrete open design calls (Exposed's DB-free scope, Koin's non-reified entry point) with measured evidence |
</phase_requirements>

## Summary

Phase 89 has unusually little left to *discover* and a lot to *verify precisely* — the milestone-level
research (`STACK.md`/`FEATURES.md`/`ARCHITECTURE.md`/`PITFALLS.md`) already did the hard design thinking,
REQUIREMENTS.md and ROADMAP.md already lock the 10-library list and the acceptance-template shape in prose,
and `.claude/skills/kettle-gsd-phase-workflow`'s own "Before sizing a 'support N more real libraries'
milestone" rule already drove the already-covered-seven cross-check before REQUIREMENTS.md was written. What
Phase 89 actually needs to produce is the literal evidence artifact COMMUNITY-01/02 ask for: a real,
re-verified coordinate + version + transitive-classpath manifest per candidate (not re-trusting the
milestone research's own flagged-MEDIUM version guesses), and a small number of concrete design decisions the
milestone research explicitly deferred to phase-level research (Koin's non-reified entry point, Exposed's
DB-free scope, and — newly found during this pass — an explicit decision about whether the sweep's own test
harness derives sibling Kotlin jars or only the headline jar).

**Primary recommendation:** Re-pin 3 of the 8 "genuinely new" candidates to the versions this research
measured directly against `repo1.maven.org` (STACK.md's `jackson-module-kotlin:2.18.x`,
`exposed-core:1.4.0`, and `kotlinx-collections-immutable:0.4.0` are all now one or more minor/major releases
stale — see table below), lock the acceptance template exactly as FEATURES.md specified it (no changes
needed), and explicitly write into the locked template that the sweep's own `*RealLibraryConsumerProofTest`
harness derives **only the headline jar** via `DerivedJarAssembler.assemble`, never the transitively-resolved
sibling Kotlin jars it also measured and records (a real divergence from the full Gradle-transform/sbt/Mill
delivery-layer behavior PITFALLS.md's Pitfall 2 describes, which this phase must disambiguate before Wave 1
plans this library-by-library).

## Verified Candidate List & Coordinates

All versions below were re-verified directly against `repo1.maven.org/maven2/.../maven-metadata.xml` and the
real POM/`.module` files on 2026-10-18 (this research session), using the project's own
`kettle-measurement-first-planning` discipline ("measure, don't trust the research prediction"). **3 of 8
STACK.md version guesses are stale and must be corrected before Wave 1/2 plans pin a version literal.**

| # | Library | STACK.md said (confidence) | **Verified current (2026-10-18)** | Verdict |
|---|---|---|---|---|
| 1 | `kotlinx-serialization-json-jvm` | `1.11.0` (HIGH) | `1.11.0` — confirmed `<release>`; `1.12.0-RC` exists but is an RC, not GA | **CORRECT, now HIGH** |
| 2 | `jackson-module-kotlin` | `2.18.x` (MEDIUM) | **`2.22.4`** — `maven-metadata.xml` `lastUpdated=20261017235358` (literally the day before this research) | **STALE — correct to 2.22.4** |
| 3 | `moshi-kotlin` | `1.15.2` (MEDIUM) | `1.15.2` — confirmed `<release>`, `lastUpdated=20241205` (genuinely the newest release, no newer one exists) | **CORRECT, now HIGH** |
| 4 | `exposed-core` | `1.4.0` (MEDIUM, flagged inconsistent w/ 1.3.0) | **`1.6.0`** — confirmed `<release>`, `lastUpdated=20261016135854` | **STALE — correct to 1.6.0** |
| 5 | `kotlinx-collections-immutable-jvm` | `0.4.0` "safe pin" (MEDIUM) | **`0.5.2`** — confirmed `<release>` (0.5.0/0.5.1/0.5.2 all GA since) | **STALE — correct to 0.5.2** |
| 6 | `kotlin-logging-jvm` | `8.0.4` (MEDIUM, uncertain patch) | `8.0.4` — confirmed `<release>` | **CORRECT, now HIGH** |
| 7 | `kotlinx-html-jvm` | `0.12.0` (MEDIUM) | `0.12.0` — confirmed `<release>` | **CORRECT, now HIGH** |
| 8 | `koin-core-jvm` | `4.2.2` (MEDIUM) | `4.2.2` — confirmed `<release>` | **CORRECT, now HIGH** |
| 9 | `kotlinx-coroutines-core-jvm` (re-confirm, COMMUNITY-11) | n/a (already pinned in build) | `1.11.0` already in `kettle-testkit/build.gradle.kts` (`kotlinxSerializationCoreProbe`'s sibling pin elsewhere); current Central release is also `1.11.0` as of this check (seen as exposed-core's own transitive pin, same version) | **No change needed for Phase 89**; Phase 92 owns re-pinning if it wants a newer leg |
| 10 | `kotlinx-datetime-jvm` (re-confirm, COMMUNITY-12) | STACK.md said `0.7.1` current | build already pins `0.8.0` (`kettle-testkit/build.gradle.kts` line 996, "exact version the 'Toplevel definition' collision was reproduced against") | Phase 92's own job to decide whether to re-confirm at the existing `0.8.0` pin or move to a newer release — **not a Phase 89 decision**, flag only |

None of these 8 corrections change *library selection* — all are patch/minor-version corrections within the
exact same artifact already locked by REQUIREMENTS.md/ROADMAP.md. Re-verify once more immediately before
Wave 1/2 plans are written (these are fast-moving artifacts — `jackson-module-kotlin` shipped a new patch the
day before this research ran).

### Full resolved Kotlin-metadata classpath per candidate (measured via real POM reads, 2026-10-18)

Per ROADMAP.md's own SC2 ("full resolved Kotlin-metadata classpath... including transitive siblings") and
PITFALLS.md's Pitfall 2 ("derive library X already means derive its entire resolved classpath — not a
design decision this milestone gets to make"), here is the measured, real transitive graph for all 8
genuinely-new candidates. "Denylisted" = matched by `KotlinJarClassifier`'s runtime-jar denylist (filename
prefix `kotlin-stdlib*`/`kotlin-reflect`/`annotations-`), so it passes through unchanged and is never
derived. Everything else that carries `@Metadata` is a real additional derivation candidate if the sweep's
harness is pointed at it.

| Library | Compile/runtime-scope deps (real POM) | Kotlin-metadata-carrying? | Denylisted? |
|---|---|---|---|
| `kotlinx-serialization-json-jvm:1.11.0` | `kotlin-stdlib:2.3.20`, `kotlinx-serialization-core-jvm:1.11.0` | core-jvm: YES | stdlib: denylisted; core-jvm: **NOT denylisted, already-covered-ground (v0.10), same exact version** |
| `jackson-module-kotlin:2.22.4` | `jackson-databind`, `jackson-annotations` (Java, no `@Metadata`), `kotlin-stdlib`(`provided`), `kotlin-stdlib-jdk8`(`provided`), `kotlin-reflect`(`compile`) | jackson-databind/annotations: NO | kotlin-reflect/stdlib/stdlib-jdk8: all denylisted by filename prefix |
| `moshi-kotlin:1.15.2` | `moshi` (Java core, no `@Metadata`), `kotlin-reflect:1.8.21`, `kotlin-stdlib-jdk8:1.8.21` | moshi: NO | kotlin-reflect/stdlib-jdk8: denylisted |
| `exposed-core:1.6.0` | `kotlin-stdlib:2.3.20`, `kotlin-reflect:2.3.20`, **`kotlinx-coroutines-core-jvm:1.11.0`**, **`kotlinx-datetime-jvm:0.7.1-0.6.x-compat`**, `slf4j-api:2.0.9` (Java) | coroutines-core-jvm: YES; datetime-jvm: YES; slf4j: NO | stdlib/reflect: denylisted; **coroutines-core-jvm and datetime-jvm are real, additional Kotlin-metadata jars, both already-covered-ground from prior milestones — but datetime's pulled-in version string (`0.7.1-0.6.x-compat`, a compatibility-shim release) is DIFFERENT from the `0.8.0` version already pinned in `kettle-testkit/build.gradle.kts` for COMMUNITY-12's own re-confirmation** |
| `kotlinx-collections-immutable-jvm:0.5.2` | `kotlin-stdlib:2.3.0` | — | stdlib: denylisted. **Cleanest candidate — zero extra Kotlin-metadata siblings.** |
| `kotlin-logging-jvm:8.0.4` | `kotlin-stdlib:2.1.21` only (verified via both POM and `.module` — **STACK.md's claim of an SLF4J transitive dependency is itself wrong**: the real published Gradle Module Metadata lists zero SLF4J dependency on either the `jvmApiElements` or `jvmRuntimeElements` variant) | — | stdlib: denylisted. **Also cleanest — zero extra siblings, simpler than STACK.md predicted.** |
| `kotlinx-html-jvm:0.12.0` | `kotlin-stdlib:2.0.21` only | — | stdlib: denylisted. **Cleanest.** |
| `koin-core-jvm:4.2.2` | `kotlin-stdlib:2.3.20` (compile), **`co.touchlab:stately-concurrency-jvm:2.1.0`** (runtime), **`co.touchlab:stately-concurrent-collections-jvm:2.1.0`** (runtime) | stately-*: YES, both are genuinely Kotlin-multiplatform-authored (carry `@Metadata`) | stdlib: denylisted; **the two Stately jars are a real, NEW finding not mentioned anywhere in STACK.md/ARCHITECTURE.md — they are real Kotlin-metadata-carrying siblings on koin-core-jvm's own runtime classpath** |

**New finding beyond the milestone-level research:** `exposed-core` transitively pulls in BOTH already-covered
libraries this milestone separately re-confirms (`kotlinx-coroutines-core-jvm`, `kotlinx-datetime-jvm`,
though at a different, compatibility-shim version string than Phase 92's own pin) — meaning Wave 1's
exposed-core candidate will, by construction, also resolve those two artifacts onto its probe classpath,
alongside Exposed's own jar. `koin-core-jvm` transitively pulls in two Touchlab `stately-*-jvm` jars that
also carry Kotlin metadata — a sibling pair absent from every piece of milestone-level research. Both facts
matter for scoping decisions below.

## A Decision This Phase Must Make Explicit (found during this research, not flagged by milestone research)

**Does the sweep's own test harness derive sibling Kotlin jars, or only the headline jar?**

`DerivedJarAssembler.assemble(plainJar: Path, classpath: List<Path>, workRoot, outJar): DerivedJar` (read in
full from `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`) takes exactly **one**
`plainJar` to derive; `classpath` is passed straight into `MetadataModuleExtractor.extractFrom(plainJar,
classpath)` purely so the front-end can resolve cross-jar type references while deriving that one jar — it is
**not** iterated and separately derived. Every existing `*RealLibraryConsumerProofTest` (verified by reading
`AtomicfuRealLibraryConsumerProofTest.kt` in full) calls `assemble` exactly once, on its own headline jar,
with every other resolved file (siblings, `kotlin-stdlib`) passed through as inert `classpath`.

This is **narrower** than PITFALLS.md's Pitfall 2 description of "every shipped delivery layer" (the real
Gradle artifact transform / sbt classpath override / Mill target override), which genuinely does iterate the
whole resolved classpath and calls `KotlinJarClassifier.carriesKotlinMetadata()` + a separate `assemble()`
call per qualifying jar — that is how `okio-jvm` got derived for real (and found a real bug) inside
`examples/consumer-showcase`'s own sbt build, a full end-to-end delivery-path example, **not** a
`kettle-testkit` unit-style proof test. The two are genuinely different validation surfaces in this codebase
today, and the milestone-level PITFALLS.md conflates them when describing what a sweep-wave smoke test
(which uses the `kettle-testkit` pattern, per ARCHITECTURE.md's own locked recommendation) will exercise.

**Recommendation for the locked template:** keep the existing, proven `kettle-testkit` convention —
**derive only the headline jar** per sweep library; pass every transitively-resolved sibling (including
`kotlinx-coroutines-core-jvm`/`kotlinx-datetime-jvm` for Exposed, the two `stately-*-jvm` jars for Koin) as
plain classpath, and **record** the full resolved manifest as evidence (satisfying ROADMAP SC2's "recorded"
wording literally) without separately deriving+smoke-testing each sibling. This is consistent with
COMMUNITY-02's own template wording ("full derivation via the real production `DerivedJarAssembler`" — for
*library L*, not for its entire transitive graph) and avoids each wave's blast radius silently including
re-proofs of two already-covered libraries (defeating FEATURES.md's own "don't waste a sweep slot on
already-settled ground" principle) or an entirely new, un-researched library pair (Stately) nobody chose to
include in the 10. Phase 89 should write this decision down explicitly in its own locked template (not leave
it ambiguous), since Wave 1 (exposed-core) and Wave 2 (koin-core) are the two waves it actually bites.

## Locked Acceptance Template

FEATURES.md's stamped per-library template (SC-L.1 through SC-L.5) needs **no design changes** — it is
already HIGH confidence, grounded in this project's own shipped `ArrowConsumerProofTest`/
`Http4kConsumerProofTest`/`AtomicfuRealLibraryConsumerProofTest` precedent, and ROADMAP.md's Phase 89 SC3
already locks it verbatim. Restated for completeness (Phase 89's own job is to confirm this is final, not to
redesign it):

- **Floor (every library):** real Gradle resolution of the exact published coordinate; full derivation via
  the real production `DerivedJarAssembler` (headline jar only, per the decision above); ≥2 representative
  objects via the library's own real idiom, ≥1 through a companion/module-facade entry point; ≥2
  value-asserted method/extension calls per object (≥4 total); every assertion checks a real value on a real
  JVM, both Scala 3 matrix legs.
- **Scaling rule:** +1 assertion per present construct category (sealed/data/enum/companion/generics/
  suspend/vararg/defaultArgs/valueClass), capped at 8-10.
- **Derivation-success definition:** PASS when the whole-jar derivation doesn't abort AND zero skip/refuse
  entries land on the smoke test's own exact call sites (a non-empty library-wide skip list is not itself a
  failure — matches the Arrow/http4k precedent, and `kettle-test-authoring`'s own skill rule: "gate per call
  site, not per jar").
- **4-way failure taxonomy:** derivation crash / skip-at-call-site / compiles-but-throws-at-runtime /
  transitive-dependency failure.

**Two concrete open design calls FEATURES.md/SUMMARY.md flagged for phase-level research — both resolved
below with real measurements, not guesses:**

### Resolved: Koin's non-reified fallback entry point (for Phase 91's own later plan, de-risked now)

Downloaded the real, exact pinned `koin-core-jvm-4.2.2.jar` and ran `javap -p` directly against
`org/koin/core/Koin.class` and `org/koin/java/KoinJavaComponent.class` (this project's own
`kettle-measurement-first-planning` discipline: measure the real jar, don't trust a secondary source).
Confirmed two genuinely non-reified, ordinary-generic (JVM-erased, ordinary `checkcast`-based, NOT
`inline`/reified) public entry points exist:

```
// org.koin.core.Koin (instance method, real constructor Koin() is public)
public final <T> T get(kotlin.reflect.KClass<?>, Qualifier, Function0<? extends ParametersHolder>)
public static Object get$default(Koin, KClass, Qualifier, Function0, int, Object)   // default-arg bridge

// org.koin.java.KoinJavaComponent (an `object` singleton — Java-interop-facing facade, i.e. a
// companion/module-facade entry point by construction, the highest-historical-defect-density shape
// the acceptance template specifically wants ≥1 of)
public static final <T> T get(java.lang.Class<?>, Qualifier, Function0<? extends ParametersHolder>)
public static final <T> T get(java.lang.Class<?>, Qualifier)
public static final <T> T get(java.lang.Class<?>)
```

Both have a real `$default` bridge for their trailing default parameters (matches Kettle's existing
default-parameter-bridge support, Phase 39). `KoinJavaComponent` is an `object` singleton, so calling it from
a derived Scala facade routes through the same `$package$`/`MODULE$`-style facade shape the acceptance
template's companion/module-facade category already requires — making `KoinJavaComponent.get(X::class.java)`
the single best candidate smoke-test entry point for Phase 91's own koin-core plan: it is explicitly
designed for non-Kotlin callers, is genuinely non-reified end to end, and satisfies the companion-facade
category in one call. The reified `inline fun <reified T> KoinComponent.get()`/`Module.single<T> { }` DSL
entry points remain refused as expected — Phase 91 should still name those exact refused call sites per
COMMUNITY-10's own wording, using this measured non-reified path for the "is it meaningfully consumable at
all" half of the finding.

### Resolved: Exposed's smoke-test scope (DSL-construction-only, no JDBC)

`exposed-core:1.6.0`'s real POM (fetched and read in full) declares exactly five dependencies: `kotlin-stdlib`,
`kotlin-reflect` (both denylisted), `kotlinx-coroutines-core-jvm`, `kotlinx-datetime-jvm`, and `slf4j-api` —
**zero JDBC API, zero database driver, zero `exposed-jdbc`/`exposed-dao` sibling**. This confirms STACK.md's
own prediction and ROADMAP's Phase 90 SC4 wording ("zero live-database dependency needed") is not just
possible but is the *only* option this exact artifact supports without adding a second library (H2) nobody
has locked. **Recommendation: scope the Exposed smoke test to DSL-construction-only** — `object MyTable :
Table("name") { val col = varchar("name", 50) }` (an `object` declaration, itself a companion/module-facade
shape, satisfying the ≥1-companion-facade floor requirement for free), delegated-property column declarations,
and operator-overloaded expression construction (e.g. `MyTable.col eq "x"` building an `Op<Boolean>`) —
asserting on the resulting `Column<T>`'s name/type or the built `Op`'s structure, never opening a
`Database.connect(...)` or a `transaction { }` block. This one idiomatic entry point naturally covers THREE
construct categories at once (companion/module-facade via the `object` declaration, delegated-property DSL,
operator overloading) — directly matching PITFALLS.md's Pitfall 6 guidance to pick a construct-rich
idiomatic entry point rather than the simplest leaf method.

## Harness Mechanics — Exact Current Pattern (for adding a new `<lib>Probe`)

Confirmed by a full read of `kettle-testkit/build.gradle.kts` (1191 lines) and
`AtomicfuRealLibraryConsumerProofTest.kt`. Adding library N follows this **exact, already 9-times-repeated**
shape — no new mechanism, no restructuring:

1. **Declare a resolvable, non-consumable Configuration** near the other `*Probe` declarations (e.g. next to
   `atomicfuProbe`/`kotlinxSerializationCoreProbe`/`ktorClientCoreProbe`):
   ```kotlin
   val <lib>Probe = configurations.create("<lib>Probe") { isCanBeResolved = true; isCanBeConsumed = false }
   ```
2. **Add its dependency declarations** in the `dependencies { }` block, exact pinned version literal (never a
   range), plus an explicit `kotlin("stdlib")` line (every existing probe adds this explicitly even though
   some artifacts already declare it transitively — matches the project's own "pin every new sweep library's
   exact version literal... so a re-resolve is byte-identical and cacheable" convention from ARCHITECTURE.md):
   ```kotlin
   "<lib>Probe"("<group>:<artifact>:<version>")
   "<lib>Probe"(kotlin("stdlib"))
   ```
3. **Wire it into `tasks.test`'s three spots**: `inputs.files(<lib>Probe).withPropertyName("<lib>ProbeFiles")`;
   a captured `val <lib>ProbeFiles = files(<lib>Probe)` inside the `tasks.test { }` block (captured at
   configuration time — dereferencing a script-level `val` from inside the `CommandLineArgumentProvider`
   lambda drags the whole build-script object into the configuration-cache-serialized task state, per this
   file's own repeated comment); and one line inside the single shared `CommandLineArgumentProvider`:
   `"-Dkettle.<lib>Jvm.files=${<lib>ProbeFiles.asPath}"`.
4. **New flat test file** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`,
   following `AtomicfuRealLibraryConsumerProofTest.kt`'s exact shape: read
   `System.getProperty("kettle.<lib>Jvm.files") ?: error(...)`, split off the headline jar by filename prefix,
   keep the rest as `siblings`, a private `derive(tmp): DerivedJarAssembler.DerivedJar` one-liner that prints
   the full report (frontEndDiagnostics/skipped/mapperUnsupported/derived `.tasty` keys) BEFORE any
   assertion, then `@Test` methods using `ConsumerJarOracle.compileAgainst`/`.run`.

**No base class, no new Gradle mechanism, no parameterized test class** — `kettle-test-authoring`'s own
skill rule states this explicitly ("Do not introduce an abstract base class... Reuse the existing
`kettle-testkit/build.gradle.kts` probe Configuration pattern... instead of inventing a resolution
mechanism"), independently confirming ARCHITECTURE.md's Anti-Pattern 1/2.

**A Gradle resolution spike for Phase 89 itself** (COMMUNITY-01's "real Gradle resolution spike," COMMUNITY-02's
proof-of-mechanism requirement) can be done with exactly this same 4-step pattern against ONE candidate (e.g.
`kotlinx-collections-immutable-jvm:0.5.2`, the cleanest-dependency-graph candidate measured above) — a
`./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` run proves real resolution end to end
without writing the library's own sweep test (that is Phase 90/91's job); this phase only needs to prove the
mechanism works once, per FEATURES.md's own "prove the template against one real library before scaling"
MVP guidance (already satisfied by the ~9 pre-existing probes, so this is a very low-risk spike, not a
new unknown).

## 429 Mitigation Reuse — Confirmed Verbatim

Read `.github/workflows/ci.yml` in full (179 lines). The exact mechanism ROADMAP.md's Phase 89 SC4 asks to be
"confirmed reused verbatim" is already live and unconditionally applies to any new probe added to
`kettle-testkit`, with zero new CI wiring needed:

- `concurrency: group: ${{ github.workflow }}-${{ github.ref }}` — one in-flight run per ref (lines 12-14).
- A literal per-leg stagger: `sleep $(( ${{ strategy.job-index }} * 45 ))` (line 68), offsetting each Scala-leg
  job so cache-cold jobs don't hit Maven Central with identical requests simultaneously.
- `:kettle-testkit:test` runs as part of the single `./gradlew build :kettle-compiler-plugin:testKt19
  :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=...` combined invocation (line 141) — adding
  10 new probes to `kettle-testkit` means they resolve inside this SAME already-staggered, already-grouped
  invocation; no separate task, no separate CI step, no new mitigation to design.

**Confirmed: nothing new to build here.** Phase 89's own evidence only needs to cite this file's exact
line numbers (already done above) to satisfy SC4 — this is a verification task, not an engineering one.

## Rule-1/Rule-3 Override — Confirmed Already Written

ROADMAP.md's v0.15 overview (read in full) already contains the exact override text ROADMAP's Phase 89 SC5
asks to be "confirmed in place": *"this project's standing executor conventions (Rule 1... Rule 3...) are
explicitly OVERRIDDEN for this milestone. Any real Kettle engine gap found while deriving, compiling, or
smoke-testing a swept library in Phases 90, 91, or 92 is NOT in scope to fix under Rule 1 or Rule 3 — it gets
disclosed as a Known gap in `docs/FEATURE_PARITY.md`..."* — and each of Phases 90/91/92's own ROADMAP
sections repeat a scope note doing the same. **Confirmed: nothing new to write here either.** Phase 89's own
closing evidence only needs to cite ROADMAP.md's exact line range as proof-of-existence (per PITFALLS.md's
own Pitfall 8 recommendation and `kettle-finding-triage`'s distinction between a genuine bug-found-by-an-
acceptance-test, which still gets fixed in-band per that skill, and a gap found in **swept library code**,
which this override specifically carves out as the one exception to that project-wide default).

## Cross-check Against Already-Covered Libraries (COMMUNITY-01's literal requirement)

Per `kettle-gsd-phase-workflow`'s own rule ("Before sizing a 'support N more real libraries' milestone,
inventory the libraries already proven end to end... Libraries already derived, compiled by scalac, and
executed on a real JVM in an earlier milestone... do not count toward the new target"), the already-covered
set is: `kotlinx-datetime-jvm`, `okhttp-jvm`, `okio-jvm` (transitively), `kotlinx-coroutines-core-jvm`,
`kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`, `ktor-client-core-jvm` — all seven confirmed present
in `kettle-testkit/build.gradle.kts`'s own probe set and REQUIREMENTS.md's own Scope Note (already written,
dated 2026-10-18, before this research ran). **Zero accidental overlap exists in the locked 10**: all 8
"genuinely new" candidates are distinct artifacts from the seven; the 2 deliberate re-confirmations
(`kotlinx-coroutines-core`, `kotlinx-datetime`) are explicitly, not accidentally, included, each with a
named reason (the `kettle-coroutines-runtime` bridge makes coroutines' smoke test meaningful; datetime's
`Instant`/`Clock` API has drifted toward `kotlin.time` since the last measurement). Phase 89's own SC1 is
therefore already satisfied by REQUIREMENTS.md's existing Scope Note — this phase's job is to re-state it
with the measured version corrections above, not to redo the cross-check from scratch.

## Common Pitfalls (carried forward from milestone research, confirmed still applicable)

### Pitfall: Trusting a stale version guess into a locked plan
**What goes wrong:** STACK.md's own MEDIUM-confidence version guesses for `jackson-module-kotlin`,
`exposed-core`, and `kotlinx-collections-immutable` are now measurably wrong (one minor-to-major version
behind each). **How to avoid:** use the corrected table above; re-verify once more immediately before Wave 1
plans pin a literal (library release cadence varies — `jackson-module-kotlin` shipped a patch the day before
this research ran, `moshi-kotlin` has had zero release in ~2 years).

### Pitfall: Conflating "derive library X" with "derive its whole transitive graph" inside the test harness
**What goes wrong:** Assuming the sweep's own `kettle-testkit`-pattern smoke test will behave like the full
Gradle-transform delivery layer and separately derive+assert on `kotlinx-coroutines-core-jvm`/
`kotlinx-datetime-jvm` (via Exposed) or the two Stately jars (via Koin). **How to avoid:** the "A Decision
This Phase Must Make Explicit" section above — lock "headline jar only, siblings recorded not derived" into
the template now, so Wave 1/2 plans don't each independently re-decide it.

### Pitfall: Re-deriving already-covered siblings and double-counting them as "new coverage"
**What goes wrong:** Exposed's own transitive pull of `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` is a
DIFFERENT version string than the `0.8.0` already pinned for Phase 92's own re-confirmation — if Wave 1's
evidence isn't explicit that this is a classpath-only sibling (not independently smoke-tested), a reader
could wrongly believe Phase 92's re-confirmation work is redundant with something Wave 1 already did, or
wrongly believe two different `kotlinx-datetime` versions were both "validated" when only one driver path
(classpath presence for Exposed's own resolution) touched the other.

### Pitfall: sbt/Mill variant-selection trap does not apply to this phase's own harness
**What goes wrong:** Over-applying PITFALLS.md's Pitfall 4 (sbt/Mill has no Gradle-style variant selection) —
every one of the 8 new candidates will be resolved purely through **Gradle** (`kettle-testkit`'s own
`*Probe` Configurations), not sbt/Mill, so the "hand-correct to the `-jvm` suffix" step is Gradle's own
automatic variant selection working correctly, already the pattern every existing probe uses. **How to
avoid:** don't invent an sbt/Mill resolution step for Phase 89 — it isn't needed; Pitfall 4 matters only if a
future phase adds these same libraries to `examples/consumer-showcase`'s sbt/Mill build, which is explicitly
out of this milestone's scope (no such example is named in ROADMAP.md's v0.15 phases).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| Config file | `kettle-testkit/build.gradle.kts` (no separate JUnit config file; task-level config only) |
| Quick run command | `./gradlew :kettle-testkit:test --tests '*ClassName*' --rerun` (single Scala leg — see note below) |
| Full suite command | `./gradlew :kettle-testkit:test --rerun` (module-scoped), or `./gradlew build --continue` for the full repo gate |

Per `kettle-gradle-build-hygiene`'s own skill rule: check `kettleScalaLtsVersion` vs. `kettleScalaLatestVersion`
in `gradle.properties` before planning a second leg — both have been `3.9.0` since commit `8c34f2c8`
(2026-10-02), so the matrix is currently single-leg; do not add a `-PscalaTestVersion=3.3.8` invocation to any
new gate command written by this phase or Phases 90-92.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMMUNITY-01 | Each of the 10 candidates resolves via real Gradle resolution to the correct `-jvm`/variant artifact | integration (Gradle resolution spike) | `./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` per candidate (or one combined spike against all 8 new probes once declared) | ❌ Wave 0 of Phase 89 itself — the `*Probe` Configurations this phase adds are the test |
| COMMUNITY-02 | Shared acceptance template, 429 mitigation, and Rule-1/Rule-3 override are all locked/confirmed in writing | documentation / inspection, not an executable test | Confirm by `grep`/direct read of `ROADMAP.md` (override text), `.github/workflows/ci.yml` (429 mitigation), and this phase's own `89-*.md` artifacts (template) | ✅ — all three already exist at HEAD; Phase 89 cites them, does not create new code |

Phase 89 itself is foundation/documentation work (coordinate verification + template lock), not
code-under-test — its own "Wave 0 gap" is limited to the throwaway resolution spike below. The real
per-library smoke tests (the actual `Req ID → test` rows with runnable JUnit commands) belong to Phases
90/91/92, which this phase's locked template feeds.

### Sampling Rate
- **Per task commit (this phase):** `./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` for
  whichever candidate(s) got a new probe declaration this session.
- **Per wave merge:** N/A for this phase (no wave structure within Phase 89 itself; it is a single
  foundation phase).
- **Phase gate:** This phase does NOT need the full blanket gate — per PITFALLS.md's own "Technical Debt
  Patterns" table ("Running the full blanket gate after every library's smoke test... reserve the blanket
  gate for the milestone's OWN closing phase, once") and ROADMAP's Phase 93 owning the one reserved full
  gate. A scoped `:kettle-testkit:test` run (confirming the new probes resolve and don't break existing
  probes) is sufficient for Phase 89's own close.

### Wave 0 Gaps
- [ ] None of the 10 candidates have a `*Probe` Configuration in `kettle-testkit/build.gradle.kts` yet
  (confirmed by `grep` during this research — only the already-covered seven have probes today). Phase 89's
  own plan(s) must add at least a throwaway/minimal probe declaration for the spike requirement; whether it
  adds all 10 now (so Waves 1-3 only need to write test files, not touch the build script) or adds them
  incrementally per wave is a planning-time sequencing choice, not a research gap — either is consistent
  with the measured mechanics above.
- [ ] No shared template/taxonomy document exists yet as a committed `.planning/phases/89-.../*.md` artifact
  (FEATURES.md's template lives at the milestone-research level, not yet copied/adapted into a phase-owned,
  citable document the later waves' plans can point to). This phase's own deliverable should produce that
  artifact.

## Sources

### Primary (HIGH confidence — direct source reads and live registry queries, this session)
- `repo1.maven.org/maven2/.../maven-metadata.xml` for all 8 new candidates — direct, live version
  verification (2026-10-18), not carried over from milestone research
- Real POM files (`jackson-module-kotlin-2.22.4.pom`, `exposed-core-1.6.0.pom`,
  `kotlinx-collections-immutable-jvm-0.5.2.pom`, `kotlin-logging-jvm-8.0.4.pom`,
  `kotlinx-html-jvm-0.12.0.pom`, `koin-core-jvm-4.2.2.pom`, `moshi-kotlin-1.15.2.pom`,
  `kotlinx-serialization-json-jvm-1.11.0.pom`) and `kotlin-logging-jvm-8.0.4.module` — direct transitive
  dependency verification
- `javap -p` against the real, downloaded `koin-core-jvm-4.2.2.jar`'s `org/koin/core/Koin.class` and
  `org/koin/java/KoinJavaComponent.class` — direct bytecode-level confirmation of the non-reified fallback
  entry points
- `kettle-testkit/build.gradle.kts` (full 1191-line read) — probe/wiring mechanics, exact current pattern
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AtomicfuRealLibraryConsumerProofTest.kt` (full
  read) — exact flat-class shape precedent
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (`assemble` signature read) —
  confirms headline-jar-only derivation, the basis for this phase's own harness-scope decision
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` (full read) —
  exact denylist mechanics (filename-prefix + manifest + `.kotlin_module` triple-signal)
- `.github/workflows/ci.yml` (full 179-line read) — confirms 429 mitigation already live
- `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md` (relevant sections) — confirms
  locked scope, override text, and next-step pointer
- `.planning/research/{SUMMARY,STACK,FEATURES,ARCHITECTURE,PITFALLS}.md` (full reads) — milestone-level
  research this phase sharpens, not replaces
- `.claude/skills/{kettle-gradle-build-hygiene,kettle-test-authoring,kettle-measurement-first-planning,
  kettle-finding-triage,kettle-gsd-phase-workflow,kettle-sbt-mill-validation-triage}/SKILL.md` — project
  conventions this phase's template and plans must respect

### Secondary (MEDIUM confidence)
- `search.maven.org`'s solr search index (used only as a cross-check before switching to the authoritative
  `maven-metadata.xml`; its own index lagged behind the real metadata for `kotlinx-serialization-json-jvm`,
  confirming it is a weaker source than `maven-metadata.xml` and should not be the primary source for any
  future version check)

### Tertiary (LOW confidence)
- A WebSearch for Koin's non-reified Java-interop API surface, superseded entirely by the direct `javap`
  measurement above once it became available — kept only as a cross-reference confirming the community's own
  understanding matches the measured bytecode

## Metadata

**Confidence breakdown:**
- Candidate coordinates/versions: HIGH — every one re-verified live against `repo1.maven.org`, not carried
  over from milestone research
- Transitive classpath manifests: HIGH — every one read from the real, exact-version POM/`.module` file
- Harness mechanics: HIGH — direct source read of the production build script, test precedent, and
  `DerivedJarAssembler` signature
- Koin non-reified entry point: HIGH — measured via `javap` against the exact pinned jar
- Exposed DB-free scope recommendation: HIGH — the real POM has zero JDBC/driver dependency, confirming the
  only low-friction option
- 429 mitigation / Rule-1/Rule-3 override: HIGH — both already exist verbatim in committed files, confirmed
  by direct read

**Research date:** 2026-10-18
**Valid until:** Re-verify all 8 version pins again if Wave 1/2 planning is delayed more than ~2-3 weeks past
this date — at least one candidate (`jackson-module-kotlin`) shipped a new patch literally the day before
this research ran, confirming this is a fast-moving surface, not a stable one.
