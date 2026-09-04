# Phase 20: Core v1.0 Surface Parity from a Plain Jar - Context

**Gathered:** 2026-09-04
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). This is a
> compiler/build-tool engineering phase with no user-facing product surface — every genuine
> ambiguity is either already resolved by measurement in `19-SPIKE-VERDICT.md` §8 (a concrete
> technical spec, not a vision question) or is a pure implementation-sequencing call that falls
> under "Claude handles these" per the discuss-phase rules. No interactive session was warranted.

<domain>
## Phase Boundary

This phase delivers the **real** `kettle-metadata-frontend` extraction front-end — `@Metadata` +
ASM → the existing `kettle-model` `KModule` IR — for the **core v1.0 surface only**:
classes/interfaces/inheritance, generics with declaration-site variance, objects/companions,
top-level functions/properties (including file facades and `@JvmMultifileClass` merging),
body-less method dispatch to the real bytecode already on the consumer's classpath. It also
stands up the **classpath-wide classifier resolver** (foundation before coverage — every later
construct in Phases 21-24 depends on it existing) and the **differential equivalence test
harness** (IR-plugin path as oracle, used from this phase forward for every construct).

**Out of this phase:** data classes / enums / sealed hierarchies and the real derived-jar
assembler (Phase 21 — deliberately pulled forward for the derived-jar risk, but the *extraction*
of these constructs' declaration surface is still Phase 21's job, not this phase's); extension
functions / context parameters / `Mirror` (Phase 22); the metadata-version-skew *diagnostic
policy* machinery (EXTRACT-04, Phase 22 — Phase 20's fixtures are all on the pinned
`kotlin-metadata-jvm` version, so skew doesn't arise here, but the underlying `readLenient` call
site is built now per below); the Gradle artifact-transform delivery (Phase 23); Arrow validation
(Phase 24).
</domain>

<decisions>
## Implementation Decisions

### Locked by measurement — `19-SPIKE-VERDICT.md` §8 ("What Phase 20 must do")

This section IS the technical spec. Restated here as locked, not re-derived:

- **Module dependency set:** `kettle-model` + `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0` +
  `asm` (the same pin `kettle-tasty-emitter` uses). Whether `asm-tree` is ALSO needed (for
  annotation-array reads) is decided at implementation time — Phase 19 never had to answer this
  since it built no real reader.
- **`checkFrontendPurity` stays green** — no `kotlin-compiler*` / `dotc` / `scala3-` artifact may
  EVER resolve on `kettle-metadata-frontend`'s four classpaths (already scaffolded in Phase 19,
  `19-01`).
