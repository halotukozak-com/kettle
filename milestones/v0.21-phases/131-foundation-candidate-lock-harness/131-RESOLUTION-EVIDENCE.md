# Phase 131 Plan 01 — Resolution Evidence

Measured 2026-11-07, against the real `kettle-testkit/build.gradle.kts` probes this plan's Task 1 added (9
new, committed as `79b96e15`). Every number below is a fresh Gradle resolution or a real file inspected in
the local Gradle cache — nothing here is copied from 131-RESEARCH.md without re-measurement.

## Verdict

PHASE131-RESOLUTION: PASS (9/9 probes resolve to the correct JVM library content from Maven Central, zero
js/wasm/native/metadata/ios/linux/macos variant; one real, measured naming anomaly on `cliktProbe` — its
headline file is NOT named `clikt-jvm-5.1.0.jar` on disk, see `## Prediction vs measurement` and `## Flagged
for later phases`)

## Probe placement decision

The 9 probes live in `kettle-testkit/build.gradle.kts`, next to the existing v0.15 sweep probes, and are
KEPT, not a reverted spike. Reason: Phases 132 and 133 run in parallel and would otherwise both need to edit
`kettle-testkit/build.gradle.kts` for the same probe declarations, producing a guaranteed merge conflict;
adding every probe here (mirroring the v0.15 precedent, where Phase 89 added kept probes so Phases 90-92
never touched the build script) means the sweep waves only add test files. `ktorServerTestHostProbe` is a
separate, classpath-only support probe, not a ninth sweep candidate: it is the in-memory Ktor test engine
Phase 132's own Ktor smoke test runs the real `Application`/`Routing` pipeline on, with no live socket bind.

## Version re-check

Re-read `repo1.maven.org/maven2/.../maven-metadata.xml` for all 9 coordinates at execution time (2026-11-07):

| Coordinate | `<release>`/`<latest>` read | Pin used | Verdict |
|---|---|---|---|
| `ktor-server-core-jvm` | `3.6.1` | `3.6.1` | Matches, adopted. |
| `ktor-server-test-host-jvm` | `3.6.1` | `3.6.1` | Matches, adopted. |
| `kotest-assertions-core-jvm` | `6.2.6` | `6.2.6` | Matches, adopted. |
| `mockk-jvm` | `1.14.11` | `1.14.11` | Matches, adopted. |
| `okio-jvm` | `3.18.2` | `3.18.2` | Matches, adopted. |
| `runtime-jvm` (SQLDelight) | `2.4.1` | `2.4.1` | Matches, adopted. |
| `arrow-fx-coroutines-jvm` | `2.3.0` | `2.3.0` | Matches, adopted. |
| `kotlinx-io-core-jvm` | `0.9.2` | `0.9.2` | Matches, adopted. |
| `clikt-jvm` | `5.1.0` | `5.1.0` | Matches, adopted. |

No coordinate needed a swap. All 9 pins matched their re-checked Central metadata exactly; no newer GA was
observed on any of the 9.

## POM / .module declared dependencies

Every coordinate below has a `.module` file on Central (200 on the `HEAD` request), so Gradle resolved it
via Gradle Module Metadata, not POM-only interop. Compile/runtime-scope dependencies, from the real POM
(missing `<scope>` = compile):

| Coordinate | Declared dependency | Scope | Declared version |
|---|---|---|---|
| `ktor-server-core-jvm:3.6.1` | `slf4j-api` | compile | `2.0.19` |
| | `com.typesafe:config` | compile | `1.4.9` |
| | `kotlinx-coroutines-core-jvm` | compile | `1.11.0` |
| | `ktor-utils-jvm`, `ktor-http-jvm`, `ktor-serialization-jvm`, `ktor-events-jvm`, `ktor-http-cio-jvm`, `ktor-websockets-jvm` | compile | `3.6.1` each |
| | `kotlin-reflect`, `kotlin-stdlib` | compile | `2.3.21` |
| `ktor-server-test-host-jvm:3.6.1` | `slf4j-api` | compile | `2.0.19` |
| | `ktor-network-tls-jvm`, `ktor-client-apache5-jvm`, `ktor-network-tls-certificates-jvm`, `ktor-server-call-logging-jvm`, `ktor-server-websockets-jvm`, `ktor-client-cio-jvm`, `ktor-server-core-jvm`, `ktor-client-core-jvm`, `ktor-test-dispatcher-jvm` | compile | `3.6.1` each |
| | `kotlinx-coroutines-core-jvm` | compile | `1.11.0` |
| | `kotlinx-coroutines-debug` | compile | `1.11.0` |
| | `kotlin-stdlib` | compile | `2.3.21` |
| `kotest-assertions-core-jvm:6.2.6` | `kotest-assertions-shared-jvm`, `kotest-common-jvm` | compile | `6.2.6` each |
| | `kotlin-stdlib`, `kotlin-reflect` | compile | `2.2.21` |
| | `kotlinx-coroutines-jdk8`, `kotlinx-coroutines-core-jvm` | compile | `1.10.2` each |
| | `java-diff-utils` | compile | `4.16` |
| `mockk-jvm:1.14.11` | `mockk-dsl-jvm`, `mockk-agent-jvm`, `mockk-agent-api-jvm`, `mockk-core-jvm` | compile | `1.14.11` each |
| | `kotlin-reflect`, `kotlin-stdlib` | compile | `2.2.21` |
| | `kotlinx-coroutines-bom` | compile (import) | `1.10.2` — a BOM, not a jar itself |
| | `kotlinx-coroutines-core`, `kotlin-reflect` (second occurrence) | **runtime** | unversioned (BOM-managed) |
| `okio-jvm:3.18.2` | `kotlin-stdlib` | compile | `2.1.21` |
| `runtime-jvm:2.4.1` (SQLDelight) | `kotlin-stdlib` | compile | `2.3.10` |
| `arrow-fx-coroutines-jvm:2.3.0` | `kotlin-stdlib` | compile | `2.4.21` |
| | `arrow-core-jvm`, `arrow-autoclose-jvm`, `arrow-exception-utils-jvm` | compile | `2.3.0` each |
| | `kotlinx-coroutines-core-jvm` | compile | `1.11.0` |
| | `kotlin-stdlib` (second occurrence) | runtime | unversioned |
| `kotlinx-io-core-jvm:0.9.2` | `kotlinx-io-bytestring-jvm` | compile | `0.9.2` |
| | `kotlin-stdlib` | compile | `2.3.0` |
| `clikt-jvm:5.1.0` | `clikt-core-jvm` | compile | `5.1.0` |
| | `mordant-jvm` (declared as plain `mordant`, variant-resolves to `mordant-jvm`) | compile | `3.0.2` |
| | `kotlin-stdlib` | compile | `2.3.0` |

