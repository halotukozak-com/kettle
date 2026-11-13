# v0.21 Community Build Round 2 — Locked Per-Library Acceptance Template

Locked: 2026-11-07
Governs: Phases 132, 133, 134 (cite this file; do not re-derive)
Evidence: 131-RESOLUTION-EVIDENCE.md
Inherits: .planning/milestones/v0.15-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md (archived path)

## 1. Locked candidate list

| # | Library | Exact coordinate | Probe Configuration | System property | Headline jar | Kind | Owning phase / requirement |
|---|---|---|---|---|---|---|---|
| 1 | `ktor-server-core-jvm` | `io.ktor:ktor-server-core-jvm:3.6.1` | `ktorServerCoreProbe` | `kettle.ktorServerCoreJvm.files` | `ktor-server-core-jvm-3.6.1.jar` | new | Phase 132 / COMMUNITY2-02 |
| 2 | `kotest-assertions-core-jvm` | `io.kotest:kotest-assertions-core-jvm:6.2.6` | `kotestAssertionsCoreProbe` | `kettle.kotestAssertionsCoreJvm.files` | `kotest-assertions-core-jvm-6.2.6.jar` | new (Tier-2/3 stretch, see note d) | Phase 133 / COMMUNITY2-03 |
| 3 | `mockk-jvm` | `io.mockk:mockk-jvm:1.14.11` | `mockkProbe` | `kettle.mockkJvm.files` | `mockk-jvm-1.14.11.jar` | new (Tier-2/3 stretch, see note d) | Phase 132 / COMMUNITY2-04 |
| 4 | `okio-jvm` | `com.squareup.okio:okio-jvm:3.18.2` | `okioProbe` | `kettle.okioJvm.files` | `okio-jvm-3.18.2.jar` | new | Phase 133 / COMMUNITY2-05 |
| 5 | `clikt-jvm` | `com.github.ajalt.clikt:clikt-jvm:5.1.0` | `cliktProbe` | `kettle.cliktJvm.files` | `clikt-mordant-jvm.jar` (measured; **NOT** `clikt-jvm-5.1.0.jar` — Clikt's own Gradle Module Metadata swaps the on-disk filename relative to the coordinate, see note (e) in `## Scope Decision: headline jar only` below) | new (swap for `jackson-module-kotlin`) | Phase 132 / COMMUNITY2-06 |
| 6 | `sqldelight runtime-jvm` | `app.cash.sqldelight:runtime-jvm:2.4.1` | `sqldelightRuntimeProbe` | `kettle.sqldelightRuntimeJvm.files` | `runtime-jvm-2.4.1.jar` | new | Phase 133 / COMMUNITY2-07 |
| 7 | `arrow-fx-coroutines-jvm` | `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0` | `arrowFxCoroutinesProbe` | `kettle.arrowFxCoroutinesJvm.files` | `arrow-fx-coroutines-jvm-2.3.0.jar` | new | Phase 132 / COMMUNITY2-08 |
| 8 | `kotlinx-io-core-jvm` | `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` | `kotlinxIoCoreProbe` | `kettle.kotlinxIoCoreJvm.files` | `kotlinx-io-core-jvm-0.9.2.jar` | new | Phase 133 / COMMUNITY2-09 |

Support probe (not a sweep candidate)

| Library | Exact coordinate | Probe Configuration | System property | Headline jar | Kind | Owning phase / requirement |
|---|---|---|---|---|---|---|
| `ktor-server-test-host-jvm` | `io.ktor:ktor-server-test-host-jvm:3.6.1` | `ktorServerTestHostProbe` | `kettle.ktorServerTestHostJvm.files` | `ktor-server-test-host-jvm-3.6.1.jar` | support, classpath only, never derived | Phase 132 / COMMUNITY2-02 |

Notes:

(a) `jackson-module-kotlin` was swapped for `clikt-jvm`: it was already swept as v0.15 COMMUNITY-04 (Phase 90, PARTIAL) — default-argument-aware reflective construction works; the entire reified `readValue<T>` family is a permanent `REIFIED_TYPE_PARAMETER` boundary, disclosed, not fixed. Sweeping it again would not be new coverage.

(b) All 8 are KMP `-jvm` variants except SQLDelight's `runtime-jvm`, whose artifactId is literally `runtime-jvm` (no library-name prefix beyond the module name itself). Select its headline by the exact filename `runtime-jvm-2.4.1.jar`, never a loose prefix — `runtime-jvm` is a plausible collision with any other library's module that also happens to be named `runtime`.

(c) Re-verify every `maven-metadata.xml` `<release>` if a wave's plans are written more than about 2-3 weeks after the Locked date; a newer GA is not adopted silently, the wave's plan records it. At this Locked date (2026-11-07), `131-RESOLUTION-EVIDENCE.md`'s own live re-check (`## Version re-check`) found **no newer GA observed on any of the 9 pins** — every one matched its re-checked Central metadata exactly; nothing needed swapping.

(d) **Disclosed scope widening:** v0.15 explicitly excluded MockK and `kotest-assertions-core` from its locked 10. Quoting `.planning/milestones/v0.15-REQUIREMENTS.md:136` verbatim: "`mockk`/`kotest-assertions-core` (test-scope libraries) | Realistic "consumer dependency" fit is weaker (test-scope, not a runtime production dependency) — kept as Tier-2/3 stretch candidates, not in this milestone's locked 10". Both are re-introduced here at the user's/roadmap's direction as deliberate picks for this round, not a silent promotion and not a reversal: their weaker test-scope consumer-dependency fit is exactly why Kotest is narrowed to its assertion module and MockK to its non-reified DSL facade (section 7 below).

## 2. Cross-check against already-validated libraries

Fully validated, not eligible as COMMUNITY2 candidates (15 total, deduplicated): the 11 named in
REQUIREMENTS.md's COMMUNITY2 preamble — `arrow-core`, `http4k-core`, `kotlinx-serialization-json`,
`exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`,
`koin-core`, `kotlinx-coroutines-core`, `kotlinx-datetime` — plus `jackson-module-kotlin`, `okhttp-jvm`,
`kotlinx-atomicfu-jvm`, and `kotlinx-serialization-core-jvm` (each with its own existing `*Probe`
Configuration in `kettle-testkit/build.gradle.kts`: `okhttpProbe`, `atomicfuProbe`, and the
`kotlinxSerializationJsonProbe`/pre-existing serialization-core wiring respectively).

Prior partial touches that do NOT disqualify this round's picks: `okio-jvm` (only ever seen as an
**underived classpath sibling** of `moshiKotlinProbe`, resolving there at `3.7.0.jar`, never independently
derived or smoke-tested on its own) and `ktor-client-core-jvm` (only a narrow v0.10 `expect`/`actual` touch;
this round's own pick, `ktor-server-core-jvm`, is a different artifact, never touched at all).

Result: zero accidental overlap.

## Scope Decision: headline jar only

Each sweep test calls `DerivedJarAssembler.assemble(plainJar = <headline jar>, classpath = <every other
resolved file>, ...)` exactly once. Siblings are classpath only, for cross-jar type resolution, and are
never derived and never smoke-tested. Sibling resolved files are RECORDED as named, underived entries in
the owning phase's evidence. The validation surface this harness exercises is explicitly the
`kettle-testkit` probe path, NOT the production Gradle artifact transform / sbt / Mill delivery layers,
which derive every Kotlin-metadata jar on the resolved classpath — those are a different validation surface
and out of scope here, exactly as v0.15 scoped it for Phases 90-92.

| Candidate | Underived Kotlin-`@Metadata` siblings (measured) | Note |
|---|---|---|
| `ktorServerCoreProbe` | `kotlinx-coroutines-core-jvm-1.11.0.jar`, `kotlinx-io-bytestring-jvm-0.9.1.jar`, `kotlinx-io-core-jvm-0.9.1.jar`, `kotlinx-serialization-core-jvm-1.11.0.jar`, `ktor-events-jvm-3.6.1.jar`, `ktor-http-cio-jvm-3.6.1.jar`, `ktor-http-jvm-3.6.1.jar`, `ktor-io-jvm-3.6.1.jar`, `ktor-network-jvm-3.6.1.jar`, `ktor-serialization-jvm-3.6.1.jar`, `ktor-utils-jvm-3.6.1.jar`, `ktor-websockets-jvm-3.6.1.jar` (12 siblings — the largest fan-out of any candidate this round; `config-1.4.9.jar`/`slf4j-api-2.0.19.jar` are plain Java, no metadata) |
| `ktorServerTestHostProbe` (support probe) | 26 siblings measured, including `ktor-server-core-jvm-3.6.1.jar` (byte-for-byte identical to `ktorServerCoreProbe`'s own headline), 4 more `kotlinx-coroutines-*-jvm` artifacts, `kotlinx-io-bytestring-jvm-0.9.1.jar`, `kotlinx-io-core-jvm-0.9.1.jar`, `kotlinx-serialization-core-jvm-1.11.0.jar`, `ktor-client-apache5-jvm-3.6.1.jar`, `ktor-client-cio-jvm-3.6.1.jar`, `ktor-client-core-jvm-3.6.1.jar`, plus 9 more Ktor-family modules (`ktor-events-jvm`, `ktor-http-cio-jvm`, `ktor-http-jvm`, `ktor-io-jvm`, `ktor-network-jvm`, `ktor-network-tls-certificates-jvm`, `ktor-network-tls-jvm`, `ktor-serialization-jvm`, `ktor-server-call-logging-jvm`, `ktor-server-websockets-jvm`, `ktor-sse-jvm`, `ktor-test-dispatcher-jvm`, `ktor-utils-jvm`, `ktor-websocket-serialization-jvm`, `ktor-websockets-jvm`) | this probe is never derived itself — it is classpath-only support for Phase 132's in-process Ktor smoke test. Apache HttpClient5 (`httpclient5`/`httpcore5`/`httpcore5-h2`), `byte-buddy`/`byte-buddy-agent`, and `jna`/`jna-platform` are plain Java, no metadata |
| `kotestAssertionsCoreProbe` | `kotest-assertions-shared-jvm-6.2.6.jar`, `kotest-common-jvm-6.2.6.jar`, `kotlinx-coroutines-core-jvm-1.10.2.jar`, `kotlinx-coroutines-test-jvm-1.10.2.jar` | `kotlinx-coroutines-jdk8-1.10.2.jar` is non-denylisted but carries **no** `.kotlin_module` entry (measured FALSE against the research's "likely YES" guess) — it is a real Kotlin-provenance artifact (multi-release `module-info.class` + a version marker resource) but does not satisfy this table's `@Metadata` test; `java-diff-utils-4.16.jar` is plain Java |
| `mockkProbe` | `mockk-agent-api-jvm-1.14.11.jar`, `mockk-agent-jvm-1.14.11.jar`, `mockk-core-jvm-1.14.11.jar`, `mockk-dsl-jvm-1.14.11.jar`, `kotlinx-coroutines-core-jvm-1.10.2.jar` | `byte-buddy-1.18.2.jar`/`byte-buddy-agent-1.18.2.jar`/`objenesis-3.4.jar` are plain Java — they perform the actual runtime mocking and are correctly never derived |
| `okioProbe` | none | cleanest candidate — only `kotlin-stdlib` (denylisted) and `annotations-13.0.jar` (plain, no metadata) |
| `sqldelightRuntimeProbe` | none | also cleanest — only `kotlin-stdlib` (denylisted) and `annotations-13.0.jar` (plain, no metadata) |
| `arrowFxCoroutinesProbe` | `arrow-annotations-jvm-2.3.0.jar`, `arrow-atomic-jvm-2.3.0.jar`, `arrow-autoclose-jvm-2.3.0.jar`, `arrow-core-jvm-2.3.0.jar`, `arrow-exception-utils-jvm-2.3.0.jar`, `kotlinx-coroutines-core-jvm-1.11.0.jar` | see required note below on `arrow-core-jvm-2.3.0.jar` |
| `kotlinxIoCoreProbe` | `kotlinx-io-bytestring-jvm-0.9.2.jar` | matches prediction exactly; only measured sibling |
| `cliktProbe` | `clikt-jvm.jar` (this is `clikt-core-jvm:5.1.0`), `colormath-jvm.jar` (Mordant's color-handling dependency), `mordant-jvm-ffm-jvm.jar`, `mordant-jvm-graal-ffi-jvm.jar`, `mordant-jvm-jna-jvm.jar` (Mordant's 3 split native-terminal-backend modules), `mordant-jvm.jar` (this is `com.github.ajalt.mordant:mordant-jvm:3.0.2` itself, despite the confusing name), `mordant-omnibus-jvm.jar` (the real headline file for coordinate `mordant-jvm:3.0.2`) | `jna-5.14.0.jar` is plain Java (Mordant's native-terminal backend), no metadata |

Required notes:

- `arrowFxCoroutinesProbe`'s `arrow-core-jvm-2.3.0.jar` sibling is classpath presence only and does **NOT**
  re-validate Arrow — v0.14 validated `arrow-core:2.2.3`, one minor version behind. `arrow-autoclose-jvm`
  and `arrow-exception-utils-jvm` are never-swept siblings, recorded here, never derived.
- Ktor's 12-sibling fan-out (`ktorServerCoreProbe`) and the even larger 26-sibling set on
  `ktorServerTestHostProbe` are the expected, now-measured baseline for this round — not a defect.
- Plain-Java siblings (`byte-buddy`, `byte-buddy-agent`, `objenesis`, `slf4j-api`, `com.typesafe:config`,
  `java-diff-utils`, Apache HttpClient5's `httpclient5`/`httpcore5`/`httpcore5-h2`, `jna`/`jna-platform`)
  carry no `@Metadata` and are not Kettle's concern.
- `cliktProbe`'s headline/sibling filenames cannot be matched by coordinate-derived filename prefix at all
  (note (e)): Clikt's and Mordant's own published Gradle Module Metadata swap each artifact's on-disk
  filename relative to its Maven coordinate — `clikt-jvm:5.1.0`'s own file is `clikt-mordant-jvm.jar`, and
  `mordant-jvm:3.0.2`'s own file is `mordant-omnibus-jvm.jar`. A smoke test must identify files by their
  real measured names (or by `ResolvedArtifactResult`/`ComponentArtifactIdentifier` moduleVersion), never by
  assuming the coordinate's artifact ID appears in the filename.

Prediction-vs-measurement disagreements from `131-RESOLUTION-EVIDENCE.md` (none required a build-script or
test-file change; all are classpath-presence observations for Phase 132/133 to design around):

1. `cliktProbe`'s headline and sibling filenames do not match their own Maven coordinates at all — the
   biggest disagreement this round, detailed in note (e) above.
2. `ktorServerCoreProbe` pulls 8 Ktor-family siblings, not the 6 originally predicted — `ktor-io-jvm` and
   `ktor-network-jvm` were measured but not predicted.
3. `ktorServerCoreProbe`/`ktorServerTestHostProbe` pull `kotlinx-io-core-jvm`/`kotlinx-io-bytestring-jvm`
   (at `0.9.1`, one patch behind the dedicated `kotlinxIoCoreProbe`'s own `0.9.2` pin) and
   `kotlinx-serialization-core-jvm` as transitive siblings, none of which were named in advance.
4. `kotestAssertionsCoreProbe` pulls `kotlinx-coroutines-core-jvm` (at `1.10.2`, a second newly measured
   version-drift pair against the dedicated `kotlinxCoroutinesCoreProbe`'s `1.11.0`) and
   `kotlinx-coroutines-test-jvm` as extra siblings, neither named in advance.
5. `kotlinx-coroutines-jdk8-1.10.2.jar` carries no `.kotlin_module` entry, contradicting the "likely YES"
   guess — it still has real Kotlin provenance via other markers, but fails this table's specific test.
6. `mockkProbe` pulls a real `kotlinx-coroutines-core-jvm-1.10.2.jar` file, not just the
   `kotlinx-coroutines-bom` import the prediction described as "a BOM, not a jar" — the BOM's own
   `runtime`-scope import still resolves to a real classpath jar.
7. `arrowFxCoroutinesProbe` pulls `arrow-annotations-jvm` and `arrow-atomic-jvm`, two Arrow-family siblings
   not named in advance (only `arrow-core-jvm`, `arrow-autoclose-jvm`, `arrow-exception-utils-jvm` were).
8. `okioProbe`/`sqldelightRuntimeProbe`/`kotlinxIoCoreProbe`'s "kotlin-stdlib only" framing under-counted by
   one: each also resolves a plain, denylisted `org.jetbrains:annotations` jar (no metadata, so the
   "zero extra Kotlin-metadata siblings" claim still holds).

## 3. Floor (every library)

Source: archived 89-ACCEPTANCE-TEMPLATE.md section 3, reused verbatim.

SC-L.1 Derive, SC-L.2 Construction, SC-L.3 Calls, SC-L.4 Compile, SC-L.5 Execute, carried over verbatim from
the archived 89-ACCEPTANCE-TEMPLATE.md section 3 with these locked refinements:

- Derivation goes through the real production `DerivedJarAssembler`, headline jar only.
- At least 2 representative objects built with the library's own real idiom. At least 1 goes through a
  companion/`object`/module-facade entry point.
- At least 2 value-asserted calls per object (at least 4 total). Every assertion checks a real value
  (`assertEquals`-style), never only "did not throw".
- `scalac -Werror` compile and real JVM execution on "both Scala 3 matrix legs". That means every leg
  `gradle.properties` defines at the wave's execution time. Today `kettleScalaLtsVersion` =
  `kettleScalaLatestVersion` = `3.9.0`, a single leg, so the default leg only and no `-PscalaTestVersion`
  flag (per kettle-gradle-build-hygiene).
- The full derivation report (`frontEndDiagnostics`, `skipped`, `mapperUnsupported`, derived `.tasty` keys)
  is printed BEFORE any assertion, and copied into the owning phase's evidence file.

## 4. Scaling rule

Source: archived 89-ACCEPTANCE-TEMPLATE.md section 4, reused verbatim.

+1 assertion per construct category the library's own public API actually exercises, from the 9-item set
`{sealed, data, enum, companion/object factory, generics, suspend, vararg, defaultArgs, valueClass}`. HARD
CAP: 10 assertions total per library. v0.15's FEATURES.md said "8-10", and v0.15 locked 10; this round keeps 10.
Each wave's research inventories the categories per library before its plans size the assertion count.

## 5. Derivation-success definition and library verdict

Source: archived 89-ACCEPTANCE-TEMPLATE.md section 5, reused verbatim.

PASS-at-derivation = no whole-jar abort AND zero `skipped`/`frontEndDiagnostics`/`mapperUnsupported`
entries on the exact FQNs/members the smoke test's own call sites touch. A non-empty library-wide skip list
is not a failure (Arrow/http4k precedent; gate per call site, not per jar). Library verdicts:

- **FULL PASS** — every planned smoke assertion for that library derives, compiles, and executes correctly.
- **PARTIAL** — derivation succeeds and the jar is usable, but one or more specific smoke assertions hit a
  skip/refuse or a runtime failure at their OWN call site; disclose exactly which ones and why.
- **BLOCKED** — derivation itself aborts for the whole jar, or every planned smoke assertion is unreachable.

Never rounded up or down.

## 6. 4-way failure taxonomy

Source: archived 89-ACCEPTANCE-TEMPLATE.md section 6, reused verbatim.

| # | Category | Detection | Disclosure destination |
|---|---|---|---|
| 1 | Derivation crash — the whole jar aborts (an exception escapes extraction/assembly entirely, or per-unit isolation itself fails to catch it) | `DerivedJarAssembler.assemble` throws instead of returning a report | Known gap row in `docs/FEATURE_PARITY.md` plus the owning phase's evidence, flagged with extra prominence given how totally blocking it is |
| 2 | Derivation skip/refuse at a smoke-test call site — jar derives, but the specific construct is in `skipped`/`mapperUnsupported`/a located `UnsupportedConstruct` | Per-call-site check against the derivation report | Known gap row in `docs/FEATURE_PARITY.md`'s Deferred table plus the owning phase's evidence |
| 3 | Compiles but throws/misbehaves at runtime — `scalac -Werror` accepts the TASTY, but the JVM smoke assertion fails (wrong value, `NoSuchMethodError`/`VerifyError`/`AbstractMethodError`, unexpected exception) | Real JVM execution of the smoke assertion | Known gap row in `docs/FEATURE_PARITY.md` plus the owning phase's evidence, given priority placement for the next fix milestone |
| 4 | Transitive-dependency resolution/derivation failure — a library's OWN dependency (not the library itself) fails to resolve via Gradle, or itself fails to derive | Gradle resolution step, or recursively applying categories 1-3 to the dependency | A scope note (not a defect) when legitimately out of scope (for example `provided`-scope); otherwise recurse categories 1-3 onto the dependency and record the finding against THAT dependency |

Every category's destination is a Known gap row in `docs/FEATURE_PARITY.md` plus the owning phase's
evidence. None is fixed inline, per the scope override. Category 4's legitimately out-of-scope case is a
scope note, not a defect.

## 7. Per-library design decisions (locked)

- **ktor-server-core (Phase 132):** routing-DSL smoke test runs in-process on `ktor-server-test-host-jvm:3.6.1`
  (`ktorServerTestHostProbe`, classpath only, never derived, not a sweep candidate). No live socket bind.
  Phase 132 decides how the two probe classpaths combine and confirms the Ktor siblings' @Metadata from the
  evidence file.
- **mockk (Phase 132):** smoke-test entry point is the `object` `io.mockk.MockKDsl`'s non-reified backing
  methods on `INSTANCE`: `internalMockk(String, boolean, KClass<?>[], boolean, Function1)`,
  `internalEvery(Function1)`, `internalVerify(Ordering, boolean, int, int, int, long, Function1)` — measured
  via `javap -p` on `mockk-dsl-jvm-1.14.11.jar` during research. `MockKDsl` being an `object` satisfies the
  companion/module-facade floor item. The sugared `mockk<T>()` / `mockkClass` / `every { }` / `verify { }`
  surface is expected to be refused and named precisely; which of those are `inline fun <reified T>` must be
  classified from MockK's Kotlin source at the `1.14.11` tag in Phase 132's research (erased bytecode cannot
  prove reification). Byte Buddy/objenesis do the runtime mocking and are not derived. JEP 451: on the test
  JVM (JDK 21 at planning) the inline mock maker self-attaches an agent; adding
  `-XX:+EnableDynamicAgentLoading` (or `-javaagent`) to `tasks.test` if needed is an environment
  prerequisite, not an engine gap.
- **clikt (Phase 132):** standard floor; the target construct is the delegated-property CLI DSL.
  `clikt-core-jvm`/`mordant-jvm` (as measured) are underived siblings.
- **arrow-fx-coroutines (Phase 132):** standard floor; the `arrow-core-jvm` version delta is recorded, not
  re-validated.
- **kotest-assertions-core (Phase 133):** `kotest-assertions-core-jvm` ONLY. No `Spec` class, no
  `kotest-runner-junit5`, no `kotest-framework-engine` (Specs are discovered by a JUnit5 `TestEngine`, not
  `ConsumerJarOracle`-callable). Infix matchers (`shouldBe`, `shouldContain`, `shouldHaveSize`) are the
  target; `shouldBeInstanceOf<T>()` / `shouldBeTypeOf<T>()` are expected reified refusals, named precisely.
  MEDIUM confidence: Phase 133's research classifies every used member before sizing assertions.
- **okio, kotlinx-io (Phase 133):** standard floor, no special scope decision.
- **sqldelight runtime (Phase 133):** DSL construction only, mirroring v0.15's `exposed-core` decision. A
  hand-written `SqlDriver` stub returning canned `SqlCursor` results and a hand-written `Query<T>` subclass
  exercising the mapper idiom; assert on the mapped value. Never `sqldelight-sqlite-driver`,
  `sqldelight-jdbc-driver`, any JDBC driver, native SQLite, or the SQLDelight Gradle plugin. MEDIUM
  confidence: Phase 133's research re-confirms the runtime's base types against the real jar.

## 8. Harness pattern for sweep test files

- Probes already exist (added by plan 131-01), so a wave edits no `build.gradle.kts`.
- One flat class per library, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`,
  shaped like `KoinCoreRealLibraryConsumerProofTest.kt` or `AtomicfuRealLibraryConsumerProofTest.kt`: read
  `System.getProperty("<system property>") ?: error(...)`, split it on `File.pathSeparator`, select the
  headline jar, keep the rest as `siblings`, and use a private `derive(tmp)` helper that prints the full
  report before any assertion. Then `@Test` methods use `ConsumerJarOracle`.
- Select the headline jar by exact filename, not a loose prefix. This round's own exact-filename collision
  traps, measured in `131-RESOLUTION-EVIDENCE.md`: `mockk-jvm-` vs the other `mockk-*-jvm-` jars
  (`mockk-dsl-jvm-`, `mockk-core-jvm-`, `mockk-agent-jvm-`, `mockk-agent-api-jvm-`); `clikt-jvm-` vs
  `clikt-core-jvm-` (and, more sharply, `cliktProbe`'s own real on-disk filenames carry no version or
  coordinate-matching prefix at all — see note (e) above); `kotlinx-io-core-jvm-` vs
  `kotlinx-io-bytestring-jvm-`; `kotest-assertions-core-jvm-` vs `kotest-assertions-shared-jvm-`; the
  generic `runtime-jvm-2.4.1.jar`; and `ktor-server-core-jvm-3.6.1.jar` appearing inside
  `ktorServerTestHostProbe`.
- No abstract base class, no parameterized class, no new Gradle mechanism.
- Before creating any file, Glob `consumer/` for an existing one to extend.
- No GSD phase or requirement IDs in source or KDoc comments.

## 9. Inherited mechanisms and the v0.21 scope override

### Maven Central 429 mitigation (reused verbatim)

- Concurrency group (`.github/workflows/ci.yml:12-13`):
  ```
  concurrency:
    group: ${{ github.workflow }}-${{ github.ref }}
  ```
- Per-leg 45-second stagger (`.github/workflows/ci.yml:68`):
  ```
          run: sleep $(( ${{ strategy.job-index }} * 45 ))
  ```
- Single combined `./gradlew build ... --continue` invocation (`.github/workflows/ci.yml:144`):
  ```
          run: ./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 :kettle-compiler-plugin:testKt21 :kettle-compiler-plugin:testKt22 :kettle-compiler-plugin:testKt23 :kettle-compiler-plugin:testKt24 --continue -PscalaTestVersion=${{ matrix.scala3-version }}
  ```

The new probes resolve inside `:kettle-testkit:test`, which already runs in that combined invocation, so no new CI step or mitigation exists or is needed.

CITE-429: CONFIRMED at 02f330c6

### Rule-1/Rule-3 scope override (authored fresh for v0.21)

At v0.15 the paragraph pre-existed in ROADMAP.md; for v0.21 only REQUIREMENTS.md's one-line Out of Scope row existed, so this phase authored it.

> **Scope override (Thread A) — restated 2026-11-07 from this milestone's REQUIREMENTS.md Out of Scope row (scoped 2026-11-06); it governs every COMMUNITY2 sweep phase below:** this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for Phases 132, 133, and 134. Any real Kettle engine gap found while deriving, compiling, or smoke-testing a swept COMMUNITY2 library in Phases 132 or 133 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, classified by the 4-way failure taxonomy locked in `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md`, and left for a dedicated future fix milestone. Phase 134 discloses those findings and confirms zero engine fix in Thread A's diff; it fixes nothing either. Test-harness authoring (smoke-test code, Scala fixtures, probe wiring) is not an engine fix and stays in scope. This matches v0.15's own user-confirmed override (archived in `.planning/milestones/v0.15-ROADMAP.md`) and does not govern Threads B or C (Phases 135-141), where the standing conventions apply. A plan-checker or executor meeting a real engine gap in Phases 132-134 must not fall back to the standing auto-fix convention.

OVERRIDE-AUTHORED: 2026-11-07
CITE-OVERRIDE: written to ROADMAP.md v0.21 overview at line 51
CITE-SCOPE-NOTE-132: ROADMAP.md line 663
CITE-SCOPE-NOTE-133: ROADMAP.md line 689

Every planner, plan-checker and executor prompt for Phases 132-134 must restate the override verbatim, because subagents do not inherit it (`kettle-gsd-phase-workflow`, "Sweep milestones: scope override").

## 10. Per-wave evidence shape

Source: archived 89-ACCEPTANCE-TEMPLATE.md section 10, reused verbatim.

Each sweep phase's `{N}-GATE-EVIDENCE.md` carries one row per library: `Library | Verdict | Assertions
planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per
failure | Underived siblings`. It also carries the cross-library collision check result its ROADMAP
section requires.
