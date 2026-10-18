# Stack Research: v2.6 "Community Build" Candidate Libraries

**Domain:** Real, published, popular Kotlin/JVM libraries to sweep against Kettle's TASTY derivation (NOT
Arrow, NOT http4k — both already proven through v2.5)
**Researched:** 2026-10-18
**Confidence:** MEDIUM overall (exact Maven Central GAVs and construct shapes are HIGH confidence —
grounded in Kettle's own already-published consumer proofs or direct Maven Central / Sonatype Central pages;
precise "most current micro-version" and "download rank" claims are explicitly flagged LOW/MEDIUM below,
never fabricated as exact numbers)

## How popularity was assessed (read this before trusting any "popular" claim)

Maven Central / Sonatype Central do **not** publish a public per-artifact download-count API or leaderboard.
WebSearch could not surface a live, dated 2026 ranking — only mvnrepository.com's "popular" sort order
(which reflects mvnrepository's own curated listing/search-volume heuristic, not raw Central download
counts) and libraries.io's dependents graph (stale, last refreshed well before 2026 for most entries). So
every "why popular" line below is one of:

- **HIGH** — Kettle's own prior milestones (v1.4/v1.5/v2.0/v2.1) already selected and consumed this exact
  artifact as a real-world validation target, i.e. the project itself already treated it as a top-tier,
  representative Kotlin library.
- **MEDIUM** — the artifact is the de-facto standard tool for its category by consistent cross-source
  agreement (official Kotlin/JetBrains docs recommend it, or it appears repeatedly as "the" library across
  independent sources) even without a numeric rank.
- **LOW** — plausible/well-known but only supported by a single weak signal (one mvnrepository listing, one
  blog) — flagged explicitly, not stated as fact.

No precise download-count figure is given anywhere in this document; where sources disagreed or offered no
number, that is stated rather than guessed.

## Already-covered ground (do NOT re-propose these as "new" coverage)

These are already real, consumer-path-proven, both as plain fixtures and as published-jar sweeps, per
`docs/FEATURE_PARITY.md` and `.planning/PROJECT.md`. Re-sweeping them is low-value for *new* fidelity
signal, though re-confirming them under this milestone's harsher "real scalac compile + real JVM smoke test
of representative APIs" bar (rather than the narrower proofs already on file) is not worthless — just low
priority relative to genuinely new libraries:

