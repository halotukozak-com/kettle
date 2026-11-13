# v0.15 Community Build — Locked Per-Library Acceptance Template

Locked: 2026-10-18
Governs: Phases 90, 91, 92 (cite this file; do not re-derive)
Evidence: 89-RESOLUTION-EVIDENCE.md

## 1. Locked candidate list

| # | Library | Exact coordinate | Probe Configuration | System property | Headline jar | Kind | Owning phase / requirement |
|---|---|---|---|---|---|---|---|
| 1 | `kotlinx-serialization-json-jvm` | `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0` | `kotlinxSerializationJsonProbe` | `kettle.kotlinxSerializationJsonJvm.files` | `kotlinx-serialization-json-jvm-1.11.0.jar` | new | Phase 90 / COMMUNITY-03 |
| 2 | `jackson-module-kotlin` | `com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4` | `jacksonModuleKotlinProbe` | `kettle.jacksonModuleKotlinJvm.files` | `jackson-module-kotlin-2.22.4.jar` | new | Phase 90 / COMMUNITY-04 |
| 3 | `moshi-kotlin` | `com.squareup.moshi:moshi-kotlin:1.15.2` | `moshiKotlinProbe` | `kettle.moshiKotlinJvm.files` | `moshi-kotlin-1.15.2.jar` | new | Phase 90 / COMMUNITY-05 |
| 4 | `exposed-core` | `org.jetbrains.exposed:exposed-core:1.6.0` | `exposedCoreProbe` | `kettle.exposedCoreJvm.files` | `exposed-core-1.6.0.jar` | new | Phase 90 / COMMUNITY-06 |
| 5 | `kotlinx-collections-immutable-jvm` | `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2` | `kotlinxCollectionsImmutableProbe` | `kettle.kotlinxCollectionsImmutableJvm.files` | `kotlinx-collections-immutable-jvm-0.5.2.jar` | new | Phase 91 / COMMUNITY-07 |
| 6 | `kotlin-logging-jvm` | `io.github.oshai:kotlin-logging-jvm:8.0.4` | `kotlinLoggingProbe` | `kettle.kotlinLoggingJvm.files` | `kotlin-logging-jvm-8.0.4.jar` | new | Phase 91 / COMMUNITY-08 |
| 7 | `kotlinx-html-jvm` | `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` | `kotlinxHtmlProbe` | `kettle.kotlinxHtmlJvm.files` | `kotlinx-html-jvm-0.12.0.jar` | new | Phase 91 / COMMUNITY-09 |
| 8 | `koin-core-jvm` | `io.insert-koin:koin-core-jvm:4.2.2` | `koinCoreProbe` | `kettle.koinCoreJvm.files` | `koin-core-jvm-4.2.2.jar` | new | Phase 91 / COMMUNITY-10 |
| 9 | `kotlinx-coroutines-core-jvm` | `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0` | `kotlinxCoroutinesCoreProbe` | `kettle.kotlinxCoroutinesCoreJvm.files` | `kotlinx-coroutines-core-jvm-1.11.0.jar` | re-confirmation | Phase 92 / COMMUNITY-11 |
| 10 | `kotlinx-datetime-jvm` | `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` | `kotlinxDatetimeProbe` (pre-existing) | `kettle.kotlinxDatetimeJvm.files` | `kotlinx-datetime-jvm-0.8.0.jar` | re-confirmation | Phase 92 / COMMUNITY-12 |

Notes:
(a) Three versions were corrected from milestone STACK.md: jackson 2.18.x → 2.22.4, exposed 1.4.0 → 1.6.0,
collections-immutable 0.4.0 → 0.5.2.
(b) `jackson-module-kotlin`, `moshi-kotlin`, and `exposed-core` are plain-JVM artifacts with no `-jvm`
suffix by design.
(c) Re-verify every `maven-metadata.xml` `<release>` if a wave's plans are written more than about 2-3
weeks after the Locked date. A newer GA is not adopted silently. The wave's plan must record it.

## 2. Cross-check against already-covered libraries

The 7 already-covered libraries: `kotlinx-datetime-jvm`, `okhttp-jvm`, `okio-jvm` transitively,
`kotlinx-coroutines-core-jvm`, `kotlinx-atomicfu-jvm`, `kotlinx-serialization-core-jvm`,
`ktor-client-core-jvm`. Result: zero accidental overlap. The 8 new artifacts (rows 1-8 above) are distinct
from the 7. The 2 re-confirmations (rows 9-10) are deliberate, each with its own reason: the
`kettle-coroutines-runtime` bridge makes a real, value-asserted call possible for coroutines-core, and
datetime's `Instant`/`Clock` API drift toward `kotlin.time` since the last measurement justifies
re-confirming it under the harsher v0.15 bar.

## Scope Decision: headline jar only

