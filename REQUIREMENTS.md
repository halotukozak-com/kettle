# Requirements: Kettle v3.0 TASTy Generation

**Defined:** 2026-05-04
**Core Value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Goal:** Ship TASTy + classfile artifacts as the primary kettle deliverable so downstream consumers no longer recompile generated code on every build. Source synthesis remains an internal intermediate; only the deliverable shifts from `*.scala` to `*.tasty + *.class`. Pipeline must work for ANY Kotlin jar (universality invariant from v1.0).

## v3.0 Requirements

Eight phases, ~30 requirements. Each maps to one phase. Reframed 2026-05-04 from "direct TASTy emission" to "TASTy harvesting" after research established no public TASTy-writer library exists.

### SPIKE-01..04 — Phase 38: Driver-Harvest Spike + Scope Reframe Lock

- [x] **SPIKE-01**: Manual experiment — take ONE generated extension (e.g., `kotlin.collections.List<T>.foldIndexed`), invoke `dotty.tools.dotc.Driver.process(["-d", spike-out, sourceFile])`, confirm Dotty's standard pipeline writes `.class + .tasty` pair to `spike-out/` with matching UUIDs.
- [x] **SPIKE-02**: Wire `spike-out/` as `unmanagedClasspath` in `example` sub-project; verify `import kotlin.interop.*` resolves and runs at example/test runtime end-to-end (one passing munit case from Phase 0 jar).
- [x] **SPIKE-03**: Run on full v2.6 production scope (all 5 jars: kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io + kotlinx-collections-immutable) — confirm Driver-harvest produces TASTy + classfile pair across the full ≥2000-method surface without ICE / OOM / deadlock. Phase passes if any jar succeeds end-to-end; document gaps for subsequent phases.
- [x] **SPIKE-04**: IDE smoke test — IntelliJ Scala plugin + Metals navigate generated extensions from TASTy-only output (no `.scala` source on classpath). Confirms no IDE-blocking issue before substantial investment.

### LEGACY-01..03 — Phase 39: Module Split + Package Marker

- [x] **LEGACY-01**: Move `CodeGenerator.scala`, `WrapperGenerator.scala`, `CompileTestHarness.scala` (and any code-emission-only helpers) to `kotlininterop.legacy.*` package — same module, package-name change only. Content unchanged. All v2.6 tests still pass.
- [x] **LEGACY-02**: Create empty `kotlininterop.tasty.*` package skeleton — placeholder `TastyEmitter.scala` (no-op stub), reserved for Phase 40.
- [x] **LEGACY-03**: Add `NoLegacyImportsFromTastyTest` lint test — fails build if any file under `kotlininterop.tasty.*` imports from `kotlininterop.legacy.*` directly. Both paths consume shared `Model` / `MetadataReader` / `TypeMapper` / `BytecodeVerifier` / `InlineDecompiler` / `SkipReason` instead.

### TASTY-01..04 — Phase 40: TastyEmitter Skeleton + DriverEmissionHarness

- [x] **TASTY-01**: Add `tasty-core_3:3.8.3` (explicit declaration; transitively present today via `scala3-compiler_3`) to `plugin` dependencies for `TastyHeaderUnpickler` / `TastyFormat` access in tests.
- [x] **TASTY-02**: Add `ch.epfl.scala:tasty-query_3:1.8.0 % Test` to `plugin` for round-trip TASTy structural validation.
- [x] **TASTY-03**: Refactor `kotlininterop.legacy.CompileTestHarness` → new `kotlininterop.tasty.DriverEmissionHarness` that captures Driver's `.tasty + .class` output (configurable retain-vs-delete output dir flag). Legacy harness keeps its delete-on-success semantics.
- [x] **TASTY-04**: Add `SkipReason.TastyEmissionFailed` parallel to existing `CompileTestFailure`. Categorized as inherent (TASTy emit failure = the generated def is invalid; no avoidable surface).

### DUAL-01..04 — Phase 41: Dual-Emit Wiring in GeneratorMain

