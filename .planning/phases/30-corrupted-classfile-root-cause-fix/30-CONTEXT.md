---
phase: 30
slug: corrupted-classfile-root-cause-fix
status: draft
created: 2026-09-09
---

# Phase 30 Context — Corrupted Classfile — Root-Cause & Fix

## Phase Boundary

Ground truth: `project_kettle_engine_gaps_from_examples` memory (finding #5, this project's own tracking
pointer) and `examples/consumer-showcase/README.md`'s own "What this found" section (finding #5) — both
document the SAME real, measured failure, found this milestone's own precursor session while building a real
sbt project consuming real, unmodified `com.squareup.okhttp3:okhttp-jvm` via `kettle-sbt-plugin`.

**The exact measured symptom** (verbatim from the real scalac error, not paraphrased):
```
error while loading WebSocketListener,
  class file okhttp3/WebSocketListener.class is broken (version 52.0),
  reading aborted with class java.lang.ArrayIndexOutOfBoundsException:
  Index 499 out of bounds for length 499
```
Triggered merely by referencing `okhttp3.OkHttpClient` (via `OkHttpClient.Builder`, which transitively
touches `WebSocketListener`) — no explicit use of `WebSocketListener` itself is needed. This is a **scalac
classfile-reader crash**, not a Kettle-level exception — genuine bytecode corruption in Kettle's own derived
jar, not merely a wrong-but-loadable TASTY representation (contrast with Phase 31/32/33's findings, which are
all TASTY-representation gaps that load fine but typecheck/resolve incorrectly).

**What Phase 30 actually owes**, per `ROADMAP.md`'s four success criteria (verbatim, do not re-derive):
1. A written root-cause diagnosis — WHICH byte-level classfile-assembly step in the derived-jar assembler
   produces the corrupted classfile — backed by real measured evidence (e.g. `javap`/binary diff of the
   classfile before and after the corrupting step), never speculation.
