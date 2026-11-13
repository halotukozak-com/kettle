# Phase 131: Foundation, Candidate Lock & Harness - Research

**Researched:** 2026-11-07
**Domain:** Locking the final COMMUNITY2 8-library candidate list (with live-verified Maven Central
coordinates) and confirming v0.15's shared per-library acceptance template/harness is reusable, before any
COMMUNITY2 sweep-wave phase (132/133) starts.
**Confidence:** HIGH overall. Every coordinate/version claim below was re-verified live against
`repo1.maven.org`'s own `maven-metadata.xml` and real POM files during this research session (2026-11-07),
not carried over from any stale prediction. MockK's non-reified fallback entry point is HIGH confidence,
measured via `javap -p` against the real, downloaded `mockk-dsl-jvm-1.14.11.jar`. The harness-mechanics
section is HIGH confidence (direct source read of `kettle-testkit/build.gradle.kts` at current HEAD and
`buildSrc/src/main/kotlin/KettleGradleHelpers.kt`). SQLDelight's and Kotest's scope recommendations are
MEDIUM confidence (grounded in third-party doc mirrors plus direct jar inspection, not an official
first-party doc page) and are flagged for re-confirmation inside Phase 132/133's own research.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMUNITY2-01 | Final 8-library candidate list locked with confirmed, Maven-Central-resolvable coordinates, reusing v0.15's shared acceptance template/harness rather than reinventing it | "Verified Candidate List & Coordinates" gives the live-re-verified GAV + transitive-classpath manifest for all 8 slots (7 tentative candidates + 1 new swap for the confirmed-duplicate `jackson-module-kotlin`); "Harness Mechanics" section documents the current (now simpler, `resolvableProbe`-based) wiring pattern; "What v0.15 Phase 89 Locked (reusable verbatim)" section gives the floor/taxonomy/429-mitigation to cite; "The Rule-1/Rule-3 Override Is Not Yet Restated for v0.21" section flags the one piece that must be freshly authored, not merely cited |

</phase_requirements>

## Standing Constraints (carry into every plan and executor prompt)

These come from the orchestrator's own additional context for this whole milestone, restated here because
subagents do not inherit it:

- **Never invoke any `gsd-tools.cjs` WRITE subcommand** (`state advance-plan`, `state update-progress`,
  `state record-session`, `roadmap update-plan-progress`, `milestone complete`, `phase complete`). Hand-edit
  REQUIREMENTS.md, ROADMAP.md, STATE.md with explicit `git commit -- <path>` (never `gsd-tools commit --files`,
  which commits the whole index, and never `git add -A`/`git add .`).
- **Never touch these 6 files + 2 untracked dirs** — a concurrent session's own uncommitted WIP, confirmed
  still present in `git status` at research time:
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionFieldRuntimeBacking.kt`,
  `JvmDescriptors.kt`, `RuntimeBackingSpecBuilders.kt`,
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt`,
  `kettle-util/src/main/kotlin/dev/kettle/util/Catching.kt`, `Nullable.kt`, `.metals/`, `.openidea/`. Name
  these as off-limits explicitly in every plan and every dispatched executor prompt.
- Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in
  `gradle.properties`, confirmed unchanged at research time). Never add `-PscalaTestVersion=3.3.8`.
- No GSD phase/plan/task/requirement IDs in source, test, or `build.gradle.kts` comments (project-standing
  rule, confirmed still enforced by `kettle-test-authoring` and `kettle-gsd-phase-workflow`).

## Summary

