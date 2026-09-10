---
phase: 32
slug: requestbody-fidelity-bytearray-abstract
status: draft
created: 2026-09-10
---

# Phase 32 Context — RequestBody Fidelity: ByteArray Overloads & Abstract/Concrete Flags

## Phase Boundary

Ground truth: `project_kettle_engine_gaps_from_examples` memory and `examples/consumer-showcase/README.md`
§ "What this found" (findings #3/#4) — both document the SAME real, measured failures, found during v1.3
while building a real sbt project consuming real, unmodified `com.squareup.okhttp3:okhttp-jvm` via
`kettle-sbt-plugin`. Two independently-diagnosed bugs sharing the same real triggering library/class shape
(`okhttp3.RequestBody`'s overloaded `create(...)` factory cluster) — combined into one phase per the
milestone's own scoping decision.

**Finding #1 — BYTEARRAY-01/02**: a `kotlin.ByteArray`-typed parameter derives to an **unresolvable**
`kotlin.type.ByteArray` TASTY reference. Critically, once ONE overload candidate of a method name carries a
broken reference, **every overload of that same method name becomes uncallable from Scala** — not just the
broken one — and even subclassing to avoid the companion entirely fails. `RequestBody.create(...)` has a
dozen-plus overloads, several taking `ByteArray`; today referencing `RequestBody` at all is broken.

**Finding #2 — ABSTRACT-01/02**: concrete Kotlin methods with real default bodies, and `final` methods, are
**wrongly marked abstract** in derived TASTY — confirmed via `javap` against the real compiled bytecode.
`RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` (ordinary open, real default bodies) and
`.sha256()` (`final`) are all wrongly abstract in Kettle's derived TASTY, forcing a Scala subclass to
reimplement methods it never touched.

**Already-flagged starting point for ABSTRACT-01** (found incidentally during Phase 30 research, deliberately
untouched there, recorded in `30-GATE-EVIDENCE.md` § 7 and `STATE.md` Pending Todos): `Scala3TreePickler.kt`'s
`defDef` flags block (~`:539-544`) writes ONLY `EXTENSION` for a method — it never writes `ABSTRACT`/
`Deferred` for a method at all, regardless of whether the real Kotlin method is abstract, open-with-body, or
final. Research must confirm whether this is the WHOLE story (a single missing flag-write) or whether the
metadata/mapper layers also fail to carry the concrete/abstract/final fact through in the first place —
investigate the full path, don't assume the fix is a one-line flag write.

**What Phase 32 owes** — `ROADMAP.md`'s four success criteria, verbatim, do not re-derive:
1. A `kotlin.ByteArray`-typed parameter derives to a resolvable TASTY reference (not `kotlin.type.ByteArray`),
   confirmed by a real fixture method taking a `ByteArray` param compiling and executing on a real JVM.
2. A regression fixture with multiple overloads of the same method name, where one previously carried a
   broken `ByteArray` reference, confirms ALL overloads remain callable from Scala after the fix — via real
   scalac overload resolution and real JVM execution.
3. Concrete methods with real default bodies, and `final` methods, are emitted as non-abstract in derived
   TASTY, confirmed via bytecode inspection (`javap`-style) showing the flag matches the real compiled
   bytecode, plus a real Scala subclass compiling without being forced to reimplement them.
4. Real, unmodified `com.squareup.okhttp3:okhttp-jvm`'s `RequestBody` companion derives such that every
   overload resolves and is callable, and `contentLength()`/`isDuplex()`/`isOneShot()`/`sha256()` are
   confirmed non-abstract matching real `javap` output, via a real scalac compile + real JVM execution.

**Frozen boundary this phase**: `kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` are near-certain
(the ByteArray type-reference mapping and the abstract/concrete flag decision both plausibly live there).
`kettle-metadata-frontend/src/main` is IN SCOPE ONLY IF research shows the concrete/abstract/final fact (or
the `ByteArray` type identity) is missing/wrong at EXTRACTION time rather than mis-mapped downstream —
investigate first, don't pre-emptively touch it. `kettle-model/src/main` is unlikely to need a change (the
`KClassDecl`/`KFunctionDecl` shape should already be able to carry these facts) but confirm rather than
assume. **STILL frozen**: all 5 delivery-layer modules.

**Two independent bugs, ONE combined phase** (already locked in ROADMAP/STATE decisions): BYTEARRAY and
ABSTRACT are unrelated in mechanism but share the same real triggering shape — a Scala subclass consuming
`RequestBody` needs BOTH fixes together to be genuinely usable. Plan waves may still separate them internally
(mirroring Phase 30's investigation→fix→fix→close shape) — that's the planner's call.

## Implementation Decisions

**Investigation-first, no premature fix commitment.** Wave 0 = real ground-truth: (a) reproduce BOTH bugs
from scratch with a minimal fixture referencing real `okhttp-jvm`'s `RequestBody`, capturing the exact
`kotlin.type.ByteArray` unresolvable-reference error and the exact wrongly-abstract `javap` diff; (b) trace
where in the pipeline (`kettle-metadata-frontend` extraction → `kettle-mapper` type mapping → `kettle-tasty-
emitter` pickling) each bug actually originates — do not assume the emitter-only fix Phase 30's incidental
note suggested is the whole ABSTRACT-01 story; (c) for BYTEARRAY, determine WHY `kotlin.ByteArray` resolves
to an unrepresentable `kotlin.type.ByteArray` form today — is there an existing but wrong type-mapping
entry, or a missing one? — and why a broken overload poisons EVERY sibling overload (a Scala/dotty overload-
resolution mechanics question as much as a Kettle-emission one — confirm with real scalac experimentation
whether the fix is purely "make the reference resolvable" or something about how overloads are grouped).

**Regression fixture shape.** BOTH a synthetic/minimal fixture (bare `ByteArray` param overload cluster;
bare concrete/open/final methods) AND the real `com.squareup.okhttp3:okhttp-jvm` end-to-end re-run
(BYTEARRAY-02/ABSTRACT-02) — mirroring Phase 30/31's own "synthetic + real triggering library" pairing. Do
not substitute one for the other.

**Where tests run.** Reuse `kettle-testkit`'s established consumer-proof pattern (`OkHttpConsumerProofTest`
already exists from Phase 30, covering `WebSocketListener`/`Task`/`MemoryCache`/`OkHttpClient.Builder` — this
phase likely EXTENDS it or adds a sibling test targeting `RequestBody` specifically, reusing the existing
`okhttpProbe` Gradle configuration verbatim rather than adding a new one). Confirm with research whether
extending `OkHttpConsumerProofTest` or adding `RequestBodyConsumerProofTest` is cleaner — likely the latter,
to keep Phase 30's own regression-guard file untouched (its own frozen-since-close status matters for
attribution).

