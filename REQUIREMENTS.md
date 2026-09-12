# Requirements: Kettle v1.4 — Engine Hardening

**Defined:** 2026-09-09
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, with native fidelity and no Java-interop fallback — *v1.4 fixes five real,
already-measured gaps in that fidelity, all found by attempting to consume real, popular, unmodified Kotlin
libraries (http4k, kotlinx-datetime, OkHttp) through Kettle's consumer-side path during v1.3.*

Requirements derived directly from real measurement performed during v1.3 (building `examples/
consumer-showcase/`, a real sbt project consuming these libraries via `kettle-sbt-plugin`), not speculative
research — every root cause below is already located to an exact file/line or an exact measured failure mode.
Confidence: HIGH (this is fix-and-regression-test work against already-diagnosed bugs, not exploratory
feature work). This milestone deliberately LIFTS v1.3's frozen-engine boundary (`kettle-model`/
`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend` `src/main`) — the first time since v1.2
Phase 22 — because that boundary is exactly where all five bugs live.

## v1.4 Requirements

### Data Object Support

- [x] **DATAOBJ-01**: A Kotlin `data object` (the zero-constructor-parameter singleton variant of `data
  class`, Kotlin 1.9+) derives successfully instead of aborting the WHOLE containing jar's derivation. Root
  cause: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:404`'s `require(!isData
  || primaryConstructorParams.isNotEmpty())` doesn't account for `kind == KDeclKind.OBJECT` — a `data object`
  legitimately has `isData=true` and zero constructor params. A bare `data object` and one nested inside a
  sealed hierarchy (matching http4k's own shape, e.g. a `sealed interface` with `data object` cases) both
  need a real fixture and test.
- [x] **DATAOBJ-02**: A real regression test against real, unmodified `org.http4k:http4k-core:6.58.0.0`
  (Maven Central) — which contains real `data object` singletons (`BodyMode.Memory`/`.Stream`,
  `ParamMeta.FileParam`, `ServerConfig.StopMode.Immediate`, plus the bare top-level `routing.Wildcard`)
  nested in sealed hierarchies — confirms the jar now derives cleanly end-to-end, not just that a synthetic
  fixture passes. [Corrected 2026-09-09 — GzipCompressionMode$Memory is NOT a data object (javap-measured,
  31-RESEARCH.md § Pitfall 3); the real nested data objects are BodyMode.Memory/.Stream, ParamMeta.FileParam,
  ServerConfig.StopMode.Immediate, plus the bare top-level routing.Wildcard.]

### Multi-File-Class Facade Merging

- [x] **MULTIFILE-01**: Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is
  replicated by Kettle's metadata extraction: a type with BOTH a common-source declaration and a
  JVM-specific one merges into ONE Kettle-derived top-level declaration, not two conflicting `.class` facades
  claiming the same top-level Scala name (the current failure: `Toplevel definition X is defined in ... and
  also in ...`).
- [x] **MULTIFILE-02**: A real regression test against real `org.jetbrains.kotlinx:kotlinx-datetime-jvm`
  confirms `LocalDate`, `LocalDateTime`, and `DayOfWeek` (all independently confirmed broken during v1.3) —
  and ideally kotlinx-datetime-jvm's public surface more broadly — compile and execute correctly through
  Kettle, not just that the ambiguous-import error is gone for one type. [Measured 2026-09-10 — beyond the
  three named types, `Month` and `LocalTime` were also confirmed genuinely broken pre-fix and fixed (33-03
  `KotlinxDatetimeConsumerProofTest`, real scalac + real JVM, `JANUARY|2024-01-01T10:15:30`); `TimeZone`'s
  disjoint-name-merge claim is proven via the already-passing Phase-20 `Utils` fixture rather than a direct
  `TimeZoneKt` live-execution probe, after three unrelated, pre-existing, out-of-scope issues were found
  blocking every other `TimeZoneKt` member and routed to v1.5 (33-GATE-EVIDENCE.md § Routed forward).]

### ByteArray Overload Resolution

- [x] **BYTEARRAY-01**: A `kotlin.ByteArray`-typed parameter no longer produces an unresolvable
  `kotlin.type.ByteArray` reference in derived TASTY, and — critically — a broken reference on one overload
  no longer poisons Scala's overload resolution for the WHOLE method name (today, once one candidate is
  broken, EVERY overload becomes uncallable, and even subclassing to avoid the companion entirely fails).
- [x] **BYTEARRAY-02**: A real regression test against real `com.squareup.okhttp3:okhttp-jvm`'s
  `RequestBody` companion (a dozen-plus overloaded `create(...)` factories, several taking `byte[]`)
  confirms every overload resolves and is callable, and that referencing the `RequestBody` type at all no
  longer fails. [Measured 2026-09-10 — exactly 15 `create(...)` overloads on the real, unmodified
  `okhttp-jvm:5.5.0` jar, 7 of them taking `byte[]`, plus 7 `create$default` bridges (32-02
  `RequestBodyConsumerProofTest`, ASM measurement against the real jar; 32-RESEARCH.md's own prose
  transcribed "6" bridges — the real jar corrects it to 7). Of the 15, 6 are Kotlin-metadata-visible and
  Kettle-derivable (3 taking `byte[]`); the other 9 are JVM-only `toRequestBody`/`asRequestBody`
  extension-function bridges never declared `create` in Kotlin metadata.]

### Abstract/Concrete Method Flags

- [x] **ABSTRACT-01**: Concrete Kotlin methods with real default bodies, and `final` methods, are correctly
  marked non-abstract in derived TASTY — matching the real compiled bytecode (confirmed via `javap`), not
  forcing unnecessary reimplementation when a Scala subclass overrides only the methods it actually needs to.
- [x] **ABSTRACT-02**: A real regression test confirms `okhttp3.RequestBody.contentLength()`/`.isDuplex()`/
  `.isOneShot()` (ordinary open, real default bodies) and `.sha256()` (`final`) are all non-abstract in
  Kettle's derived TASTY, matching the real class.

### Corrupted Classfile Fix

- [x] **CORRUPT-01**: Kettle's derived-jar assembler never emits a classfile that crashes a downstream JVM
  classfile reader. Root-cause and fix the specific corruption behind `okhttp3/WebSocketListener.class is
  broken (version 52.0) ... ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` — the
  most severe of the five findings, since it's bytecode-level corruption, not merely a TASTY-representation
  gap like the other four. Root-causing this FIRST (before the other four, if scheduling allows) is
  recommended: a genuinely broken `.class` file is a correctness bug regardless of which library or
  construct triggers it, and understanding its root cause may inform how the other fixes are implemented.
- [x] **CORRUPT-02**: A real regression test against real `com.squareup.okhttp3:okhttp-jvm`'s
  `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` confirms the derived classfile is well-formed
  and loads correctly under real scalac, with no classfile-reader crash.

### Milestone Acceptance

- [x] **EXAMPLE-01**: `examples/consumer-showcase/` is updated to use the REAL Kotlin libraries (http4k,
  kotlinx-datetime, OkHttp) instead of today's JDK workarounds, and runs successfully end-to-end on a real
  JVM — the milestone's own falsifiable proof that all five fixes hold together in a real, realistic
  consuming project, not just in isolated unit-fixture tests. This is v1.4's analogue of every prior
  milestone's own real-library acceptance bar (v1.0 Phase 8 Arrow, v1.2 Phase 24 Arrow + version-skew, v1.3's
  per-plugin Arrow validation).

### A1 Tag-Confusion Family Fix

Added 2026-09-11 (user decision, during Phase 34) — INSERTED as Phase 34.1, between Phase 34 and Phase 35. A
parallel, isolated-worktree diagnosis root-caused and prototyped a fix for the recurring `scala.MatchError:
162` family (dotc's semantic type reader confusing TASTY tag 162/`APPLIEDtpt` with 161/`APPLIEDtype`) that had
been tracked as a v1.5 candidate since Phase 30. The user chose to pull the fix into v1.4 now rather than
deferring it.

- [x] **A1FIX-01**: The diagnosed `semantic`-flag fix is re-derived and applied against CURRENT mainline
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (not blindly copied
  from the old-commit diagnosis worktree), with zero golden-byte movement outside the three flipped call sites.
  `okhttp3.Handshake`, `okhttp3.MediaType`'s mechanism, and `org.http4k.routing.RoutingHttpHandler` are
  re-confirmed fixed via real rung-3 evidence (real build → real derived jar → real scalac compile → real JVM
  execution), including a new regression test for `RoutingHttpHandler`. Full blanket both-legs engine gate
  green, zero unexplained failures vs. Phase 34's closing baseline.
  [Measured 2026-09-12]: four call sites flipped (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`,
  `selfAwareCtorParamTpt`'s applied branch — 34.1-02; `classParentApply` — a genuine 4th call site discovered
  via real measurement mid-phase — 34.1-05), `UNEXPECTED: 0` golden-byte movement both times
  (`34.1-02-golden-movement-scala-3.8.4.txt`, `34.1-05-golden-movement-scala-3.8.4.txt`). `Handshake`/
  `MediaType`/`RoutingHttpHandler` re-verified rung-3 (`34.1-04-rung3-real-libraries-scala-3.8.4.txt`), plus a
  new byte-level `RoutingHttpHandler` regression test. Full blanket both-legs gate GREEN (224c/1614t/0f
  default leg, 224c/1614t/0f/3-skip LTS leg, `34.1-08-gate-scala-3.8.4.txt` /
  `34.1-08-gate-scala-3.3.8.txt`, `UNATTRIBUTED DELTAS: 0`). `Wildcard`'s JVM execution and `Sorter`'s
  cyclic-reference gap confirmed still out of scope, routed to v1.5. See `34.1-GATE-EVIDENCE.md`.