Phase 131 is almost entirely a verification task, not a design task — v0.15's own Phase 89 already solved
every *mechanism* question (the floor, the construct-category scaling rule, the 4-way failure taxonomy, the
headline-jar-only scope decision, the Maven Central 429 mitigation) and this project's own skill files
(`kettle-gsd-phase-workflow`'s "Sweep milestones: scope override" section) already generalize those
mechanisms to any future sweep. What Phase 131 actually has to produce is new, measured evidence for 8
different coordinates (7 tentative candidates, re-verified fresh, plus one new library to replace the
already-swept `jackson-module-kotlin`), plus three concrete corrections this research found that the v0.15
precedent did not anticipate:

1. **The harness mechanics changed since v0.15.** Adding a probe today is no longer the 4-line
   `configurations.create("xProbe") { isCanBeResolved = true; isCanBeConsumed = false }` block Phase 89
   documented — a `kettle-gradle-build-hygiene`-driven dedup pass (sometime in v0.19/v0.20) collapsed it into
   one shared `buildSrc` extension function, `Project.resolvableProbe(name: String): Configuration`
   (`buildSrc/src/main/kotlin/KettleGradleHelpers.kt:62-65`). Adding a new library probe today is a
   **one-line** `val xProbe = resolvableProbe("xProbe")` plus the same 2 dependency lines and 3
   `tasks.test` wiring lines Phase 89 documented. 89-RESEARCH.md's own "Harness Mechanics" section (and
   89-01-PLAN.md's whole Task 1) describe the now-superseded 4-line form; cite this research's version, not
   that one, for the mechanical shape.
2. **The Rule-1/Rule-3 scope override is not yet restated anywhere live for v0.21.** At v0.15, the full
   override paragraph already existed in ROADMAP.md's milestone overview *before* Phase 89 started, so
   Phase 89 only had to confirm-and-cite it (grep, record line numbers, done). For v0.21, only a one-line
   mention survives in REQUIREMENTS.md's Out of Scope table ("Fixing any COMMUNITY2 engine gap found this
   round | Matches v0.15's own binding scope override..."); the full verbatim "...are explicitly OVERRIDDEN
   for this milestone..." paragraph that ROADMAP's own Phase 131 SC5 asks to be "restated and confirmed in
   place" does not exist anywhere in the live ROADMAP.md or REQUIREMENTS.md yet. **Phase 131 must author
   this paragraph**, not merely cite an existing one, and should put it in the same place v0.15 did (the
   milestone overview paragraph in ROADMAP.md, or — since that file is a single shared document spanning 12
   milestones now — equally validly in REQUIREMENTS.md's existing Out of Scope row, expanded to the full
   quoted form) before Phase 132/133's plans are drafted.
3. **`89-ACCEPTANCE-TEMPLATE.md` now lives at an archived path.** v0.15 shipped and was archived via
   `/gsd:complete-milestone`, so the template Phase 131 must "confirm reusable verbatim" is no longer at
   `.planning/phases/89-.../89-ACCEPTANCE-TEMPLATE.md` — it is at
   `.planning/milestones/v0.15-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`. Every
   citation Phase 131/132/133/134 write must use the archived path.

**Primary recommendation:** Lock the 8 candidates as `ktor-server-core-jvm:3.6.1` (not `ktor-client-core`,
which already got a narrow v0.10 touch and whose own HttpClient-builder DSL is a weaker fit for "routing DSL"
than the roadmap's own Phase 132 SC1 wording wants), `io.mockk:mockk-jvm:1.14.11`, `com.squareup.okio:okio-jvm:3.18.2`,
`app.cash.sqldelight:runtime-jvm:2.4.1`, `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0`,
`org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2`, `io.kotest:kotest-assertions-core-jvm:6.2.6`, and — as the
genuinely-new swap for the confirmed-duplicate `jackson-module-kotlin` — `com.github.ajalt.clikt:clikt-jvm:5.1.0`.
Cite v0.15's locked floor/taxonomy/429-mitigation verbatim from the archived template; author a fresh
Rule-1/Rule-3 override paragraph for v0.21 since none exists live yet; and use the one-line
`resolvableProbe(...)` helper for every new probe, not the old 4-line form.

## Verified Candidate List & Coordinates

All versions below were re-verified live against `repo1.maven.org/maven2/.../maven-metadata.xml` and the
real POM files on 2026-11-07 (this research session). All 8 resolve to real, correctly-`-jvm`-suffixed (or
plain-JVM, by design) published artifacts — **zero candidate is Android-only, non-existent, or resolves to a
non-JVM-generic variant** — but two (SQLDelight, MockK) carry real operational risk beyond coordinate
correctness, detailed in their own sections below.

| # | Library (tentative) | Verified coordinate | `-jvm` or plain? | Already-covered overlap? |
|---|---|---|---|---|
| 1 | Ktor | `io.ktor:ktor-server-core-jvm:3.6.1` | KMP, `-jvm` variant | None — `ktor-client-core-jvm` (a *different* artifact) only got a narrow v0.10 `expect`/`actual` touch, never a full sweep; `ktor-server-core-jvm` has never been touched at all |
| 2 | Kotest | `io.kotest:kotest-assertions-core-jvm:6.2.6` | KMP, `-jvm` variant | None |
| 3 | MockK | `io.mockk:mockk-jvm:1.14.11` | KMP, `-jvm` variant | None |
| 4 | Okio | `com.squareup.okio:okio-jvm:3.18.2` | KMP, `-jvm` variant | Partial — only ever seen as an **underived classpath sibling** of `moshi-kotlin` (`okio-jvm-3.7.0.jar`, recorded but never derived/smoke-tested on its own) in v0.15 Phase 90. Its own buffer/operator-overload surface has never been independently exercised, so it is legitimately new |
| 5 | **jackson-module-kotlin** | **CONFIRMED DUPLICATE** — already swept as COMMUNITY-04 (v0.15 Phase 90, outcome PARTIAL: default-argument-aware reflective construction works; the entire reified `readValue<T>` family is a permanent `REIFIED_TYPE_PARAMETER` boundary, disclosed, not fixed) | n/a | n/a — must be swapped |
| 6 | SQLDelight | `app.cash.sqldelight:runtime-jvm:2.4.1` | plain Kotlin JVM module name (no KMP target suffix beyond `-jvm`) | None |
| 7 | arrow-fx-coroutines | `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0` | KMP, `-jvm` variant | None directly, but see the transitive-sibling note below (pulls `arrow-core-jvm`, itself an already-validated library) |
| 8 | kotlinx-io | `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` | KMP, `-jvm` variant | None |
| **8 (swap)** | **Clikt** (recommended replacement for jackson-module-kotlin) | `com.github.ajalt.clikt:clikt-jvm:5.1.0` | KMP, `-jvm` variant | None |

### Full resolved Kotlin-metadata classpath per candidate (measured via real POM reads, 2026-11-07)

Per the headline-jar-only Scope Decision v0.15 already locked (see below), every row here is a **recorded,
underived** sibling unless noted — none of these get independently derived or smoke-tested, they are
classpath-only for cross-jar type resolution.

| Library | Compile/runtime-scope deps (real POM) | Kotlin-metadata-carrying? | Denylisted? |
|---|---|---|---|
| `ktor-server-core-jvm:3.6.1` | `slf4j-api` (Java), `com.typesafe:config` (Java), `kotlinx-coroutines-core-jvm` (**already-covered-ground**), `ktor-utils-jvm`, `ktor-http-jvm`, `ktor-serialization-jvm`, `ktor-events-jvm`, `ktor-http-cio-jvm`, `ktor-websockets-jvm` (6 Ktor-family siblings, each itself a real KMP-shaped Kotlin JVM artifact, almost certainly carrying `@Metadata`), `kotlin-reflect`, `kotlin-stdlib` | 6 Ktor siblings: YES (not yet directly confirmed with `unzip`/`@Metadata` grep — do that in Phase 132's own research before finalizing the smoke test); coroutines-core-jvm: YES | kotlin-reflect/kotlin-stdlib: denylisted; slf4j/config: NO (plain Java, no metadata); the 6 Ktor siblings and `kotlinx-coroutines-core-jvm` are real, additional, NOT denylisted entries — by far the largest sibling fan-out of any candidate this round |
| `kotest-assertions-core-jvm:6.2.6` | `kotest-assertions-shared-jvm`, `kotest-common-jvm` (2 Kotest-family siblings), `kotlin-reflect`, `kotlin-stdlib`, `kotlinx-coroutines-jdk8` (likely carries metadata), `java-diff-utils` (Java, no metadata) | Kotest siblings + coroutines-jdk8: likely YES | stdlib/reflect: denylisted; java-diff-utils: NO |
| `mockk-jvm:1.14.11` | `mockk-dsl-jvm`, `mockk-agent-jvm`, `mockk-agent-api-jvm`, `mockk-core-jvm` (4 MockK-family siblings — the whole library is a thin umbrella over these), `kotlin-reflect`, `kotlin-stdlib`, `kotlinx-coroutines-bom` (a BOM, not a jar) | 4 MockK siblings: YES, all real Kotlin-authored modules | stdlib/reflect: denylisted; **`mockk-agent-jvm` itself transitively pulls `net.bytebuddy:byte-buddy`/`byte-buddy-agent` and `org.objenesis:objenesis`** — plain Java bytecode-manipulation libraries, no `@Metadata`, but see the Risk section below: these are what actually perform the mocking at runtime, and they are NOT derived by Kettle (correctly — they carry no Kotlin metadata) |
| `okio-jvm:3.18.2` | `kotlin-stdlib` only | — | stdlib: denylisted. **Cleanest candidate — zero extra Kotlin-metadata siblings, matching the v0.15-era prediction exactly** |
| `runtime-jvm:2.4.1` (SQLDelight) | `kotlin-stdlib` only | — | stdlib: denylisted. **Also cleanest — zero extra siblings** |
| `arrow-fx-coroutines-jvm:2.3.0` | `arrow-core-jvm:2.3.0` (**already-covered-ground, but at a NEWER version — 2.3.0 — than the 2.2.3 Kettle's own v0.14 milestone validated end to end**), `arrow-autoclose-jvm:2.3.0` (new, real Arrow module never swept before), `arrow-exception-utils-jvm:2.3.0` (new, real Arrow module never swept before), `kotlinx-coroutines-core-jvm` (already-covered-ground), `kotlin-stdlib` | arrow-core-jvm/arrow-autoclose-jvm/arrow-exception-utils-jvm/coroutines-core-jvm: all YES | stdlib: denylisted. **New finding beyond any prior milestone's research: `arrow-autoclose-jvm` and `arrow-exception-utils-jvm` are two real Arrow modules that have never appeared in any prior Kettle sweep or validation — they are genuinely new siblings, not previously-seen ones** |
| `kotlinx-io-core-jvm:0.9.2` | `kotlinx-io-bytestring-jvm:0.9.2` (new, real Kotlin-metadata-carrying sibling, never swept before), `kotlin-stdlib` | bytestring-jvm: YES | stdlib: denylisted |
| `clikt-jvm:5.1.0` | `clikt-core-jvm:5.1.0` (new Clikt-family sibling), `com.github.ajalt.mordant:mordant-jvm` (a real, separate, actively-maintained terminal-rendering library, also Kotlin-authored — new sibling, never swept), `kotlin-stdlib` | clikt-core-jvm/mordant-jvm: likely YES | stdlib: denylisted |

**Arrow version drift flagged for the owning wave phase, not decided here:** `arrow-fx-coroutines-jvm:2.3.0`'s
own transitive `arrow-core-jvm` pin is `2.3.0`, one minor version ahead of the `arrow-core-jvm:2.2.3` the
v0.14 milestone's own end-to-end `ArrowConsumerProofTest` validated. This is classpath-presence only under
the headline-jar-only Scope Decision (mirrors the v0.15-era `exposed-core` → `kotlinx-datetime-jvm` version-string
divergence exactly) — it does **not** mean Arrow needs to be re-validated at 2.3.0, but Phase 132's own
research should note the version delta explicitly in its evidence so nobody mistakes "arrow-fx-coroutines's
probe classpath happens to carry arrow-core 2.3.0" for "Arrow re-confirmed at 2.3.0".

## A Named Risk: Ktor's Large Sibling Fan-Out

`ktor-server-core-jvm` pulls in **6** real Ktor-family siblings plus `kotlinx-coroutines-core-jvm` — by far
the largest transitive classpath of any candidate in this round (compare: Okio and SQLDelight pull in
nothing but `kotlin-stdlib`). None of these get derived under the locked headline-jar-only Scope Decision,
so this is not a blocker, but it does mean:
- The resolution spike for `ktorServerCoreProbe` will print a visibly longer sibling list than any other new
  probe this round. Phase 131's evidence file should not treat that as a surprise or a defect.
- A real, in-process smoke test of Ktor's routing DSL (`routing { get("/x") { call.respondText(...) } }`)
  needs either a live socket bind (undesirable, mirrors the precedent set against Exposed's
  `Database.connect` and Koin's reified DSL — this project consistently avoids live external resources in
  its sweep smoke tests) or the **test-host** artifact, confirmed to resolve live:
  `io.ktor:ktor-server-test-host-jvm:3.6.1` — an officially-published, in-memory test engine that runs the
  real `Application`/`Routing` pipeline with no real socket. **Recommend Phase 132's own research pins this
  artifact** as an additional, explicitly-declared classpath-only test dependency (not a sweep candidate
  itself), the same way the Arrow glue-fixture pattern and Exposed's DSL-only scoping each avoid a live
  external resource.

## A Named Risk: MockK Is a Test-Scope Library, and v0.15 Already Flagged This

v0.15's own `REQUIREMENTS.md` Out of Scope table (now archived to
`.planning/milestones/v0.15-REQUIREMENTS.md`) explicitly excluded MockK and `kotest-assertions-core` from the
original 10-library list with this exact reasoning: *"Realistic 'consumer dependency' fit is weaker
(test-scope, not a runtime production dependency) — kept as Tier-2/3 stretch candidates, not in this
milestone's locked 10."* COMMUNITY2-01's tentative list re-introduces both at the user's/roadmap's explicit
direction. This is not an oversight to silently fix — it is a deliberate scope widening this round, and
Phase 131's own evidence should name it as such (cite the archived Out of Scope row) rather than let a
later reader assume nobody noticed the prior exclusion.

Beyond the test-scope-realism point, MockK carries one more concrete, measured risk:

- **JEP 451 dynamic agent loading.** MockK's inline mock maker (the mechanism `every { }`/`verify { }` rely
  on at runtime) self-attaches a Byte Buddy agent dynamically. On JDK 21+ this already prints a warning; a
  future JDK release is expected to disallow dynamic self-attach by default, after which MockK's own
  documentation (`mockk.io/doc/md/jep451-dynamic-agent-loading.html`) recommends loading the agent at JVM
  startup via `-javaagent` instead, or setting `-XX:+EnableDynamicAgentLoading -Djdk.attach.allowAttachSelf=true`.
  Whichever Kotlin/JDK combination `kettle-testkit`'s own test JVM runs under at Phase 132 execution time,
  this is a real operational prerequisite, independent of anything Kettle's derivation does — confirm the
  JDK version `:kettle-testkit:test` actually runs under before writing the smoke test, and add the flag (or
  the `-javaagent` form) to `tasks.test` if the warning appears or the inline mock maker fails to initialize.
  This is an environment-setup concern, not a Kettle engine gap — do not disclose it as one.

**A concrete, measured mitigation for MockK's reified boundary (this research's own finding, mirroring the
Koin precedent from v0.15 Phase 89):** MockK's public DSL (`mockk<T>()`, `every { }`, `verify { }`,
`mockkClass`) is built entirely from `inline fun <reified T>` wrappers. Downloading the real
`mockk-dsl-jvm-1.14.11.jar` and running `javap -p` against `io/mockk/MockKDsl.class` confirms it is a real
Kotlin `object` (a companion/module-facade shape, satisfying the floor's ≥1-companion-facade requirement for
free) whose `INSTANCE` exposes **non-reified, ordinary-generic** backing methods the reified public
functions delegate to, for example:
```
public final <T> T internalMockk(java.lang.String, boolean, kotlin.reflect.KClass<?>[], boolean, kotlin.jvm.functions.Function1<? super T, kotlin.Unit>)
public final <T> io.mockk.MockKStubScope<T, T> internalEvery(kotlin.jvm.functions.Function1<? super io.mockk.MockKMatcherScope, ? extends T>)
public final void internalVerify(io.mockk.Ordering, boolean, int, int, int, long, kotlin.jvm.functions.Function1<? super io.mockk.MockKVerificationScope, kotlin.Unit>)
```
`internalMockk` takes an ordinary `KClass<?>[]` array (erased, not reified) exactly like Koin's
`Koin.get(KClass<?>, ...)` did. **Recommend Phase 132's own plan use `MockKDsl.INSTANCE.internalMockk(...)`/
`internalEvery(...)`/`internalVerify(...)` as the smoke-test entry point**, the same way v0.15 used
`KoinJavaComponent.get(Class<?>)` — this is a non-reified, directly-callable, companion-facade-shaped path
through MockK's real production code, with the `mockk<T>()`/`every { }` sugar (and the reified
`mockkClass<T>()` family) expected to be refused and named precisely, not silently worked around.