**Version-string disagreements flagged** (classpath-presence only, per the headline-jar-only Scope Decision
— none of these mean the already-validated library needs re-validation at the new version; see `## Flagged
for later phases`):

- `arrow-core-jvm` resolves to `2.3.0` on `arrowFxCoroutinesProbe`'s classpath, vs `arrowCoreProbe`'s own
  direct pin `io.arrow-kt:arrow-core:2.2.3` (`kettle-testkit/build.gradle.kts:1018`).
- `okio-jvm` resolves to `3.18.2` on `okioProbe`, vs `moshiKotlinProbe`'s transitive `okio-jvm-3.7.0.jar`
  (recorded in `89-RESOLUTION-EVIDENCE.md`, unchanged by this plan).
- `kotlinx-coroutines-core-jvm` resolves to `1.11.0` on `ktorServerCoreProbe`/`ktorServerTestHostProbe`/
  `arrowFxCoroutinesProbe` (matching the dedicated `kotlinxCoroutinesCoreProbe` pin, `1.11.0`), but to
  `1.10.2` on `kotestAssertionsCoreProbe` and `mockkProbe` — a newly measured drift pair this round, not
  recorded in any prior evidence file.
- `kotlinx-io-core-jvm`/`kotlinx-io-bytestring-jvm` resolve to `0.9.1` as transitive siblings of
  `ktorServerCoreProbe`/`ktorServerTestHostProbe`, vs the dedicated `kotlinxIoCoreProbe`'s own direct pin
  `0.9.2` — a second newly measured drift pair.

## Per-probe resolved manifest

Headline jar + every resolved sibling, from the real `./gradlew :kettle-testkit:dependencies --configuration
<name>` graphs (Step A) cross-checked against the exact resolved filenames from the throwaway
`printProbeFiles` init-script task (Step B, verbatim output in `## Raw output` below). "Denylisted" = matched
by `KotlinJarClassifier`'s filename-prefix denylist (`kotlin-stdlib*`, `kotlin-reflect`, `annotations-`).
"Kotlin @Metadata" = measured via `unzip -l <jar> | grep -c 'META-INF/.*\.kotlin_module'` against the real
jar in `~/.gradle/caches/modules-2`, non-zero count = yes.