- [x] **A1FIX-02**: `examples/consumer-showcase`'s `EventApi` is swapped from hand-rolled dispatch to the real
  http4k `bind`/`routes` DSL, with real `./run.sh`/`verify.sh` both green. README.md and both shared triage
  docs (`post-v1.4-candidates.md` Thread 2, `unsupported-construct-triage.md` § A1) are updated to reflect
  what's now fixed, what's still open (`Wildcard`'s new JVM bug, `Sorter`'s cyclic-reference gap), and the
  Lens/`FBOUNDED_METHOD_TYPE_PARAMETER` conflation correction.
  [Measured 2026-09-12]: `EventApi`'s four-route `bind`/`routes` table (`/health`, `POST /events`,
  `GET /events`, `GET /events/{id}`), real `./run.sh` BUILD SUCCESSFUL and `./verify.sh: all expected
  fragments present` (`34.1-06-run-sh-routing-dsl.txt`, `34.1-06-verify-sh.txt`). README.md,
  `post-v1.4-candidates.md` Thread 2 (+ new Thread 2b), and `unsupported-construct-triage.md` (Bucket A1 split
  into A1/A6/A7/A8/A9/A10) all corrected: the Lens `owner = null` bug and `FBOUNDED_METHOD_TYPE_PARAMETER`
  confirmed genuinely separate, unrelated, still-open v1.5 candidates. See `34.1-GATE-EVIDENCE.md`.

