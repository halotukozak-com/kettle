---
phase: 33
slug: multifile-class-facade-merging
status: draft
created: 2026-09-10
---

# Phase 33 Context — Multi-File-Class Facade Merging

## Phase Boundary

Ground truth: `project_kettle_engine_gaps_from_examples` memory (finding #2) and
`examples/consumer-showcase/README.md` § "What this found" — both document the SAME real, measured failure,
found during v1.3 while building a real sbt project consuming real, unmodified
`org.jetbrains.kotlinx:kotlinx-datetime-jvm` via `kettle-sbt-plugin`.

**The bug**: every kotlinx-datetime-jvm type that has both a common-source declaration and a JVM-specific one
(`LocalDate`, `LocalDateTime`, `DayOfWeek`, likely more) derives into TWO physically separate `.class` facades
in the same jar (e.g. `kotlinx/datetime/LocalDateTime$package.class` AND
`kotlinx/datetime/LocalDateTimeJvm$package.class`), both claiming the SAME top-level Scala name. Real Kotlin
merges these into one facade at compile time via `@JvmMultifileClass`/`@JvmName`; Kettle's per-classfile
metadata extraction sees them as two independent declarations, producing:
`Toplevel definition X is defined in ... and also in ...`. Net effect: kotlinx-datetime-jvm cannot be used
through Kettle at all today, for almost any of its public types. Verified twice during v1.3 (dropping
`DayOfWeek`, then `LocalDateTime`, from the example — same failure shape both times).

**Why this is the last of the four independent v1.4 engine fixes** (ROADMAP.md's own ordering rationale,
already locked): MULTIFILE is architecturally the most involved — a genuinely NEW extraction capability
(recognizing and merging classfiles sharing a JVM facade name before handoff to the mapper/emitter), not a
validation-check relaxation or a missing type-mapping row like Phases 30-32's fixes. It is also the SECOND
and LAST phase covered by the dependency-scoped closing-gate rule (PROJECT.md/ROADMAP.md Constraints,
"Phases 32-33" — Phase 34 reverts to the full blanket both-legs gate).

**What Phase 33 owes** — `ROADMAP.md`'s four success criteria, verbatim, do not re-derive:
1. A written ground-truth analysis of the real multi-file-class bytecode/metadata shape (how
   `@JvmMultifileClass`/`@JvmName` actually appear in compiled `.class` files + `@Metadata`, measured via a
   real ASM/metadata dump against kotlinx-datetime-jvm) precedes any extraction-front-end code change.
2. A synthetic fixture with a type declared across two classfiles (a common-source declaration and a
   JVM-specific one, sharing the same `@JvmName`) derives into exactly ONE top-level Kettle declaration,
   confirmed by a real scalac compile with no "Toplevel definition X is defined in ... and also in ..." error.
3. Real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm` derives `LocalDate`, `LocalDateTime`, and
   `DayOfWeek` (all three independently confirmed broken during v1.3) without the ambiguous-import error, each
   real-scalac-compiled and real-JVM-executed, exercising at least one member from both the merged common and
   JVM-specific halves.
4. kotlinx-datetime-jvm's public surface is spot-checked more broadly than just the three named types, real
   scalac-compiled and real-JVM-executed, not just the minimum three-type bar.

**Frozen boundary this phase**: `kettle-metadata-frontend/src/main` is the primary expected surface — the
extraction front-end (`MetadataClassExtractor.kt`, `MetadataModuleExtractor.kt`, `AsmClassFacts.kt`,
`ClasspathIndex.kt` are the current files there) is what sees classfiles one at a time today and must instead
recognize `@JvmMultifileClass`/`@JvmName` grouping and merge before emitting a single logical declaration.
`kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main` are plausibly UNCHANGED
this phase (research must confirm — if the merge happens entirely at extraction time, downstream stages never
see the duplicate) but stay unfrozen from v1.4's own lift, so a genuine need there is in-scope, not a
surprise violation. **STILL frozen**: all 5 delivery-layer modules.

**Two-classfile shape to reproduce, not assume**: research must capture the REAL bytecode/metadata shape
(class-level `@Metadata` `xi`/multifile-class facade markers, `@JvmMultifileClass`/`@JvmName` annotation
presence, and how `kotlinx-datetime-jvm` itself lays out `LocalDateTime$package.class` vs
`LocalDateTimeJvm$package.class` — real names may differ from the illustrative example above, confirm via a
real ASM dump against the real jar) before committing to a merge strategy.

## Implementation Decisions

**Ground-truth-first, no premature fix commitment** — SC1 make this explicit as a phase gate, not just a
convention: the ground-truth analysis document must exist and be read before any extraction-front-end code
changes, mirroring Phase 30-32's own "investigation wave before fix wave" shape.

**Regression fixture shape.** BOTH a synthetic/minimal fixture (two classfiles sharing a JVM facade name,
built as a targeted regression) AND the real `org.jetbrains.kotlinx:kotlinx-datetime-jvm` end-to-end re-run
(MULTIFILE-02) — mirroring Phases 30-32's own "synthetic + real triggering library" pairing. Do not
substitute one for the other.

**Where tests run.** Follow the established `kettle-testkit` consumer-proof pattern
(`OkHttpConsumerProofTest`, `RequestBodyConsumerProofTest`, `Http4kConsumerProofTest` are the existing
siblings) — likely a new `KotlinxDatetimeConsumerProofTest` targeting kotlinx-datetime-jvm specifically, kept
separate from the existing consumer-proof files so their own frozen-since-close status is undisturbed.

**Dependency-scoped gate applies to this phase's closing plan** (user decision 2026-09-09, recorded in
PROJECT.md/ROADMAP.md § Constraints; this is the rule's SECOND and LAST scheduled use): the closing gate runs
`:test` only for modules this phase's `src/main` changes touch + their build-graph reverse-dependencies +
`kettle-testkit`; a module the frozen-boundary proof shows byte-unchanged AND with no changed dependency may
be skipped. Scalac-version-sensitive suites (real Scala-oracle / consumer-proof tests) still run both legs;
pure Kettle-output unit suites run once. Document exactly what ran/was skipped and why in
`33-GATE-EVIDENCE.md`, MEASURED via `grep -c scalaOracle` per module, not assumed.

**No speculative gap-hunting.** If exploring kotlinx-datetime-jvm's broader public surface (SC4) turns up an
UNRELATED gap (not a multi-file-class merge symptom), record and route it forward by name (mirroring the A1
family's handling across Phases 30-32) — do not fold a fix for it into this phase's scope.

## Canonical References

- `project_kettle_engine_gaps_from_examples` (Claude's own memory) — finding #2, the original diagnosis.
- `examples/consumer-showcase/README.md` § "What this found" — same finding, public-facing detail.
- `.planning/research/post-v1.4-candidates.md` — Thread 4 area context (kotlinx interop) if relevant framing
  carries over; MULTIFILE itself is in-scope for v1.4, not deferred.
- Phase 30/31/32's own CONTEXT.md/RESEARCH.md/GATE-EVIDENCE.md files — established pattern for ground-truth
  investigation, synthetic+real fixture pairing, and dependency-scoped gate evidence documentation.
