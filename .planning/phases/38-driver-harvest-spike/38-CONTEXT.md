# Phase 38: Driver-Harvest Spike + Scope Reframe Lock - Context

**Gathered:** 2026-05-04
**Status:** Ready for planning

<domain>
## Phase Boundary

Milestone go/no-go gate. Manual + minimal-code experiments to prove that `dotty.tools.dotc.Driver.process()` (already invoked at `CompileTestHarness.scala:80,186,253,314`) emits a usable `.tasty + .class` pair when the temp output dir is preserved instead of deleted, and that downstream consumers (IntelliJ Scala plugin + Metals + sbt-zinc on `example`) can navigate + run the harvested artifacts without source on the classpath.

In scope:
- One generated extension `kotlin.collections.List<T>.foldIndexed` (or equivalent kotlin-stdlib Iterable-receiver extension that we know currently emits successfully) → `Driver.process(["-d", spike-out, sourceFile])` invocation → assert `.tasty + .class` pair appears in `spike-out/` with matching UUIDs (TASTy attribute in classfile points at the `.tasty` payload)
- Wire `spike-out/` as `unmanagedClasspath` for `example`; one passing munit case proves runtime reachability
- Full v2.6 production-scope smoke (all 5 jars: kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io + kotlinx-collections-immutable) — confirms ≥2000-method surface compiles + harvests without ICE / OOM / deadlock; phase passes if any jar succeeds end-to-end and gaps are documented for downstream phases
- IntelliJ Scala plugin + Metals smoke: open the harvested `.tasty + .class` pair in both IDEs; verify code-completion + go-to-definition (without source on classpath); confirm no IDE-blocking issue surfaces before substantial Phase 39+ investment
- GO/NO-GO verdict committed: GO → proceed to Phase 39; NO-GO → re-scope v3.0 (potentially abandon TASTy harvest in favor of staying source-only, revisit in v3.x with different driver strategy)

Out of scope (per REQUIREMENTS Out of Scope + STATE.md milestone-start lock):
- Production-quality `TastyEmitter` (lands Phase 40)
- Module split / package rename (lands Phase 39)
- New sbt task / dual-emit toggle (lands Phase 41)
- Two-phase wrapper emission (lands Phase 42)
- Inline-body parity / tasty-query round-trip (lands Phase 44)
- KCI mutate semantics bug fix (lands Phase 43)
- DropInJarUniversalityTest infrastructure (lands Phase 44)
- Direct `TastyPickler` / `TreePickler` invocation (NON-GOAL per Anti-Patterns; never)
- Custom TASTy serializer (NON-GOAL)
- Performance tuning / TASTy emit speed (defer to v3.x+)

</domain>

<decisions>
## Implementation Decisions

### Spike location

**Locked:** `plugin/src/test/scala/kotlininterop/spike/DriverHarvestSpike.scala` — a munit test (NOT a main app). Reason: piggybacks on existing `sbt plugin/test` infrastructure, classloader, and Coursier-cache jar resolution (`TestUtils.scala`); keeps spike outputs to the existing `target/` dir; auto-runs on every plugin/test execution after Phase 38 ships, providing a continuous regression guard for the harvest path even though Phase 41+ owns the production wiring.

### Spike experiment 1 — single-extension end-to-end (SPIKE-01 + SPIKE-02)

**Locked:** Generate ONE extension via the existing `CodeGenerator` (the smallest non-empty surface — `kotlin.collections.List<T>.first(): T` or similar from kotlin-stdlib). Write the synthesized source to a temp `.scala` file. Invoke `new dotty.tools.dotc.Driver().process(Array("-d", spikeOutDir, scalaFile, "-classpath", classpath))`. Assertions:
- `spikeOutDir / "kotlin" / "_ktInterop" / "package.tasty"` (or equivalent path matching the synthesized package) exists
- Same path with `.class` suffix exists
- TASTy header bytes 0-3 match `TastyFormat.MajorVersion=28, MinorVersion=9` magic per `tasty-core_3:3.8.3` constants
- `.class` file's `TASTY` attribute points at a payload whose UUID matches the `.tasty` file's UUID

For SPIKE-02: extend the spike with an `example/test` invocation that imports the harvested extension and asserts behavior at runtime. May require sbt-side wiring (small build.sbt edit) — accept the dirty edit for spike duration; revert on Phase 38 close-out.

### Spike experiment 2 — full 5-jar smoke (SPIKE-03)

**Locked:** Run the existing `MilestoneGateTest` 5-jar pipeline once with the harness's `deleteDirRecursive` call (line 366-369 region) commented out / replaced with an artifact-capture step. Walk the output dir; count `.tasty` files; cross-reference with method-emission count; document gaps where `.tasty` is absent for emitted methods. **Phase passes if any one of the 5 jars yields a fully-paired output.** Gaps logged to phase SUMMARY for Phase 39+ scoping; phase does NOT require all 5 jars green.

### Spike experiment 3 — IDE smoke (SPIKE-04)

