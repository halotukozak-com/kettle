# Phase 37: v2.6 Success Gate - Context

**Gathered:** 2026-05-04
**Status:** Ready for planning

<domain>
## Phase Boundary

Final v2.6 milestone gate. Codify all v2.6 invariants in test code. Extend `MilestoneGateTest` jar list 4 → 5 (add `kotlinx-collections-immutable-jvm`). Tighten `GATE-03` total method count threshold ≥1950 → ≥2000 (re-baselined per FUNCN-04 + JAR-04 audit corrections). Extend `SkipReductionTest` per-jar avoidable assertion to KCI. Three deterministic `sbt plugin/test` runs back-to-back with `parallelExecution := true`. Zero compile errors across 5 jars. Update `PROJECT.md` Out-of-Scope.

In scope:
- `MilestoneGateTest.scala` — extend `pipelineFiles` map / jar scan list to include KCI; assert KCI emissions present (JAR-04 floor ≥40 def, JAR-05 mutate, JAR-03 internal-package suppression at MilestoneGateTest level)
- `MilestoneGateTest.scala` GATE-03 threshold ≥1950 → ≥2000 (re-baselined per Phase 35 + 36 audit corrections)
- `SkipReductionTest.scala` — extend per-jar avoidable assertion to KCI; assert KCI avoidable count == 0
- Three deterministic `sbt plugin/test` runs (manually run + record timings; document in 37-VERIFICATION.md)
- `PROJECT.md` Out-of-Scope evolution: KCI no longer "external jar coverage" gap; FUNCN-01 closed; remaining future capability list (SUSPEND-01, FLOW-01, SERIAL-01, TASTY-01, MAVEN-01, FUNCN-SUSPEND, FUNCN-FOLLOWUP, KCI-FOLLOWUP)
- `PROJECT.md` Validated section: add v2.6 entries

Out of scope:
- New code generation logic (Phase 35 + 36 closed all generation work)
- Suspend / Flow / serialization (separate v3+ milestones)
- New jar coverage beyond KCI (out per STATE.md milestone-start lock)
- FUNCN-FOLLOWUP / KCI-FOLLOWUP investigation work — captured for v2.7+

</domain>

<decisions>
## Implementation Decisions

### MilestoneGateTest 5-jar extension

**Locked decision:** Extend `pipelineFiles` map (the dictionary of `<jar-key> → generated-extension-file`) to include `"kotlinx-collections-immutable" → "kotlinx_collections_immutable_extensions.scala"`. Keep existing 4 entries verbatim.

Rationale: pipelineFiles is currently the canonical "production-scope jar list" within MilestoneGateTest. Extending it is the minimal-change pattern that propagates KCI through all gate assertions.

### GATE-03 threshold tightening

**Locked decision:** Update GATE-03 in `MilestoneGateTest.scala:632` from `>= 1950` to `>= 2000`. Update line 13 comment + line 633 comment to cite v2.6 baseline + FUNCN-04 + JAR-04 + KCI yield.

Per REQUIREMENTS.md GATE-03 (re-baselined): "1950 v2.5 baseline + ≥40 KCI + ≥10 FUNCN-01 unlock, conservative". Actual sum at v2.6 ship: 1950 + 41 KCI + 12 FUNCN-01 = 2003 → threshold ≥2000 with 3-method buffer.

### SkipReductionTest per-jar KCI assertion

**Locked decision:** Add KCI to the per-jar avoidable-skip assertion (currently 4-jar). Threshold: KCI avoidable count == 0 (preserves v2.5 hard invariant across all 5 jars).

Investigate first: does KCI's metadata-read produce ANY avoidable skips? If yes → diagnose root cause, file as deviation OR fix. If no → straightforward extension.

### Deterministic 3× run

**Locked decision:** Run `sbt plugin/test` three times back-to-back. Record total times + per-suite pass counts. Assert no flaky failures (all 3 runs must pass with identical pass counts; only timing may vary). Document in 37-VERIFICATION.md.

`parallelExecution := true` already in build.sbt per v2.4. No build change needed.

### PROJECT.md evolution

**Locked decision:** Add v2.6 Validated entries to PROJECT.md "Validated Requirements" section. Move "external jar coverage" / "Function3+ bridge" from Out-of-Scope to Validated. Add the new future-capability list (FUNCN-FOLLOWUP, KCI-FOLLOWUP, plus carried-forward SUSPEND-01, FLOW-01, SERIAL-01, TASTY-01, MAVEN-01, FUNCN-SUSPEND, KCI-RT-01).

### Plan structure

**Suggested split:**
- **37-01-PLAN.md** — MilestoneGateTest 5-jar extension + GATE-03 threshold tighten + SkipReductionTest KCI per-jar assertion. Pre-commit: scalafmt + plugin/test green; all gate assertions pass on 5-jar pipeline.
- **37-02-PLAN.md** — Deterministic 3× run + PROJECT.md evolution + 37-VERIFICATION manifest. May fold into 37-01 if work is small.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets

- `MilestoneGateTest.scala` — existing 4-jar `pipelineFiles` map structure
- `MilestoneGateTest.scala:632` — current GATE-03 `>= 1950` literal (target for tightening)
- `SkipReductionTest.scala` — existing per-jar avoidable assertion pattern
- `KotlinKciSmokeTest.scala` — already asserts JAR-03/04 invariants at runtime; MilestoneGateTest gate is a generation-time complement
- `.planning/research/PITFALLS.md` Pitfall 11 — InlineClassMangledMethod regression risk on jar count change; relevant to MilestoneGateTest extension

### Established Patterns

- v2.5 Phase 34 (success gate) is the closest precedent for this work — also extended MilestoneGateTest + SkipReductionTest + did 3× determinism run + ratcheted thresholds.
- Threshold ratchet pattern: literal-integer change + comment update; minimal blast radius.

### Integration Points

- KCI extension file path: `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_collections_immutable_extensions.scala` (verified by Phase 36)
- KCI extension file def count: 41 (verified by Phase 36 SUMMARY)
- KCI mutate sites: 2 (PersistentList line 86, PersistentSet line 132 — verified by Phase 36 SUMMARY)

</code_context>

<specifics>
## Specific Ideas

- For determinism run: capture pass counts + wall-clock per run; assert all 3 runs pass with identical pass count
- For PROJECT.md evolution: keep entries terse; cite shipped milestone version (v2.6) and key invariants closed

</specifics>

<deferred>
## Deferred Ideas

- FUNCN-FOLLOWUP investigation (relax `hasUnboundTypeParams` for Function3+) — v2.7+
- KCI-FOLLOWUP investigation (categorize ~40 missing KCI methods + mutate semantics bug) — v2.7+

</deferred>
