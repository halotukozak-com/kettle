# Phase 24: Arrow Plain-Jar Validation + v0.2 Fidelity Reach - Context

**Gathered:** 2026-09-06
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). This is the v0.3
> milestone's falsifiable acceptance gate — compiler/build-tool engineering, no user-facing vision
> question. It mirrors v0.1 Phase 8 and v0.2 Phase 18 (each milestone's own real-world gate).

<domain>
## Phase Boundary

The final v0.3 phase. Three requirements, all closing here:

1. **CVALID-01** — Arrow, consumed as its **own real published jars** (`io.arrow-kt:arrow-core` from
   Maven Central, Arrow's build grep-asserted free of `dev.kettle`), produces a derived jar against
   which a real Scala 3 consumer compiles `-Werror` and executes on BOTH matrix legs, with a
   `-Ycheck` pass on the generated TASTY on at least one leg. The milestone's falsifiable bar.
2. **CVALID-02** — a version-skew slice: the same fixture library published by at least two
   different kotlinc majors, consumed correctly OR cleanly skipped-with-diagnostic on both legs,
   plus a `-Ycheck` pass.
3. **CPARITY-06** — the v0.2 fidelity surface (nullable types, operators, delegated properties,
   companion factories, default arguments, `typealias`, interface delegation, inner classes,
   `@JvmInline value class` / unsigned primitives, generic-constructor inference) layered onto the
   consumer path **additively as reach allows**. Anything not reached stays a located
   skip-with-warning + Java-interop fallback, never a silent gap. **"Refuse more, ship less" is a
   pre-blessed acceptable milestone close** (explicit v0.2 precedent).

Plus success criterion 4 (not its own ID): the full downstream test gate + the differential
equivalence suite green on both legs; `REQUIREMENTS.md` traceability and `FEATURE-PARITY.md` /
`FEATURE-PARITY`-equivalent reflect the final shipped/deferred status of every v0.3 requirement.

**After this phase:** the v0.3 milestone lifecycle — `/gsd:audit-milestone` →
`/gsd:complete-milestone v0.3` → `/gsd:cleanup` — then `/gsd:new-milestone` for v0.4 (per the
standing instruction to continue across milestone boundaries).
</domain>

<decisions>
## Implementation Decisions

### The Arrow gate (CVALID-01)
- **Real published `io.arrow-kt:arrow-core`, resolved from Maven Central**, NOT the vendored source
  subset the current `examples/arrow-showcase/kotlin-lib` compiles locally. The exact version and
  its transitive shape (does it pull `arrow-annotations` / `arrow-atomic`; is the jar an MRJAR; is
  it signed; is it a plain JVM jar or a `-jvm` variant of a multiplatform module) is a **research
  question** — measure against the real artifact before planning the fixture.
- The consumer exercises at minimum `Either` / `Option` / `Ior`, extension functions, and
  generics-with-variance (criterion 1's named surface). The existing
  `examples/arrow-showcase/scala-consumer/Main.scala` is the starting point for the consumer program
  — re-pointed at the derived jar via the `dev.kettle.consumer` Gradle plugin (Phase 23) rather than
  the vendored-lib path.
- **`-Ycheck` on the generated TASTY**: `ConsumerJarOracle.run` already takes
  `options: List<String> = listOf("-Werror")` — pass `listOf("-Werror", "-Ycheck:all")` (confirm
  the exact flag spelling for both 3.3.8 and 3.8.4 in research; `-Ycheck:all` is the long-standing
  dotty form). At least one leg per criterion 1 and 2.
- **kotlin-stdlib on the consumer classpath — the first real exercise of this** (flagged as an open
  item since Phase 23's C4). Arrow's runtime classpath pulls `org.jetbrains.kotlin:kotlin-stdlib`,
  which HAS `@Metadata` and IS an MRJAR. **Decision: the transform must NOT derive kotlin-stdlib** —
  a Scala 3 consumer never consumes Kotlin stdlib types as native Scala, stdlib is huge, and it is a
  large MRJAR. The mechanism (an explicit skip for `org.jetbrains.kotlin:kotlin-stdlib*` /
  `kotlin-reflect` / `kotlin-stdlib-jdk*` coordinates in `KettleDerivedJarTransform`, or — cleaner —
  transform only the artifacts the consumer configuration *directly* declares, not transitive
  runtime libraries) is a **research/planning decision**. Whichever mechanism: kotlin-stdlib passes
  through unchanged and is on the consumer's runtime classpath for `Intrinsics` etc.

### Version-skew slice (CVALID-02)
- "At least two different kotlinc majors." **Preferred: at least one genuinely different real
  kotlinc** (e.g. a 1.9.x-built fixture jar alongside the pinned-2.4.0 one) if a second kotlinc is
  obtainable in the build environment. **Fallback: the synthetic `-Xmetadata-version` /
  metadata-version-patch technique Phase 19 established** (`MetadataVersionGroundTruthTest`,
  permanent) to simulate the skew — documented explicitly as synthetic if a real second kotlinc
  isn't available, not silently substituted. Research decides which is feasible here.
- The skew fixture is a SMALL library (not Arrow) — its own construct surface just needs to be
  broad enough that a metadata-shape difference between the two kotlinc majors would actually
  surface. Reuse an existing fixture shape (`coreFixture` / `dataEnumSealedFixture`) if it serves.
- "Consumed correctly OR cleanly skipped-with-diagnostic" — either outcome ticks CVALID-02, as long
  as the skip is located and carries a Java-interop fallback (never a silent gap).

### v0.2 fidelity reach (CPARITY-06) — "refuse more, ship less" pre-blessed
- **Attempt, in rough reach order** (each: a small plain-kotlinc fixture through the real consumer
  pipeline, rung-3 both legs where it works, a located skip-with-warning where it doesn't):
  nullable types / nullable-primitive boxing; operators (class-member — extension operators already
  shipped in Phase 22); delegated & mutable properties; companion factory methods; default
  arguments (`copy()` / non-trailing / constructor); `typealias`; interface delegation; inner
  classes; `@JvmInline value class` + unsigned primitives; generic-constructor inference.
- **The `MetadataTypeMapper.classifierRef` nested-class-name (dot-vs-`$`) gap** — carried forward
  unexercised since Phase 20 — **will surface here** if any fidelity-reach fixture (inner classes,
  typealias to a nested type) or the Arrow surface references a nested classifier through the
  mapper's own resolve path. **This phase must either close that gap (apply the same
  `toAsmInternalName()` normalization `MetadataClassExtractor` already uses, at
  `MetadataTypeMapper.classifierRef`'s resolve call site — a `kettle-metadata-frontend` change,
  NOT a pickler-boundary change) or explicitly defer it with a located diagnostic.** Prefer closing
  it — it's a small, well-understood normalization and `MetadataClassExtractor` already proves the
  fix shape.
- **EXTRACT-02's `PermittedSubclasses` partial** (captured-but-unconsumed since Phase 20) — Arrow's
  `Option`/`Either`/`Ior` are real Kotlin `sealed` classes with real JVM `PermittedSubclasses`
  attributes. If the derived-jar assembly needs that attribute consumed/patched for the sealed
  hierarchy to typecheck on the consumer side (as v0.1's FIDELITY-12 needed on the plugin path —
  see the `arrow-showcase` build script's `None$`/`Some$` note), **close it here**; otherwise
  document it as still-deferred with the reason.
- Constructs that don't clear the rung-3 bar in the reach budget: located skip-with-warning +
  Java-interop fallback, recorded in the gate evidence and the parity doc. Not a phase failure.

### Production-code boundary
- `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` `src/main` stay **byte-unchanged** —
  same as Phase 23, **no pre-blessed exception this phase**. Anything that looks like it needs a
  mapper/pickler change is a signal the metadata front-end isn't populating `kettle-model`
  faithfully — fix the front-end (`kettle-metadata-frontend/src/main`), which IS in scope, as are
  `kettle-consumer/src/main` and `kettle-gradle-plugin/src/main` (e.g. the stdlib-skip mechanism).
- `kettle-compiler-plugin/src/main` (the IR oracle) may be touched ONLY if the differential
  equivalence suite finds a genuine pre-existing bug in the oracle itself (as happened in Phases
  20-21) — with that finding named.

### The falsifiable framing
- This is a GATE. If Arrow-core as a real published jar genuinely cannot be consumed on both legs
  even after reasonable front-end fixes, that is a **milestone finding** to surface — not something
  to paper over. The "refuse more, ship less" latitude applies to the *v0.2 fidelity reach*
  (CPARITY-06) and to *individual skew outcomes* (CVALID-02), NOT to CVALID-01's core
  `Either`/`Option`/`Ior` surface — that must actually compile `-Werror` and execute, or the
  milestone doesn't close clean.

### Bookkeeping discipline (tracked past bug — every phase has hit it)
- Phase 24 requirement IDs: CVALID-01, CVALID-02, CPARITY-06. Non-closing plans carry
  `requirements: []`; only the designated closing plan ticks all three, only after all four ROADMAP
  success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call.
- Sequential plan execution (concurrent-Gradle-build hazard); doubly so where nested `GradleRunner`
  builds are involved (the Arrow acceptance path via the Phase 23 plugin).
- Both matrix legs for every rung-3 measurement; `-Ycheck` on at least one.

### Claude's Discretion
- Plan decomposition (how many plans; how the Arrow gate, the skew slice, the fidelity-reach
  fixtures, and the classifier-gap fix are grouped and ordered).
- The exact fidelity-reach budget — how many v0.2 constructs to attempt before calling "refuse
  more, ship less" on the remainder.
- Whether the Arrow consumer runs through the real `dev.kettle.consumer` Gradle plugin (Phase 23)
  end-to-end, or through `ConsumerJarOracle` + a headless `DerivedJarAssembler` call (faster,
  already both-legs-wired), or both. Recommend: at least the headless rung-3 path for every
  construct, plus one full Gradle-plugin end-to-end Arrow run for CVALID-01's "as a dependency"
  wording.
- Exact fixture source beyond the shapes above.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The load-bearing specs
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — §1 (derived-jar
  mechanism), §2 (metadata-version-skew policy — the basis for CVALID-02's skew handling), §4/§5
  (the field-by-field and source-of-truth audits).
- `.planning/research/PITFALLS.md` — Pitfall 3 (signed/MRJAR/classpath-order — Arrow-core may be an
  MRJAR; kotlin-stdlib definitely is), and the "skip signed-jar/MRJAR handling" and "deliver as
  `scalac -Xplugin`" decision-table rows.
- `.planning/STATE.md` §"Phase 23 close" and §"Phase 22 close" — the two carried-forward partials
  (`PermittedSubclasses`, `classifierRef` dot-vs-`$`) that this phase must resolve or explicitly
  defer, and the milestone-wide production-code boundary.

### Requirements + roadmap
- `.planning/REQUIREMENTS.md` — CVALID-01, CVALID-02, CPARITY-06 (full text + acceptance bar) and
  the traceability table (this phase flips the last 3 rows).
- `.planning/ROADMAP.md` §"Phase 24" — goal + 4 success criteria; the v0.3 cross-cutting rules
  block (incl. the now-two pre-blessed pickler-boundary exceptions and "refuse more, ship less"
  pre-blessed for CPARITY-06).

### Kettle source this phase exercises / extends / mirrors
- `examples/arrow-showcase/kotlin-lib/build.gradle.kts` + `scala-consumer/Main.scala` — the v0.1
  plugin-path Arrow showcase (vendored source). Phase 24's consumer-path Arrow gate is its
  published-jar sibling. The build script's `None$`/`Some$` `PermittedSubclasses` note (FIDELITY-12)
  is directly relevant to whether EXTRACT-02 must close here.
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` — `run(options=...)` /
  `assertRoundTrips(...)`, the rung-3 harness; `-Ycheck:all` goes through `options`.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` — the
  `classifierRef` resolve call site with the residual dot-vs-`$` gap (see its own KDoc).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — the
  `toAsmInternalName()` normalization already applied at ITS resolve call sites (the fix shape to
  mirror), and the fully-general `isInner` handling implemented in Phase 20 but never fixture-tested.
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` —
  where a kotlin-stdlib skip mechanism lands (Phase 23's `@Metadata`-marker pass-through is the
  starting point).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt` +
  `DataEnumSealedDifferentialTest.kt` — the differential suite that must stay green (success
  criterion 4); extend for any new fidelity-reach construct.
- `.planning/phases/19-consumer-side-feasibility-spike/*ARROW-PIN.md` /
  `kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` — the pinned Arrow subset
  provenance; cross-check the real published jar's surface against it.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `ConsumerJarOracle` + the real `kettle-consumer` `DerivedJarAssembler` (Phases 20-22) — every
  rung-3 fixture calls them the same way `DataEnumSealedProofTest` / `MirrorFormalValidationTest`
  do.
- The `dev.kettle.consumer` Gradle plugin + `KettleConsumerSampleProject` + `ConsumerTransformAcceptanceTest`
  (Phase 23) — the end-to-end "Arrow as a real Gradle dependency" path.
- The differential-equivalence harness (`KettleCompilation.compile()` both paths, diff `KModule`) —
  extend per new construct.
- Phase 19's `-Xmetadata-version` / metadata-version-patch technique (`MetadataVersionGroundTruthTest`,
  permanent) — the CVALID-02 skew-simulation fallback.
- The vendored Arrow subset + `ARROW-PIN.md` — the reference surface to validate the real jar against.

### Established Patterns
- "Measured, not assumed" — the real `arrow-core` jar shape, the second-kotlinc availability, and
  the `-Ycheck` flag spelling all get a research probe, not a guess.
- Differential-test-as-oracle — from construct one, for every fidelity-reach construct.
- "Refuse more, ship less" — pre-blessed for CPARITY-06 and individual CVALID-02 skew outcomes; NOT
  for CVALID-01's core surface.
- Both matrix legs, strictly sequential, for every rung-3 measurement; `-Ycheck` at least one leg.
- `checkFrontendPurity` / `checkModelPurity` / `checkConsumerPurity` — all must stay green.

### Integration Points
- `.planning/REQUIREMENTS.md` traceability table (CVALID-01/02, CPARITY-06 rows) — the closing plan
  ticks these; the Coverage line goes 19→22 Validated, 3→0 Pending.
- A `FEATURE-PARITY.md` (or the v0.3-equivalent parity doc) — final shipped/deferred status of every
  v0.3 requirement, per criterion 4. Confirm the exact filename in research (v0.2 had
  `FEATURE-PARITY.md`).
- `examples/arrow-showcase` + `examples/feature-showcase` — rebuilt on both legs at phase close;
  consider a consumer-path Arrow showcase variant.

</code_context>

<specifics>
## Specific Ideas

- v0.1 Phase 8's Arrow validation found FIDELITY-12 (`PermittedSubclasses` on `None$`/`Some$`). The
  consumer path has never assembled a real sealed hierarchy from a jar whose `.class` files carry a
  real JVM `PermittedSubclasses` attribute (Phase 21's sealed fixture was plain top-level classes at
  a jvm-target that may not have emitted the attribute). Arrow-core WILL. Expect this to be the
  phase's hardest single item — plan a measured probe first.
- The real `arrow-core` jar almost certainly references nested classifiers through the mapper —
  this is what finally forces the `classifierRef` dot-vs-`$` gap. Budget for closing it early.
- kotlin-stdlib as an MRJAR passing through the transform untouched is the clean outcome, but
  verify the transform's `@Metadata`-marker pass-through doesn't currently try to derive it (it
  would: stdlib has `@Metadata`). This is a real Phase-23-carried risk, not hypothetical.

</specifics>

<deferred>
## Deferred Ideas

- sbt / Mill / scala-cli plugins reusing headless `kettle-consumer` — v0.4+ (noted by the user this
  session; `kettle-consumer` is already headless to make these cheap).
- v0.4 consumer-side Scala 3 compiler plugin reading Kotlin metadata directly (memory
  `project_kettle_v1_2_intent.md`) — post-v0.3.
- BOUNDS-01 / BOUNDS-02 (deferred to v2 in v0.2) — not revisited here.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy (21-05) — cleanup,
  not required.

</deferred>

---

*Phase: 24-arrow-plain-jar-validation-+-v0.2-fidelity-reach*
*Context gathered: 2026-09-06*
