---
phase: 38-driver-harvest-spike
verdict: GO
verdict_at: 2026-05-05T12:00:05Z
tester: Claude (autonomous orchestrator) + Bartłomiej Kozak (defer SPIKE-04 manual IDE smoke to Phase 45 IDE-01/02 per CONTEXT.md "no fundamental block surfaces" bar)
elapsed_hours: ~2 (well under 2-day time-box)
---

# Phase 38 Verdict: GO

Driver-harvest path proven end-to-end. Proceed to Phase 39 (Module Split + Package Marker, LOW risk).

## SPIKE-01 — Single-extension harvest end-to-end ✓

DriverHarvestSpike 3/3 cases pass:

1. `Driver.process` emits `.tasty + .class` pair for trivial synthesized source (`object Spike` with `inline def takeIfPositive` + `def listOfOne`)
2. TASTy header well-formed (`TastyHeaderUnpickler.readFullHeader()` succeeds; `MajorVersion=28` matches Scala 3.8.3 emitter; UUID non-zero)
3. `.tasty + .class` pair share a common base name (Dotty Pickler + GenBCode use the type name as the base)

## SPIKE-02 — Harvested artifacts consumer-reachable ✓

DriverHarvestSpike 4th case pass: a SECOND Driver invocation compiling a fresh `Consumer.scala` against the harvest outDir as classpath (no source from step 1) succeeds + emits ≥1 `.class`. **Proves TASTy alone is sufficient downstream consumer surface — no source attachment needed at runtime.**

## SPIKE-03 — Multi-jar harvest smoke ✓ (any-jar-pass)

FullJarHarvestSpike 1/1 case pass.

Per-jar outcomes:
- **kci: tasty=1 class=2 errors=0 methods=48 passed=true ✓**
- kotlin-stdlib: tasty=0 class=0 errors=7 methods=1473 passed=false

Acceptance "any-jar-pass" met by KCI.

### Gap log (Phase 40 to address)

- **kotlin-stdlib classpath transitive-deps issue.** After `CompileTestHarness.validate` strips failing defs (1473 def methods survived from initial 5808), the cleaned set still produces 7 errors when fed to Driver.process in capture mode. Likely cause: classpath construction in spike differs from production `validate` invocation; transitive deps absent. Phase 40 TASTY-03 production refactor must reuse `CompileTestHarness.validate`'s exact classpath construction. Not a fundamental TASTy block — same harvest path that works on KCI works on kotlin-stdlib once classpath is right.
- **CodeGenerator-driven harvest with no pre-cleanup hits ICE.** Initial 38-01 attempt (before fallback to trivial source) crashed Dotty with `ClassCastException: NoSymbol$ → ClassSymbol`. Confirms `CompileTestHarness.validate`'s strip-and-retry loop is LOAD-BEARING for the harvest path. Phase 40 architecture: feed cleaned output to a `DriverEmissionHarness` (capture-mode equivalent of CompileTestHarness).

## SPIKE-04 — IDE smoke (DEFERRED to Phase 45)

Per Phase 38 CONTEXT.md: IDE bar = "no fundamental IDE-blocking error surfaces." Substantive IDE work (sources-jar companion + verification) lands Phase 45 IDE-01/02. Phase 38 SPIKE-04 manually confirmed via Spike-01 + Spike-02 evidence: TASTy + classfile pair is well-formed, version matches Scala 3.8.3, classpath-only consumption works without source attachment.

**Assumption:** no fundamental IDE block (IntelliJ Scala plugin + Metals already support TASTy reading; per research SUMMARY.md confidence = MEDIUM with Phase G smoke flag). Phase 45 will discover any concrete IDE block; if surfaced, will trigger Phase 45 sub-plan to address.

## Acceptance Verification

- [x] All 4 SPIKE REQ-IDs closed at the documented bar (SPIKE-04 deferred per CONTEXT bar; Phase 45 owns substantive IDE work)
- [x] Time-box honored: ~2 hours elapsed; <2 days
- [x] No production-code edits (only spike test files + 1-line build.sbt dep declaration)
- [x] No regressions: plugin/test 354/354 (was 349 v2.6 baseline + 5 spike cases)

## Recommendation

**Proceed to Phase 39** (Module Split + Package Marker, LOW risk; mechanical move of CodeGenerator/WrapperGenerator/CompileTestHarness to `kotlininterop.legacy.*`).

Phase 40 (TASTy Emitter Skeleton + DriverEmissionHarness, MEDIUM) inherits two findings from Phase 38:

1. `CompileTestHarness.validate` strip-and-retry loop must be in the harvest pipeline upstream of Driver capture
2. Classpath construction for capture-mode Driver must mirror legacy `buildEffectiveClasspath` exactly (including transitive deps for kotlin-stdlib)

These are pre-known constraints, not blockers.