**Locked:** MANUAL test — Phase 38 SUMMARY records: tester name, IntelliJ Scala plugin version, Metals + Bloop versions, screenshot or terminal-log evidence that go-to-definition / code-completion works on a harvested extension WITHOUT `.scala` on the IDE classpath. NOT automated; deferring to Phase 45 IDE-01 + IDE-02 for production smoke. Phase 38 IDE pass-criterion: "no obvious IDE-blocking error surfaces (e.g., 'TASTy version mismatch' / 'Cannot read TASTy' / 'Missing source attachment')" — explicitly low-bar; substantive IDE work lands in Phase 45.

### GO/NO-GO verdict commit

**Locked:** Phase 38 ships a single-line entry in `.planning/phases/38-driver-harvest-spike/38-VERDICT.md`:
- `GO` — proceed to Phase 39; record gaps documented during SPIKE-03 for downstream phases
- `NO-GO` — milestone re-scopes; record specific failure modes; STATE.md status flips back to `defining_requirements` with new constraints

`gsd-verifier` reads `38-VERDICT.md` during phase-verification step; `gaps_found` verdict triggers user-decision prompt per autonomous workflow blocker handling.

### Tooling

**Locked:**
- `tasty-core_3:3.8.3` — explicit declaration in `plugin` `% Test` scope (not yet `Compile` — TASTY-01 owns Compile-scope add in Phase 40); used in spike for `TastyHeaderUnpickler` header validation
- `tasty-query_3:1.8.0` % Test — NOT added in Phase 38 (TASTY-02 owns it in Phase 40); spike uses raw byte-inspection only
- No new compile-scope deps; no new sbt plugins; no production-code edits beyond the spike test file

### Risk acceptance

**Locked:** Phase 38 risk = **HIGH-RESEARCH (milestone go/no-go)**. Time-box: 1 day max for the spike test code; 1 day max for IDE smoke. If spike isn't producing valid TASTy after 2 days, the GO/NO-GO verdict is forced to NO-GO regardless of partial progress, and milestone re-scopes.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets

- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala:75-80, 186, 253, 314` — already invokes `new dotty.tools.dotc.Driver().process(...)` with `-d tmpOutDir`; output is exactly what Phase 38 wants to capture
- `CompileTestHarness.scala:366-369` — `deleteDirRecursive(tmpOutDir)` is THE line that needs to be conditional/captured; harvest experiment swaps this
- `plugin/src/test/scala/kotlininterop/TestUtils.scala` — jar resolution from Coursier cache + classloader; reuse for spike classpath construction
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — synthesizes Scala source from `KotlinExtensionFunction`; spike uses this verbatim (no edit) to produce one-extension test input
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — full 5-jar pipeline harness; spike experiment 2 forks a copy with output-capture instead of delete
- `tasty-core_3:3.8.3` is already a transitive dep via `scala3-compiler_3:3.8.3` — spike adds explicit declaration in Test scope only

### Established Patterns

- v2.5 Phase 33 / v2.6 Phase 35 plumbing-edit + verify pattern: small-surface code change + verification test + atomic commits
- v2.6 Phase 36 dependency-add pattern (KCI Phase 36-01): single build.sbt edit + acceptance grep
- `Using.resource` discipline for temp-dir cleanup (kettle global rule)

### Integration Points

- spike output path → eventually feeds `Compile / unmanagedClasspath` in Phase 41 DUAL-03; Phase 38 just proves the path is non-empty + valid TASTy
- spike test classloader = sbt-managed; no Fork.java needed for the spike (lighter than production generator path)
- IDE smoke is OUT-of-CI (manual); SUMMARY captures evidence for Phase 45 IDE-01/IDE-02 to verify against

</code_context>

<specifics>
## Specific Ideas

- Pick the simplest possible Kotlin extension function for SPIKE-01: target `kotlin.collections.IterableKt.first<T>(Iterable<T>): T` (verified in v2.6 generated output at `kotlin_collections_extensions.scala`). Avoids inline-body decompilation, generic-receiver complexity, opaque-type wrappers — pure end-to-end harvest validation.
- SPIKE-03 acceptance: run on `kotlin-stdlib` first (largest surface = most likely to surface ICE / OOM); if it passes, run on KCI (smallest surface = fastest iteration); skip arrow-core / kotlinx-datetime / kotlinx-io for Phase 38 unless free time remains. Gaps logged to SUMMARY for Phase 39 / 40 / 42 to address.
- IDE smoke (SPIKE-04): test in IntelliJ first (broader user base), then Metals. Both must show ≥1 successful go-to-definition for phase pass. If either IDE fails completely (cannot load TASTy at all), surface as Phase 45 blocker — NOT Phase 38 blocker (Phase 38's IDE bar is "no fundamental block surfaces").

</specifics>

<deferred>
## Deferred Ideas

- Phase 0 opportunistic NEL.apply investigation (carried from v2.5/v2.6 OPARROW-01) — out of Phase 38 scope; revisit in Phase 44 if free time during parity push
- Phase 0 opportunistic FUNCN-FOLLOWUP (relax `hasUnboundTypeParams` for Function3+) — out of Phase 38 scope; v3.x candidate
- Phase 0 opportunistic TASTy-only Scala 3 features (transparent inline, match types) — out of v3.0 entirely; v3.x+

</deferred>
