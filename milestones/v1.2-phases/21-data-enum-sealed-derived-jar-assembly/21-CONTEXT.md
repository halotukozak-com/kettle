# Phase 21: Data / Enum / Sealed + Derived-Jar Assembly - Context

**Gathered:** 2026-09-05
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). Like Phases 19-20,
> this is a compiler/build-tool engineering phase with no user-facing vision question — every
> genuine ambiguity is either locked by measurement (`19-SPIKE-VERDICT.md`, the Phase 20 close
> hazards in `STATE.md`) or a pure implementation-sequencing call under "Claude handles these."

<domain>
## Phase Boundary

This phase delivers two things together, deliberately:

1. **The REAL `kettle-consumer` module** — the derived-jar assembler, replacing Phase 19/20's
   throwaway `DerivedJarAssembler` test helper. It copies every sidecar-referenced real `.class`
   out of the immutable dependency jar into a Kettle-owned work dir, drives the **unchanged**
   `RuntimeBackingPass` + `TastyAttributionPass` over that work dir exactly as Phase 19/20 proved,
   then re-jars deterministically. This is the single riskiest new integration point in v1.2 —
   pulled to this phase deliberately, hit with well-understood shapes now rather than late with
   Arrow (Phase 24).
2. **Data classes, enums, and sealed hierarchies** consumed from a plain published jar — extending
   `kettle-metadata-frontend`'s extraction (Phase 20's `MetadataClassExtractor`) to these three
   constructs, and proving them rung-3 on both matrix legs through the real `kettle-consumer`
   assembler (not the throwaway one).

**Out of this phase:** extension functions / context parameters (Phase 22); the `readLenient`
diagnostic-emission *policy* machinery, signed/MRJAR jar hygiene (Phase 22, EXTRACT-04/DJAR-04);
the Gradle artifact-transform delivery (Phase 23); value classes / unsigned primitives / the rest
of the v1.1 fidelity surface (Phase 24, CPARITY-06 — "refuse more, ship less" pre-blessed); Arrow
validation (Phase 24).
</domain>

<decisions>
## Implementation Decisions

### `kettle-consumer` module shape (DJAR-01)
- New module, name locked by REQUIREMENTS.md's own DJAR-01 text: `kettle-consumer`. Depends on
  `kettle-metadata-frontend` (Phase 20, unchanged) + `kettle-mapper` + `kettle-tasty-emitter`
  (both unchanged — reused, never edited) + ASM (already pinned).
