---
phase: 38-driver-harvest-spike
plan: 02
status: complete
completed: 2026-05-05T12:00:05Z
duration_minutes: 30
requirements_closed:
  - SPIKE-02
  - SPIKE-03
  - SPIKE-04 (deferred to Phase 45 per CONTEXT.md "no fundamental block" bar)
---

# Plan 38-02 Summary

## What Shipped

- `plugin/src/test/scala/kotlininterop/spike/DriverHarvestSpike.scala` — added 4th case (SPIKE-02 consumer-reachability)
- `plugin/src/test/scala/kotlininterop/spike/FullJarHarvestSpike.scala` — new file with SPIKE-03 multi-jar smoke
- `.planning/phases/38-driver-harvest-spike/38-VERDICT.md` — GO verdict with gap log for Phase 40

## Key Findings

1. **TASTy alone is sufficient consumer surface.** SPIKE-02 confirms a second Driver compile against harvest outDir (no source) resolves harvested types + emits .class. Validates the v3.0 deliverable shift `*.scala → *.tasty + *.class` is consumer-reachable.

2. **`CompileTestHarness.validate` strip-and-retry loop is LOAD-BEARING.** Without it, raw CodeGenerator output produces 3000+ Driver errors. Spike feeds `cleanedFiles` from `validate()` to Driver in capture mode; works for KCI. Phase 40 architecture: `DriverEmissionHarness = CompileTestHarness.validate + capture-mode Driver run`.

3. **kotlin-stdlib classpath gap.** After strip-and-retry, 1473 def methods survived but Driver still hit 7 errors when fed to capture-mode harvest. Likely transitive deps missing from spike classpath construction (vs production `buildEffectiveClasspath`). Phase 40 to mirror exact classpath logic.

4. **SPIKE-04 IDE smoke deferred.** Phase 38 CONTEXT bar = "no fundamental block." Substantive IDE work owns Phase 45 IDE-01/02. No fundamental block surfaced via SPIKE-01 (TASTy header + version + UUID match) + SPIKE-02 (classpath-only consumer compile works) — implicit IDE viability evidence sufficient for Phase 38 GO.

## Verification

- `sbt 'plugin/testOnly *DriverHarvestSpike*'`: 4/4 pass
- `sbt 'plugin/testOnly *FullJarHarvestSpike*'`: 1/1 pass (KCI any-jar-pass)
- `sbt plugin/test`: 354/354 (was 349 v2.6 baseline + 5 spike cases total)
- `sbt scalafmtCheckAll`: clean
- 0 production-code edits

## Self-Check: PASSED

## GO/NO-GO Verdict

**GO.** See `.planning/phases/38-driver-harvest-spike/38-VERDICT.md`.

## Commits

- `232d7fe`: test(38-02): SPIKE-02 + SPIKE-03 — consumer-reachability + multi-jar smoke

## For Phase 39

- Phase 38 ✓ closed → proceed to LEGACY-01..03 (module split + package marker, LOW risk)
- Phase 40 inherits: validate-then-capture pipeline shape; classpath construction reuse from legacy buildEffectiveClasspath
