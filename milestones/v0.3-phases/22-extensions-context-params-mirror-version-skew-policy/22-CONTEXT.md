# Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy - Context

**Gathered:** 2026-09-05
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). Like every v0.3
> phase so far, this is compiler/build-tool engineering with no user-facing vision question.

<domain>
## Phase Boundary

This phase closes four distinct requirement areas, all riding the resolver (Phase 20) and derived-jar
assembly (Phase 21) once proven:

1. **Extension functions + context parameters** consumed from a plain published jar, executed via
   Scala 3 dot-syntax / `given`/`using`, both legs.
2. **`Mirror` derivation formally validated** (CPARITY-05) — Phase 21 already proved
   `Mirror.ProductOf`/`Mirror.SumOf` work opportunistically but deliberately did NOT tick CPARITY-05
   (STATE.md "Phase 21 close" point 4). This phase's closing plan formalizes that tick with its own
   dedicated evidence, not a retroactive citation of Phase 21's fixture.
3. **The metadata-version-skew diagnostic *policy*** (EXTRACT-04) — Phase 19 measured the RAW
   `readLenient` reader behavior (`MetadataVersionGroundTruthTest`, permanent, ships in CI already);
   Phase 20 built the ONE `readLenient` call site (`MetadataReader.kt`) but explicitly deferred the
   diagnostic-EMISSION machinery ("exactly one module-level diagnostic on a too-new `mv`", "located
   refusal for a `@Metadata`-less class") to this phase. This phase wires that policy on top of the
   existing call site — no new raw-reading measurement needed, this is production diagnostic code.
4. **Signed jar + multi-release jar (MRJAR) hygiene** (DJAR-04) — genuinely new territory for
   `kettle-consumer`'s `DerivedJarAssembler`: strip/re-derive jar signatures, neutralize `Sealed:`,
   patch every `META-INF/versions/N/` copy while preserving MRJAR structure, or refuse with a
   diagnostic naming why.

**Out of this phase:** the Gradle artifact-transform delivery (Phase 23 — this phase's assembler
stays headless); Arrow validation + the rest of the v0.2 fidelity surface (Phase 24, CPARITY-06).
</domain>

<decisions>
## Implementation Decisions

### Extension functions + operator aliases (success criterion 1)
- Fixture: at least one Kotlin extension function on a plain type (`fun Point.doubled(): Point`
  style), called via Scala 3 dot-syntax (`point.doubled()`), rung-3 executed both legs.
- **Operator aliases route through Kettle-authored Scala-3 `extension` members — the dependency
  jar's own classes are NEVER mutated for them** (ROADMAP criterion 1, explicit). This mirrors the
  v0.1/v0.2 architecture already shipped (`OperatorAliasRuntimeBacking.kt`, classified "reusable
  as-is" by Phase 19's Audit 3 but never yet exercised by a real v0.3 construct — this phase is its
  first real exercise on the consumer path). Fixture needs an `operator fun plus`/similar on a
  plain-published class.
- `KmFunction.receiverParameterType` → `extensionReceiver` is already a "full" (Audit 1) field —
  this is population, not a new extraction capability.

### Context parameters (success criterion 1 & 4) — genuine open question, not pre-decided
- ROADMAP criterion 4 says the front-end must read BOTH `contextParameters` (named, Kotlin 2.2+)
  AND legacy `contextReceiverTypes` (unnamed). **However, Phase 20's `20-03-SUMMARY.md` already
  found that the pinned `kotlin-metadata-jvm` 2.4.0 no longer populates `contextReceiverTypes` at
  all** — it documented a decision NOT to implement that fallback for exactly this reason.
- **This is a real tension to resolve by research/measurement, not to pre-decide here.** Two
  possibilities: (a) the pinned kotlinc genuinely cannot even PRODUCE the legacy shape any more (in
  which case "reads both" is vacuously satisfied — there's nothing legacy left to read, document
  this explicitly rather than silently dropping the requirement text), or (b) an OLDER kotlinc
  (mirroring Phase 19's `-Xmetadata-version` older-point technique) can still produce
  `contextReceiverTypes`-shaped metadata that the reader must handle. Research must measure which,
  the way Phase 19 measured the metadata-skew matrix — do not assume.
- Fixture (for the primary, `contextParameters` path): a Kotlin `context(logger: Logger)` function,
  consumed on the Scala 3 side via `given`/explicit `using`, rung-3 executed both legs.

### `Mirror` formal validation (success criterion 2)
- CPARITY-05's OWN dedicated test — do not just re-cite Phase 21's opportunistic proof. Reuse the
  SAME fixture shapes is fine (a data class + a sealed hierarchy), but this phase's closing plan
  must run its own `Mirror.ProductOf`/`Mirror.SumOf derives` test and tick CPARITY-05 from ITS OWN
  evidence, consistent with the "no dedicated Kettle-side Mirror code" bar (zero Kettle-authored
  code on the Scala 3 side).

### Metadata-version-skew diagnostic policy (success criterion 3, EXTRACT-04)
- Build ON `MetadataReader.kt`'s existing single `readLenient` call site (Phase 20) — do not add a
  second call site.
- **Policy, restated from `19-SPIKE-VERDICT.md` §2 (already measured, now to be WIRED as
  production diagnostic emission, not re-measured):**
  - A too-new `mv` reads leniently, successfully, with a usable model, and emits **exactly ONE**
    module-level diagnostic (not one per class); extraction never aborts for the whole module.
  - A `readLenient` throw for one class is a **located refusal for that one class only** — the
    module still compiles.
  - A `@Metadata`-less class is **detected and refused with a clear message**, never silently
    skipped (Phase 19 already measured the mechanical detection: `metadataAnnotation() == null`).
- "Recognized constructs emit, unrecognized constructs are skipped with a located diagnostic" — for
  THIS phase's testable scope, "unrecognized construct" realistically means: a metadata field/kind
  the front-end doesn't yet model (there is no genuinely newer Kotlin metadata format available to
  test against). Don't invent a fake unrecognized-construct scenario — if this can't be measured
  against a real artifact, document that limitation in the verdict/evidence rather than faking it.
- Fixture: reuse Phase 19's proven older/pinned/synthetic-too-new/stripped skew points (already
  permanent in `MetadataVersionGroundTruthTest`) — this phase's NEW work is the diagnostic-emission
  wiring on top, tested end-to-end through the real `kettle-consumer` pipeline (not just the raw
  reader in isolation).