- Orchestration order (mirrors what the throwaway assembler already proved in 19-02/20-06, now as
  production code): (1) enumerate the dependency jar, (2) run `MetadataModuleExtractor` to get a
  `KModule`, (3) run the unchanged `KotlinToScala3Mapper` + `Scala3TastyEmitter`, (4) copy every
  sidecar-referenced real `.class` into a Kettle-owned work dir (never point any pass at the
  resolved jar's own directory), (5) run the unchanged `RuntimeBackingPass` then
  `TastyAttributionPass` over that work dir, (6) re-jar deterministically.
- Ships a `main()` entry point (headless, no Gradle dependency yet — the Gradle wiring is Phase
  23's job per `TastyAttributionMain.kt`'s "needs a v1.2 caller" open item from `19-SPIKE-VERDICT.md`
  §6). This phase does NOT wire a Gradle plugin.
- The measured `TastyAttributionPass.Report` shape for a `@JvmMultifileClass` facade (STATE.md
  "Phase 20 close" hazard #2, verbatim) is the shape this real assembler must reproduce: the facade
  host class itself is never patched or backed, only the per-file synthetic `$package` module
  classes are.

### Fixture constructs (success criterion 2)
- **Data class:** a plain-published `data class` with ≥2 properties, consumed via `apply` /
  `unapply` (pattern match) / `copy` — real JVM execution asserted via `ConsumerJarOracle`.
- **Enum:** a plain-published `enum class` with ≥3 entries, **at least one entry with a body
  override** (e.g. an abstract method each entry implements differently) — this deliberately
  exercises the `KEnumEntry.hasBodyOverride` ASM `InnerClasses` fallback measured in Phase 19
  (`Color$GREEN`) and consumes `AsmClassFacts.innerClassNamesOf`, not just `values`/`fromOrdinal`.
- **Sealed hierarchy:** genuinely **multi-file AND nested** — at least 2 `.kt` files, at least 2
  levels deep (a sealed subclass that is itself sealed with further subclasses), so "exhaustive
  match at every level" (criterion 2) is actually exercised, not simulated with a single-level
  toy. Cross-class sealed classification (criterion 3) must be provably exercised: include a test
  that a subclass whose jar entry is (deliberately, in a negative-control test) missing produces a
  located refuse-to-seal diagnostic, never a dangling `@Child`.
- **`Mirror` derivation:** a `derives Mirror.Product` / `derives Mirror.Sum` on the Scala 3
  consumer side for the data class and the sealed hierarchy respectively — zero Kettle-authored
  code, proving the shipped pickler's existing Mirror support holds unchanged for metadata-sourced
  declarations too (per `19-SPIKE-VERDICT.md` §7, `kettle-mapper`/`kettle-tasty-emitter` stay
  untouched).
- These fixtures live in a NEW fixture set, parallel to Phase 20's `coreFixture` (not editing it) —
  same Gradle source-set mechanism, confirmed by Phase 20's research to need no new plugin.

### `EXTRACT-02`'s `PermittedSubclasses` partial (carried forward, not this phase's requirement)
- Phase 20 explicitly deferred consuming `AsmClassFacts.permittedSubclassesOf` (captured but
  unconsumed) to "alongside the sealed-hierarchy construct" (`STATE.md` Phase 20 close). EXTRACT-02
  itself is NOT one of this phase's requirement IDs (already ticked, Validated, in Phase 20) — so
  this phase does not re-tick it. If the sealed-hierarchy extraction ends up consuming
  `permittedSubclassesOf` as a cross-check against `KmClass.sealedSubclasses` (Audit 2's stated
  future use), that is a welcome bonus documented in this phase's own SUMMARY, not a reason to
  reopen Phase 20's already-closed REQUIREMENTS.md entry.

### Cross-class sealed classification (success criterion 3)
- The resolver (Phase 20's `ClasspathIndex`) must, for a sealed class's `sealedSubclasses` list,
  load EACH subclass's own `@Metadata` to classify it (`isObject`/`isTopLevel`, Audit 1's `partial`
  rows). A missing subclass jar entry is a **located refuse-to-seal** diagnostic (via the existing
  `UnsupportedFeature`/`UnsupportedConstruct` registry, never a crash, never a dangling `@Child`) —
  this needs a dedicated negative-control test, not just the happy path.

### Determinism + substitution (success criterion 1 & 4)
- The derived jar must be byte-identical for byte-identical inputs (DJAR-03) — this phase is where
  that gets PROVEN for the first time by a real production assembler (Phase 19 measured it for the
  throwaway one on a 2-class toy; this phase re-confirms it holds for the real module on richer
  constructs).
- The resolved Gradle/Coursier cache artifact must be byte-unchanged after the derived-jar
  generation (criterion 1) — verify with a checksum/hash comparison before/after, not just "it
  looks the same."
- Substitution (never prepending) is already measured and justified in `19-SPIKE-VERDICT.md` §1/§3
  — this phase's tests reconfirm it holds with the real assembler, they don't re-derive the
  justification.

### The 3.8.4-only bare-`.tasty` hazard (carried forward, `STATE.md` Phase 20 close hazard #1)
- The real assembler must NEVER leave an un-backed `.tasty` file reachable on a consumer's
  classpath without its matching TASTY-attributed sibling `.class` — a negative-control test for
  this (assembler produces a jar with every `.tasty` file's sibling `.class` provably attributed,
  no orphans) belongs in this phase's closing verification, on the 3.8.4 leg specifically (where
  the trap is real; 3.3.8 is inert by comparison).

### Bookkeeping discipline (tracked past bug — carried forward)
- Phase 21 requirement IDs: DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03. Non-closing plans
  carry `requirements: []`; only the designated closing plan ticks all five, only after all 4
  ROADMAP.md success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call — this
  tool has corrupted these files in literally every phase so far this milestone.
- Sequential plan execution (concurrent-Gradle-build hazard) — same as every v1.2 phase so far.
- Both matrix legs (3.3.8 + 3.8.4) for every rung-3 measurement.

### Claude's Discretion
- Plan decomposition (how many plans; how the `kettle-consumer` module scaffold, the
  data/enum/sealed extraction extensions to `MetadataClassExtractor`, the real assembler logic,
  the fixture set, and the rung-3 proof are grouped).
- Exact fixture source code beyond the shapes locked above.
- Whether existing Phase 19/20 tests that use the throwaway `DerivedJarAssembler` get refactored to
  call the real `kettle-consumer` assembler instead, or are left as historical regression tests
  against the throwaway helper (already-closed phases' tests should not need to change; new tests
  in this phase use the real module).
- Internal design of the deterministic re-jarring (entry ordering, timestamp normalization, etc.)
  — the constraint is byte-identical output for byte-identical input, not a specific mechanism.
- Whether `MetadataClassExtractor`'s data/enum/sealed additions are new files or extensions of the
  existing file — whichever keeps Audit 1's "one helper per fact" discipline intact.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The load-bearing measured specs
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — §1 (Blocker A
  mechanism, the derived-jar packaging + substitution proof), §3 (delivery justification), §6
  (Audit 3 — `RuntimeBackingPass`/`TastyAttributionPass` confirmed reusable as-is; `EnumRuntimeBacking.kt`,
  `CaseClassRuntimeBacking.kt` not yet exercised by a real construct until THIS phase), §4 (Audit 1
  — `KEnumEntry.hasBodyOverride` ASM fallback, `KSealedSubclass.isObject`/`.isTopLevel`).
- `.planning/STATE.md` §"Phase 20 close (20-07, 2026-09-05)" — the two named hazards (3.8.4-only
  bare-`.tasty` trap; the measured `TastyAttributionPass.Report` shape for a multifile facade) this
  phase's real assembler must respect; the `EXTRACT-02`/`PermittedSubclasses` partial-closure note.
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md` — Phase 20's
  full evidence trail; the differential-test pattern (`DifferentialEquivalenceTest`,
  `KModuleNormalizer`) this phase extends to data/enum/sealed constructs.
- `.planning/phases/19-consumer-side-feasibility-spike/19-02-SUMMARY.md` — the throwaway
  `DerivedJarAssembler`'s exact composition (which primitives it calls in which order) — this
  phase's real assembler is the same composition, promoted to production code.

### Requirements + roadmap
- `.planning/REQUIREMENTS.md` — DJAR-01/02/03, CPARITY-02/03 (full text + acceptance bar).
- `.planning/ROADMAP.md` §"Phase 21: Data / Enum / Sealed + Derived-Jar Assembly" — goal + 4
  success criteria; the v1.2 cross-cutting rules block.

### v1.2 domain research
- `.planning/research/ARCHITECTURE.md` — the `kettle-consumer` module description (orchestrator +
  derived-jar assembler).
- `.planning/research/PITFALLS.md` — pitfall 4 (patching a jar you don't own — invented coordinate,
  substitution not prepend, cache/checksum landmines).

### Kettle source this phase extends or reuses unchanged
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`
  (Phase 20) — extend with `isData`/`enumEntries`/`sealedSubclasses` mapping to `KClassDecl`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`,
  `TastyAttributionPass.kt`, `CaseClassRuntimeBacking.kt`, `EnumRuntimeBacking.kt` — reused
  unchanged; this phase's assembler is their new production-code caller.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt` (Phase 19,
  throwaway) — the exact composition to promote into `kettle-consumer`'s real assembler.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KEnumEntry`,
  `KSealedSubclass` target shapes (Audit 1 field tables already resolved these).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- The throwaway `DerivedJarAssembler` (Phase 19) — its composition IS this phase's assembler,
  promoted from a test helper to a real module.
- `ConsumerJarOracle` (Phase 19, extended in Phase 20) — this phase's rung-3 tests call it the same
  way `CoreSurfaceProofTest` did.
- `MetadataClassExtractor`/`MetadataModuleExtractor` (Phase 20) — extended, not replaced.
- `DifferentialEquivalenceTest` pattern (Phase 20) — extend to cover data/enum/sealed constructs
  against the IR-plugin oracle.

### Established Patterns
- "Measured, not assumed" — the derived-jar mechanism is proven on richer constructs here, not
  re-derived from scratch.
- Differential-test-as-oracle (born Phase 20) — used again here for every new construct.
- "One helper per fact" (Audit 2) — extend, don't duplicate, the existing fact-reading helpers.

### Integration Points
- New `kettle-consumer` module registered in `settings.gradle.kts`.
- `.planning/REQUIREMENTS.md` traceability table (DJAR-01/02/03 + CPARITY-02/03 rows) — the
  closing plan ticks these.
- `examples/feature-showcase` + `examples/arrow-showcase` — rebuilt on both legs at phase close,
  per the v1.2 both-legs-at-every-close rule.

</code_context>

<specifics>
## Specific Ideas

- This is the phase where "measured, not assumed" gets its biggest test yet — Phase 19 proved the
  derived-jar mechanism on a 2-class toy; this phase must prove it holds for data classes, enums,
  and (crucially) a genuinely multi-file nested sealed hierarchy, which is a meaningfully more
  complex shape than anything tested so far.
- The `@JvmMultifileClass` facade `TastyAttributionPass.Report` shape (STATE.md hazard #2) is not
  hypothetical — it's a verbatim measured value from Phase 20. The real assembler must reproduce it
  exactly, not merely "something similar."

</specifics>

<deferred>
## Deferred Ideas

- Extension functions / context parameters / `Mirror`-for-other-shapes / signed-jar & MRJAR hygiene
  / the `readLenient` diagnostic policy — Phase 22.
- Gradle artifact-transform wiring for `kettle-consumer` — Phase 23 (this phase ships `main()`
  only).
- Value classes / unsigned primitives / the rest of the v1.1 fidelity surface — Phase 24.
- Arrow-as-plain-jar validation — Phase 24.

</deferred>

---

*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Context gathered: 2026-09-05*