- [x] **DUAL-01**: `GeneratorMain` orchestrator branches at Step 7 (post-verification) → Step 8 (emission). Both legacy source path and new TASTy path consume the same verified `KotlinExtensionFunction` corpus.
- [x] **DUAL-02**: System-property toggle `kotlinInteropEmitMode=Source|Tasty|Both` (default `Source` until Phase 45 cutover). Read via `sys.props.getOrElse("kotlinInteropEmitMode", "Source")`.
- [x] **DUAL-03**: New sbt task `generateKotlinTastyArtifacts` parallel to existing `generateKotlinExtensions`. Output → `Compile / unmanagedClasspath`. zinc cache scoped per task.
- [x] **DUAL-04**: `Both` mode runs both pipelines; emission counts + skip reasons compared at end-of-run; divergence logged (categorical, not gating, until Phase 45 cutover criterion).

### WRAP-01..03 — Phase 42: Wrapper-Extension Two-Phase Emit

- [x] **WRAP-01**: Two-phase Driver invocation port — wrapper TASTy emitted first; wrapper classpath augmented; extension TASTy emitted second. Mirrors v2.6 `validateWithWrappers` two-pass mechanics (existing `CompileTestHarness` lines 142-369 port directly with capture-vs-delete swap).
- [x] **WRAP-02**: Type-alias fallback path under harvest — when wrapper compile-test fails, type-alias fallback fires same as legacy path; resulting type-alias TASTy emits.
- [ ] **WRAP-03**: Duration relay round-trip test — emit Duration-relay TASTy via harvest; load back via `tasty-query`; assert no cyclic-reference exception (regression guard for the v1.1 Dotty classfile-reader ICE that motivated the relay pattern).

### KCI-MUTATE-01 — Phase 43: KCI mutate semantics bug closure (pre-parity)

- [ ] **KCI-MUTATE-01**: Close v2.6 KCI-FOLLOWUP `mutate` semantics bug (`InlineDecompiler` loses `apply(mutator)` chain step; generated body is `self.builder.build` instead of `builder().apply(mutator).build()`). Must close BEFORE TASTy parity gate — otherwise the bug becomes invisible in pickled bytes. New test asserts `PersistentList.mutate { b => b.add(...) }` actually mutates.

### PARITY-01..05 — Phase 44: TASTy-Path Parity Coverage on 5 Jars

- [ ] **PARITY-01**: Dual-emit (`Both` mode) runs across all 5 v2.6 production jars; both pipelines produce ≥2000 generated methods (matches v2.6 GATE-03 floor).
- [ ] **PARITY-02**: TASTy emit count ≥ source emit count across full 5-jar pipeline (TASTy MUST NOT regress source coverage).
- [ ] **PARITY-03**: Per-skip-reason categorization matches across pipelines: 0 categorical divergence (same number of avoidable / inherent skips per category, per jar).
- [ ] **PARITY-04**: `tasty-query` round-trip validation succeeds on all inline-body-decompiled methods (sumOf, takeIf/let/run/with, mutate, FunctionN bridges) — confirms inline expansion semantics preserved end-to-end.
- [ ] **PARITY-05**: All v2.6 munit suites pass against TASTy output: `KotlinFunction2BridgeTest`, `KotlinFunction3BridgeTest`, `KotlinKciSmokeTest`, `DurationSyntaxTest`, `ULongRangeRelayTest`, `ArrowExtendedTest`, `KtorArrowDemo`. 1266+ tests green; 0 regressions.

### GENERIC-01..02 — Phase 44 (cross-cutting): Drop-in-Jar Universality Surface

- [ ] **GENERIC-01**: Add `plugin/src/test/resources/test-jars/` directory + `DropInJarUniversalityTest`. Test scans the directory for `*.jar`, runs the full TASTy harvest pipeline against each found jar, asserts: (a) pipeline does not throw; (b) ≥1 extension method emits; (c) per-jar avoidable_skip == 0 OR justified failure with categorized SkipReason. Test passes with empty directory (no-op). User can drop any Kotlin jar into the directory and re-run to validate universality on their own jar without modifying production code.
- [ ] **GENERIC-02**: README / contributing doc snippet documents the drop-in-jar test surface — how to add a jar, how to read the output, how to file an issue if the harvest fails for that jar.

### IDE-01..02 — Phase 45: Sources-Jar Companion + IDE Verification