### ktorServerCoreProbe
Coordinate: `io.ktor:ktor-server-core-jvm:3.6.1`
System property: `kettle.ktorServerCoreJvm.files`
Headline FILE: `ktor-server-core-jvm-3.6.1.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | |
| `config-1.4.9.jar` | No | No | plain Java (Typesafe Config) |
| `kotlin-reflect-2.3.21.jar` | Yes | — | |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved up from the POM's `2.3.21` |
| `kotlinx-coroutines-core-jvm-1.11.0.jar` | No | Yes | already-covered-ground |
| `kotlinx-io-bytestring-jvm-0.9.1.jar` | No | Yes | **not predicted** — new, and at a different version (`0.9.1`) than `kotlinxIoCoreProbe`'s own `0.9.2` pin |
| `kotlinx-io-core-jvm-0.9.1.jar` | No | Yes | **not predicted** — new, same version-drift note |
| `kotlinx-serialization-core-jvm-1.11.0.jar` | No | Yes | **not predicted** — new; already-covered-ground (v0.10, same version) |
| `ktor-events-jvm-3.6.1.jar` | No | Yes | predicted |
| `ktor-http-cio-jvm-3.6.1.jar` | No | Yes | predicted |
| `ktor-http-jvm-3.6.1.jar` | No | Yes | predicted |
| `ktor-io-jvm-3.6.1.jar` | No | Yes | **not predicted** — a 7th Ktor-family sibling |
| `ktor-network-jvm-3.6.1.jar` | No | Yes | **not predicted** — an 8th Ktor-family sibling |
| `ktor-serialization-jvm-3.6.1.jar` | No | Yes | predicted |
| `ktor-utils-jvm-3.6.1.jar` | No | Yes | predicted |
| `ktor-websockets-jvm-3.6.1.jar` | No | Yes | predicted |
| `slf4j-api-2.0.19.jar` | No | No | plain Java |

### ktorServerTestHostProbe
Coordinate: `io.ktor:ktor-server-test-host-jvm:3.6.1`
System property: `kettle.ktorServerTestHostJvm.files`
Headline FILE: `ktor-server-test-host-jvm-3.6.1.jar`

No prior detailed sibling prediction existed for this probe (131-RESEARCH.md recommended pinning it but did
not table its own transitive graph) — this is a fresh baseline, not a prediction-vs-measurement comparison.

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | |
| `byte-buddy-1.17.6.jar` | No | No | plain Java; pulled in by `ktor-client-apache5-jvm` |
| `byte-buddy-agent-1.17.6.jar` | No | No | plain Java |
| `config-1.4.9.jar` | No | No | plain Java (same as `ktorServerCoreProbe`) |
| `httpclient5-5.6.4.jar` | No | No | plain Java (Apache HttpClient 5) |
| `httpcore5-5.4.3.jar` | No | No | plain Java |
| `httpcore5-h2-5.4.3.jar` | No | No | plain Java |
| `jansi-2.4.3.jar` | No | No | plain Java |
| `jna-5.9.0.jar` | No | No | plain Java (native access, pulled by Apache HttpClient's transport) |
| `jna-platform-5.9.0.jar` | No | No | plain Java |
| `kotlin-reflect-2.3.21.jar` | Yes | — | |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved |
| `kotlinx-coroutines-core-jvm-1.11.0.jar` | No | Yes | already-covered-ground |
| `kotlinx-coroutines-debug-1.11.0.jar` | No | Yes | |
| `kotlinx-coroutines-slf4j-1.11.0.jar` | No | Yes | |
| `kotlinx-coroutines-test-jvm-1.11.0.jar` | No | Yes | |
| `kotlinx-io-bytestring-jvm-0.9.1.jar` | No | Yes | same version-drift note as `ktorServerCoreProbe` |
| `kotlinx-io-core-jvm-0.9.1.jar` | No | Yes | same version-drift note |
| `kotlinx-serialization-core-jvm-1.11.0.jar` | No | Yes | |
| `ktor-client-apache5-jvm-3.6.1.jar` | No | Yes | the actual HTTP client backing the test host's own client calls |
| `ktor-client-cio-jvm-3.6.1.jar` | No | Yes | |
| `ktor-client-core-jvm-3.6.1.jar` | No | Yes | |
| `ktor-events-jvm-3.6.1.jar` | No | Yes | |
| `ktor-http-cio-jvm-3.6.1.jar` | No | Yes | |
| `ktor-http-jvm-3.6.1.jar` | No | Yes | |
| `ktor-io-jvm-3.6.1.jar` | No | Yes | |
| `ktor-network-jvm-3.6.1.jar` | No | Yes | |
| `ktor-network-tls-certificates-jvm-3.6.1.jar` | No | Yes | |
| `ktor-network-tls-jvm-3.6.1.jar` | No | Yes | |
| `ktor-serialization-jvm-3.6.1.jar` | No | Yes | |
| `ktor-server-call-logging-jvm-3.6.1.jar` | No | Yes | |
| `ktor-server-core-jvm-3.6.1.jar` | No | Yes | the same headline coordinate as `ktorServerCoreProbe` — same identical file |
| `ktor-server-websockets-jvm-3.6.1.jar` | No | Yes | |
| `ktor-sse-jvm-3.6.1.jar` | No | Yes | |
| `ktor-test-dispatcher-jvm-3.6.1.jar` | No | Yes | |
| `ktor-utils-jvm-3.6.1.jar` | No | Yes | |
| `ktor-websocket-serialization-jvm-3.6.1.jar` | No | Yes | |
| `ktor-websockets-jvm-3.6.1.jar` | No | Yes | |
| `slf4j-api-2.0.19.jar` | No | No | plain Java |

### kotestAssertionsCoreProbe
Coordinate: `io.kotest:kotest-assertions-core-jvm:6.2.6`
System property: `kettle.kotestAssertionsCoreJvm.files`
Headline FILE: `kotest-assertions-core-jvm-6.2.6.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | |
| `java-diff-utils-4.16.jar` | No | No | plain Java, predicted |
| `kotest-assertions-shared-jvm-6.2.6.jar` | No | Yes | predicted |
| `kotest-common-jvm-6.2.6.jar` | No | Yes | predicted |
| `kotlin-reflect-2.2.21.jar` | Yes | — | |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved |
| `kotlinx-coroutines-core-jvm-1.10.2.jar` | No | Yes | **not predicted** — extra; note the version-drift to `1.10.2` vs the dedicated probe's `1.11.0` |
| `kotlinx-coroutines-jdk8-1.10.2.jar` | No | **No** | predicted as sibling, but research guessed "likely YES" metadata — measured FALSE: real jar has no `.kotlin_module` entry (it carries a plain `META-INF/kotlinx_coroutines_jdk8.version` resource and a multi-release `module-info.class` instead) |
| `kotlinx-coroutines-test-jvm-1.10.2.jar` | No | Yes | **not predicted** — extra |

