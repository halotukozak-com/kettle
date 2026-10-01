# Phase 58: Contained Mapper & Consumer-Path Fixes - Context

**Gathered:** 2026-09-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Close four independent, low-file-contention residuals by extending already-proven mechanisms rather than
building anything new: default argument values on abstract members (DEFARG-04), consuming the already-captured
`PermittedSubclasses` attribute for sealed-hierarchy exhaustiveness (EXTRACT-07), a nested plain class's `val`
accessor-name gap (FIDELITY-15), and a uniform `kettle doctor`/`--dry-run` diagnostic across Gradle/sbt/Mill
(DOCTOR-01). No new modules, no new cross-cutting mechanisms — each item is additive to (or a narrow extension
of) code this project has already built and proven.

</domain>

<decisions>
## Implementation Decisions

All four items have fully specified, measurable success criteria already in ROADMAP.md, and this milestone's
own architecture research (`.planning/research/ARCHITECTURE.md` §§4/7/8/9, read below) has already located the
exact extension point for each — there is no founder-level product ambiguity to discuss (matching this
project's own precedent for spike/engineering-shaped phases: Phase 46, Phase 56, Phase 57 all skipped
interactive discussion for the same reason). The decisions below are the architecture research's own findings,
carried into this phase's context so the planner does not have to re-derive them.

### DEFARG-04 (default args on abstract members)
- Same class of problem `DEFAULTBRIDGE-01` (v1.5 Phase 39) already solved for the CONCRETE-member case — that
  phase's fix is the direct precedent to extend, not a fresh design. Read `39-*-SUMMARY.md` at planning time.
- An abstract member has no method body to synthesize a `$default$N` bridge from (Kotlin's calling-convention
  puts the default-VALUE computation on a synthetic bridge on a CONCRETE class, not the abstract declaration)
  — the fix must decide what an abstract-with-defaults declaration erases to with no concrete implementation
  to hang the bridge off.
- Verification per ROADMAP SC1: `javap` against at least two real Kotlin/JVM target compilations, plus real
  JVM execution — not typecheck-only.

### EXTRACT-07 (PermittedSubclasses consumption)
- Capture already lives in `kettle-metadata-frontend/.../AsmClassFacts.kt` (front-end-specific,
  consumer-path-only — the compiler-plugin path has full IR access and never needed this signal).
- Consumption means cross-referencing `AsmClassFacts`'s captured list against `kettle-mapper`'s
  `SealedHierarchySynthesis.kt` exhaustiveness logic, as a fallback/cross-check against Kotlin's own
  `@Metadata` sealed-subclass list (which can be incomplete/absent pre-Java-17 bytecode).
- **Explicit precedence rule required** (ROADMAP SC2: "an explicit, tested precedence rule against
  `@Metadata`'s own sealed-subclass list") — per `PITFALLS.md`'s risk register, no real library case has yet
  been found where `@Metadata` and `PermittedSubclasses` actually disagree. If none is found during this
  phase either, a "prove it can't happen under real toolchains, document the precedence rule anyway, add a
  regression fixture pinning the chosen behavior" outcome is an ACCEPTABLE, complete result for this item —
  mirroring this project's own "measured, not forced" precedent (e.g. SPEED-06's NO-GO). Do not force new
  disagreement-handling code if no disagreement case is measurable.
- Verified against a real JVM-17+-targeted Kotlin library on the consumer path (ROADMAP SC2), not a synthetic
  fixture alone if a real one is findable.

### FIDELITY-15 (nested plain class `val` accessor-name gap)
- Confirmed shared-mapper naming choice, not a front-end population gap: `KPropertyDecl.jvmGetterName` is
  already populated correctly by both front-ends; `KotlinToScala3Mapper.kt`'s ordinary (non-companion)
  class-member property accessor emission path just doesn't currently choose the JVM-real getter name
  (`getName()`) for a NESTED class's property the way it apparently does for a TOP-LEVEL one.
- Fix: extend the SAME forwarder-emission pattern already used three times (`@JvmName` methods at
  `KotlinToScala3Mapper.kt:1481-1483`, companion constants, companion factories) to ordinary nested-class
  properties — not a new mechanism.
- Verified via real JVM execution against real kotlinc-compiled `getX()` (ROADMAP SC3), not typecheck-only.

### DOCTOR-01 (`kettle doctor`/`--dry-run`)
- Integration point is `kettle-consumer-support` (`KotlinJarClassifier.kt`, `DerivedJarCache.kt`) — the one
  tool-agnostic module built in v1.3 specifically so classification/caching logic is shared unchanged across
  every delivery layer (SHARE-01/02/03). It already computes exactly the per-dependency substitution decision
  `doctor` needs to report (`KotlinJarClassifier` answers "would substitute"/"why"; `DerivedJarCache.lookup`
  answers "cache hit or fresh derive").
- New surface: a read-only reporting function/class inside `kettle-consumer-support` (no new classification or
  caching logic — a wrapper around what already exists), plus one thin new entry point per delivery layer that
  calls it and prints the result: a new Gradle task (`kettleDoctor`) in `kettle-gradle-plugin`, a new sbt task
  in `KettlePlugin.scala`, a new Mill target in `KettleModule.scala` — each delegating to the shared function,
  never re-deriving the decision independently.