### Scala 3.9 LTS Matrix Currency

Added 2026-09-09 (user decision, during Phase 30) — Scala 3.9.0 LTS was released 2026-09-03, six days after
this milestone's roadmap was created. A cross-cutting infra bump, deliberately given its own dedicated closing
phase (Phase 35) rather than folded into an engine-fix phase, so each fix phase keeps its theme and v1.4 still
ships validated on the current LTS.

- [x] **SCALA39-01**: The "latest" Scala 3 matrix leg moves `3.8.4 → 3.9.x` (`kettleScalaLatestVersion` in
  `gradle.properties`, the single source of truth per VERSCFG-01); the `3.3.8` LTS floor is unchanged (Scala
  3.3 LTS stays actively maintained for one year past 3.9.0). `tasty-core` (`gradle/libs.versions.toml`, today
  pinned `3.8.4` for buffer/tag/hash primitives) is bumped only if 3.9 genuinely requires it — checked against
  the real 3.9 `tasty-core` artifact and its TASTY version, with the decision written down either way, not
  assumed. All `3.8.4`-naming docs (`docs/version-configuration.md`, `docs/tasty-version-target.md`,
  `docs/USAGE.md`) updated to match.
  **Validated 2026-09-12** (Phase 35, `35-06/35-GATE-EVIDENCE.md` § SC1): `kettleScalaLatestVersion=3.9.0`,
  `kettleScalaLtsVersion=3.3.8` (byte-unchanged); `tasty-core` deliberately NOT bumped (stays `3.8.4`) — real
  Maven Central `maven-metadata.xml` confirms `tasty-core_3:3.9.0` exists, but Kettle's own 28.3-0 emission
  target needs no tag introduced after 28.3 (TASTY's minor-version-monotonic readability contract), written
  down in `evidence/35-01-tasty-core-decision.txt`. All named docs plus README/USAGE/FEATURE_PARITY updated
  (Phase 35-04); repo-wide sweep confirms zero surviving bare `3.8.4` literal outside a tasty-core line.
- [x] **SCALA39-02**: The full v1.4 engine test suite passes on BOTH new matrix legs (`3.3.8` + `3.9.x`), run
  strictly sequentially, with zero new failures vs. the Phase 30-34 baseline — real `./gradlew` execution. AND
  Kettle's emitted TASTY (version 28.3-0, the 3.3.8 LTS-floor version) is confirmed still loaded without error
  by real scalac 3.9.x via a real derive → real 3.9 `scalac` compile → real JVM execution of at least one
  existing derived-jar acceptance fixture (Arrow, or the Phase 34 showcase). Any residual that only reproduces
  on 3.9 is documented and routed to a v1.5 candidate, not silently accepted or silently blocking.
  **Validated 2026-09-12** (Phase 35, `35-06/35-GATE-EVIDENCE.md` § SC2-SC3, SC5): full blanket both-legs
  gate green — default leg (3.9.0) 224c/1614t/0f/0e/0s, LTS leg (3.3.8) 224c/1614t/0f/0e/3s (unchanged
  `ExtensionAmbiguityAcceptanceTest` skips), `UNATTRIBUTED DELTAS: 0`, exact match to Phase 34.1's baseline.
  Arrow rung-3 proof: real derive → real scalac 3.9.0 compile ("Compiled project (Scala 3.9.0, JVM (21))")
  → real JVM execution, all three RUNG verdicts PASS, compiler version independently proven via the real
  resolved `scala3-compiler_3-3.9.0.jar` artifact. Every still-open v1.5 residual reachable this phase
  (Wildcard, Sorter, AppliedIntRepo) reads IDENTICAL to its 3.8.4 measurement — "Phase 35 found 0
  residual(s) that reproduce only on Scala 3.9.0" (`unsupported-construct-triage.md`,
  `post-v1.4-candidates.md`).