## A Named Risk: SQLDelight Needs a Scope Decision Like Exposed's

SQLDelight is fundamentally a **code-generation tool** paired with a `SqlDriver`: real production use
requires a Gradle plugin that reads `.sq` files and generates `Query`/`Mapper` subclasses at compile time —
Kettle's sweep has no SQLDelight Gradle plugin invocation and generates nothing. The `runtime-jvm` artifact
itself (the only one this round's slot needs) ships the **hand-extendable base types** the generated code
would otherwise subclass: `Query<T>`, `ExecutableQuery<T>`, `QueryResult` (a sealed interface with `Value`
and `AsyncValue` variants), `SqlDriver`, `SqlCursor`, `Transacter`. These are ordinary, non-reified Kotlin
abstract classes/interfaces — nothing here is reified or inline by nature of the runtime module itself
(confidence: MEDIUM, confirmed only via third-party doc mirrors during this research pass, not an official
first-party page; re-confirm against the real downloaded jar at Phase 133 research time).

**Recommend scoping SQLDelight's smoke test to DSL-construction-only, mirroring Exposed's own locked
decision exactly:** hand-write a trivial `SqlDriver` stub (returning canned `SqlCursor` results, never
opening a real database connection or adding a JDBC driver dependency) and a hand-written `Query<T>`
subclass exercising `SqlDelight`'s own `mapper`/`ColumnAdapter` idiom, asserting on the mapped result — never
pulling in `sqldelight-sqlite-driver`, `sqldelight-jdbc-driver`, or any native SQLite library. This keeps the
smoke test inside the "zero live external resource" precedent this project has now set twice (Exposed: no
`Database.connect`; Koin: no live DI container needed beyond its own in-memory registry) and avoids adding
a second, un-researched, out-of-scope dependency.

## A Named Observation: Okio and Kotlinx-io Are Clean, Low-Risk Picks

Both resolve to real, correctly-`-jvm`-suffixed artifacts with the cleanest transitive graphs of any
candidate this round (Okio: zero siblings beyond stdlib; kotlinx-io: one new sibling,
`kotlinx-io-bytestring-jvm`). Neither needs a live external resource, a database driver, or a JVM-agent
flag. Both are straightforward buffer/I/O-primitive libraries whose public surface (operator overloading,
sealed result types, extension functions) is a good match for this project's existing construct-category
scaling rule, with no special scope decision needed beyond the standard floor.

## A Named Observation: Kotest's "Spec Hierarchy" Framing in ROADMAP.md May Be Stale, Like kotlin-logging's Was

ROADMAP's own Phase 133 SC1 says Kotest's "spec-class hierarchy and matcher DSL" should be exercised. This
mirrors exactly the kind of roadmap-level framing `kettle-measurement-first-planning` warns against treating
as settled before measurement: v0.15 Phase 91's own research found the ROADMAP's "reified-inline-function
boundary probe" framing for `kotlin-logging` was stale once the real jar was measured (zero reified
declarations existed). The analogous risk here: Kotest's `Spec` classes (`StringSpec`, `FunSpec`, etc.) are
designed to be **discovered and instantiated by Kotest's own JUnit5 Platform `TestEngine`** via
`ServiceLoader`, not meant to be subclassed and driven directly by arbitrary non-Kotlin production code. A
Scala class extending `StringSpec` would not be runnable through Kettle's existing `ConsumerJarOracle`
pattern (which compiles-and-calls, not "registers a TestEngine participant"), so attempting to smoke-test
the *spec* half of Kotest's public API is a weak match for this project's derive→compile→run bar.