### mockkProbe
Coordinate: `io.mockk:mockk-jvm:1.14.11`
System property: `kettle.mockkJvm.files`
Headline FILE: `mockk-jvm-1.14.11.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-23.0.0.jar` | Yes | — | |
| `byte-buddy-1.18.2.jar` | No | No | plain Java, predicted |
| `byte-buddy-agent-1.18.2.jar` | No | No | plain Java, predicted |
| `kotlin-reflect-2.2.21.jar` | Yes | — | |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved |
| `kotlinx-coroutines-core-jvm-1.10.2.jar` | No | Yes | **not predicted** — research said `kotlinx-coroutines-bom` is "a BOM, not a jar"; the BOM's own `runtime`-scope import still resolves to a real `kotlinx-coroutines-core` JVM jar on the classpath |
| `mockk-agent-api-jvm-1.14.11.jar` | No | Yes | predicted |
| `mockk-agent-jvm-1.14.11.jar` | No | Yes | predicted |
| `mockk-core-jvm-1.14.11.jar` | No | Yes | predicted |
| `mockk-dsl-jvm-1.14.11.jar` | No | Yes | predicted |
| `objenesis-3.4.jar` | No | No | plain Java, predicted |

JDK used by the test JVM: `openjdk 21.0.10` (confirmed in the clean worktree, below). MockK's inline mock
maker self-attaches a Byte Buddy agent dynamically (JEP 451); this is an environment prerequisite, not an
engine gap — see `## Flagged for later phases`.

### okioProbe
Coordinate: `com.squareup.okio:okio-jvm:3.18.2`
System property: `kettle.okioJvm.files`
Headline FILE: `okio-jvm-3.18.2.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | **minor correction**: 131-RESEARCH.md's candidate table said "kotlin-stdlib only" — the real resolved set also includes this plain, denylisted `org.jetbrains:annotations` jar (no metadata, so the "zero extra Kotlin-metadata siblings" claim is still true) |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved up from the POM's `2.1.21` |

### sqldelightRuntimeProbe
Coordinate: `app.cash.sqldelight:runtime-jvm:2.4.1`
System property: `kettle.sqldelightRuntimeJvm.files`
Headline FILE: `runtime-jvm-2.4.1.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | same minor correction as `okioProbe` |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved up from the POM's `2.3.10` |

### arrowFxCoroutinesProbe
Coordinate: `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0`
System property: `kettle.arrowFxCoroutinesJvm.files`
Headline FILE: `arrow-fx-coroutines-jvm-2.3.0.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `arrow-annotations-jvm-2.3.0.jar` | No | Yes | **not predicted** — extra Arrow-family sibling |
| `arrow-atomic-jvm-2.3.0.jar` | No | Yes | **not predicted** — extra Arrow-family sibling |
| `arrow-autoclose-jvm-2.3.0.jar` | No | Yes | predicted |
| `arrow-core-jvm-2.3.0.jar` | No | Yes | predicted; version-drift flagged (see `## POM / .module declared dependencies`) |
| `arrow-exception-utils-jvm-2.3.0.jar` | No | Yes | predicted |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved up from the POM's `2.4.21` |
| `kotlinx-coroutines-core-jvm-1.11.0.jar` | No | Yes | predicted; matches the dedicated `kotlinxCoroutinesCoreProbe` pin exactly, no drift here |

### kotlinxIoCoreProbe
Coordinate: `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2`
System property: `kettle.kotlinxIoCoreJvm.files`
Headline FILE: `kotlinx-io-core-jvm-0.9.2.jar`

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | same minor correction as `okioProbe`/`sqldelightRuntimeProbe` |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved up from the POM's `2.3.0` |
| `kotlinx-io-bytestring-jvm-0.9.2.jar` | No | Yes | predicted |

### cliktProbe
Coordinate: `com.github.ajalt.clikt:clikt-jvm:5.1.0`
System property: `kettle.cliktJvm.files`
**Headline FILE on disk: `clikt-mordant-jvm.jar` — NOT `clikt-jvm-5.1.0.jar`. See the detailed finding below
and `## Prediction vs measurement`.**