- **Extraction order** (mirrors `IrModuleExtractor`'s own two-pass shape):
  1. Enumerate the jar; bucket `.class` entries by `@Metadata.kind` (`Class` / `FileFacade` /
     `MultiFileClassFacade` / `MultiFileClassPart`); reconstruct `KFileDecl`'s file-grouping from
     the ASM `SourceFile` attribute + `@JvmMultifileClass` merging (the one genuinely
     reconstructive fact — no `IrFile` exists on this path).
  2. Build the **classpath-wide classifier resolver FIRST**, before any single class is fully
     mapped — every `superClass`/`superInterfaces` partition, every `isTypeParameterRef`
     `id → name` resolution, every value-class cross-class read depends on it existing.
  3. Read each class's `@Metadata` via `KotlinClassMetadata.readLenient` — **NEVER
     `readStrict`** (Blocker B's pinned policy) — producing the `KClassDecl`/`KFunctionDecl`/
     `KPropertyDecl`/etc. tree per the Audit-1 field table.
  4. Read the ASM-only facts in the SAME pass over the SAME already-open `.class` bytes — no
     second jar walk.
- **Fields needing the classifier resolver** (Audit 1 `partial` rows): `KClassDecl.superClass` /
  `.superInterfaces` / `.nested` / `.isOuterGeneric`; `KTypeRef.isValueClass` /
  `.valueClassUnderlying` / `.valueClassHasExtraSupertype`; `KSealedSubclass.isObject` /
  `.isTopLevel`. (Most of these belong to constructs Phase 21/22 add — the resolver is built
  fully general NOW so those phases don't re-touch it.)
- **Fields needing an ASM read** (never in `@Metadata`): `KSourceLocation.fileName` (all of
  them); `KEnumEntry.hasBodyOverride` (Phase 21's concern, but the `InnerClasses` fallback
  mechanism is the resolver-adjacent infrastructure this phase's ASM pass sets up).
- **Fields that are free via the metadata signature object — do NOT ASM-scan for these:** erased
  descriptor / `@JvmName` / mangled name, via `KmFunction.signature` /
  `KmProperty.getterSignature`/`setterSignature`/`fieldSignature` directly.
- **The one degrading field:** `KSourceLocation.line` → `0` (diagnostic-cosmetic only; verdict §7
  measured that `UnsupportedFeature.toString()`/`.render()` already handle `line=0` and
  `UNKNOWN` gracefully — no mapper change needed).
- **`readLenient` call site:** exactly ONE call site in `kettle-metadata-frontend`, wrapping every
  `readLenient` invocation for the whole module. Phase 20 only needs it to not crash (its own
  fixtures are all pinned-version); the "emit exactly one module-level diagnostic on a too-new
  `mv`" *policy* is EXTRACT-04's job (Phase 22) — but route every read through this one site now
  so Phase 22 has a single place to add the diagnostic later.
- **Differential-test oracle:** the shipped IR-plugin path (`kettle-compiler-plugin` +
  `IrModuleExtractor`) is the oracle. Compile the SAME fixture through both paths, diff the
  resulting `kettle-model` trees (and/or emitted `.tasty`); any divergence is attributed to a
  named construct. Audit 1's per-field table (in the verdict) is the pre-built checklist of where
  a divergence is EXPECTED (`partial` rows) vs. a genuine bug (any `full` row that diverges).
- **Source-of-truth matrix enforcement (Audit 2):** funnel every type/name resolution through ONE
  helper per fact (one for "erased descriptor", one for "declaration surface", one for
  "nesting/static-ness") — never re-derive ad hoc at each call site.
- **Named constraints, unconditional:** no pickler change (a metadata-sourced generic hitting
  `APPLIEDtpt`/`162` is refused with the EXISTING diagnostic, exactly like the IR path — Phase 12
  precedent, not re-opened); `kettle-mapper`/`kettle-tasty-emitter` `src/main` stay byte-unchanged,
  only NEW CALLERS are added; carry forward the 3.8.4-only bare-`.tasty` compile-time-resolution
  hazard as a named Phase 21/22/23 design constraint (not this phase's problem to solve, but the
  real derived-jar assembler, Phase 21, must never leave an un-backed `.tasty` reachable).

### Fixture shapes for the 4 required both-legs constructs (success criterion 3)
- **Plain class:** `class Point(val x: Int, val y: Int)` — reuse the SAME shape as the Phase 19
  toy (already proven end-to-end through the derived-jar path in `19-02`), or a close sibling;
  the point is continuity with the spike's own evidence, not novelty.
- **Generic class with `in`/`out` variance:** a NEW fixture, e.g. `class Box<out T>(val value: T)`
  plus a consumer/producer pair (`class Sink<in T>`) — must exercise BOTH variance directions,
  since `19-03`'s probe only measured `out` on `Out<out T>`.
  contravariant use.
- **Object / companion object:** a plain `object Registry { fun greet(): String = ... }` plus a
  class with a companion (`class Widget { companion object { fun create(): Widget = Widget() } }`).
- **Top-level function + property + `@JvmMultifileClass` facade:** at least 2 files under
  `@file:JvmName("Utils")` `@file:JvmMultifileClass` merging into one facade, each with a
  top-level `fun` and `val`, so the facade-vs-part `jvmOwnerInternalName` distinction (Audit 1) is
  genuinely exercised, not simulated.
- These fixtures live in a NEW fixture source set (this phase's construct set is broader than
  Phase 19's minimal 2-class toy) — parallel to, not a replacement for, `kettle-testkit`'s existing
  `toyFixture`/`toyFixtureOld` source sets from Phase 19.

### Bookkeeping discipline (tracked past bug — carried forward)
- Phase 20 requirement IDs: EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06,
  CPARITY-01. Non-closing plans carry `requirements: []`; only the designated closing plan ticks
  all six, and only after all 5 success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call (the tool
  has corrupted these files in every phase so far this milestone — drops the milestone column,
  clobbers frontmatter with stale text).
- Sequential plan execution (concurrent-Gradle-build hazard) — same as every v1.2 phase.
- Both matrix legs (3.3.8 + 3.8.4) for every rung-3 measurement — the v1.1 fast-leg lever does not
  carry into v1.2.

### Claude's Discretion
- Plan decomposition (how many plans; how the resolver / extraction passes / ASM-fact reads /
  differential harness / the 4 fixture constructs / purity-guard maintenance are grouped).
- Whether `asm-tree` is added, decided against the actual annotation-array reads needed.
- Exact internal shape of the classifier resolver (data structures, caching, jar-index format).
- Exact differential-diff mechanics (tree equality vs. structural diff vs. `.tasty`-byte diff) —
  whichever most cheaply and reliably attributes a divergence to a named construct.
- Whether the "one helper per fact" enforcement (Audit 2) is a shared object, an extension
  function set, or something else — the constraint is ONE call site per fact category, not a
  specific Kotlin idiom.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The load-bearing spec for this entire phase
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — §4 (Audit 1,
  `KotlinDecls.kt` field-by-field), §5 (Audit 2, source-of-truth matrix), §6 (Audit 3, emitter
  reuse), §7 (kettle-mapper survives unchanged), §8 ("What Phase 20 must do" — read this section
  FIRST, it is written to be actionable alone). Also §1-§2 for Blocker A/B mechanics this phase's
  fixtures ride on.
- `.planning/phases/19-consumer-side-feasibility-spike/19-01-SUMMARY.md`,
  `19-02-SUMMARY.md`, `19-03-SUMMARY.md` — the raw measurements backing the verdict, including
  `ConsumerJarOracle`'s exact API and the toy-fixture pattern to extend.

### Requirements + roadmap
- `.planning/REQUIREMENTS.md` — EXTRACT-01/02/03/05/06, CPARITY-01 (full text + acceptance bar).
- `.planning/ROADMAP.md` §"Phase 20: Core v1.0 Surface Parity from a Plain Jar" — goal + 5 success
  criteria; the v1.2 cross-cutting rules block above it (rung-3, both-legs, differential test,
  `checkFrontendPurity`, "do NOT re-open the pickler").

### v1.2 domain research
- `.planning/research/ARCHITECTURE.md` Q2 — the `KmClass` → `KClassDecl` field map (the verdict's
  Audit 1 formalizes and measures this; read both together).
- `.planning/research/FEATURES.md` — the ~31/35 construct reachability table (context for why
  core-surface constructs are all RECOVERABLE).

### Kettle source the front-end must mirror / reuse
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (full,
  706 lines per the v1.2 research) — the fact inventory + two-pass shape this front-end mirrors.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — the exact target
  IR shape; every field's verdict is in `19-SPIKE-VERDICT.md` §4.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — the
  `KSourceLocation`/`UnsupportedFeature` formatting already proven line-0/UNKNOWN-safe (verdict §7).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — unchanged; every
  `refuse(...)` call site forwards `location` structurally, confirmed 20+ sites (verdict §7).
- `kettle-metadata-frontend/build.gradle.kts` + `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReaderCeiling.kt`
  (Phase 19 scaffolding — extend, don't recreate).
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (Phase 19) — the rung-3
  harness this phase's acceptance tests call.
- `kettle-testkit/src/toyFixture/...` (Phase 19) — the existing minimal fixture pattern to extend
  with this phase's broader construct set.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `ConsumerJarOracle` (`kettle-testkit/src/main`) — already proven end-to-end in Phase 19; this
  phase's rung-3 acceptance tests are its next real caller.
- `kettle-metadata-frontend` module skeleton + `checkFrontendPurity` (Phase 19, `19-01`) — extend
  in place, do not re-scaffold.
- `MetadataReaderCeiling` (Phase 19, `19-03`) — the pinned `[2,4,0]` constant; the `readLenient`
  call site this phase builds sits next to it or wraps it.
- The Phase 19 toy fixture (`Point`/`Box<T>`) — reusable as the "plain class" fixture; the other 3
  constructs need new fixtures.

### Established Patterns
- "Measured, not assumed" — every genuinely uncertain fact in this phase (asm-tree need, resolver
  internals) gets a spike-style probe before being trusted, mirroring Phase 19's own discipline.
- "One helper per fact" — Audit 2's enforcement rule; avoid ad hoc re-derivation of the same JVM
  fact at multiple call sites.
- Differential-test-as-oracle — a NEW pattern this phase introduces, used by every subsequent v1.2
  phase (21-24) for every new construct.

### Integration Points
- `kettle-metadata-frontend` — where the extraction logic itself lives.
- `.planning/REQUIREMENTS.md` traceability table (EXTRACT-01/02/03/05/06 + CPARITY-01 rows) — the
  closing plan ticks these.
- `examples/feature-showcase` + `examples/arrow-showcase` — rebuilt (not typechecked) on both legs
  at phase close, per the v1.2 both-legs-at-every-close rule.

</code_context>

<specifics>
## Specific Ideas

- This phase is where the "differential test — IR path as oracle" pattern is BORN. Get its
  mechanics right here; every later phase (21-24) leans on it for every new construct without
  re-deriving the approach.
- The verdict's §8 was explicitly written to be "concrete enough to scope `kettle-metadata-frontend`
  from THIS section alone" — the planner should treat it as load-bearing input, not background
  color.

</specifics>

<deferred>
## Deferred Ideas

- Data classes / enums / sealed hierarchies + the real derived-jar assembler — Phase 21.
- Extension functions / context parameters / `Mirror` / the EXTRACT-04 diagnostic-emission policy
  — Phase 22.
- Gradle artifact-transform delivery — Phase 23.
- Arrow-as-plain-jar validation + v1.1 fidelity reach — Phase 24.
- MRJAR / signed-jar / `module-info.class` hygiene — explicitly deferred to Phase 22 (DJAR-04) by
  the verdict itself, not exercised by this phase's plain fixtures.

</deferred>

---

*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Context gathered: 2026-09-04*