**Recommendation for Phase 133's own research:** scope Kotest to `kotest-assertions-core-jvm` only — its
matcher DSL (`x shouldBe y`, `shouldContain`, `shouldBeInstanceOf<T>()`) is plain, production-adjacent,
callable Kotlin code with no test-engine participation required, and is a realistic standalone dependency on
its own (many non-Kotest codebases use `kotest-assertions-core` purely as an assertion library). Within that
module, `shouldBe`/`shouldContain`/`shouldHaveSize` are ordinary infix extension functions (non-reified);
`shouldBeInstanceOf<T>()`/`shouldBeTypeOf<T>()` are `inline fun <reified T>` and are expected refusals,
precisely named, mirroring the Koin/MockK pattern above. Confirm this split with a real `javap`/jar-content
check at Phase 133 research time (this research's own `unzip -l` pass already found both shapes present in
the real jar, but did not exhaustively classify every member).

## What v0.15 Phase 89 Locked (reusable verbatim — cite the archived path)

Everything below is **already fully designed**; Phase 131's job is to cite it, not redesign it. The
authoritative source is now at
`.planning/milestones/v0.15-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md` (archived
out of `.planning/phases/89-.../` when v0.15 shipped — **use this path in every citation**, the old
`.planning/phases/89-.../` path no longer resolves).