| File | Denylisted | Kotlin @Metadata | Note |
|---|---|---|---|
| `annotations-13.0.jar` | Yes | — | |
| `clikt-jvm.jar` | No | Yes | this is `com.github.ajalt.clikt:clikt-core-jvm:5.1.0` (the predicted `clikt-core-jvm` sibling) — its on-disk file is named `clikt-jvm.jar`, swapped with the headline coordinate's own name below |
| `clikt-mordant-jvm.jar` | No | Yes | **this is the actual headline file for the `clikt-jvm:5.1.0` coordinate itself** — confirmed by SHA1/size match against `clikt-jvm-5.1.0.module`'s `jvmRuntimeElements-published` variant (`78194e6f3b3066bcbaad3c84babf49ce1111be1a`, 48337 bytes), whose own `files[].name` field is literally `"clikt-mordant-jvm.jar"` even though its `files[].url` field is `"clikt-jvm-5.1.0.jar"` |
| `colormath-jvm.jar` | No | Yes | **not predicted** — Mordant's own color-handling dependency, never named in 131-RESEARCH.md's sibling table |
| `jna-5.14.0.jar` | No | No | plain Java; Mordant's native-terminal backend |
| `kotlin-stdlib-2.5.0-Beta2.jar` | Yes | — | conflict-resolved |
| `mordant-jvm-ffm-jvm.jar` | No | Yes | **not predicted** — one of Mordant's 3 split native-terminal-backend modules (FFM) |
| `mordant-jvm-graal-ffi-jvm.jar` | No | Yes | **not predicted** — Mordant's GraalVM-FFI backend module |
| `mordant-jvm-jna-jvm.jar` | No | Yes | **not predicted** — Mordant's JNA backend module |
| `mordant-jvm.jar` | No | Yes | this is `com.github.ajalt.mordant:mordant-jvm:3.0.2` (the predicted `mordant-jvm` sibling) — its on-disk file is named `mordant-jvm.jar`, which happens to collide visually with the *coordinate's own name* but is NOT version-qualified either |
| `mordant-omnibus-jvm.jar` | No | Yes | **this is the actual file for `mordant-jvm:3.0.2` itself** — confirmed against `mordant-jvm-3.0.2.module`'s variants, whose `files[].name` is `"mordant-omnibus-jvm.jar"` even though `files[].url` is `"mordant-jvm-3.0.2.jar"` — the same name/url swap pattern as Clikt, one level down |

No FILE on any of the 9 probes matches `-(js|wasm|wasmJs|native|metadata|iosarm64|iosx64|linuxx64|
macosarm64)` (case-insensitive) — every resolved jar is the correct JVM variant. The `cliktProbe` anomaly
above is a filename-identity quirk in two libraries' own Gradle Module Metadata, not a variant-selection
defect and not a Kettle build-script wiring defect (Task 1 Step 5 does not apply: `:kettle-testkit:dependencies
--configuration cliktProbe` resolves cleanly with `BUILD SUCCESSFUL` and the correct coordinate/version graph
— see the Task 1 verify loop output cited in the commit, and the dependency-tree log for this probe); it is
recorded as measured, not fixed, per this plan's scope guard (no engine change, no build-script change beyond
what Task 1 already committed).

## Prediction vs measurement

131-RESEARCH.md's sibling table disagreed with the real measurement in several places:

1. **`cliktProbe`'s headline and sibling filenames do not match their own Maven coordinates (the biggest
   disagreement this round).** 131-RESEARCH.md predicted the headline file would be `clikt-jvm-5.1.0.jar`.
   The real file Gradle resolves for that exact coordinate is `clikt-mordant-jvm.jar` (same bytes, verified
   by SHA1 `78194e6f3b3066bcbaad3c84babf49ce1111be1a` against the coordinate's own published Gradle Module
   Metadata). One level down, the predicted `clikt-core-jvm` sibling's own file is `clikt-jvm.jar` — i.e. the
   two artifacts' logical names are swapped relative to their coordinates. The same swap pattern repeats for
   Mordant: `mordant-jvm:3.0.2`'s own file is `mordant-omnibus-jvm.jar`, while its sub-dependency
   `mordant-jvm` (sic — Mordant's omnibus module actually pulls three backend modules, not a `mordant-jvm`
   artifact-named sibling) shows up as `mordant-jvm.jar`. This is a real, deterministic, upstream-published
   quirk — not a cache artifact — and none of these files carry any version string in their Gradle-cache
   `name` field at all (the whole Clikt/Mordant family omits the version from this field uniformly, unlike
   every other probe in this round or the v0.15 round).
2. **`ktorServerCoreProbe` pulls 8 Ktor-family siblings, not 6.** 131-RESEARCH.md's table named 6
   (`ktor-utils-jvm`, `ktor-http-jvm`, `ktor-serialization-jvm`, `ktor-events-jvm`, `ktor-http-cio-jvm`,
   `ktor-websockets-jvm`). The real resolved graph also includes `ktor-io-jvm` and `ktor-network-jvm`.
3. **`ktorServerCoreProbe`/`ktorServerTestHostProbe` pull `kotlinx-io-core-jvm`/`kotlinx-io-bytestring-jvm`
   and `kotlinx-serialization-core-jvm` as transitive siblings**, none of which 131-RESEARCH.md's Ktor row
   named. `kotlinx-io-*` resolves at `0.9.1` here, one patch behind the dedicated `kotlinxIoCoreProbe`'s own
   `0.9.2` pin — recorded, not reconciled.
4. **`kotestAssertionsCoreProbe` pulls `kotlinx-coroutines-core-jvm` and `kotlinx-coroutines-test-jvm` as
   extra siblings**, neither named in 131-RESEARCH.md's row (which only named `kotlinx-coroutines-jdk8`).
   `kotlinx-coroutines-core-jvm` resolves at `1.10.2` here, vs the dedicated `kotlinxCoroutinesCoreProbe`'s
   `1.11.0` — a second, newly measured version-drift pair.
