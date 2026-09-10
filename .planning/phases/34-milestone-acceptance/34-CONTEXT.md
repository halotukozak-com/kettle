---
phase: 34
slug: milestone-acceptance
status: draft
created: 2026-09-10
---

# Phase 34 Context — Milestone Acceptance: Real-Library Consumer Showcase

## Phase Boundary

Ground truth: `examples/consumer-showcase/README.md` (current state) and this milestone's own five closed
engine-fix phases (30 CORRUPT, 31 DATAOBJ, 32 BYTEARRAY/ABSTRACT, 33 MULTIFILE). The example was originally
scoped for FOUR real Kotlin libraries (Arrow, kotlinx-datetime, http4k, OkHttp) but during v1.3, getting it
to actually run surfaced five real engine gaps, so only Arrow survived intact — the REST server and client
fell back to plain JDK APIs (`java.time`, `com.sun.net.httpserver.HttpServer`, `java.net.http.HttpClient`).
Every one of v1.4's five fixes targets a gap this exact example hit.

**What Phase 34 owes** — `ROADMAP.md`'s four success criteria, verbatim, do not re-derive:
1. `examples/consumer-showcase/`'s README and build no longer describe or require any JDK-equivalent
   workaround for `data object`, kotlinx-datetime multi-file classes, `ByteArray` overloads, or
   wrongly-abstract `RequestBody` methods.
2. The example project compiles with real scalac against the real, unmodified http4k-core, kotlinx-
   datetime-jvm, and okhttp-jvm jars, consumed via Kettle's consumer-side path — no Kettle step in any of
   the three libraries' own builds.
3. The example project executes successfully end-to-end on a real JVM, demonstrably exercising all four
   fixed constructs (a `data object` singleton, a multi-file-class type, a `ByteArray`-taking overload, and
   a previously-wrongly-abstract method) in real runtime code paths, not just at compile time.
4. The example runs green under the project's own automated gate (matching the acceptance-bar precedent —
   v1.0 Phase 8 Arrow, v1.2 Phase 24 Arrow, v1.3's per-plugin Arrow validation).

**Depends on Phases 30-33 (all four engine fixes must be in place first)** — satisfied: all four closed and
independently verified (30 CORRUPT-01/02, 31 DATAOBJ-01/02, 32 BYTEARRAY-01/02+ABSTRACT-01/02, 33
MULTIFILE-01/02). `REQUIREMENTS.md` shows `Validated: 10/13`.

**Unfrozen this phase**: none expected — `ROADMAP.md` is explicit that this phase only touches
`examples/consumer-showcase/` (an example project, not a Kettle module) and its own README/build. If it
uncovers a residual gap not already covered by Phases 30-33, that is a v1.5 candidate to route by name, NOT
folded in here (the milestone's "no speculative gap-hunting" rule, already exercised repeatedly this
milestone for the A1 family and Phase 33's two new findings).

**Known residual constraints this phase must navigate, not fix** (already routed to v1.5, all confirmed real
during Phases 30-33 — pick usage patterns in the example that avoid these specific known-broken paths;
document explicitly if avoided rather than silently steering around them):
- **The A1 family (`APPLIEDtpt`/162 tag confusion)** — blocks http4k's typed `Lens` API entirely
  (`org.http4k.lens.LensExtractor`/`LensInjector`/`BiDiLens`, refused not just crashing) and crashes on
  `okhttp3.MediaType` (any Scala subclass of `okhttp3.RequestBody` that reaches `contentType(): MediaType`).
  The example's http4k usage should avoid the typed-Lens API (use ordinary path/body parsing instead,
  mirroring how `Http4kConsumerProofTest`/`RequestBodyConsumerProofTest` already route around it); OkHttp
  `RequestBody` usage should avoid triggering `MediaType.tasty` loading if possible, or explicitly document
  the constraint if it can't be avoided (e.g. use `RequestBody.create(String, ByteArray)`-shaped calls that
  don't force a `contentType()` override in a NEW Scala subclass).
- **Phase 33's two new findings**: cross-facade top-level name collision (avoid referencing kotlinx-datetime
  members that resolve through `UtcOffset`, e.g. `offsetIn`/`offsetAt`, or cross-facade colliding names like
  `toLocalDateTime` called ambiguously — stick to `LocalDate`/`LocalDateTime`/`DayOfWeek`/`Month`/`LocalTime`
  member access patterns already proven in `KotlinxDatetimeConsumerProofTest`); the unexposed
  `OverloadMarker`/`$default` bridge (avoid kotlinx-datetime functions gated behind it, e.g.
  `TimeZoneKt.atStartOfDayIn`/`toInstant`/`localDateTimeToInstant` — use `TimeZone.of(...)` construction and
  simple `LocalDate`/`LocalDateTime` arithmetic instead, which Phase 33's own consumer proof already
  confirmed works).
