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

- [ ] **DATAOBJ-01**: A Kotlin `data object` (the zero-constructor-parameter singleton variant of `data
  class`, Kotlin 1.9+) derives successfully instead of aborting the WHOLE containing jar's derivation. Root
  cause: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:404`'s `require(!isData
  || primaryConstructorParams.isNotEmpty())` doesn't account for `kind == KDeclKind.OBJECT` — a `data object`
  legitimately has `isData=true` and zero constructor params. A bare `data object` and one nested inside a
  sealed hierarchy (matching http4k's own shape, e.g. a `sealed interface` with `data object` cases) both
  need a real fixture and test.
- [ ] **DATAOBJ-02**: A real regression test against real, unmodified `org.http4k:http4k-core:6.58.0.0`
  (Maven Central) — which contains real `data object` singletons (`BodyMode$Memory`,
  `GzipCompressionMode$Memory`) nested in sealed hierarchies — confirms the jar now derives cleanly
  end-to-end, not just that a synthetic fixture passes.

### Multi-File-Class Facade Merging

- [ ] **MULTIFILE-01**: Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is
  replicated by Kettle's metadata extraction: a type with BOTH a common-source declaration and a
  JVM-specific one merges into ONE Kettle-derived top-level declaration, not two conflicting `.class` facades
  claiming the same top-level Scala name (the current failure: `Toplevel definition X is defined in ... and
  also in ...`).
- [ ] **MULTIFILE-02**: A real regression test against real `org.jetbrains.kotlinx:kotlinx-datetime-jvm`
  confirms `LocalDate`, `LocalDateTime`, and `DayOfWeek` (all independently confirmed broken during v1.3) —
  and ideally kotlinx-datetime-jvm's public surface more broadly — compile and execute correctly through
  Kettle, not just that the ambiguous-import error is gone for one type.

### ByteArray Overload Resolution

- [ ] **BYTEARRAY-01**: A `kotlin.ByteArray`-typed parameter no longer produces an unresolvable
  `kotlin.type.ByteArray` reference in derived TASTY, and — critically — a broken reference on one overload
  no longer poisons Scala's overload resolution for the WHOLE method name (today, once one candidate is
  broken, EVERY overload becomes uncallable, and even subclassing to avoid the companion entirely fails).
- [ ] **BYTEARRAY-02**: A real regression test against real `com.squareup.okhttp3:okhttp-jvm`'s
  `RequestBody` companion (a dozen-plus overloaded `create(...)` factories, several taking `byte[]`)
  confirms every overload resolves and is callable, and that referencing the `RequestBody` type at all no
  longer fails.

### Abstract/Concrete Method Flags

- [ ] **ABSTRACT-01**: Concrete Kotlin methods with real default bodies, and `final` methods, are correctly
  marked non-abstract in derived TASTY — matching the real compiled bytecode (confirmed via `javap`), not
  forcing unnecessary reimplementation when a Scala subclass overrides only the methods it actually needs to.
- [ ] **ABSTRACT-02**: A real regression test confirms `okhttp3.RequestBody.contentLength()`/`.isDuplex()`/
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

- [ ] **EXAMPLE-01**: `examples/consumer-showcase/` is updated to use the REAL Kotlin libraries (http4k,
  kotlinx-datetime, OkHttp) instead of today's JDK workarounds, and runs successfully end-to-end on a real
  JVM — the milestone's own falsifiable proof that all five fixes hold together in a real, realistic
  consuming project, not just in isolated unit-fixture tests. This is v1.4's analogue of every prior
  milestone's own real-library acceptance bar (v1.0 Phase 8 Arrow, v1.2 Phase 24 Arrow + version-skew, v1.3's
  per-plugin Arrow validation).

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
| DATAOBJ-01 | Phase 31 | Pending |
| DATAOBJ-02 | Phase 31 | Pending |
| MULTIFILE-01 | Phase 33 | Pending |
| MULTIFILE-02 | Phase 33 | Pending |
| BYTEARRAY-01 | Phase 32 | Pending |
| BYTEARRAY-02 | Phase 32 | Pending |
| ABSTRACT-01 | Phase 32 | Pending |
| ABSTRACT-02 | Phase 32 | Pending |
| CORRUPT-01 | Phase 30 | Validated |
| CORRUPT-02 | Phase 30 | Validated |
| EXAMPLE-01 | Phase 34 | Pending |

**Coverage:**
- v1.4 requirements: 11 total
- Mapped to phases: 11/11 ✓
- Unmapped: 0
- Validated: 2/11 (CORRUPT-01, CORRUPT-02 — Phase 30, 2026-09-09)
- Pending: 9/11

---
*Requirements defined: 2026-09-09*
*Last updated: 2026-09-09 — Phase 30 closed: CORRUPT-01 / CORRUPT-02 ticked Validated, evidence `.planning/phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` (full engine gate green on both Scala matrix legs 3.8.4 + 3.3.8; only `kettle-tasty-emitter/src/main` changed)*