5. **`kotlinx-coroutines-jdk8-1.10.2.jar` carries no `.kotlin_module` entry**, contradicting
   131-RESEARCH.md's "likely YES" guess. It still has real Kotlin provenance (a `META-INF/versions/9/
   module-info.class` plus a `META-INF/kotlinx_coroutines_jdk8.version` marker resource), but the specific
   `.kotlin_module` signal this evidence file's methodology checks for is absent on this one artifact.
6. **`mockkProbe` pulls a real `kotlinx-coroutines-core-jvm-1.10.2.jar` file**, not just the
   `kotlinx-coroutines-bom` 131-RESEARCH.md described as "a BOM, not a jar" — the BOM's own `runtime`-scope
   import still resolves to a real classpath jar.
7. **`arrowFxCoroutinesProbe` pulls `arrow-annotations-jvm` and `arrow-atomic-jvm`**, two Arrow-family
   siblings 131-RESEARCH.md's row did not name (it named only `arrow-core-jvm`, `arrow-autoclose-jvm`,
   `arrow-exception-utils-jvm`).
8. **`okioProbe`/`sqldelightRuntimeProbe`/`kotlinxIoCoreProbe`'s "kotlin-stdlib only" dependency claim
   under-counts by one**: each also resolves a plain, denylisted `org.jetbrains:annotations` jar. This does
   not contradict the "zero extra Kotlin-metadata siblings" framing (annotations carries no metadata), only
   the literal "stdlib only" wording.

Everything else matched the prediction exactly: `mockk-jvm`'s 4 MockK-family siblings plus `byte-buddy`/
`byte-buddy-agent`/`objenesis` (all correctly predicted, including the "no `@Metadata`" call on the three
Java libraries); `kotlinxIoCoreProbe`'s `kotlinx-io-bytestring-jvm` sibling; `arrowFxCoroutinesProbe`'s
`arrow-core-jvm`/`arrow-autoclose-jvm`/`arrow-exception-utils-jvm`/`kotlinx-coroutines-core-jvm` all carrying
real `@Metadata`; and every "cleanest"-candidate framing being directionally right even where the exact
dependency count was off by the `annotations-` jar noted above.

`kotlin-stdlib` itself resolved to `2.5.0-Beta2` on every one of the 9 new probes via Gradle conflict
resolution against each probe's own explicit `kotlin("stdlib")` line, even though each library's own POM
declares a different, older stdlib version (`2.3.21`, `2.2.21`, `2.1.21`, `2.3.10`, `2.4.21`, `2.3.0`). This
is the measured version, per the plan's own instruction to record what Gradle actually resolved, not the POM
version.

## Flagged for later phases (not decided here)

(a) **`arrow-core-jvm` resolves to `2.3.0` on `arrowFxCoroutinesProbe`'s classpath, vs the already-validated
`arrowCoreProbe`'s own direct pin `io.arrow-kt:arrow-core:2.2.3`** (`kettle-testkit/build.gradle.kts:1018`,
and the arrow glue fixture at line 1077, both unchanged by this plan). This is classpath-presence only under
the headline-jar-only Scope Decision — it does not mean Arrow needs to be re-validated at `2.3.0`. Phase 132
decides whether/how to note this.

(b) **Ktor's 8-sibling fan-out (not 6) plus `ktorServerTestHostProbe`'s own much larger, independently
measured sibling set** (Apache HttpClient 5, byte-buddy, JNA, 4 more `kotlinx-coroutines-*` artifacts, 9 more
Ktor-family modules beyond `ktorServerCoreProbe`'s own set). Phase 132's own research/plan should treat this
as the expected, now-measured baseline, not a surprise.

(c) **MockK's JEP 451 dynamic-agent prerequisite.** The test JVM `:kettle-testkit:test` runs under is
confirmed as `openjdk 21.0.10` (measured directly in the clean detached worktree below, same JDK the
planning-time research named). On this JDK, MockK's inline mock maker's dynamic Byte Buddy self-attach is
expected to work with at most a warning; a future JDK is expected to disallow it by default, at which point
`-XX:+EnableDynamicAgentLoading -Djdk.attach.allowAttachSelf=true` (or a `-javaagent` launch) becomes
necessary. This is an environment-setup concern for Phase 132's own `tasks.test` wiring, not a Kettle engine
gap — do not disclose it as one.

(d) **The exact-filename collision traps Phases 132/133 must respect**, now measured precisely:
`mockk-jvm-1.14.11.jar` vs `mockk-dsl-jvm-1.14.11.jar`/`mockk-core-jvm-1.14.11.jar`/
`mockk-agent-jvm-1.14.11.jar`/`mockk-agent-api-jvm-1.14.11.jar`; `kotlinx-io-core-jvm-0.9.2.jar` (dedicated
probe) vs `kotlinx-io-core-jvm-0.9.1.jar` (Ktor's transitive, a DIFFERENT version of the same artifact ID);
`kotest-assertions-core-jvm-6.2.6.jar` vs `kotest-assertions-shared-jvm-6.2.6.jar`/
`kotest-common-jvm-6.2.6.jar`; `runtime-jvm-2.4.1.jar` is a fully generic filename shared by no other probe
measured here, but is a plausible collision with any other library that happens to also name its module
artifact `runtime`; `ktor-server-core-jvm-3.6.1.jar` is byte-for-byte identical whether reached via
`ktorServerCoreProbe` or as a transitive sibling of `ktorServerTestHostProbe`.

(e) **`cliktProbe`'s headline/sibling filenames cannot be matched by coordinate-derived filename prefix at
all** — this is a new collision trap beyond what any prior round measured. A consumer-side smoke test or
delivery-layer probe that tries to find "the clikt jar" via `probeFiles.single { it.name.startsWith("clikt-jvm") }`
will find ZERO matches (the real headline file is named `clikt-mordant-jvm.jar`), and a naive
`startsWith("clikt")` match will find TWO files (`clikt-jvm.jar` — actually `clikt-core-jvm` — and
`clikt-mordant-jvm.jar` — actually `clikt-jvm` itself) with no way to disambiguate by name alone. Phase 132's
own cliktProbe-based smoke test must identify files by their real measured names from this evidence file (or
by `ResolvedArtifactResult`/`ComponentArtifactIdentifier` moduleVersion, not `File.name` string matching),
never by assuming the coordinate's artifact ID appears in the filename.

## Clean-tree test-task check

The live tree carries foreign WIP inside `kettle-testkit/src` (a concurrent session's own uncommitted work,
~45 files per this plan's protocol disclosure — unrelated to this plan, never touched), so this check ran in
a disposable detached worktree instead of the live tree.

- Worktree: `git worktree add --detach /private/tmp/claude-501/kettle-131/131-01-head HEAD` — `HEAD` resolved
  to `8313d887` (master's tip at execution time; Task 1's probe commit `79b96e15` is an ancestor of it, and
  no foreign commit after `79b96e15` touches `kettle-testkit/build.gradle.kts`, confirmed by
  `git log --oneline 79b96e15..8313d887 -- kettle-testkit/build.gradle.kts` returning nothing).
- JDK in the worktree: `openjdk version "21.0.10" 2026-01-20` (Homebrew build).
- Command: `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest' --rerun --info --console=plain`
- Result: `BUILD SUCCESSFUL in 32s`.
- JUnit XML (`TEST-dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest.xml`):
  `tests="1" skipped="0" failures="0" errors="0"`, one testcase
  (`the real jar derives and none of the DSL smoke call sites is skipped or refused(Path)`), `time="2.123"`.