- [ ] **IDE-01**: Synthesized `.scala` files persisted alongside `.tasty + .class` in a sources-jar / sources directory. IntelliJ Scala plugin + Metals can navigate go-to-source from TASTy. Always-on (cost ≈ 0; user expectation).
- [ ] **IDE-02**: `example/test` runs unchanged on TASTy-only output (no source on test classpath). Smoke validates real consumer build flow through TASTy artifacts.

### CUTOVER-01..03 — Phase 45: Cutover + Sunset Timeline + Ship

- [ ] **CUTOVER-01**: Flip `kotlinInteropEmitMode` default `Source` → `Tasty`. Legacy source path still selectable via override.
- [ ] **CUTOVER-02**: New `GATE-07` in `MilestoneGateTest` — asserts TASTy emit count ≥ 2000, ≥ source emit count, 0 categorical divergence, 3 deterministic runs. Replaces / supplements GATE-03 for v3.0 scope.
- [ ] **CUTOVER-03**: Sunset timeline pinned in MILESTONES.md / CHANGELOG.md — legacy source-emission path retained for ≥2 release cycles after v3.0 ship; deletion candidate phase scheduled for v3.2 or later. Never deleted in v3.0 (per STATE.md).

## Success Criteria — v3.0 Ship Gate

All requirements satisfied AND:

- TASTy emit count ≥ 2000 across 5-jar pipeline
- TASTy emit count ≥ source emit count (no regression vs legacy)
- 0 categorical skip-reason divergence between source + TASTy paths
- 3 deterministic `sbt plugin/test` runs (parity gate stable)
- KotlinFunction2/3BridgeTest + KotlinKciSmokeTest + DurationSyntaxTest + KtorArrowDemo all pass against TASTy-only output
- IntelliJ + Metals navigate generated extensions from TASTy + sources-jar
- DropInJarUniversalityTest passes with v2.6 5-jar surface in `test-jars/`; passes with empty directory; passes with at least one out-of-scope jar dropped in
- KCI `mutate` semantics bug closed (KCI-FOLLOWUP partial closure)
- 0 compile errors on clean build
- Cutover criterion verified: 3 consecutive deterministic runs match across all 5 jars

## Out of Scope

Explicitly excluded for v3.0. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Direct `TastyPickler` / `TreePickler` invocation | Package-private; reproducing compiler internals = 3-6 month effort + perpetual minor-version churn (research §Pitfalls 2-4 advocacy rejected on STACK + ARCHITECTURE evidence) |
| Custom TASTy serializer | Tracking minor-version format changes by reading scala/scala3 PRs is astronomical maintenance burden |
| `scala3-staging` / macro-based emission | Wrong mechanism (in-process runtime, not disk emitter) |
| TASTy-only distribution (drop classfile) | Java consumers + JVM runtime need classfiles; STATE.md says TASTy + classfile pair |
| Cross-version TASTy emission | Lock to one Scala 3 minor (3.8.x); next-minor support is v3.x+ |
| `transparent inline def` generation | TASTy-enables feature; not in v3.0 MVP |
| Match types / whitebox macros / implicit function types | TASTy enables but kettle has no machinery to construct them; defer to v3.x+ |
| Best-effort partial TASTy emission | avoidable_skip == 0 invariant carries from v2.5; no degraded TASTy |
| Dual-emit forever (steady-state) | Cutover criteria + sunset timeline mandatory; transition only |
| Bumping Scala 3.8.3 → 3.8.4-RC2 mid-milestone | Mid-milestone churn risk on legacy path serving ~2000 methods during dual-emit |
| Maven Central publishing | Existing OOS (MAVEN-01); separate milestone |
| Suspend / Flow / serialization | Existing OOS (SUSPEND-01 / FLOW-01 / SERIAL-01); v3.x+ |
| FUNCN-FOLLOWUP (relax `hasUnboundTypeParams`) | v2.6 deferred; not gating v3.0; opportunistic in Phase 0 spike if cheap |
| NEL.apply pipeline integration | v2.5 OPARROW-01 partial-deferred; investigate opportunistically in Phase 0; do NOT gate v3.0 |
| Performance optimization (TASTy-emit speed) | First make it correct; tune in v3.x+ |
| Source-emission deletion | Move to legacy module; keep reachable for ≥2 release cycles per CUTOVER-03 |

## Out-of-Scope Items Promoted to Future Milestones