Each sweep test calls `DerivedJarAssembler.assemble(plainJar = <headline jar>, classpath = <every other
resolved file>, ...)` exactly once. Siblings are classpath only, for cross-jar type resolution, and are
never derived and never smoke-tested. Sibling resolved files are RECORDED as named, underived entries in
the owning phase's evidence. The validation surface this harness exercises is explicitly the
`kettle-testkit` probe path, NOT the production Gradle artifact transform / sbt / Mill delivery layers,
which derive every Kotlin-metadata jar on the resolved classpath — those are a different validation surface
and out of scope for Phases 90-92.

| Candidate | Underived Kotlin-`@Metadata` siblings (measured) | Note |
|---|---|---|
| `kotlinx-serialization-json-jvm` | `kotlinx-serialization-core-jvm-1.11.0.jar` | already-covered-ground, same exact version already validated at v0.10 |
| `jackson-module-kotlin` | none | `jackson-databind`/`jackson-annotations`/`jackson-core` carry no `@Metadata` |
| `moshi-kotlin` | `moshi-1.15.2.jar`; `okio-jvm-3.7.0.jar` | the plain Java-core `moshi-1.15.2.jar` carries real `@Metadata` (`META-INF/moshi.kotlin_module` plus two Kotlin-compiled extension classes) — a real finding beyond the research's prediction; `okio-jvm` also carries real `@Metadata` |
| `exposed-core` | `kotlinx-coroutines-core-jvm-1.11.0.jar`; `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar` | both already-covered-ground, classpath-only here, not independently derived/smoke-tested; the `kotlinx-datetime-jvm` sibling resolves at a DIFFERENT version string (`0.7.1-0.6.x-compat`) than the `0.8.0` directly pinned to `kotlinxDatetimeProbe` — see the Flagged items in 89-RESOLUTION-EVIDENCE.md |
| `kotlinx-collections-immutable-jvm` | none | cleanest candidate, matches prediction exactly |
| `kotlin-logging-jvm` | none | zero extra siblings, zero SLF4J transitive |
| `kotlinx-html-jvm` | none | zero extra siblings |
| `koin-core-jvm` | `stately-concurrency-jvm-2.1.0.jar`; `stately-concurrent-collections-jvm-2.1.0.jar`; `stately-strict-jvm-2.1.0.jar` | all three Touchlab `stately-*-jvm` jars carry real Kotlin `@Metadata` and are not denylisted; `stately-strict-jvm` is a real finding NOT in the predicted sibling list (two were predicted, three were measured) |
| `kotlinx-coroutines-core-jvm` | none | zero extra siblings |
| `kotlinx-datetime-jvm` | none | unchanged from the probe's pre-existing, already-proven behavior |

`exposed-core`'s transitive `kotlinx-datetime-jvm` (at `0.7.1-0.6.x-compat`) is classpath presence only and
does NOT count as datetime re-confirmation, which Phase 92 does against its own, independently pinned
`kotlinxDatetimeProbe` jar.

## 3. Floor (every library)

SC-L.1 Derive, SC-L.2 Construction, SC-L.3 Calls, SC-L.4 Compile, SC-L.5 Execute, carried over from
FEATURES.md lines 264-277 with these locked refinements:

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

+1 assertion per construct category the library's own public API actually exercises, from the 9-item set
`{sealed, data, enum, companion/object factory, generics, suspend, vararg, defaultArgs, valueClass}`. HARD
CAP: 10 assertions total per library. FEATURES.md said "8-10", and this plan locks 10. Each wave's research
inventories the categories per library before its plans size the assertion count.

## 5. Derivation-success definition and library verdict

PASS-at-derivation = no whole-jar abort AND zero `skipped`/`frontEndDiagnostics`/`mapperUnsupported`
entries on the exact FQNs/members the smoke test's own call sites touch. A non-empty library-wide skip list
is not a failure (Arrow/http4k precedent; gate per call site, not per jar). Library verdicts:

- **FULL PASS** — every planned smoke assertion for that library derives, compiles, and executes correctly.
- **PARTIAL** — derivation succeeds and the jar is usable, but one or more specific smoke assertions hit a
  skip/refuse or a runtime failure at their OWN call site; disclose exactly which ones and why.
- **BLOCKED** — derivation itself aborts for the whole jar, or every planned smoke assertion is unreachable.

Never rounded up or down.

## 6. 4-way failure taxonomy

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

- **koin-core (Phase 91):** the smoke-test entry point is `org.koin.java.KoinJavaComponent.get(java.lang.Class<?>)`
  (also `get(Class<?>, Qualifier)` / `get(Class<?>, Qualifier, Function0)`, with a `$default` bridge). It is
  non-reified and erased, measured via `javap -p` against `koin-core-jvm-4.2.2.jar`. `KoinJavaComponent` is
  an `object`, so it satisfies the companion/module-facade floor item. `org.koin.core.Koin.get(KClass<?>,
  Qualifier, Function0)` is the instance-method alternative. The reified `inline fun <reified T>
  KoinComponent.get()` / `Module.single<T> { }` / `Module.factory<T> { }` call sites are expected to be
  refused (`REIFIED_TYPE_PARAMETER`). Phase 91 names each one precisely in its disclosure. Expected verdict:
  PARTIAL.