- **Floor (every library):** real Gradle resolution of the exact published coordinate; full derivation via
  the real production `DerivedJarAssembler` (headline jar only); ≥2 representative objects via the
  library's own real idiom, ≥1 through a companion/module-facade entry point; ≥2 value-asserted
  method/extension calls per object (≥4 total); every assertion checks a real value on a real JVM, both
  Scala 3 matrix legs (today still a single leg, `3.9.0` == `3.9.0`, confirmed unchanged at this research's
  own `gradle.properties` check).
- **Scaling rule:** +1 assertion per present construct category (sealed/data/enum/companion/generics/
  suspend/vararg/defaultArgs/valueClass), hard-capped at 10.
- **Derivation-success definition:** PASS when the whole-jar derivation doesn't abort AND zero skip/refuse
  entries land on the smoke test's own exact call sites.
- **4-way failure taxonomy:** derivation crash / skip-at-call-site / compiles-but-throws-at-runtime /
  transitive-dependency failure — every category's destination is a Known gap row in
  `docs/FEATURE_PARITY.md` plus the owning phase's evidence.
- **Headline-jar-only Scope Decision:** each sweep test calls `DerivedJarAssembler.assemble(plainJar =
  <headline jar>, classpath = <every other resolved file>, ...)` exactly once. Siblings are classpath only,
  recorded, never independently derived or smoke-tested. This decision is the reason the Ktor/arrow-fx-
  coroutines sibling fan-outs documented above are not themselves new sweep slots.
- **Maven Central 429 mitigation:** confirmed still live, re-grepped at this research's own HEAD
  (`801972e6`): concurrency group at `.github/workflows/ci.yml:13`, per-leg 45-second stagger at line 68
  (`sleep $(( ${{ strategy.job-index }} * 45 ))`), single combined invocation at line 144 (now
  `./gradlew build :kettle-compiler-plugin:testKt19 ... testKt24 --continue -PscalaTestVersion=...` — 6
  Kotlin-line legs, reflecting the v0.18 Kotlin-version-matrix extension; the line number moved from 141 to
  144 since v0.15, re-cite the current number). Nothing new needs to be built.

## The Rule-1/Rule-3 Override Is Not Yet Restated for v0.21 — Phase 131 Must Author It