### Future generator capabilities

- **TASTY-TRANSPARENT-01**: `transparent inline def` generation (compile-time type refinement; TASTy-only feature)
- **TASTY-MATCH-01**: Match-type emission for kotlin sealed-class hierarchies
- **MAVEN-01**: Maven Central publishing pipeline (carries forward)
- **SUSPEND-01**: Suspend function support via Continuation bridge (carries forward)
- **FLOW-01**: kotlinx-coroutines Flow interop (depends on SUSPEND-01)
- **SERIAL-01**: kotlinx-serialization support (Kotlin compiler plugin)
- **FUNCN-SUSPEND**: Suspend Function3+ bridge (depends on SUSPEND-01)
- **KCI-RT-01**: KCI runtime ergonomics helper (`builderUse`, etc.)
- **FUNCN-FOLLOWUP**: Relax `hasUnboundTypeParams` for Function3+ on raw-generic receivers — carries from v2.6
- **KCI-FOLLOWUP**: Investigate ~40-method KCI yield gap — carries from v2.6 (mutate semantics bug closes in v3.0 KCI-MUTATE-01)
- **TASTY-LEGACY-DELETE**: Delete legacy source-emission path entirely (≥2 release cycles after v3.0 ship; v3.2+ candidate)
- **TASTY-CROSS-VERSION**: Cross-Scala-3-minor TASTy emission (e.g., 3.7 + 3.8 + 3.9 from one milestone) — v3.x+ if user demand surfaces

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| SPIKE-01 | 38 | Complete |
| SPIKE-02 | 38 | Complete |
| SPIKE-03 | 38 | Complete |
| SPIKE-04 | 38 | Complete |
| LEGACY-01 | 39 | Complete |
| LEGACY-02 | 39 | Complete |
| LEGACY-03 | 39 | Complete |
| TASTY-01 | 40 | Complete |
| TASTY-02 | 40 | Complete |
| TASTY-03 | 40 | Complete |
| TASTY-04 | 40 | Complete |
| DUAL-01 | 41 | Complete |
| DUAL-02 | 41 | Complete |
| DUAL-03 | 41 | Complete |
| DUAL-04 | 41 | Complete |
| WRAP-01 | 42 | Complete |
| WRAP-02 | 42 | Complete |
| WRAP-03 | 42 | Pending |
| KCI-MUTATE-01 | 43 | Pending |
| PARITY-01 | 44 | Pending |
| PARITY-02 | 44 | Pending |
| PARITY-03 | 44 | Pending |
| PARITY-04 | 44 | Pending |
| PARITY-05 | 44 | Pending |
| GENERIC-01 | 44 | Pending |
| GENERIC-02 | 44 | Pending |
| IDE-01 | 45 | Pending |
| IDE-02 | 45 | Pending |
| CUTOVER-01 | 45 | Pending |
| CUTOVER-02 | 45 | Pending |
| CUTOVER-03 | 45 | Pending |

**Coverage:**
- v3.0 requirements: 31 total
- Mapped to phases: 31 (all mapped via 8-phase decomposition; no orphans; no duplicates)
- Unmapped: 0

**Phase distribution:**
- Phase 38 (Spike — milestone go/no-go): 4 reqs (SPIKE-01..04)
- Phase 39 (Module Split): 3 reqs (LEGACY-01..03)
- Phase 40 (TastyEmitter Skeleton): 4 reqs (TASTY-01..04)
- Phase 41 (Dual-Emit Wiring): 4 reqs (DUAL-01..04)
- Phase 42 (Wrapper Two-Phase): 3 reqs (WRAP-01..03)
- Phase 43 (KCI mutate bug closure): 1 req (KCI-MUTATE-01)
- Phase 44 (Parity + GENERIC + Drop-in-Jar): 7 reqs (PARITY-01..05 + GENERIC-01..02)
- Phase 45 (IDE + Cutover + Ship): 5 reqs (IDE-01..02 + CUTOVER-01..03)

---
*Requirements defined: 2026-05-04*
*Roadmap ratified: 2026-05-04 — phase numbering 38..45*
*Status: ready_to_plan → plan-phase per phase, starting with Phase 38 (HIGH-RESEARCH milestone go/no-go gate)*