- **exposed-core (Phase 90):** DSL construction only. The probe resolves zero JDBC API, zero driver, and no
  `exposed-jdbc`/`exposed-dao`. The test declares or uses an `object X : Table("...")` with column
  declarations (`varchar`, `integer`, ...) and builds operator expressions (e.g. `eq` producing an
  `Op<Boolean>`). It asserts on column name/type and on expression structure. It never calls
  `Database.connect(...)` or `transaction { }`, and it adds no H2 or other database dependency.
- **kotlinx-coroutines-core (Phase 92):** the probe is pinned to `1.11.0`, while `gradle/libs.versions.toml`
  pins `kotlinxCoroutinesCore = "1.8.0"` for `kettle-coroutines-runtime`. Phase 92 decides how to reconcile
  them. This template does not.
- **kotlinx-datetime (Phase 92):** the existing `kotlinxDatetimeProbe` at `0.8.0` is the probe. A
  `KotlinxDatetimeConsumerProofTest.kt` already exists in
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`. Phase 92 extends it (or justifies not doing
  so) instead of creating a parallel file. Re-pinning is Phase 92's decision.

## 8. Harness pattern for sweep test files

- Probes already exist, so a wave edits no `build.gradle.kts`.
- One flat class per library, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/<Lib>RealLibraryConsumerProofTest.kt`,
  shaped like `AtomicfuRealLibraryConsumerProofTest.kt`: read `System.getProperty("<system property>") ?:
  error(...)`, split it on `File.pathSeparator`, select the headline jar, keep the rest as `siblings`, and
  use a private `derive(tmp)` helper that prints the full report before any assertion. Then `@Test` methods
  use `ConsumerJarOracle`.
- Select the headline jar by exact `<artifactId>-<version>.jar` filename, not a loose prefix. `moshi-` would
  also match the `moshi-1.15.2.jar` sibling, and `kotlinx-coroutines-core-jvm-` is a sibling inside
  `exposedCoreProbe`.
- No abstract base class, no parameterized class, no new Gradle mechanism.
- Before creating any file, Glob `consumer/` for an existing one to extend.
- No GSD phase or requirement IDs in source or KDoc comments.

## 9. Inherited mechanisms (cited, not rebuilt)

### Maven Central 429 mitigation (reused verbatim)

Three mechanisms, confirmed present at HEAD by direct grep against `.github/workflows/ci.yml`:

1. **Concurrency group** — one in-flight run per ref. Measured line 12-13:
   ```
   12: concurrency:
   13:   group: ${{ github.workflow }}-${{ github.ref }}
   ```
2. **Per-leg 45-second stagger** — offsets each Scala-leg job so cache-cold jobs don't hit Maven Central
   with identical requests simultaneously. Measured line 68:
   ```
   68:         run: sleep $(( ${{ strategy.job-index }} * 45 ))
   ```
3. **Single combined `./gradlew build ... --continue` invocation** — `:kettle-testkit:test` runs as part of
   this one combined task invocation, not a separate CI step. Measured line 141:
   ```
   141:        run: ./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=${{ matrix.scala3-version }}
   ```

The new probes resolve inside `:kettle-testkit:test`, which already runs in that same combined invocation,
so no new CI step or mitigation exists or is needed.

CITE-429: CONFIRMED at 1d796477

### Rule-1/Rule-3 scope override (already written)

ROADMAP.md's v0.15 overview paragraph (lines approximately 385-393) already contains the override text,
confirmed present at HEAD by direct grep. Its key sentence, quoted verbatim:

> "...are explicitly OVERRIDDEN for this milestone. Any real Kettle engine gap found while deriving,
> compiling, or smoke-testing a swept library in Phases 90, 91, or 92 is NOT in scope to fix under Rule 1
> or Rule 3..."

(measured anchor: line 387 matches `it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly
OVERRIDDEN for this milestone. Any real`)

Each of Phases 90, 91, and 92's own ROADMAP sections repeats a `**Scope note**: per this milestone's
explicit, user-confirmed scope override...` paragraph, confirmed present at these measured lines: 467
(Phase 90), 493 (Phase 91), 519 (Phase 92).

Every planner, plan-checker, and executor prompt for Phases 90-92 must restate the override verbatim,
because subagents do not inherit it (kettle-gsd-phase-workflow, "Sweep milestones: scope override").

CITE-OVERRIDE: CONFIRMED at 1d796477

## 10. Per-wave evidence shape

Each sweep phase's `{N}-GATE-EVIDENCE.md` carries one row per library: `Library | Verdict | Assertions
planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per
failure | Underived siblings`. It also carries the cross-library collision check result its ROADMAP
section requires.
