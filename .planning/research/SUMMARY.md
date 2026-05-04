# v3.0 TASTy Generation — Research Summary

**Project:** Kettle — Kotlin to Scala 3 extension generator
**Milestone:** v3.0 TASTy Generation
**Synthesized:** 2026-05-04
**Confidence:** HIGH (4 independent researchers converged on the central finding)

---

## Headline Recommendation

**Drive the existing `dotty.tools.dotc.Driver.process()`** (already invoked by kettle's `CompileTestHarness` at lines 80, 186, 253, 314) and stop deleting the temp output directory — Dotty already produces the `.tasty + .class` pair on every run; v3.0 simply harvests it. **Do NOT** attempt to invoke `dotty.tools.dotc.core.tasty.TastyPickler` directly: it is package-private, requires a fully-staged compiler `Context` plus typed `tpd.Tree` instances, and would amount to forking compiler internals (3–6 month single-contributor effort, perpetual minor-version churn). Recommended path is ~50 LOC of new code on top of v2.6 infrastructure.

---

## Scope Reframe (REQUIRED before phase planning)

The current language in `STATE.md:40-41` and `PROJECT.md:111` says:

> "Read Kotlin `@Metadata` → emit TASTy + classfile pair directly. **Skip Scala source step** on the primary path."

This is **incorrect on the recommended path** and must be revised before roadmap creation. The convergent research finding (STACK §Executive Summary; ARCHITECTURE Top-Line Finding #2; FEATURES §6 Adjacent Libraries; PITFALLS Pitfall 2) is that **no public TASTy-writer library exists** and constructing one is infeasible in v3.0's effort envelope.

**Replacement language:**

> v3.0 reframes "TASTy direct emission" as **TASTy harvesting**: continue invoking `dotty.tools.dotc.Driver.process()` (already kettle's compile-test mechanism), capture the `.tasty + .class` pair Dotty's standard pipeline emits, and ship those artifacts in the kettle distribution rather than re-deriving them on every consumer build. Source synthesis remains an internal intermediate (the typer is the safety net); only the **deliverable shifts** from `*.scala` to `*.tasty + *.class`.

This reframe preserves the user-visible v3.0 outcome (downstream consumers no longer recompile kettle's generated source — savings of 3–7s per consumer compile per FEATURES §3) while honoring the empirical reality of the Scala 3 ecosystem in 2026-Q2.

**Note on dissent:** PITFALLS Pitfalls 2/3/4/9 advocate direct `TastyPickler` invocation behind a version-isolating facade. STACK rates this as 3-6 month effort to reproduce ~2K LOC of compiler internals — **infeasible for v3.0**. Synthesis ratifies the Driver-harvest path; PITFALLS' direct-pickler recommendation is logged as **EXPLICIT NON-GOAL** below.

---

## Volume Baseline Resolution

FEATURES.md cites **1574** unique `def ` emissions (grep over `example/target/.../kotlin-interop/*.scala`); PROJECT.md line 102 cites **2003** generated methods. Discrepancy = grep-pattern coverage:

- **1574 = source-emission baseline def count** — leading-spaces `^\s+def ` in extension-block files only
- **2003 = milestone-shipped generated count** — includes runtime shims, KCI alias variants, relay-impl methods inside `object` bodies, package-level functions

**v3.0 parity gate: ≥2000** (matches existing GATE-03 floor; same methodology as v2.6 close-out).

---

## Stack (HIGH confidence — see STACK.md)

**Core technologies (no version churn):**
- **Scala 3.8.3** (existing) — TASTy + classfile emission via `Driver.process()`. Stay on 3.8.3.
- **`scala3-compiler_3:3.8.3`** (existing plugin dep) — hosts Driver, Pickler phase, GenBCode backend.
- **`tasty-core_3:3.8.3`** (NEW explicit; transitively present) — read-side TASTy header validation in tests (`TastyHeaderUnpickler`, `TastyFormat.MajorVersion=28`, `MinorVersion=9`).
- **`ch.epfl.scala:tasty-query_3:1.8.0`** (NEW; test-only) — round-trip TASTy structural validation. Apache-2.0; loose version coupling.
- **kotlin-metadata-jvm 2.1.20, ASM 9.7.1, scalameta 4.15.2, sbt-assembly 2.3.0, munit 1.0.3** — unchanged from v2.6.

**TASTy version compatibility:** Scala 3.8.3 emits TASTy `28.9-0`. Backward-compat policy `3.x1.y1` reads `3.x2.y2` if `x1 ≥ x2`; major 28 stable since Scala 3.0.0 (2021). Low maintenance burden.

---

## Features (HIGH parity / MEDIUM TASTy-enables — see FEATURES.md)

**Must have (table stakes — parity bar):** every v2.6 feature category re-emits via TASTy path; ≥2000 generated methods; avoidable_skip == 0 across 5 jars; 0 compile errors; Function0..22 lambda bridges; inline `def` with decompiled bodies (5+ patterns + sumOf hand-template); WrapperGenerator opaque types + alias-fallback; opaque-relay objects (12 relay files); operator symbols; `@deprecated` redirects; `given Ordering[T]`.

**Should have (transition):** dual-emit infrastructure (`EmitMode.Source` / `Tasty` / `Both`); TASTy validation harness via `tasty-query`; cutover criteria + sunset timeline; sources-jar companion for IDE go-to-source.

**Defer (v3.x+):** `transparent inline def`; match types; whitebox macros; performance optimizations; legacy source-path sunset.

---

## Architecture (HIGH confidence — see ARCHITECTURE.md)

**Recommended: same-module + package marker** (NOT separate sbt sub-module). Shared layer (Model, MetadataReader, TypeMapper, BytecodeVerifier, InlineDecompiler, SkipReason — 1689 LOC) consumed by both paths verbatim.

**Major components:**

1. **`kotlininterop.legacy.*` (relocated, content unchanged)** — `CodeGenerator`, `WrapperGenerator`, `DataClassGenerator`, `SealedClassGenerator`, `CompileTestHarness`. Pure package-name change.
2. **`kotlininterop.tasty.*` (NEW)** — `TastyEmitter` (entry point), `DriverEmissionHarness` (refactor of `CompileTestHarness` that *captures* output instead of *deleting* it), `EmittedArtifact` (data carrier).
3. **Shared (unchanged)** — Model, MetadataReader, TypeMapper, BytecodeVerifier, InlineDecompiler, SkipReason (+1 case `TastyEmissionFailed`).
4. **`GeneratorMain.scala`** — orchestrator extended to invoke both paths post-verification (Step 7 → 8 boundary).
5. **build.sbt** — add `generateKotlinTastyArtifacts` task feeding `Compile / unmanagedClasspath`. Two parallel sbt tasks let zinc cache each output type independently.

**Pipeline branch point:** post-verification, pre-emission. Both paths share Steps 1–7; diverge at Step 8.

**Compile-test harness fate:** Driver-emit IS the validator. Same Driver invocation that legacy harness uses for compile-test becomes the TASTy emit operation; failures map to `SkipReason.TastyEmissionFailed`; satisfies v2.5 `avoidable == 0` invariant trivially.

---

## Pitfalls — Top 5 Milestone-Shaping

1. **TASTy version coupling (Pitfall 1).** Auto-mitigated under harvest model — emitter IS the runtime compiler's pickler. Phase 0 confirms.
2. **Inline expansion semantics (Pitfall 5).** Typer runs in harvest model, so semantics preserved. Close KCI `mutate` semantics bug *before* TASTy cutover; round-trip via `tasty-query` for inline-body methods; dual-emit during transition.
3. **JVM classfile + TASTy pairing (Pitfall 6).** Dotty's `GenBCode` emits paired output with matching UUIDs; kettle copies both atomically. **Reject** any plan that emits TASTy via hand-rolled ASM classfiles.
4. **WrapperGenerator two-phase order (Pitfall 8).** Wrapper TASTy must be on classpath before extension TASTy. Two-phase Driver invocation; existing `validateWithWrappers` two-pass mechanics (line 142-369) port directly.
5. **CompileTestHarness obsoletion (Pitfall 7).** Harness is *not* obsolete under harvest — it IS the emitter. Driver succeeds → artifact written; failures → `removeFailingDefs` + retry.

**Plus dual-emit drift (Pitfall 10, MAJOR):** define cutover criterion EARLY — concrete: same extension method names + same skip-reason categorization across 5 jars, N ≥ 3 deterministic runs, 0 categorical divergence.

---

## Suggested Phase Decomposition (8 phases)

1. **Phase 0 — Driver-Harvest Spike + Scope Reframe Lock** (HIGH-research; milestone go/no-go gate). Manual experiment: ONE generated extension → `Driver.process(["-d", spike-out, sourceFile])` → confirm `.class + .tasty` pair → wire as `unmanagedClasspath` in `example` → verify IntelliJ + Metals see extensions.
2. **Phase 1 — Module Split + Package Marker** (LOW; ~0.5 day). `kotlininterop.legacy.*` and `kotlininterop.tasty.*` boundaries; `NoLegacyImportsFromTastyTest` lint.
3. **Phase 2 — TastyEmitter Skeleton + DriverEmissionHarness**. New deps `tasty-core_3:3.8.3` + `tasty-query_3:1.8.0`. `SkipReason.TastyEmissionFailed` added.
4. **Phase 3 — Dual-Emit Wiring in GeneratorMain**. Branch at Step 7→8; `kotlinInteropEmitMode=Source|Tasty|Both` selector; `generateKotlinTastyArtifacts` sbt task → `Compile / unmanagedClasspath`; default still `Source` until parity verified.
5. **Phase 4 — Wrapper-Extension Two-Phase Emit**. Type-alias fallback under harvest; Duration relay round-trip test (cyclic-ref ICE regression guard).
6. **Phase 5 — TASTy-Path Parity Coverage**. Dual-emit on all 5 jars; emit-count comparison; `tasty-query` round-trip for inline-body methods; KCI `mutate` semantics bug closure (recommend dedicated phase between 4 and 5).
7. **Phase 6 — Sources-Jar Companion + IDE Verification**. Persist synthesized `.scala` to `classDirectory/sources/`; verify Metals + IntelliJ.
8. **Phase 7 — Cutover + Ship**. Verify cutover criterion; flip default to TASTy; new `GATE-07` for TASTy parity; sunset timeline (≥2 release cycles before legacy deletion).

**Phase numbering:** continue from v2.6's 35-37 → Phase 0 spike = Phase 38, Phase 1 = Phase 39, … Phase 7 = Phase 45.

---

## Open Questions for Requirements / Roadmap

1. **Phase 0 spike scope:** all 5 jars OR `kotlin-stdlib` + KCI only? **Recommend latter** (time-boxed risk).
2. **Cutover criterion N:** **Recommend 3** deterministic runs (matches existing 3-run gate).
3. **Sources-jar persistence:** always-persist vs opt-in? **Recommend always-persist** (cost ≈ 0; preserves IDE go-to-source).
4. **KCI `mutate` bug closure:** dedicated pre-Phase-5 phase OR parallel? **Recommend dedicated**.
5. **NEL.apply investigation:** Phase 0 opportunistic or v3.x? **Recommend opportunistic, don't gate v3.0.**
6. **Phase numbering:** continue from v2.6's 35-37 (38 = Phase 0 spike, …) — **recommend continue**.
7. **Cutover gate location:** new `GATE-07` for TASTy parity, or extend GATE-03? **Recommend new GATE-07**.
8. **Dual-emit toggle name:** `kettle.tastyEmit=true|false` vs `kotlinInteropEmitMode=Source|Tasty|Both`? **Recommend latter** (3-state semantics).
9. **Sunset timeline:** what counts as a "release cycle"? Pin in Phase 7 close-out.
10. **Failure attribution:** Phase 0 verifies that synthetic positions reference Kotlin classfile + method signature debuggably.

---

## Anti-Patterns / Non-Goals (v3.0 will NOT attempt)

1. **NO direct `TastyPickler` / `TreePickler` invocation.** Package-private; reproducing compiler internals = 3-6 month effort with perpetual minor-version churn. (PITFALLS Pitfalls 2/3/4/9 advocacy rejected on STACK + ARCHITECTURE evidence.)
2. **NO custom TASTy serializer.** Tracking minor-version format changes by reading scala/scala3 PRs is astronomical maintenance burden.
3. **NO scala3-staging or macro-based emission.** Wrong mechanism.
4. **NO TASTy-only distribution.** Java consumers need classfiles; STATE.md says TASTy + classfile.
5. **NO cross-version TASTy emission.** Choose ONE Scala 3 minor (3.8.x).
6. **NO bytecode-level optimization in TASTy.** Dotty backend already does this.
7. **NO `transparent inline def`** in v3.0 scope.
8. **NO whitebox macros, match types, implicit function types** in generated output.
9. **NO best-effort partial TASTy emission.** avoidable_skip == 0 invariant carries.
10. **NO dual-maintenance forever (A11).** Cutover criteria + sunset timeline mandatory.
11. **NO bumping Scala 3.8.3 → 3.8.4-RC2 mid-milestone.**
12. **NO Maven Central publishing in v3.0** (existing OOS).
13. **NO source-emission deletion in v3.0.** Move to legacy module; keep reachable per STATE.md.

---

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | POM + cellar verification of `tasty-core_3:3.8.3` and `scala3-compiler_3:3.8.3`; "no public TASTy-writer library exists" verified across docs.scala-lang.org, scalacenter/tasty-query, scalacenter/tasty-mima, scala3 source. |
| Features | HIGH (parity) / MEDIUM (TASTy-enables) | Parity matrix anchored to `find + grep + wc`. TASTy-enables speculation honestly labeled. |
| Architecture | HIGH | Direct source read of GeneratorMain, CompileTestHarness (lines 80/186/253/314), WrapperGenerator, InlineDecompiler, Model, build.sbt. |
| Pitfalls | HIGH (TASTy versioning + classfile pairing) / MEDIUM (Dotty internal API stability under harvest) | Pitfalls 2-3 (custom serializer + internal API drift) MOOT under recommended Driver-harvest path. PITFALLS.md was written assuming direct-pickler invocation; recommendations for that path documented but DEPRIORITIZED. |

**Overall confidence:** HIGH. 4 independent researchers converged on Driver-harvest, no public TASTy-writer.

---

*Synthesis written: 2026-05-04*