Unlike v0.15 (where the full override paragraph pre-existed in ROADMAP.md before Phase 89 started), a live
grep of the current ROADMAP.md and REQUIREMENTS.md at this research's own HEAD (`801972e6`) found **no**
full verbatim restatement of the override for v0.21 — only REQUIREMENTS.md's Out of Scope table carries a
one-line mention ("Fixing any COMMUNITY2 engine gap found this round | Matches v0.15's own binding scope
override: find and disclose this round, fix in a dedicated future milestone, not inline"). Yet Phase
132/133's own ROADMAP sections already say "per this milestone's **restated** Rule-1/Rule-3 override" —
assuming Phase 131 will have written it. **Phase 131's own plan must author the full paragraph**, not just
cite one, quoting v0.15's own wording as the template:

> "This project's standing executor conventions (Rule 1, 'a bug found mid-plan is in scope, fix it'; Rule 3,
> 'a blocking issue gets an auto-fix') are explicitly OVERRIDDEN for this milestone. Any real Kettle engine
> gap found while deriving, compiling, or smoke-testing a swept library in Phases 132 or 133 is NOT in scope
> to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md`..."

Put this paragraph into ROADMAP.md's v0.21 overview (the natural place, matching v0.15's own precedent) or
expand REQUIREMENTS.md's existing Out of Scope row to the full quoted form — either satisfies Phase 131's
own SC5 ("restated and confirmed in place"), but the plan must pick one and do the writing, not treat SC5 as
a citation-only task the way the old 89-02-PLAN.md's Task 2 did.

## Harness Mechanics — Exact Current Pattern (superseding 89-RESEARCH.md's 4-line form)

Confirmed by a full read of `kettle-testkit/build.gradle.kts` at current HEAD and
`buildSrc/src/main/kotlin/KettleGradleHelpers.kt`. Adding library N today is:

1. **One line**, using the shared `buildSrc` helper (no more 4-line inline `Configuration` block):
   ```kotlin
   val xProbe = resolvableProbe("xProbe")
   ```
   (`KettleGradleHelpers.kt:62-65`: `fun Project.resolvableProbe(name: String): Configuration =
   configurations.create(name) { isCanBeResolved = true; isCanBeConsumed = false }`)
2. **Two dependency lines**, exact pinned version literal, same convention as before:
   ```kotlin
   "xProbe"("<group>:<artifact>:<version>")
   "xProbe"(kotlin("stdlib"))
   ```
3. **Three `tasks.test` wiring lines**, unchanged in shape from v0.15:
   `inputs.files(xProbe).withPropertyName("xProbeFiles")`; a configuration-time-captured
   `val xProbeFiles = files(xProbe)`; one `"-Dkettle.<name>.files=${xProbeFiles.asPath}"` line inside the
   single shared `CommandLineArgumentProvider`.
4. **New flat test file** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`,
   exact same shape every existing one uses (confirmed by reading `KoinCoreRealLibraryConsumerProofTest.kt`
   in full): read `System.getProperty("kettle.<lib>.files") ?: error(...)`, split on `File.pathSeparator`,
   select headline jar by exact filename (never a loose prefix — this project's own
   `kettle-test-authoring` skill names the exact `moshi-`/`kotlinx-coroutines-core-jvm-` prefix-collision
   traps), keep the rest as `siblings`, a private `derive(tmp)` helper printing the full report before any
   assertion.

Currently 26 `configurations.create(...)` call sites exist (compiler-version probes and fixture jars
included, not just library probes); 17 are named `*Probe` for real published libraries. No base class, no
parameterized test class — confirmed unchanged from v0.15 (`kettle-test-authoring`'s "no abstract base class"
rule is still in force, and `AtomicfuRealLibraryConsumerProofTest.kt`/`KoinCoreRealLibraryConsumerProofTest.kt`
remain flat, independent classes).

**A Gradle resolution spike for Phase 131 itself** can be done with exactly this same pattern against one
candidate (e.g. `okio-jvm:3.18.2`, the cleanest-dependency-graph candidate) — a
`./gradlew :kettle-testkit:dependencies --configuration okioJvmProbe` run proves resolution end to end
without writing any library's own sweep test.

## Cross-check Against Already-Covered Libraries (COMMUNITY2-01's literal requirement)

The project's own `kettle-gsd-phase-workflow` rule ("Before sizing a 'support N more real libraries'
milestone, inventory the libraries already proven end to end") was already applied once, by the user's own
additional context for this phase, naming 12 already-validated libraries. This research independently
re-confirmed the full, deduplicated set by reading `kettle-testkit/build.gradle.kts`'s current probe list
plus `.planning/milestones/v0.15-REQUIREMENTS.md`'s own Scope Note:

**Fully validated, not eligible as COMMUNITY2 candidates (15 total, deduplicated):** `arrow-core`,
`http4k-core`, `kotlinx-serialization-json` (and its `kotlinx-serialization-core` sibling, validated at
v0.10), `exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`,
`koin-core`, `kotlinx-coroutines-core`, `kotlinx-datetime`, `jackson-module-kotlin` (the 12 from this
phase's own prompt), plus `okhttp-jvm` and `kotlinx-atomicfu-jvm` (both from the pre-v0.15 "already covered
seven," confirmed by their own existing `okhttpProbe`/`atomicfuProbe` Configurations and
`OkHttpConsumerProofTest.kt`/`AtomicfuRealLibraryConsumerProofTest.kt`).

**Legitimately still-new despite a prior partial touch:** `okio-jvm` (only ever an underived classpath
sibling, never independently smoke-tested — see above) and `ktor-client-core-jvm` (only a narrow v0.10
`expect`/`actual` touch; this round's own pick, `ktor-server-core-jvm`, is a different artifact entirely,
never touched at all). **Zero accidental overlap exists in the locked 8** once `jackson-module-kotlin` is
swapped for Clikt.

## Common Pitfalls (carried forward from v0.15 precedent, confirmed still applicable)