- **Report shape is fixed by ROADMAP SC4 itself**: "would-substitute / would-skip / cache-hit / cache-miss,
  and why" — identical-shaped across all three delivery layers for the same real dependency set. This
  specification is treated as locked (it is the phase's own success criterion, not a gray area to re-litigate).
  Exact CLI presentation (table vs plain lines, exact flag name `--dry-run` vs subcommand `doctor` per tool
  convention) is Claude's discretion below — the underlying reported facts and their shape are not.

### Claude's Discretion
- Exact CLI invocation shape per tool for DOCTOR-01 (Gradle task name/flags, sbt task name, Mill target name)
  — follow each tool's own idiomatic convention (Gradle task, sbt task key, Mill target), not a forced uniform
  flag across all three; the uniform requirement is the REPORT'S shape, not the invocation syntax.
- Whether EXTRACT-07's real-library JVM-17+ test target is a purpose-built minimal fixture or a real published
  library, if researcher/planner finds one exercising the shape — either satisfies ROADMAP SC2 as long as it
  is genuinely JVM-17+-targeted with `PermittedSubclasses` in the real bytecode.
- Plan/wave grouping across the four items — ARCHITECTURE.md's own research already found them file-contention-
  free (different modules/files each), so planner may group them however is most efficient; no forced split.
- If EXTRACT-07 turns up an unresolvable `@Metadata`/`PermittedSubclasses` disagreement in a real library that
  the precedence rule can't cleanly settle: escalate to the user rather than silently picking a resolution,
  per this phase's own frozen boundary (no new cross-cutting mechanism beyond what's scoped here).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Architecture (per-item integration points, all backed by direct file reads this milestone)
- `.planning/research/ARCHITECTURE.md` §4 (DOCTOR-01, lines ~157-189), §7 (default args on abstract members,
  lines ~265-281), §8 (EXTRACT-02's PermittedSubclasses, lines ~283-302), §9 (nested-plain-class `val`
  accessor-name gap, lines ~304-327) — exact file/line integration points for all four items.
- `.planning/research/SUMMARY.md` (Phase 3 grouping rationale, lines ~86-89; Wave grouping, lines ~518-521) —
  confirms these four items were grouped together for zero cross-item file contention.

### Requirements
- `.planning/REQUIREMENTS.md` — DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01 entries (lines ~61-78) plus the
  traceability table (lines ~155-160).

### Prior precedent to extend (not re-design)
- v1.5 Phase 39's `DEFAULTBRIDGE-01` summary (`.planning/milestones/v1.5-phases/39-*/39-*-SUMMARY.md` or
  equivalent archived path) — the concrete-member default-argument bridge mechanism DEFARG-04 extends to
  abstract members.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` — where PermittedSubclasses
  is already captured (KDoc at line ~42 confirms "captured ... never throws").
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `jvmGetterName`/`jvmMethodName`
  forwarder call sites (lines ~1481-1483, ~1494) and the existing `@JvmName`/companion forwarder-emission
  pattern FIDELITY-15 extends.
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,DerivedJarCache}.kt`
  — the shared classification/caching logic DOCTOR-01 wraps in a read-only report, never re-implements.

### Risk register
- `.planning/research/PITFALLS.md` risk-register row: "`PermittedSubclasses` consumption disagrees with
  `@Metadata` on a real jar found post-ship" (MEDIUM likelihood) — mitigation is an explicit precedence rule
  plus a regression fixture pinning the chosen behavior, already folded into the EXTRACT-07 decision above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-consumer-support`'s `KotlinJarClassifier`/`DerivedJarCache` — DOCTOR-01 wraps these read-only, adds
  no new classification/caching logic.
- The `@JvmName`/companion-forwarder emission pattern (three existing call sites in
  `KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`) — FIDELITY-15's fix is a fourth instance of this same
  pattern, not a new mechanism.
- v1.5 Phase 39's `DEFAULTBRIDGE-01` concrete-member default-bridge mechanism — DEFARG-04's direct precedent.
- `AsmClassFacts.kt`'s already-captured `PermittedSubclasses` list + `kettle-mapper`'s
  `SealedHierarchySynthesis.kt` — EXTRACT-07 wires an existing capture into an existing consumer, both files
  already open for editing.

### Established Patterns
- "Contained fixes with no cross-item file contention" — this project's own established grouping heuristic
  (per `SUMMARY.md`'s Phase 3 rationale) for bundling multiple small residuals into one phase.
- "Measured, not forced" — a documented precedence rule + regression fixture is an acceptable, complete
  outcome for EXTRACT-07 even without a real disagreement case found (mirrors SPEED-06's NO-GO precedent).
- Real JVM execution, `javap` verification — every success criterion in this phase requires real
  compiled-bytecode proof, never typecheck-only (consistent project-wide discipline).

### Integration Points
- `kettle-mapper` (function/parameter mapping, `KotlinToScala3Mapper.kt`) for DEFARG-04 and FIDELITY-15.
- `kettle-tasty-emitter`'s `RuntimeBackingSpec.kt` (`buildDefaultForwarder`) for DEFARG-04's bridge emission.
- `kettle-metadata-frontend` (`AsmClassFacts.kt`) + `kettle-mapper` (`SealedHierarchySynthesis.kt`) for
  EXTRACT-07.
- `kettle-consumer-support` (new reporting function) + one thin task/target per delivery layer
  (`kettle-gradle-plugin`, `kettle-sbt-plugin`, `kettle-mill-plugin`) for DOCTOR-01.

</code_context>

<specifics>
No specific requirements beyond the phase boundary and decisions above — all four items are engineering
extensions of already-proven mechanisms, with success criteria fully specified in ROADMAP.md.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (No interactive discussion was needed: all four items are
already fully specified by ROADMAP.md's own success criteria plus this milestone's own architecture research,
with no founder-level product ambiguity — matching Phase 46/56/57's own precedent of skipping discuss-phase
questions for fully-specified engineering-shaped phases.)

</deferred>

---

*Phase: 58-contained-mapper-consumer-path-fixes*
*Context gathered: 2026-09-28*