### Signed + MRJAR hygiene (success criterion 4, DJAR-04)
- **Signed jar:** strip `*.SF`/`*.RSA`/`*.DSA` signature files, neutralize `Sealed:` manifest
  entries, regenerate the manifest — this is new `kettle-consumer` assembler logic. Fixture: a
  self-signed toy jar (e.g. via `jarsigner` in the fixture build, or a hand-constructed signed
  jar), assembled successfully into a derived jar, rung-3 executed both legs.
- **MRJAR (multi-release jar):** every `META-INF/versions/N/` copy of a patched class must ALSO be
  patched (matching TASTY attribute etc.), versioned entries preserved, the base + all version
  directories consistent. Fixture: a toy MRJAR with at least one `META-INF/versions/9/` (or higher)
  variant class alongside the base version.
- **Refuse-with-diagnostic is an acceptable outcome** for either shape if full support proves too
  complex for this phase's scope — name exactly why in the refusal message, per the "refuse more,
  ship less" precedent. This is NOT a license to skip the attempt; only a documented fallback if the
  real construct turns out structurally harder than the ROADMAP criterion assumed.

### Carried-forward partials from Phase 21 (STATE.md "Phase 21 close", restated so the planner
doesn't have to re-derive from 6 separate SUMMARY.md files)
- **EXTRACT-02's `PermittedSubclasses` partial is STILL open** — captured but unconsumed. Not this
  phase's requirement; no action needed unless a context-param/extension-function fixture happens
  to need it (unlikely).