- **Phase 33's `enumCaseValDef()` gap** (from Phase 31/32's routed findings) and Phase 32's `generic
  kotlin.Array<T>` gap — unlikely to surface given the example's planned usage shape, but keep in mind if
  a compile error appears in an unexpected place.

## Implementation Decisions

**Restore all three previously-JDK-workaround sections** (http4k REST server, kotlinx-datetime for the event
service's date/time handling, OkHttp for the REST client) to their originally-intended real libraries — the
README's own "What this found" section documents the ORIGINAL FOUR-library intent; this phase fulfills it,
modulo the known residual constraints above (which existed before and are unrelated to the five FIXED gaps).

**Each of the four fixed constructs must be demonstrably exercised at runtime**, not just present in a
dependency: a real `data object` (e.g. http4k's `BodyMode.Memory` or similar, from the real
`Http4kConsumerProofTest`-proven set), a real multi-file-class-derived type (kotlinx-datetime's
`LocalDate`/`LocalDateTime`/`DayOfWeek`, per Phase 33's own proof set), a `ByteArray`-taking overload (real
`okhttp3.RequestBody.create(...)`, per Phase 32's proven call shapes), and a previously-wrongly-abstract
method (e.g. `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()`, per Phase 32's fix) — each traceable
to the exact real-library shape already validated in `kettle-testkit`'s own consumer-proof tests
(`Http4kConsumerProofTest`, `KotlinxDatetimeConsumerProofTest`, `RequestBodyConsumerProofTest`,
`OkHttpConsumerProofTest`). Reuse those exact proven call shapes rather than re-discovering them from
scratch — they're the ground truth for "what compiles and runs" against these real jars today.

**README rewrite, not just build changes.** The "What this found" section (5 gaps, 4 now fixed) needs
updating to reflect the NEW state: which gaps are now fixed (with the fixing phase named), which residual
gaps remain and why they're being navigated around rather than hit (the A1 family + Phase 33's two new
findings, all already documented in `.planning/research/post-v1.4-candidates.md` and
`.planning/research/unsupported-construct-triage.md` — cite those, don't re-derive). This mirrors how
`arrow-showcase`'s own README treats its findings — disclosure-first, not silent.

**Where verification runs.** This is an sbt-based example (`kettle-sbt-plugin`, not `kettle-testkit`) —
follow `run.sh`'s existing three-step pattern (publish Kettle modules → publish sbt plugin → `sbt run`) as
the acceptance mechanism, matching v1.0 Phase 8 / v1.2 Phase 24's own precedent for this exact example
project. No new kettle-testkit consumer-proof test is needed here — the example project itself IS the proof.

**Gate scope**: this phase REVERTS to the full blanket both-legs gate (per ROADMAP.md — the dependency-
scoped gate's last scheduled use was Phase 33). No `src/main` changes are expected in ANY Kettle module this
phase (frozen — this phase only touches the example project), so the closing plan's gate is primarily a
final full-milestone regression confirmation, not a change-scoped one.

## Canonical References

- `examples/consumer-showcase/README.md` — current state, the "What this found" section to rewrite.
- `examples/arrow-showcase/README.md` — the disclosure-first README style precedent to mirror.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — proven http4k
  call shapes (data object handling, Wildcard routing avoidance).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — proven
  kotlinx-datetime call shapes (LocalDate/LocalDateTime/DayOfWeek/Month/LocalTime, TimeZone.of avoidance of
  OverloadMarker-gated members, offsetIn/offsetAt avoidance).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` — proven
  okhttp3.RequestBody.create(...) call shapes (ByteArray overloads, MediaType-first ordering).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` — proven broader
  OkHttp surface (WebSocketListener/Task/MemoryCache/OkHttpClient.Builder), Phase 30's own precedent.
- `.planning/research/post-v1.4-candidates.md` — Thread 2 (A1 family) and Thread 6 (Phase 33's two new
  findings) — cite by name in the rewritten README, don't re-derive.
- `.planning/research/unsupported-construct-triage.md` — same findings, internal tracking detail.
- `examples/consumer-showcase/run.sh`, `build.sbt`, `project/` — the existing build/run mechanism to extend,
  not replace.