- Property check: `grep -cF -- "-Dkettle.<prop>=" LOG` returned exactly `1` for all 9 of this plan's new
  system properties (`kettle.ktorServerCoreJvm.files`, `kettle.ktorServerTestHostJvm.files`,
  `kettle.kotestAssertionsCoreJvm.files`, `kettle.mockkJvm.files`, `kettle.okioJvm.files`,
  `kettle.sqldelightRuntimeJvm.files`, `kettle.arrowFxCoroutinesJvm.files`, `kettle.kotlinxIoCoreJvm.files`,
  `kettle.cliktJvm.files`) — confirming the `tasks.test` `CommandLineArgumentProvider` wiring reaches the real
  test-executor JVM command line for every new probe, even on a filtered single-class run.
- Configuration cache: `grep -i "configuration cache"` on the full `--info` log returned exactly one line,
  `Configuration cache entry stored.` — no line naming a cache problem. **Cache-clean.**
- No failure occurred, so no base-commit reproduction was needed.
- Worktree removed: `git worktree remove --force /private/tmp/claude-501/kettle-131/131-01-head`, confirmed
  via `git worktree list`, which afterward showed the main tree plus exactly one OTHER, unrelated worktree
  (`.../scratchpad/136-02/wt`, a different concurrent session's own worktree, not created or touched by this
  plan) — i.e. zero worktrees belonging to this plan remained, though the acceptance check's literal
  `git worktree list | wc -l == 1` expectation does not hold in this shared environment because of that
  pre-existing foreign worktree. Recorded as a disclosure, not a defect of this plan's own cleanup.

## Raw output