| Artifact | Already touched in | What's already proven |
|---|---|---|
| `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | v1.4 (`examples/consumer-showcase`), v1.5 (`DEFAULTBRIDGE-01`, `atStartOfDayIn`/`toInstant`), v2.1 (`actual` shapes) | Multi-file-class merging fix; default-parameter bridge; KMP `actual` re-check. **One disclosed, still-open gap**: `Clock.System.now().toLocalDateTime(zone)` does not yet execute (v1.5 EXAMPLE-02, PARTIAL) |
| `com.squareup.okhttp3:okhttp-jvm` | v1.4 (`RequestBody`, `OkHttpClient`, `WebSocketListener`) | `ByteArray`-overload poisoning fix, wrongly-abstract-method fix, the "A1" TASTY tag-confusion fix, the corrupted-classfile fix (the single most severe engine bug found to date) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | v2.0 (`kettle-coroutines-runtime` built specifically for it), v2.1 (`actual` re-check) | `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`, `launch`/`async` reverse-CPS bridge, `Flow`/`FlowCollector` construction+collection, parent-cancels-child cancellation |
| `org.jetbrains.kotlinx:kotlinx-atomicfu-jvm` | v2.1 | Real multiplatform `-jvm` consumption, `AtomicRef<T>` alias-name preservation |
| `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm` | v2.1 | Real multiplatform `-jvm` consumption (the **`-core`** artifact only — `-json` is still fresh, see below) |
| `io.ktor:ktor-client-core-jvm` | v2.1 | Real multiplatform `-jvm` consumption. **Disclosed limit**: an extension property with a receiver type, e.g. `ProxyConfig.type`, is refused by the metadata front-end |

**Implication for this milestone:** `kotlinx-coroutines-core` is explicitly worth keeping in the final list
anyway (per the milestone brief) *because* it is uniquely well-prepared for — `kettle-coroutines-runtime`
exists specifically to make a smoke test of it meaningful, not just "does it compile." The other five are
lower-priority re-confirmations; prefer spending the 10+ slots on genuinely new libraries below unless the
roadmapper wants "confirm under the harsher v2.6 bar" as an explicit goal.

## Recommended Stack — Ranked Candidate List (22 candidates)

Ranked by (a) genuinely new construct coverage, (b) popularity confidence, (c) realistic "plain
`implementation`/`compile`-scope dependency" fit (not test-only), (d) manageable transitive graph. Each row:
exact GAV, a version string with its own confidence note, the one-line popularity rationale with confidence,
and the Kotlin-specific constructs it is likely to exercise.

### Tier 1 — highest-priority NEW coverage (recommend picking most of these for the final 10+)

| # | GAV (groupId:artifactId) | Version | Popularity rationale (confidence) | Kotlin constructs exercised | Flags |
|---|---|---|---|---|---|
| 1 | `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm` (also resolvable as `org.jetbrains.kotlinx:kotlinx-serialization-json` metadata module) | `1.11.0` (HIGH — matches Sonatype Central's current dependency snippet, consistent with the already-consumed `-core` sibling at the same version) | JetBrains' own official, de-facto-standard JSON codec for Kotlin; recommended first in the Kotlin docs for any serialization need (MEDIUM) | `@Serializable` data classes and **sealed-class polymorphic serialization** (a genuinely different shape from plain sealed-hierarchy `when`), `object`-as-serializer singletons, generic serializers, inline/value-class serializers (`JsonPrimitive`'s wrapper shapes) | KMP library — use the `-jvm` artifact (publishes a `.module`/Gradle-metadata multiplatform POM; a plain Maven `implementation(...)` resolves the JVM variant automatically via Gradle, but a bare `mvn` dependency declaration needs the explicit `-jvm` classifier). Builds on `kotlinx-serialization-core`, already proven — this is the first time the JSON-specific sealed/polymorphic encoding shape gets exercised |
| 2 | `com.fasterxml.jackson.module:jackson-module-kotlin` | `2.18.x` is the safest MEDIUM-confidence pin (multiple independent sources landed between 2.18.2 and 2.18.3; one Sonatype snapshot claimed `2.20.0` but could not be corroborated — verify the exact patch on `central.sonatype.com` before pinning). **Caution**: a parallel Jackson-3 line now exists under a *different* group, `tools.jackson.module:jackson-module-kotlin` (seen at `3.2.0`) — do not conflate the two; pick the classic `com.fasterxml.jackson.module` 2.x line for this sweep unless Jackson 3 is a deliberate separate target | One of the single most-depended-upon Kotlin interop modules in the entire JVM ecosystem — ubiquitous wherever Jackson + Kotlin coexist (Spring Boot, Micronaut, most backend services) (MEDIUM-HIGH, by consistent cross-source agreement, no numeric rank available) | Reflection-driven construction of **data classes with default parameter values** (Jackson's Kotlin module specifically detects and uses Kotlin's primary-constructor defaults and nullability), named-parameter binding, `KotlinModule` DSL builder (`KotlinModule.Builder`) | Plain JVM jar, no KMP concerns. Pulls in `jackson-databind`/`jackson-core`/`kotlin-reflect` transitively — moderate, not fragile, graph |
| 3 | `com.squareup.moshi:moshi-kotlin` | `1.15.2` (MEDIUM — corroborated across Sonatype Central's dependency snippet and Square's own doc examples) | Square's flagship JSON library, the most common Moshi-for-Kotlin pairing in Android and backend Kotlin code alongside Retrofit (MEDIUM, by repeated cross-source naming, no numeric rank) | Reflection-based adapter generation off data classes (`KotlinJsonAdapterFactory`), nullable-type handling, default-argument-aware construction — a different reflective-construction strategy than Jackson's, good for differential construct coverage | Plain JVM jar. Note: `moshi-kotlin-codegen` (the annotation-processor sibling) is a *build-time* code generator, not a runtime dependency — don't confuse the two; use the reflection-based `moshi-kotlin` artifact for this sweep since codegen output is just plain generated Kotlin and adds no new derivation signal |
| 4 | `org.jetbrains.exposed:exposed-core` | `1.4.0` per JetBrains' own current docs is the best available signal (MEDIUM — one sibling module page showed an inconsistent `1.3.0`, so verify the exact release on Central before pinning; Exposed has a history of fast point-release churn) | JetBrains' own official Kotlin SQL framework — the standard recommendation for typesafe SQL in Kotlin backend code (MEDIUM-HIGH, official JetBrains project, no numeric rank) | Heavy **delegated-property DSL** (`val name = varchar("name", 50)` — a `Table`'s columns are themselves Kotlin property delegates), a **DSL with receiver lambdas** (`transaction { ... }`, `SqlExpressionBuilder` receiver scope), operator overloading (`eq`, `less`, `and`/`or` on `Column<T>`), object-declared `Table`s. A genuinely different construct cluster from anything Arrow/http4k already exercised | `exposed-core` alone has **no JDBC driver dependency** — it's safe to compile/typecheck/call-metadata-only against without pulling a database. A full "query a real DB" smoke test would need `exposed-jdbc` + a driver (e.g. H2) — scope the smoke test to construction/DSL-building calls that don't need a live connection, or add H2 deliberately if a real round-trip is wanted |
| 5 | `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm` (also `kotlinx-collections-immutable`, metadata module) | `0.4.0` is the best-corroborated stable release across multiple independent sources (MEDIUM); a `0.5.x` migration guide exists but no exact `0.5.x` version number could be confirmed from search — treat `0.5.x` as plausible-but-unverified and `0.4.0` as the safe pin | Official JetBrains `kotlinx` persistent-collections library, the standard choice wherever immutable collections are needed in Kotlin (including as Jetpack Compose's own dependency, though this artifact itself is plain JVM-usable) (MEDIUM, official JetBrains project) | `persistentListOf`/`persistentMapOf`/`persistentSetOf` builder DSLs, sealed-interface-shaped `PersistentCollection`/`ImmutableCollection` hierarchies, generics with variance, a `mutate { }` receiver-lambda builder pattern | KMP library — use the `-jvm` artifact explicitly when not resolving through Gradle's multiplatform-aware dependency resolution. Directly matches the milestone brief's "Arrow-adjacent but independent" functional-collections category |
| 6 | `io.github.oshai:kotlin-logging-jvm` | `8.0.4` (MEDIUM — Sonatype Central's dependency snippet; one community PR independently corroborates an `8.0.x` line as current in 2026, landing on `8.0.02`, so the exact patch digit is less certain than the major/minor) | The de-facto standard idiomatic-Kotlin logging facade (successor to the old `io.github.microutils` coordinates after a 2023 group-ID migration) — extremely widely depended-on as a thin wrapper over SLF4J (MEDIUM, by consistent repeated sourcing, no numeric rank) | `KotlinLogging.logger {}` — a companion-object-scoped **inline function with a reified type parameter** used purely for class-name inference, lambda-based lazy message evaluation (`log.debug { "msg" }`), extension functions on `KLogger`. Deliberately picked to probe Kettle's reified-generics boundary at a tiny, low-risk surface (see "Risk" note below) | Plain JVM jar, tiny transitive graph (SLF4J API only). **Risk**: its single most common entry point, `KotlinLogging.logger {}`, is itself a reified inline function — if Kettle's permanent `REIFIED_TYPE_PARAMETER` refusal reaches this call site, the "representative API" smoke test may need to target a non-reified overload (`KotlinLogging.logger(name: String)` exists as a fallback) rather than the idiomatic one |
| 7 | `io.insert-koin:koin-core-jvm` | `4.2.2` is the newest Sonatype Central shows (MEDIUM — one `klibs.io` snapshot lagged at `4.2.1`/dated Apr 2026, consistent with 4.2.2 being a later patch, not a conflicting number) | The most widely used lightweight Kotlin-native DI framework (the explicit non-reflective alternative to Dagger/Hilt), heavily promoted by JetBrains-adjacent Kotlin community content (MEDIUM, by consistent cross-source naming, no numeric rank) | A **DSL with receiver lambdas** (`module { single<T> { ... } }`), **delegated properties** (`by inject()`, `by koinApplicationFoundationModule`), and extremely heavy use of **reified generics** (`inline fun <reified T> get()`, `single<T>`) | **Highest reified-generics density of any candidate on this list.** Kettle's `REIFIED_TYPE_PARAMETER` boundary is a *permanent, by-design* refusal (not a bug) — expect many of Koin's own entry points to be unreachable from a derived facade. Still valuable to include *specifically* to produce a clean, well-understood "partial/refused" disclosure in `docs/FEATURE_PARITY.md`, exactly the kind of honest finding this milestone wants, but the roadmapper should budget for a likely PARTIAL/refused outcome rather than a full green smoke test |
| 8 | `org.jetbrains.kotlinx:kotlinx-html-jvm` | `0.12.0` (MEDIUM — Sonatype Central's current version page; older `0.7.x``/0.11.x` numbers are clearly stale per cross-source dates) | JetBrains' own official type-safe HTML-builder DSL, the canonical example used in most "Kotlin DSL" teaching material (MEDIUM, official JetBrains project, frequently cited as *the* reference DSL example) | The canonical **receiver-lambda DSL** (`html { body { div { +"text" } } }`), extensive **operator overloading** (`unaryPlus` for text nodes, `get`/`set` for attributes), extension functions scoped to builder receiver types, infix functions | KMP library — use the `-jvm` artifact. Good diversity pick specifically because it is the single clearest "receiver-lambda DSL" exemplar the question asked for, distinct from Exposed's delegated-property DSL and Koin's module DSL |

### Tier 2 — strong candidates, but with real caveats (recommended as a supplementary slice, not the core 10)

| # | GAV | Version | Popularity rationale (confidence) | Kotlin constructs exercised | Flags |
|---|---|---|---|---|---|
| 9 | `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | `1.11.0` (MEDIUM — corroborated by two independent sources dated May 2026) | JetBrains' own concurrency primitives library, effectively mandatory in any nontrivial Kotlin codebase (HIGH — already Kettle's own v2.0/v2.1 validation target) | `suspend fun`, `Flow`, structured concurrency, `Job`/`Deferred` hierarchies — all already covered | **Overlap flag: HIGH overlap** with existing v2.0/v2.1 coverage. Include only if the goal is "re-confirm under the v2.6 harsher bar using `kettle-coroutines-runtime`," not for new fidelity signal |
| 10 | `com.squareup.okhttp3:okhttp-jvm` | `5.3.1` (MEDIUM — mvnrepository's version-history page, dated Nov 2025, is the newest corroborated entry; could not confirm a later 2026 release) | Square's near-ubiquitous Kotlin-native HTTP client (HIGH — already Kettle's own v1.4 validation target, and the single most severe engine bug found to date was found here) | Already covered: `ByteArray` overloads, abstract-flag fidelity, `WebSocketListener` | **Overlap flag: HIGH overlap.** OkHttp converted its own implementation to Kotlin at v4.0 (2021) and now ships as a genuine multiplatform artifact (`okhttp-jvm`), confirming the KMP-classifier flag applies here too, not just to `kotlinx-*`. Low NEW-coverage value given v1.4's depth; only worth it for a fresh regression re-check on new versions |
| 11 | `org.jetbrains.kotlinx:kotlinx-datetime-jvm` | `0.7.1` is the best-corroborated current release (MEDIUM — official docs explicitly recommend upgrading straight to `0.7.1`; note `Instant`/`Clock` were deprecated in favor of `kotlin.time` starting at `0.7.0`, a real behavior change since Kettle's last v1.4/v1.5 measurement against an older version) | JetBrains' own date/time library (HIGH — already a Kettle validation target, with one still-open disclosed gap) | Multi-file-class merging (fixed), `Clock.System.now().toLocalDateTime(zone)` (still broken per v1.5 EXAMPLE-02) | **Overlap flag: HIGH overlap**, but genuinely useful to re-run at the *current* `0.7.x` release specifically because the `Instant`/`Clock` deprecation changed the API shape since Kettle's last measurement — this could either dodge or re-trigger the old gap, which is itself new information worth one phase |
| 12 | `io.kotest:kotest-assertions-core-jvm` | `6.2.3` is the safest corroborated pin (MEDIUM — Sonatype Central's dependency snippet for the core JVM artifact; a native `-macosx64` sibling showed a later `6.2.5`, likely a platform-specific point release, not evidence the JVM artifact itself is behind) | One of the two dominant Kotlin testing/assertion libraries (MEDIUM, by consistent naming, no numeric rank) | Matcher DSL with extensive infix functions and operator overloading (`shouldBe`, `shouldContain`), inline/reified matchers | **Test-scope caveat, explicit**: Kotest is realistically a `testImplementation`-only dependency for almost every real consumer — using it as a `implementation`-scope sweep target is somewhat artificial (nobody ships production code *depending on* Kotest's assertions at runtime, though nothing technically prevents it). Including it tests whether Kettle's derivation holds up on a library whose own API is unusually generics/DSL-heavy, which has real fidelity value even if the "representative consumer" framing is a little forced — disclose this honestly in the roadmap rather than pretending it's a typical dependency |
| 13 | `io.mockk:mockk-jvm` | `1.14.11` (MEDIUM — Sonatype Central's dependency snippet, corroborated by a third-party release-date note of May 2026; one January-2026 Sonatype Guide snapshot lagged at `1.14.9`) | The dominant Kotlin-native mocking library (MEDIUM, by consistent naming, no numeric rank) | Extremely heavy reified-generics use (`mockk<T>()`, `every { ... }` DSL, `slot<T>()`), inline functions capturing lambdas, Kotlin's own proxy/bytecode-manipulation internals | **Same test-scope caveat as Kotest, and the same high reified-generics risk as Koin** — expect this to be a mostly-refused, PARTIAL-outcome candidate. Lower priority than Koin for the "representative API smoke test" bar specifically because MockK's entire value proposition (mocking) may not even be meaningfully exercisable through a derived facade; include only as a stretch/bonus target, not a core pick |

### Tier 3 — plausible extras / stretch picks (optional, to round out breadth past 10)

| # | GAV | Version | Popularity rationale (confidence) | Kotlin constructs exercised | Flags |
|---|---|---|---|---|---|
| 14 | `io.ktor:ktor-client-core-jvm` | `3.6.0` confirmed by Kettle's own already-published v2.1 proof (HIGH confidence on that specific version; a newer `3.x` patch may exist in Oct 2026, unverified) | JetBrains' own official async HTTP client (HIGH — already a Kettle validation target) | `HttpClient` DSL builder, plugin-installation receiver lambdas, suspend-fun request methods | **Overlap flag: HIGH overlap** — already proven on the KMP `actual`-target path in v2.1. Low new-coverage value; a `ktor-client-content-negotiation` or `ktor-server-core` pick would exercise more NEW surface but see graph-size warning below |
| 15 | `org.jetbrains.kotlinx:kotlinx-atomicfu-jvm` | `0.33.0` confirmed by Kettle's own v2.1 proof (HIGH) | Official JetBrains atomics library (HIGH — already validated) | `AtomicRef`/`AtomicInt` wrapper shapes, the `actual typealias`-to-platform-class mechanism | **Overlap flag: HIGH overlap** — already proven, skip unless re-confirming |
| 16 | `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm` | `1.11.0` confirmed by Kettle's own v2.1 proof (HIGH) | Official JetBrains serialization runtime (HIGH — already validated) | Already covered: core `Serializer`/`SerialDescriptor` shapes | **Overlap flag: HIGH overlap** — prefer candidate #1 (`-json`) over this one; re-proposing the already-proven `-core` artifact adds little |
| 17 | `com.sksamuel.hoplite:hoplite-core` | `3.0.0.RC3` is the newest found (LOW confidence as a "stable" pick — this is an **unreleased release-candidate**, not a GA version; a prior stable `2.x` line exists but its exact current patch could not be corroborated in this search) | A well-regarded Kotlin-native typed-config library, config/property-delegation category the milestone brief asked about (LOW — single-source signal, no cross-corroboration found) | Data-class-based config binding via reflection, sealed-class config variants, property-delegation-adjacent builder patterns | **Caution: pin a stable `2.x` release instead of the `3.0.0.RC3` found here** if this candidate is chosen — an RC dependency is a weak foundation for a milestone's own pass/fail bar. Treat as a stretch pick only, and verify the exact stable version on Central before use |
| 18 | `org.jetbrains.kotlinx:kotlinx-io-core-jvm` | Not independently verified in this research pass — flagged LOW confidence, newer/smaller `kotlinx` library (circa `0.x`, exact current version unverified) | A newer official JetBrains low-level I/O primitives library (LOW — no popularity signal found beyond being an official `kotlinx` project) | `Buffer`/`Sink`/`Source` value-class-adjacent shapes, sealed exception hierarchies | Exact version unverified — do not pin without checking Central directly. Lowest-confidence entry on this list; included only to flag it exists, not as a real recommendation at this confidence level |

## Explicitly excluded or flagged as poor fits

The milestone brief specifically asked to flag Android-only or not-genuinely-Kotlin candidates. These
should NOT be swept, or only swept with the caveat made explicit in the roadmap:

| Candidate considered | Why excluded / flagged | Recommendation |
|---|---|---|
| `com.squareup.retrofit2:retrofit` | **Not actually a Kotlin-authored artifact.** Retrofit's core jar is written in **Java**, not Kotlin — it carries no `@Metadata` annotation at all, so there is nothing Kotlin-specific for Kettle's metadata front-end to read or derive. Its Kotlin-facing surface (coroutine `suspend` support, the reified `create<T>()` extension) lives in build-time usage patterns and separate thin modules, not in the core jar's own bytecode | **Exclude.** Including it would silently test "does Kettle handle a plain Java jar," not "does Kettle handle real Kotlin," and would waste a sweep slot |
| Plain `com.google.code.gson:gson` / "Gson's Kotlin extensions" | Same issue as Retrofit: Gson's core jar is Java-authored, no `@Metadata`. No canonical, widely-adopted separate "gson-kotlin" artifact was found corroborated on Maven Central during this research (unlike Moshi, which does ship a real, separate, Kotlin-authored `moshi-kotlin` module) | **Exclude** in favor of Moshi-kotlin (candidate #3) and/or Jackson-module-kotlin (candidate #2), both of which are genuinely Kotlin-authored interop modules |
| `androidx.core:core-ktx` and any other `androidx.*` KTX artifact | Depends transitively on `android.*` platform classes (`android.content.Context`, etc.) that exist only inside the Android SDK stub jar, not on a real JVM classpath. A Scala/JVM consumer cannot load these classes at all, let alone run a smoke test against them | **Exclude entirely** — not resolvable as a plain JVM dependency in the first place |
| Jetpack Compose (`androidx.compose.runtime:runtime`, etc.) | Technically multiplatform-published, but its practically-useful surface is tightly coupled to Android/Compose-Multiplatform rendering, not meaningful as an isolated plain-JVM API to smoke-test | **Exclude** — out of character for this sweep's "representative API call" bar |
| `com.jakewharton.timber:timber` | Its entire implementation is a thin wrapper around `android.util.Log` — functionally Android-only despite being a plain-looking jar | **Exclude** |

## Version Compatibility / KMP Classifier Notes

| Concern | Detail |
|---|---|
| "Plain JVM jar" vs `-jvm` classifier | Every `org.jetbrains.kotlinx:*` artifact in this list (`serialization-json`, `collections-immutable`, `coroutines-core`, `atomicfu`, `datetime`, `html`, `io-core`) and `io.ktor:ktor-client-core` publish as genuine Kotlin Multiplatform modules. A Gradle `implementation(...)` dependency resolves the JVM variant transparently via Gradle Module Metadata, but any direct/manual Maven coordinate resolution (e.g. a bare `pom.xml` or a hand-written resolver) needs the explicit `-jvm` suffix (e.g. `kotlinx-serialization-json-jvm`, `kotlinx-collections-immutable-jvm`). This matches Kettle's own already-documented KMP-handling boundary — it only ever reads the already-resolved JVM `actual` target, never `.klib`/common metadata directly |
| OkHttp is now KMP too | `com.squareup.okhttp3:okhttp` converted to Kotlin at v4.0 and now ships `okhttp-jvm` as its JVM artifact, same pattern as the `kotlinx-*` libraries — this was not true when v1.4 first consumed it under an older release line, worth noting as a drifted assumption |
| Jackson 2.x vs 3.x group-ID split | `com.fasterxml.jackson.module:jackson-module-kotlin` (2.x line) and `tools.jackson.module:jackson-module-kotlin` (3.x line, new group ID) are **different artifacts**, not just different versions. Pin the 2.x line for this sweep unless a deliberate separate "Jackson 3" phase is wanted |
| Exposed's `exposed-core` has zero JDBC dependency | Good for a derivation-only or DSL-construction smoke test with no database; a round-trip smoke test needs `exposed-jdbc` plus a driver (H2 recommended for a self-contained, no-external-service smoke test) — a real but modest graph addition, not fragile |
| Koin / MockK reified-generics risk | Both lean on `inline fun <reified T>` as their primary entry point. Kettle's `REIFIED_TYPE_PARAMETER` refusal is a **permanent, by-design boundary** (see `docs/FEATURE_PARITY.md`'s Out-of-scope table), not a bug to fix — expect a PARTIAL/refused finding for these two specifically, and scope their "representative API" smoke test around a non-reified overload where one exists, or disclose the refusal honestly if none does |

## What NOT to Use (as primary sweep targets)

| Avoid as a "fresh coverage" pick | Why | Use Instead |
|---|---|---|
| Re-sweeping `kotlinx-coroutines-core`/`kotlinx-atomicfu`/`kotlinx-serialization-core`/`ktor-client-core` as if they were new | Zero new fidelity signal — already proven in v2.0/v2.1 | Spend the slot on Tier 1 candidates (#1–#8) instead |
| Treating Retrofit or plain Gson as "Kotlin libraries" | Both are Java-authored jars with no `@Metadata` — nothing for Kettle's frontends to read | Moshi-kotlin (#3) and/or Jackson-module-kotlin (#2) |
| Pinning Hoplite at the RC found here (`3.0.0.RC3`) | Release candidates are a weak foundation for a pass/fail milestone bar | Find and pin the latest *stable* `2.x` Hoplite release before using it, or drop the config category entirely given the breadth already achieved by Tier 1 |

## Suggested Final-10+ Shortlist (for the roadmapper's convenience)

A reasonable "pick exactly these" shortlist maximizing new-construct diversity while honoring the explicit
request to keep `kotlinx-coroutines-core` in scope:

1. `kotlinx-serialization-json-jvm` — polymorphic/sealed JSON serialization (NEW)
2. `jackson-module-kotlin` — reflection + default-arg-aware data class construction (NEW)
3. `moshi-kotlin` — alternate reflective JSON construction strategy (NEW)
4. `exposed-core` — delegated-property + receiver-lambda DSL (NEW)
5. `kotlinx-collections-immutable-jvm` — persistent collections, Arrow-adjacent functional style (NEW)
6. `kotlin-logging-jvm` — small, low-risk reified-boundary probe (NEW)
7. `kotlinx-html-jvm` — canonical receiver-lambda DSL exemplar (NEW)
8. `koin-core-jvm` — DI, heavy reified-generics stress test, honest PARTIAL expected (NEW, high-risk/high-info)
9. `kotlinx-coroutines-core-jvm` — explicitly requested despite overlap; `kettle-coroutines-runtime` makes the smoke test meaningful (OVERLAP, deliberate)
10. `kotlinx-datetime-jvm` at the current `0.7.x` release — re-check against the `Instant`/`Clock` deprecation API change since last measured (OVERLAP, but API-drifted, worth one phase)

Optional 11th/12th if the roadmapper wants to push past the floor: `mockk-jvm` (test-scope caveat, same
reified-risk pattern as Koin) and/or `kotest-assertions-core-jvm` (test-scope caveat, DSL/matcher diversity).

## Sources

- Kettle's own `.planning/PROJECT.md` and `docs/FEATURE_PARITY.md` — ground truth for what's already
  consumed/proven, HIGH confidence (first-party project record)
- [central.sonatype.com — kotlinx-serialization-json](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-serialization-json) / [kotlinx-serialization-json-jvm/1.11.0](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-serialization-json-jvm/1.11.0) — version confirmation
- [central.sonatype.com — koin-core-jvm/4.2.2](https://central.sonatype.com/artifact/io.insert-koin/koin-core-jvm/4.2.2), [koin-core/4.2.2](https://central.sonatype.com/artifact/io.insert-koin/koin-core/4.2.2) — version confirmation
- [central.sonatype.com — moshi-kotlin](https://central.sonatype.com/artifact/com.squareup.moshi/moshi-kotlin) — version confirmation (1.15.2)
- [central.sonatype.com — kotest-assertions-core](https://central.sonatype.com/artifact/io.kotest/kotest-assertions-core), [kotest-assertions-core/6.2.2](https://central.sonatype.com/artifact/io.kotest/kotest-assertions-core/6.2.2) — version confirmation
- [central.sonatype.com — mockk](https://central.sonatype.com/artifact/io.mockk/mockk), [guide.sonatype.com — mockk/1.14.9 versions](https://guide.sonatype.com/component/maven/io.mockk%3Amockk/1.14.9/versions) — version confirmation
- [central.sonatype.com — jackson-module-kotlin/2.18.3](https://central.sonatype.com/artifact/com.fasterxml.jackson.module/jackson-module-kotlin/2.18.3), [jackson-module-kotlin/2.14.2](https://central.sonatype.com/artifact/com.fasterxml.jackson.module/jackson-module-kotlin/2.14.2), [tools.jackson.module/jackson-module-kotlin (Jackson 3 line)](https://central.sonatype.com/artifact/tools.jackson.module/jackson-module-kotlin) — version confirmation and group-ID-split warning
- [jetbrains.com/help/exposed — Adding dependencies](https://www.jetbrains.com/help/exposed/adding-dependencies.html), [guide.sonatype.com — exposed-java-time/1.3.0 versions](https://guide.sonatype.com/component/maven/org.jetbrains.exposed%3Aexposed-java-time/1.3.0/versions) — version confirmation (inconsistency noted)
- [central.sonatype.com — kotlinx-collections-immutable](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-collections-immutable), migration-guide search results — version confirmation (0.4.0 safe pin, 0.5.x unverified exact number)
- [central.sonatype.com — kotlin-logging-jvm](https://central.sonatype.com/artifact/io.github.oshai/kotlin-logging-jvm) — version confirmation (8.0.4)
- [central.sonatype.com — kotlinx-html-jvm/0.12.0](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0) — version confirmation
- [mvnrepository.com — okhttp-jvm/5.2.1](https://mvnrepository.com/artifact/com.squareup.okhttp3/okhttp-jvm/5.2.1), [okhttp-jvm versions](https://mvnrepository.com/artifact/com.squareup.okhttp3/okhttp-jvm) — version confirmation (5.3.1) and KMP-conversion confirmation
- kotlinx-datetime official docs (via WebSearch snippet) — 0.7.1 current, `Instant`/`Clock` deprecation since 0.7.0
- [central.sonatype.com — hoplite-core](https://central.sonatype.com/artifact/com.sksamuel.hoplite/hoplite-core) — version confirmation (3.0.0.RC3, flagged as RC)
- [mvnrepository.com — Kotlin tag, popular sort](https://mvnrepository.com/tags/kotlin), [JetBrains tag](https://mvnrepository.com/tags/jetbrains) — weak popularity signal only (listing order, not a download count), used only as corroboration, never as the sole basis for a claim
- WebSearch (no Context7 library IDs were applicable — this is a library-selection/ecosystem-survey question, not an API-usage question for a single library already known to the project)

---
*Stack research for: v2.6 Community Build candidate-library selection*
*Researched: 2026-10-18*