## v2 Requirements

Deferred to a future milestone. Tracked but not in v1.4's roadmap — all carried forward from v1.3's own
REQUIREMENTS.md, none re-scoped here since v1.4 is deliberately single-themed (engine correctness fixes, not
new delivery capability).

- **SCALACLI-02**: A true scala-cli-native wrapper/launcher — gated on demonstrated user demand.
- **METALS-01**: Metals/BSP-visible derived symbols (navigate-to-definition into synthetic runtime-backing
  members) for sbt and Mill — needs its own targeted spike.
- **DOCTOR-01**: A uniform `kettle doctor`/`--dry-run` diagnostic subcommand across all delivery layers.
- Publishing `kettle-sbt-plugin`/`kettle-mill-plugin` to Maven Central or any public registry (today only in
  this project's own local test repository) — a packaging/distribution gap, not addressed here.
- EXTRACT-02's `PermittedSubclasses` (captured, unconsumed since v1.2) — revisit if a validation target ever
  needs it.
- The frozen nested-plain-class `val` accessor-name gap (`Owner$Nested.name()` vs kotlinc's real
  `getName()`, v1.2 Phase 24) — a shared-mapper/emitter naming choice, orthogonal to this milestone's five
  findings.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Any new build-tool delivery layer or scala-cli capability | v1.3's own theme, fully shipped; v1.4 is exclusively engine-correctness work |
| Re-validating already-shipped Kotlin-fidelity constructs (v1.0-v1.2's own surface) | Already closed and proven; this milestone touches only the five NEW gaps found via real-library usage, not a general fidelity re-audit |
| Speculatively hunting for MORE undiscovered engine gaps beyond these five | Out of scope by design — if a sixth gap surfaces during v1.4's own work, it becomes a candidate for v1.5, not silently folded into this milestone (scope discipline, matching this project's own established practice) |
| Fixing `ExternalLauncher.launch()`'s confirmed recurring stream-read-before-`waitFor` hang | Phase-26-owned v1.3 test-harness code, a real known issue but unrelated to engine correctness — a separate, smaller candidate for whenever it's prioritized |

## Traceability

Which phases cover which requirements. Populated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| DATAOBJ-01 | Phase 31 | Validated |
| DATAOBJ-02 | Phase 31 | Validated |
| MULTIFILE-01 | Phase 33 | Validated |
| MULTIFILE-02 | Phase 33 | Validated |
| BYTEARRAY-01 | Phase 32 | Validated |
| BYTEARRAY-02 | Phase 32 | Validated |
| ABSTRACT-01 | Phase 32 | Validated |
| ABSTRACT-02 | Phase 32 | Validated |
| CORRUPT-01 | Phase 30 | Validated |
| CORRUPT-02 | Phase 30 | Validated |
| EXAMPLE-01 | Phase 34 | Validated |
| A1FIX-01 | Phase 34.1 | Validated |
| A1FIX-02 | Phase 34.1 | Validated |
| SCALA39-01 | Phase 35 | Validated |
| SCALA39-02 | Phase 35 | Validated |

**Coverage:**
- v1.4 requirements: 15 total (11 at roadmap creation + SCALA39-01/02 added 2026-09-09 + A1FIX-01/02 added
  2026-09-11)
- Mapped to phases: 15/15 ✓
- Unmapped: 0
- Validated: 15/15 (CORRUPT-01, CORRUPT-02 — Phase 30, 2026-09-09; DATAOBJ-01, DATAOBJ-02 — Phase 31,
  2026-09-09; BYTEARRAY-01, BYTEARRAY-02, ABSTRACT-01, ABSTRACT-02 — Phase 32, 2026-09-10; MULTIFILE-01,
  MULTIFILE-02 — Phase 33, 2026-09-10; EXAMPLE-01 — Phase 34, 2026-09-11; A1FIX-01, A1FIX-02 — Phase 34.1,
  2026-09-12; SCALA39-01, SCALA39-02 — Phase 35, 2026-09-12)
- Pending: 0/15

---
*Requirements defined: 2026-09-09*
*Last updated: 2026-09-09 — Phase 30 closed: CORRUPT-01 / CORRUPT-02 ticked Validated, evidence `.planning/phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` (full engine gate green on both Scala matrix legs 3.8.4 + 3.3.8; only `kettle-tasty-emitter/src/main` changed). SCALA39-01/02 added (user decision) → Phase 35, a new dedicated closing phase for the Scala 3.9.0 LTS matrix bump; milestone now 13 requirements / 6 phases (30-35).*
*Phase 31 closed 2026-09-09: DATAOBJ-01 / DATAOBJ-02 ticked Validated, evidence `.planning/phases/31-data-object-derivation/31-GATE-EVIDENCE.md` (full engine gate green on both Scala matrix legs 3.8.4 + 3.3.8; exactly `kettle-model`, `kettle-mapper`, and `kettle-tasty-emitter` `src/main` changed — the emitter unfreeze an authorization-cited deviation). Two findings routed to v1.5 by name: the `fun <R : EnclosingClassTypeParam>` generics bug (known Phase-34 Lens-API downstream cost) and the `Wildcard` applied-type PARENT-position `APPLIEDtpt`/162 finding.*
*Phase 32 closed 2026-09-10: BYTEARRAY-01 / BYTEARRAY-02 / ABSTRACT-01 / ABSTRACT-02 ticked Validated,
evidence `.planning/phases/32-requestbody-fidelity-bytearray-abstract/32-GATE-EVIDENCE.md` (the
DEPENDENCY-SCOPED gate's first use in this project — three scalac-invoking modules `kettle-tasty-emitter`/
`kettle-compiler-plugin`/`kettle-testkit` green on both Scala matrix legs 3.8.4 + 3.3.8, five modules
`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-consumer`/`kettle-consumer-support`
default-leg-only per 32-02's measured `scalaOracle` basis). Exactly `kettle-model` (1 file), `kettle-mapper`
(2 files), and `kettle-tasty-emitter` (1 file) `src/main` changed; `kettle-metadata-frontend` needed NO
change (a measured narrowing, not an omission). Four findings routed to v1.5 by name: `okhttp3.MediaType`'s
`APPLIEDtpt`/162 crash (the same A1 family as Phase 30's `Handshake`/Phase 31's `Wildcard`), generic
`kotlin.Array<T>`, `enumCaseValDef()`'s body-less enum-case VALDEF, and Open Question 2's explicit-`ABSTRACT`-
flag verdict (KEPT, per a real `-Ycheck:all` A/B measurement).*
*Phase 33 closed 2026-09-10: MULTIFILE-01 / MULTIFILE-02 ticked Validated, evidence
`.planning/phases/33-multifile-class-facade-merging/33-GATE-EVIDENCE.md` (the DEPENDENCY-SCOPED gate's
second and last use in this project — three scalac-invoking modules `kettle-tasty-emitter`/
`kettle-compiler-plugin`/`kettle-testkit` green on both Scala matrix legs 3.8.4 + 3.3.8, five modules
`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-consumer`/`kettle-consumer-support`
default-leg-only per the re-verified `scalaOracle` basis, `kettle-gradle-plugin` covered separately by its
own ten-class transform regression subset). Exactly ONE `src/main` file changed anywhere in the repository
across the whole phase:
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` — one
grouping-key change in one `when` branch, replicating Kotlin's own `@JvmMultifileClass`/`@JvmName` merging
that was already being decoded but never used as the extraction grouping key. Three findings routed to
v1.5 by name: the IR-vs-metadata multifile divergence (`kettle-compiler-plugin/src/main`'s `IrModuleExtractor`
still groups multifile parts per source file, frozen this phase — not a sixth v1.4 gap), a cross-facade
top-level name collision (`UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`), and Kotlin's
internal `OverloadMarker` default-parameter bridge not exposed to Scala callers.*
*Phase 34 closed 2026-09-11: EXAMPLE-01 ticked Validated, evidence
`.planning/phases/34-milestone-acceptance/34-GATE-EVIDENCE.md` (citing `34-ACCEPTANCE.md`'s own
already-derived SC-by-SC case for all four ROADMAP Phase 34 success criteria, rather than re-deriving
it). `examples/consumer-showcase/` — a real sbt project — now consumes the REAL, unmodified
`http4k-core:6.58.0.0`, `kotlinx-datetime-jvm:0.8.0`, and `okhttp-jvm:5.5.0` end-to-end on a real JVM
via Kettle's consumer-side path, demonstrably exercising all four fixed constructs at runtime
(`data object` — `BodyMode.Memory`/`.Stream`, `memory|stream`; the multi-file-class type —
`kotlinx.datetime.LocalDateTime`/`DayOfWeek`, `2024-01-01T00:00|2024-01-01T00:00`/`MONDAY`; the
`ByteArray`-taking overload and the previously-wrongly-abstract methods — real
`okhttp3.RequestBody.create(null, jsonBody)`, `duplex=false oneShot=false`), and runs green under its
own committed automated gate (`verify.sh`, real exit code 0). This phase REVERTED to the FULL
blanket both-legs engine gate (its last scheduled use before Phase 35's own full-matrix re-gate,
per ROADMAP.md), run strictly sequentially: default leg (3.8.4, all 8 modules) 222 classes / 1607
tests / 0 failures — an EXACT match to Phase 33's own closing baseline; LTS leg (3.3.8, the SAME 8
modules — full blanket, not dependency-scoped) 222 classes / 1607 tests / 0 failures / 3
pre-existing skips (`ExtensionAmbiguityAcceptanceTest`, unchanged reason), the correct full-blanket
signature (identical totals on both legs, differing only by the pre-existing skip count); Gradle-plugin
regression subset 10 classes / 30 tests / 0 failures. Frozen boundary independently re-derived over
the FULL 34-01-through-34-05 range against git-log anchor `8cab250b`: zero `src/main` changes
anywhere in any Kettle module — the ONLY four non-`.planning/` files changed anywhere in the
repository all live under `examples/consumer-showcase/` (`README.md`, `build.sbt`,
`src/main/scala/Main.scala`, `verify.sh`). Zero new (sixth) v1.4 engine gap found — every residual
finding (the A1 family's four sites, Phase 33's two cross-facade findings, and two NEW http4k-core
companion-backing findings this phase itself uncovered — `Status`'s `@JvmField` constants and
`Response`'s unbacked invoke-`apply`) was successfully navigated around and routed forward to
`.planning/research/post-v1.4-candidates.md`/`unsupported-construct-triage.md` by name, none fixed
in this frozen phase (`src/main` untouched in every Kettle module).*
*Phase 34.1 (A1 Tag-Confusion Family Fix) inserted 2026-09-11 between Phase 34 and Phase 35 — user decision to
pull a diagnosed, isolated-worktree-prototyped fix for the recurring `scala.MatchError: 162`/`APPLIEDtpt`
family into v1.4 now rather than deferring to v1.5. A1FIX-01/A1FIX-02 added; milestone now 15 requirements /
7 phases (30-35 + 34.1). Requirements not yet validated — Phase 34.1 not yet planned.*
*Phase 34.1 closed 2026-09-12: A1FIX-01 / A1FIX-02 ticked Validated, evidence
`.planning/phases/34.1-a1-tag-confusion-family-fix/34.1-GATE-EVIDENCE.md` (full blanket both-legs engine gate
green — 224 classes / 1614 tests / 0 failures both legs, LTS leg's 3 skips unchanged from every prior phase,
`UNATTRIBUTED DELTAS: 0`; Gradle-plugin regression subset 10 classes / 30 tests / 0 failures, exact match to
every prior phase). Exactly ONE `src/main` file changed anywhere in the repository across the whole phase —
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — edited twice
(34.1-02's three call sites `identTpt`/`classLevelTypeParam`'s `TYPEBOUNDS`/`selfAwareCtorParamTpt`'s applied
branch; 34.1-05's fourth and final call site `classParentApply`, a genuine 4th A1-family site discovered via
real measurement mid-phase, growing the phase from 7 to 8 plans), `UNEXPECTED: 0` golden-byte movement both
times. `okhttp3.Handshake`, `okhttp3.MediaType`'s mechanism, and `org.http4k.routing.RoutingHttpHandler` all
re-confirmed FIXED via real rung-3 evidence (real derive → real scalac → real JVM execution), including a new
byte-level `RoutingHttpHandler` regression test. `examples/consumer-showcase`'s `EventApi` swapped from
hand-rolled dispatch to the real `org.http4k.routing` `bind`/`routes` DSL (four routes: `/health`,
`POST /events`, `GET /events`, `GET /events/{id}`), reversing `34-ROUTING-SPIKE.md`'s own `VERDICT: RED`, with
real green `./run.sh`/`verify.sh`. `README.md`, `post-v1.4-candidates.md` (Thread 2 + new Thread 2b), and
`unsupported-construct-triage.md` (Bucket A1 split into A1/A6/A7/A8/A9/A10) all corrected: the Lens
`owner = null` bug and `FBOUNDED_METHOD_TYPE_PARAMETER` confirmed genuinely separate, unrelated, still-open
v1.5 candidates — the previous conflation is corrected in all three documents. Residuals routed forward by
name: `Wildcard`'s JVM-execution `AssertionFailedError` (not the originally-predicted
`IncompatibleClassChangeError`), `Sorter`'s cyclic-reference gap, the Lens `owner = null` bug,
`FBOUNDED_METHOD_TYPE_PARAMETER`, Phase 33's two cross-facade findings, Phase 34's `Status`/`Response`
companion-backing findings, `okio.ByteString`'s still-unmeasured A1 status, `AppliedIntRepo`'s
`NoSuchMethodError` generic-bridge finding, and the separate `kotlin.Array<T>` vararg gap on
`routes(vararg ...)` (routed around, not fixed). Zero new (sixth) v1.4 engine gap found. Coverage now 13/15
Validated, 2/15 Pending (SCALA39-01/02 — Phase 35 only).*
*Phase 35 closed 2026-09-12: SCALA39-01 / SCALA39-02 ticked Validated, evidence
`.planning/phases/35-scala-3-9-lts-matrix-bump/35-GATE-EVIDENCE.md` (full blanket both-legs engine gate
green on the NEW `3.9.0`/`3.3.8` matrix — 224 classes / 1614 tests / 0 failures both legs, LTS leg's 3
`ExtensionAmbiguityAcceptanceTest` skips unchanged, `UNATTRIBUTED DELTAS: 0`; Gradle-plugin regression
subset 10 classes / 30 tests / 0 failures, exact match to every prior phase). **ZERO** Kettle engine
`src/main` files changed anywhere in the repository across the whole phase — stricter than Phase 34.1's
own "exactly one" result; `kettleScalaLatestVersion` moved `3.8.4 → 3.9.0` (`kettleScalaLtsVersion`
byte-unchanged at `3.3.8`), `tasty-core` deliberately NOT bumped (written decision, real Maven Central
check). Arrow rung-3 real derive → real scalac 3.9.0 compile → real JVM execution: all three RUNGs PASS,
compiler version independently proven via the real resolved `scala3-compiler_3-3.9.0.jar` artifact, zero
`examples/` files edited. Every still-open v1.5 residual reachable this phase (`Wildcard`, `Sorter`,
`AppliedIntRepo`) re-measured against real scalac 3.9.0 and found IDENTICAL to its prior 3.8.4
measurement, zero diagnostic-wording drift — "Phase 35 found 0 residual(s) that reproduce only on Scala
3.9.0" (`unsupported-construct-triage.md`, `post-v1.4-candidates.md`). ROADMAP Phase 35's own stale SC5
`Handshake` example (already FIXED by Phase 34.1) corrected to `Sorter`'s still-open cyclic-reference gap.
**v1.4 Engine Hardening reaches 15/15 requirements Validated — the milestone is COMPLETE.***