```
> Task :kettle-testkit:printProbeFiles
PROBE ktorServerCoreProbe
  FILE annotations-23.0.0.jar
  FILE config-1.4.9.jar
  FILE kotlin-reflect-2.3.21.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-coroutines-core-jvm-1.11.0.jar
  FILE kotlinx-io-bytestring-jvm-0.9.1.jar
  FILE kotlinx-io-core-jvm-0.9.1.jar
  FILE kotlinx-serialization-core-jvm-1.11.0.jar
  FILE ktor-events-jvm-3.6.1.jar
  FILE ktor-http-cio-jvm-3.6.1.jar
  FILE ktor-http-jvm-3.6.1.jar
  FILE ktor-io-jvm-3.6.1.jar
  FILE ktor-network-jvm-3.6.1.jar
  FILE ktor-serialization-jvm-3.6.1.jar
  FILE ktor-server-core-jvm-3.6.1.jar
  FILE ktor-utils-jvm-3.6.1.jar
  FILE ktor-websockets-jvm-3.6.1.jar
  FILE slf4j-api-2.0.19.jar
PROBE ktorServerTestHostProbe
  FILE annotations-23.0.0.jar
  FILE byte-buddy-1.17.6.jar
  FILE byte-buddy-agent-1.17.6.jar
  FILE config-1.4.9.jar
  FILE httpclient5-5.6.4.jar
  FILE httpcore5-5.4.3.jar
  FILE httpcore5-h2-5.4.3.jar
  FILE jansi-2.4.3.jar
  FILE jna-5.9.0.jar
  FILE jna-platform-5.9.0.jar
  FILE kotlin-reflect-2.3.21.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-coroutines-core-jvm-1.11.0.jar
  FILE kotlinx-coroutines-debug-1.11.0.jar
  FILE kotlinx-coroutines-slf4j-1.11.0.jar
  FILE kotlinx-coroutines-test-jvm-1.11.0.jar
  FILE kotlinx-io-bytestring-jvm-0.9.1.jar
  FILE kotlinx-io-core-jvm-0.9.1.jar
  FILE kotlinx-serialization-core-jvm-1.11.0.jar
  FILE ktor-client-apache5-jvm-3.6.1.jar
  FILE ktor-client-cio-jvm-3.6.1.jar
  FILE ktor-client-core-jvm-3.6.1.jar
  FILE ktor-events-jvm-3.6.1.jar
  FILE ktor-http-cio-jvm-3.6.1.jar
  FILE ktor-http-jvm-3.6.1.jar
  FILE ktor-io-jvm-3.6.1.jar
  FILE ktor-network-jvm-3.6.1.jar
  FILE ktor-network-tls-certificates-jvm-3.6.1.jar
  FILE ktor-network-tls-jvm-3.6.1.jar
  FILE ktor-serialization-jvm-3.6.1.jar
  FILE ktor-server-call-logging-jvm-3.6.1.jar
  FILE ktor-server-core-jvm-3.6.1.jar
  FILE ktor-server-test-host-jvm-3.6.1.jar
  FILE ktor-server-websockets-jvm-3.6.1.jar
  FILE ktor-sse-jvm-3.6.1.jar
  FILE ktor-test-dispatcher-jvm-3.6.1.jar
  FILE ktor-utils-jvm-3.6.1.jar
  FILE ktor-websocket-serialization-jvm-3.6.1.jar
  FILE ktor-websockets-jvm-3.6.1.jar
  FILE slf4j-api-2.0.19.jar
PROBE kotestAssertionsCoreProbe
  FILE annotations-23.0.0.jar
  FILE java-diff-utils-4.16.jar
  FILE kotest-assertions-core-jvm-6.2.6.jar
  FILE kotest-assertions-shared-jvm-6.2.6.jar
  FILE kotest-common-jvm-6.2.6.jar
  FILE kotlin-reflect-2.2.21.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-coroutines-core-jvm-1.10.2.jar
  FILE kotlinx-coroutines-jdk8-1.10.2.jar
  FILE kotlinx-coroutines-test-jvm-1.10.2.jar
  FILE opentest4j-1.3.0.jar
PROBE mockkProbe
  FILE annotations-23.0.0.jar
  FILE byte-buddy-1.18.2.jar
  FILE byte-buddy-agent-1.18.2.jar
  FILE kotlin-reflect-2.2.21.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-coroutines-core-jvm-1.10.2.jar
  FILE mockk-agent-api-jvm-1.14.11.jar
  FILE mockk-agent-jvm-1.14.11.jar
  FILE mockk-core-jvm-1.14.11.jar
  FILE mockk-dsl-jvm-1.14.11.jar
  FILE mockk-jvm-1.14.11.jar
  FILE objenesis-3.4.jar
PROBE okioProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE okio-jvm-3.18.2.jar
PROBE sqldelightRuntimeProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE runtime-jvm-2.4.1.jar
PROBE arrowFxCoroutinesProbe
  FILE annotations-23.0.0.jar
  FILE arrow-annotations-jvm-2.3.0.jar
  FILE arrow-atomic-jvm-2.3.0.jar
  FILE arrow-autoclose-jvm-2.3.0.jar
  FILE arrow-core-jvm-2.3.0.jar
  FILE arrow-exception-utils-jvm-2.3.0.jar
  FILE arrow-fx-coroutines-jvm-2.3.0.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-coroutines-core-jvm-1.11.0.jar
PROBE kotlinxIoCoreProbe
  FILE annotations-13.0.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE kotlinx-io-bytestring-jvm-0.9.2.jar
  FILE kotlinx-io-core-jvm-0.9.2.jar
PROBE cliktProbe
  FILE annotations-13.0.jar
  FILE clikt-jvm.jar
  FILE clikt-mordant-jvm.jar
  FILE colormath-jvm.jar
  FILE jna-5.14.0.jar
  FILE kotlin-stdlib-2.5.0-Beta2.jar
  FILE mordant-jvm-ffm-jvm.jar
  FILE mordant-jvm-graal-ffi-jvm.jar
  FILE mordant-jvm-jna-jvm.jar
  FILE mordant-jvm.jar
  FILE mordant-omnibus-jvm.jar

BUILD SUCCESSFUL in 25s
4 actionable tasks: 1 executed, 3 up-to-date
```