2. A regression-test fixture matching the triggering real bytecode shape derives to a well-formed classfile,
   confirmed by loading it with a real classfile reader (scalac's own, or equivalent) with no crash.
3. Real, unmodified `com.squareup.okhttp3:okhttp-jvm` — specifically `OkHttpClient`/`OkHttpClient.Builder`/
   `WebSocketListener` — derives via Kettle with no classfile-reader crash, confirmed by a real scalac
   compile that successfully loads the derived jar.
4. The root-cause explanation states explicitly whether the same class of corruption reproduces in any OTHER
   derived classfile in the same jar, or is confirmed isolated to this one construct — documented either way.

**FROZEN BOUNDARY LIFTED THIS PHASE** (first time since v1.2 Phase 22) for exactly the modules where
investigation locates the bug — `kettle-model/src/main`, `kettle-mapper/src/main`,
`kettle-tasty-emitter/src/main`, `kettle-metadata-frontend/src/main`. Do NOT assume which one(s) the fix
lands in before investigating — the corruption could originate in the runtime-backing pass
(`kettle-consumer`), the metadata extraction (`kettle-metadata-frontend`), or the TASTY emitter's
classfile-patching step (`kettle-tasty-emitter`) — investigate first, then edit only what the evidence points
to. **STILL frozen**: every delivery-layer module (`kettle-consumer`'s own CLI contract, `kettle-gradle-
plugin`, `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`) — v1.4 is exclusively
engine-correctness work, no delivery-layer changes are in scope, per `ROADMAP.md`'s own v1.4 cross-cutting
rules.

**Why this phase runs FIRST among the five v1.4 fixes** (locked in `REQUIREMENTS.md`'s own CORRUPT-01 text
and `ROADMAP.md`'s phase ordering, not re-litigated here): this is the most severe of the five findings —
real bytecode corruption, not just a representation gap — and understanding its root cause may inform how
the other four fixes (Phases 31-33) are implemented, since all five touch the same derived-jar-assembly
machinery.

## Implementation Decisions

**Investigation-first, no premature fix commitment.** This phase's own first plan (wave 0, no requirement ID)
should be a real ground-truth investigation: reproduce the crash from scratch in this repo (a minimal sbt or
Gradle consumer referencing real `okhttp-jvm`'s `OkHttpClient`), then use `javap -v` / a raw hex/byte dump on
BOTH the original `WebSocketListener.class` (inside the unmodified okhttp jar) and Kettle's derived one, diff
them, and trace which pass in the derivation pipeline (`kettle-consumer`'s `DerivedJarAssembler` calling into
`kettle-metadata-frontend`'s extraction and `kettle-tasty-emitter`'s runtime-backing/TASTY-attribution
passes) actually introduces the divergence. Only after the diff pinpoints the exact step should a fix be
designed — matching this project's own "ground-truth plan before implementation" convention (v1.1 Phase 11,
v1.2 Phase 19, v1.3 Phase 26 all led with a measurement-only plan before any fix commitment).

**Regression fixture shape.** The regression test needs BOTH a synthetic/minimal fixture reproducing
whatever byte-level shape actually triggers the corruption (once known) AND the real
`com.squareup.okhttp3:okhttp-jvm` end-to-end re-run (CORRUPT-02) — mirroring this project's own established
"synthetic fixture + real triggering library" pairing (e.g. Phase 27/28's `TOOL_LEAK_DENYLIST` fixture +
real Arrow validation). Do not substitute one for the other.

**Where the investigation runs.** Reuse `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`'s
existing harness conventions (`ExternalLauncher`, `LocalMavenRepoFixture`, real-jar-fixture patterns) if the
investigation needs a real subprocess build to reproduce the crash — same as every v1.3 investigation phase.
If the crash reproduces purely via the existing Gradle-based `kettle-consumer`/`ConsumerMain` JVM-level tests
(no new build tool needed), prefer that — this phase does NOT need a new build-tool harness, it's an engine
bug, not a delivery-layer concern.

**Scope of "OTHER derived classfiles" (SC4).** A real sweep across the WHOLE derived `okhttp-jvm` jar (not
just `WebSocketListener`) — e.g. iterate every derived `.class` entry through the same classfile-reader
validation used to detect this corruption, or javap every entry — to answer SC4 with real evidence, not an
assumption based on one class alone.

## Canonical References

- `project_kettle_engine_gaps_from_examples` (Claude's own memory) — finding #5, the original diagnosis,
  including the exact triggering condition (`OkHttpClient.Builder` reference, not a direct
  `WebSocketListener` reference) and the confirmed-isolated-to-this-one-class scope at discovery time
  (informal, not yet formally re-verified against SC4's bar).
- `examples/consumer-showcase/README.md` § "What this found", finding #5 — the same finding, documented for
  a general audience; also documents findings #3/#4 (Phase 32's own scope) and #1/#2 (Phase 31/33's scope),
  useful cross-reference for understanding how all five findings relate to the SAME `okhttp-jvm`/`http4k-
  core`/`kotlinx-datetime-jvm` real-library exploration.
- `.planning/ROADMAP.md` § "Phase 30" — the four success criteria, verbatim, and the milestone's own
  cross-cutting rules (frozen-boundary handling, sequential builds, closing-plan-only requirement ticks).
- `.planning/REQUIREMENTS.md` — CORRUPT-01/CORRUPT-02's exact wording.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (or wherever the actual
  derivation pipeline lives — confirm the real path before citing it in RESEARCH.md; do not assume this
  exact file/path without checking, since v1.3's frozen boundary meant no one has touched this pipeline
  recently and its exact shape should be re-confirmed by reading, not remembered).

## Specific Ideas

- Start the investigation with `javap -v -p` (verbose, private members included) on both the original and
  derived `WebSocketListener.class`, plus a raw byte-level diff (`xxd`/`hexdump` or a small Kotlin/Scala
  script comparing byte arrays) — the exact `ArrayIndexOutOfBoundsException: Index 499 out of bounds for
  length 499` suggests a length-prefixed structure (a constant-pool entry, an attribute, a descriptor string)
  is truncated or mis-sized somewhere in whatever pass rewrites/patches the classfile.
- `WebSocketListener` in real OkHttp is an abstract class with `open`/default-bodied methods (similar in
  shape to `RequestBody`, Phase 32's own subject) — worth checking whether the corruption is somehow related
  to Phase 32's "wrongly-abstract flags" finding (a shared root cause in how default/open method bodies are
  patched), though they were measured as textually distinct failures (a scalac classfile-reader crash vs. a
  wrong-but-loadable TASTY flag) — do not assume they share a root cause, but do check.

## Deferred Ideas (OUT OF SCOPE)

- Fixing DATAOBJ-01/02, MULTIFILE-01/02, BYTEARRAY-01/02, ABSTRACT-01/02 — Phases 31/33/32 respectively, not
  this phase's concern (even though ABSTRACT-01's "wrongly-abstract flags" finding shares a triggering class,
  `RequestBody`, with a similar shape to `WebSocketListener` — see Specific Ideas above for the one
  legitimate cross-check, but the FIX itself belongs to Phase 32).
- `examples/consumer-showcase/` itself reverting to real OkHttp — Phase 34's own closing-acceptance concern,
  not this phase's.
- Any delivery-layer change (Gradle/sbt/Mill plugin code) — out of v1.4's whole scope, not just this phase's.
- `kettle-runtime` (coroutine interop helpers) — a v1.5+ candidate per `PROJECT.md`'s own note, unrelated to
  this phase.