- **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap is STILL unexercised**
  — Phase 21 deliberately used top-level classes to sidestep it. **If this phase's context-parameter
  or extension-function fixtures reference a nested classifier (e.g. a nested type as a context
  parameter's type), this gap WILL surface — test carefully, fix if it does, don't assume it stays
  latent.**
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy for a missing
  sealed subclass (21-05 finding) is a known, non-blocking, pre-existing verbosity issue — available
  for cleanup, not required this phase.

### Bookkeeping discipline (tracked past bug — carried forward, every phase has hit it)
- Phase 22 requirement IDs: EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05. Non-closing plans carry
  `requirements: []`; only the designated closing plan ticks all four, only after all 4 ROADMAP.md
  success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call.
- Sequential plan execution (concurrent-Gradle-build hazard).
- Both matrix legs for every rung-3 measurement.

### Claude's Discretion
- Plan decomposition (how many plans; how extension/context-param extraction, the skew-diagnostic
  wiring, the signed/MRJAR assembler work, and the Mirror formal-validation tick are grouped).
- The exact research approach for resolving the `contextReceiverTypes` tension (older-kotlinc probe
  vs. documenting it as vacuously satisfied).
- Exact fixture source code beyond the shapes locked above.
- Internal design of the signed-jar/MRJAR handling mechanism (the constraint is correctness +
  clear refusal, not a specific implementation).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The load-bearing measured specs
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — §2 (Blocker B policy,
  the exact diagnostic-emission rules to wire), §4 (Audit 1 — `extensionReceiver`, `contextParameters`
  fields already resolved "full").
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-03-SUMMARY.md` — the
  `contextReceiverTypes`-not-populated-by-pinned-version finding this phase must resolve by research.
- `.planning/STATE.md` §"Phase 21 close" — the two carried-forward partials (PermittedSubclasses,
  classifierRef dot-vs-`$`) and the explicit non-tick of CPARITY-05.
- `.planning/research/PITFALLS.md` — pitfall 4 (signed/MRJAR/classpath-order landmines — the
  original research-level treatment of DJAR-04's territory).

### Requirements + roadmap
- `.planning/REQUIREMENTS.md` — EXTRACT-04, DJAR-04, CPARITY-04/05 (full text + acceptance bar).
- `.planning/ROADMAP.md` §"Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy" —
  goal + 4 success criteria; the v0.3 cross-cutting rules block.

### Kettle source this phase extends or exercises for the first time
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt` (Phase 20) — the
  single `readLenient` call site to wire diagnostic emission onto.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` —
  `extensionReceiver`/`contextParameters` population.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt`
  — reused unchanged, first real exercise this phase.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (Phase 21) — where
  the signed/MRJAR handling logic is added.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — the
  refusal-diagnostic registry the skew policy and signed/MRJAR refusals both route through.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MetadataVersionGroundTruthTest` (Phase 19, permanent) — the raw skew-matrix measurements this
  phase's diagnostic policy is built on top of, unchanged.
- `ConsumerJarOracle`, the real `kettle-consumer` assembler (Phase 21) — this phase's rung-3 tests
  call them the same way `DataEnumSealedProofTest` did.
- `OperatorAliasRuntimeBacking.kt`, `DefaultForwarderRuntimeBacking.kt` — classified reusable-as-is
  by Phase 19's Audit 3, still unexercised by a real v0.3 construct until this phase.

### Established Patterns
- "Measured, not assumed" — the `contextReceiverTypes` tension gets a research probe, not a guess.
- Differential-test-as-oracle — extend to extension functions / context parameters.
- "Refuse more, ship less" — an acceptable close for DJAR-04 if full signed/MRJAR support proves
  too complex, provided the refusal names why.

### Integration Points
- `.planning/REQUIREMENTS.md` traceability table (EXTRACT-04, DJAR-04, CPARITY-04/05 rows) — the
  closing plan ticks these.
- `examples/feature-showcase` + `examples/arrow-showcase` — rebuilt on both legs at phase close.

</code_context>

<specifics>
## Specific Ideas

- This phase closes out the "core mechanism" work of v0.3 — after this, Phase 23 is pure delivery
  plumbing (Gradle) and Phase 24 is validation against a real library (Arrow). Get the
  `contextReceiverTypes` tension and the signed/MRJAR hygiene genuinely right here; there's no later
  phase that revisits them.
- The double-diagnostic redundancy (Phase 21 finding) is a good candidate for an opportunistic
  cleanup IF this phase's own diagnostic-policy work touches the same code path — but it's not
  required.

</specifics>

<deferred>
## Deferred Ideas

- Gradle artifact-transform delivery — Phase 23.
- Arrow-as-plain-jar validation + v0.2 fidelity reach (value classes, typealiases, inner classes,
  etc.) — Phase 24.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy cleanup — noted,
  not required.

</deferred>

---

*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Context gathered: 2026-09-05*
