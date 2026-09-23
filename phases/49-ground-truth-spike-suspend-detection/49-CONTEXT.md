# Phase 49: Ground-Truth Spike & Suspend Detection - Context

**Gathered:** 2026-09-23
**Status:** Ready for planning

<domain>
## Phase Boundary

Settle the real, measured suspend-fn ABI/TASTY facts this milestone depends on (ABI shape invariance, the
real `COROUTINE_SUSPENDED` accessor, the suspend-function-TYPE scope boundary) before any mapper/pickler
code is written, and wire the trivial, low-risk `isSuspend` detection into both front-ends. This is the
first phase of v1.7 (Suspend Function Support) — a pure spike/foundation phase, no derivation/emission work
happens here (that's Phase 51+). Mirrors this project's own established pre-construction spike pattern
(CSPIKE-01, TSPIKE-01/02, GENINFER-01, v1.6 Phase 46's canary spike).

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/measurement phase, matching
Phase 44/45/46/47/48's own treatment in v1.6. Every ROADMAP success criterion is a technical,
mechanically-verifiable outcome (a real `javap`/decompilation measurement, a real differential-equivalence
test, a real degradation check). No user-facing behavior. The exact spike methodology (which fixtures to
compile, how to structure the `javap`/ASM inspection, how to write the differential-equivalence test between
the two front-ends) is a technical judgment call for research/planning, not a user preference.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### This milestone's own domain research (2026-09-23, real decompilation/source-reading, not speculation)
- `.planning/research/SUMMARY.md` — synthesis of all four research dimensions, the 9-phase build-order
  rationale this roadmap's 7-phase structure was condensed from
- `.planning/research/STACK.md` — the real, `javap`-verified suspend-fn compiled ABI shape on this project's
  exact pinned Kotlin 2.4.0 toolchain; real `Continuation`/`COROUTINE_SUSPENDED`/`Result` signatures from
  real `kotlin-stdlib-2.4.0.jar` decompilation; real TASTY `ORtype`/`using`-clause encoding read directly
  from a local `dotc` source checkout — this phase's Success Criteria 1/2/4 are grounded directly in this
  file's findings, re-verify them for real rather than trusting the doc alone
- `.planning/research/ARCHITECTURE.md` — the resolved IR-vs-bytecode asymmetry (both front-ends see the
  SAME pre-transform logical signature; the real asymmetry is ASM access, not signature shape), the exact
  `isSuspend` read sites for both extractors, the `KFunctionDecl` field addition — this phase's Success
  Criterion 3 is grounded directly in this file's findings
- `.planning/research/PITFALLS.md` — Q1 (ABI invariance across tail-call-optimized vs. state-machine
  suspend functions — already HIGH confidence, this phase's SC1 converts it to a project-owned, re-verified
  fact), Q3 (sentinel accessor must be the real synthetic accessor, not a raw field read), the
  suspend-function-TYPE-vs-declaration scope-boundary pitfall (this phase's SC4)
- `.planning/research/FEATURES.md` — confirms suspend properties/constructors/suspend-operator-overloads do
  not exist in the Kotlin language (nothing to detect for those; don't build detection logic for them)

### Prior project context
- `.planning/PROJECT.md` §"Current Milestone: v1.7 Suspend Function Support" — the milestone's own
  Level-1-only scope statement
- `.planning/REQUIREMENTS.md` — SUSPEND-01 (this phase's sole requirement), full wording and acceptance bar
- `.planning/ROADMAP.md` §"Phase 49: Ground-Truth Spike & Suspend Detection" — the four authoritative
  success criteria, quoted verbatim by whatever validation/gate-evidence doc this phase produces

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:368-407`
  (`extractFunction`) — where `IrSimpleFunction.isSuspend` must be read; confirmed via research this session
  to currently NOT read it. Mirrors the existing `isOperator`/`modality`/`visibility` read pattern one line
  away — same shape, new field.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:70-124`
  (`extractFunction`) — where `KmFunction.isSuspend` must be read; confirmed to exist as a real extension
  property in the project's own pinned `kotlin-metadata-jvm-2.4.0-sources.jar`
  (`kotlin/metadata/Attributes.kt:272`), verified this session, not assumed.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KFunctionDecl`'s field
  list; needs exactly one new field, `isSuspend: Boolean = false`. Per this project's own established
  layering convention (confirmed via ARCHITECTURE.md research), this field must NOT carry the `Continuation`
  param or union return type — those are Scala-target shape decisions belonging in `KotlinToScala3Mapper`
  (Phase 51+), never in the extractors or `KFunctionDecl` itself.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:54` — the existing
  `SUSPEND_FUNCTION`/`FUTURE-03` dead registry entry. This phase does not need to remove or wire it up
  (Phase 51+'s job once real support exists) but should not be confused with the new `isSuspend` field.
- `kettle-compiler-plugin/src/test/resources/arrow/arrow/core/raise/Effect.kt` (and siblings) — real,
  already-vendored `suspend fun` declarations usable as ready-made fixtures for this phase's differential-
  equivalence test, if convenient; not required, a purpose-built minimal fixture is equally valid.

### Established Patterns
- Pre-construction ground-truth spikes are this project's own standing convention before any novel/
  high-risk TASTY-emission or ABI work: CSPIKE-01 (v1.2), TSPIKE-01/02 (v1.3), GENINFER-01 (v1.1), v1.6
  Phase 46's canary spike. This phase continues that pattern — real `javap`/ASM measurement on the exact
  pinned toolchain, not documentation-sourced assumption.
- "Measured, not forced": this phase's own success criteria are framed as falsifiable measurements
  (a written verdict backed by real decompiled evidence), not just "it works" assertions — consistent with
  every other spike phase this project has run.
- `KettleIrGenerationExtension.kt:10-13`'s own doc comment is load-bearing evidence for SC1/SC3: the plugin
  hook fires AFTER Fir2Ir but BEFORE any JVM lowering, confirming the IR extractor sees the pre-CPS-transform
  signature — cite this directly rather than re-deriving it.

### Integration Points
- Both `IrModuleExtractor` and `MetadataMemberExtractor` feed the same shared `KFunctionDecl` — the new
  `isSuspend` field is the single integration point both front-ends converge on for this phase. No mapper or
  emitter changes happen in this phase (downstream, Phase 51+).
- No `kettle-runtime` module exists yet (Phase 50) — this phase's `COROUTINE_SUSPENDED`-accessor finding is
  a prerequisite Phase 50 explicitly depends on (per ROADMAP.md's own "Depends on" line), so the finding must
  be written down precisely enough (exact accessor signature) for Phase 50 to consume without re-deriving it.

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches. The research documents already ground the technical
approach in real, this-session-verified measurements (not assumptions); planning should build directly on
those findings rather than re-researching from scratch.

</specifics>

<deferred>
## Deferred Ideas

- Full `kotlinx-coroutines` primitives, `Flow`, suspend-lambda-as-parameter, Scala-implementing-Kotlin-
  suspend-interface — all already explicitly out of this milestone's scope (see REQUIREMENTS.md's v2
  section), not just this phase's. Not re-deferred here, already tracked at the milestone level.
- Compounding-feature measurement (suspend + context-param / default-arg / value-class composition) belongs
  to Phase 51 (SUSPEND-02's own success criteria), not this phase — this phase only needs to confirm the
  suspend-function-TYPE-vs-declaration scope boundary (SC4), a narrower check.

</deferred>

---

*Phase: 49-ground-truth-spike-suspend-detection*
*Context gathered: 2026-09-23*