**Dependency-scoped gate applies to this phase's closing plan** (user decision 2026-09-09, recorded in
PROJECT.md/ROADMAP.md § Constraints): the closing gate runs `:test` only for modules this phase's `src/main`
changes touch + their build-graph reverse-dependencies + `kettle-testkit`; a module the frozen-boundary proof
shows byte-unchanged AND with no changed dependency may be skipped. Scalac-version-sensitive suites (real
Scala-oracle / consumer-proof tests) still run both legs; pure Kettle-output unit suites run once. Document
exactly what ran/was skipped and why in `32-GATE-EVIDENCE.md`.

## Canonical References

- `project_kettle_engine_gaps_from_examples` (Claude's own memory) — findings #3/#4, the original diagnosis.
- `examples/consumer-showcase/README.md` § "What this found" — findings #3/#4 documented for a general
  audience; cross-reference for how this relates to findings #1/#2/#5 (Phases 31/33/30's own scope).
- `.planning/ROADMAP.md` § "Phase 32" — the 4 success criteria verbatim + v1.4 cross-cutting rules
  (frozen-boundary handling, sequential builds, closing-plan-only requirement ticks, the new
  dependency-scoped-gate rule).
- `.planning/REQUIREMENTS.md` — BYTEARRAY-01/02 + ABSTRACT-01/02 exact wording.
- `.planning/phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` § 7 and
  `.planning/STATE.md`'s Pending Todos — the incidental `Scala3TreePickler.kt:539-544` `defDef` flags-block
  finding from Phase 30 research (a starting point for ABSTRACT-01, not a complete diagnosis).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `defDef`'s flags
  block; `pickleClass()`'s own ABSTRACT-writing for class roots (already correct, contrast case).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — where `kotlin.ByteArray` would be
  (or should be) special-cased; confirm current handling by reading, not assuming (a repo-wide grep for
  `ByteArray` in `kettle-mapper/src/main` currently returns nothing — meaning it falls through to whatever
  the DEFAULT type-reference path does, which is presumably the bug).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` +
  `okhttpProbe` wiring in `kettle-testkit/build.gradle.kts` (Phase 30) — reusable real-okhttp-jvm harness
  pattern; this phase's own regression test should reuse the `okhttpProbe` config, not duplicate it.

## Specific Ideas

- Start the ByteArray investigation with a real `javap -v` / TASTY dump comparing a `kotlin.ByteArray`
  parameter's derived type reference against a native Scala `Array[Byte]` reference — establish the correct
  TARGET shape before touching the mapper.
- For the overload-poisoning mechanism specifically: write a MINIMAL two-overload Scala 3 fixture by hand
  (one broken reference, one clean) and confirm with real scalac whether Scala's own overload resolution
  genuinely refuses the WHOLE name when one candidate's signature is unreadable, or whether Kettle's own
  emission is doing something extra (e.g. refusing/dropping the whole overload GROUP rather than just the
  broken member) — this determines whether the fix is purely "resolve ByteArray correctly" or ALSO "don't
  let one broken overload take its siblings down with it."
- For ABSTRACT-01: check whether `kettle-metadata-frontend`'s extraction even captures Kotlin's
  `ACC_ABSTRACT`/method-body-presence facts per-method today, or whether that fact is already captured in
  `KFunctionDecl` and simply never read by the emitter's `defDef` flags block.

## Deferred Ideas (OUT OF SCOPE)

- MULTIFILE-01/02 (Phase 33), EXAMPLE-01 (Phase 34), SCALA39-01/02 (Phase 35) — not this phase.
- The A1 `APPLIEDtpt`/162 generics family (Phase 30 `Handshake`, Phase 31 `Lens`+`Wildcard`) — a v1.5
  candidate, already tracked in `.planning/research/post-v1.4-candidates.md` and
  `unsupported-construct-triage.md`; unrelated to ByteArray/abstract-flags unless research finds a genuine
  shared root cause (check, do not assume — but do not fold a fix in here regardless).
- `examples/consumer-showcase/` reverting to real okhttp-jvm — Phase 34's closing-acceptance concern.
- Any delivery-layer change — out of v1.4's whole scope.