### Pitfall: Trusting the old v0.15 harness-mechanics description
**What goes wrong:** Following `89-RESEARCH.md`'s or `89-01-PLAN.md`'s literal 4-line
`configurations.create { isCanBeResolved = true; isCanBeConsumed = false }` instructions, producing code
that duplicates what `resolvableProbe(...)` already does in one line, and that a fresh `kettle-gradle-build-
hygiene`-style reviewer would flag as a regression of the already-landed dedup. **How to avoid:** use this
research's "Harness Mechanics" section, which reflects the current, post-dedup HEAD.

### Pitfall: Citing a since-archived phase-89 path
**What goes wrong:** Writing `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`
into a new plan or citation — this path no longer exists; v0.15's whole phase directory was moved under
`.planning/milestones/v0.15-phases/` at milestone archival. **How to avoid:** always cite
`.planning/milestones/v0.15-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`.

### Pitfall: Treating the Rule-1/Rule-3 override as pre-existing when it is not
**What goes wrong:** Phase 131's plan copies Phase 89's own Task-2 pattern ("confirm by grep only, do not
edit") verbatim, expecting a grep for "explicitly OVERRIDDEN for this milestone" to find a v0.21 paragraph —
it currently finds none (only the archived v0.15 text, under a different milestone's own ROADMAP section).
**How to avoid:** author the paragraph fresh (see the dedicated section above), citing v0.15's wording as the
template, not as something already in place for this milestone.

### Pitfall: Re-deriving already-covered siblings and double-counting them as "new coverage"
**What goes wrong:** `arrow-fx-coroutines`'s transitive pull of `arrow-core-jvm:2.3.0` and
`kotlinx-coroutines-core-jvm` could be mistaken for a re-validation of Arrow at a newer version, or evidence
that coroutines-core needs re-confirming. Neither is true under the headline-jar-only Scope Decision — both
are classpath-only. **How to avoid:** record them as named, underived siblings (as this research's own table
does), explicitly noting the version delta from Arrow's own v0.14-validated `2.2.3` pin, without treating
either as new coverage.

### Pitfall: Assuming a reified-generics boundary exists before measuring it
**What goes wrong:** Writing MockK's or Kotest's smoke test around the sugared, reified public API
(`mockk<T>()`, `every { }`, `shouldBeInstanceOf<T>()`) and expecting it to compile, mirroring the exact trap
`kettle-measurement-first-planning` already names for `kotlin-logging` ("a roadmap claim that a library hits
a 'reified boundary' is a hypothesis... run `javap -p`... before planning"). **How to avoid:** this research
already did the `javap -p` pass for MockK (`MockKDsl.internalMockk`/`internalEvery`/`internalVerify` are the
real non-reified entry points) and a lighter jar-content pass for Kotest; Phase 132/133's own research should
complete the exhaustive member-by-member classification before locking assertion counts.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| Config file | `kettle-testkit/build.gradle.kts` (task-level config only, no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-testkit:dependencies --configuration <name>Probe --console=plain` per new probe (resolution-only; no smoke test exists yet) |
| Full suite command | `./gradlew :kettle-testkit:test --rerun` (module-scoped); `./gradlew build --continue` for the full repo gate (reserved for Phase 134's own one blanket gate, not Phase 131) |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`, confirmed unchanged
at this research's own check of `gradle.properties`). Never add `-PscalaTestVersion=3.3.8`.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMMUNITY2-01 | Each of the 8 final candidates resolves via real Gradle resolution to the correct `-jvm`/variant artifact | integration (Gradle resolution spike) | `./gradlew :kettle-testkit:dependencies --configuration <name>Probe --console=plain` per candidate | ❌ Wave 0 of Phase 131 itself — the `*Probe` Configurations this phase adds via `resolvableProbe(...)` are the test |

Phase 131 is foundation/documentation work (coordinate verification + template confirmation + override
authorship), not code-under-test — its own "Wave 0 gap" is limited to the resolution spike. The real
per-library smoke tests belong to Phases 132/133, which this phase's confirmed template and authored
override feed.

### Sampling Rate
- **Per task commit (this phase):** `./gradlew :kettle-testkit:dependencies --configuration <name>Probe` for
  whichever candidate(s) got a new probe declaration this session.
- **Per wave merge:** N/A — Phase 131 is a single foundation phase, no internal wave structure.
- **Phase gate:** No full blanket gate needed here; Phase 134 owns the one reserved full gate for Thread A.
  A scoped `:kettle-testkit:test --rerun` run (confirming the new probes resolve and existing probes are
  undisturbed) is sufficient for this phase's own close.

### Wave 0 Gaps
- [ ] None of the 8 final candidates (7 kept + Clikt swap) have a `*Probe` Configuration in
  `kettle-testkit/build.gradle.kts` yet (confirmed by grep during this research — only the 10 v0.15-era
  libraries plus pre-existing fixtures have probes today). Phase 131's own plan(s) must add at least a
  throwaway/minimal probe declaration for the spike requirement, using the one-line `resolvableProbe(...)`
  helper, not the superseded 4-line form.
- [ ] No phase-owned acceptance-template or candidate-lock artifact exists yet for v0.21 (the v0.15 template
  lives at an archived path and is cited, not copied). This phase's own deliverable should produce a fresh,
  phase-owned `131-ACCEPTANCE-TEMPLATE.md` (or equivalently-named artifact) that Phases 132/133 cite,
  following v0.15's own precedent of a phase-owned, citable document.
- [ ] No fresh Rule-1/Rule-3 override paragraph exists yet for v0.21 anywhere live (ROADMAP.md or
  REQUIREMENTS.md) — see the dedicated section above. This is this phase's own authorship gap, not merely a
  citation gap.

## Sources

### Primary (HIGH confidence — direct source reads and live registry queries, this session, 2026-11-07)
- `repo1.maven.org/maven2/.../maven-metadata.xml` for all 8 candidates (Ktor server/client-core,
  kotest-assertions-core/runner-junit5/framework-engine, mockk-jvm, okio-jvm, sqldelight runtime-jvm,
  arrow-fx-coroutines-jvm, kotlinx-io-core-jvm, clikt-jvm, arrow-autoclose-jvm, arrow-exception-utils-jvm,
  arrow-core-jvm, kotlinx-io-bytestring-jvm, mockk-agent-jvm, ktor-server-test-host-jvm,
  kotlin-result-jvm) — direct, live version verification, not carried over from any prior document
- Real POM files for Ktor server-core/client-core, MockK (mockk-jvm, mockk-agent-jvm), Okio, Kotest
  (assertions-core, framework-engine), SQLDelight runtime-jvm, arrow-fx-coroutines-jvm, kotlinx-io-core-jvm,
  Clikt — direct transitive dependency verification
- `javap -p` against the real, downloaded `mockk-dsl-jvm-1.14.11.jar`'s `io/mockk/MockKDsl.class` — direct
  bytecode-level confirmation of the non-reified fallback entry points
- `kettle-testkit/build.gradle.kts` (current HEAD, full relevant-section read: probe declarations,
  dependencies block, `tasks.test` wiring, `CommandLineArgumentProvider`) — confirms current probe count
  (26 `configurations.create`, 17 named `*Probe` for real libraries) and the now-superseded 4-line pattern
- `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` (lines 62-65) — the `resolvableProbe(...)` helper that
  supersedes the inline 4-line Configuration block
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` (full
  class-header read) — confirms the current flat-class test pattern is unchanged in shape from v0.15
- `.github/workflows/ci.yml` (grep at current HEAD `801972e6`) — confirms 429 mitigation still live, with
  the combined-invocation line now at 144 (not 141), reflecting the v0.18 6-leg Kotlin matrix extension
- `.planning/ROADMAP.md` (Overview paragraph, Phase 131-134 sections) and `.planning/REQUIREMENTS.md` (full
  read) — confirms the locked scope, the ROADMAP's own "restated... override" assumption, and that no full
  override paragraph exists live yet
- `.planning/milestones/v0.15-phases/89-foundation-candidate-lock-harness/{89-RESEARCH,89-ACCEPTANCE-TEMPLATE,
  89-01-PLAN,89-02-PLAN}.md` and `.planning/milestones/v0.15-REQUIREMENTS.md` — the structural precedent this
  phase reuses, and the archived path every future citation must use
- `.claude/skills/{kettle-measurement-first-planning,kettle-test-authoring,kettle-gsd-phase-workflow,
  kettle-gradle-build-hygiene}/SKILL.md` — project conventions this phase's plan must respect, including the
  "Sweep milestones: scope override" section that generalizes v0.15's own mechanism

### Secondary (MEDIUM confidence)
- `mockk.io/doc/md/jep451-dynamic-agent-loading.html` and a WebSearch cross-referencing a real-world JDK 21
  MockK failure report — used to confirm the dynamic-agent-loading risk is real and has a documented
  mitigation, not independently verified against Kettle's own test JVM version
- Third-party doc mirrors (`tessl.io`, `klibs.io`) for SQLDelight's `runtime` module's `Query`/`QueryResult`/
  `SqlDriver`/`SqlCursor` shape — no official first-party SQLDelight doc page was directly read; re-confirm
  against the real downloaded jar before Phase 133 locks its scope decision
- A partial `unzip -l` content listing of `kotest-assertions-core-jvm-6.2.6.jar` — confirms both reified
  (`shouldBeInstanceOf`-family) and plain infix (`shouldBe`-family) shapes exist, but is not an exhaustive
  member classification

### Tertiary (LOW confidence)
- A WebSearch for general Kotlin/JVM library popularity rankings (used only to cross-check Clikt as a
  genuinely popular, actively-maintained candidate) returned no reliable current star-count data; Clikt's
  own freshness (a `5.1.0` release in January 2026, confirmed via live Maven metadata) is the stronger,
  HIGH-confidence signal actually relied on for the recommendation

## Metadata

**Confidence breakdown:**
- Candidate coordinates/versions: HIGH — every one re-verified live against `repo1.maven.org` this session
- Transitive classpath manifests: HIGH — every one read from the real, exact-version POM file
- MockK non-reified entry point: HIGH — measured via `javap -p` against the exact downloaded jar
- Harness mechanics (`resolvableProbe`): HIGH — direct source read of the current build script and buildSrc
- Rule-1/Rule-3 override gap: HIGH — confirmed by direct grep of the live ROADMAP.md/REQUIREMENTS.md finding
  no full paragraph, contrasted with the archived v0.15 paragraph that does exist
- SQLDelight/Kotest scope recommendations: MEDIUM — grounded in jar inspection and third-party doc mirrors,
  not an official first-party doc page; flagged for re-confirmation in Phase 132/133's own research
- Clikt as the swap recommendation: MEDIUM — real, fresh, popular by reasonable inference (active 2026
  release, genuine CLI-parsing category with no existing Kettle coverage), but not backed by a hard
  popularity metric from this session's searches

**Research date:** 2026-11-07
**Valid until:** Re-verify all 8 coordinate pins again if Phase 132/133 planning is delayed more than ~2-3
weeks past this date — this project's own precedent (`jackson-module-kotlin` shipped a patch the day before
v0.15's own research ran) shows this ecosystem moves fast enough that a 2-3 week gap is a real risk, not a
theoretical one.
