# GATE-01 / GATE-03 / GATE-05 Evidence — Clean Build + Full Suite

**Date:** 2026-04-28
**Task:** 28-01 Task 2

## GATE-05: example/clean + example/compile

```
sbt "example/clean"   → success (0s)
sbt "example/compile" → success (11s), 0 errors, 86 pre-existing warnings
```

**GATE-05: PASS**

## GATE-01: All test suites

| Suite         | Passed | Failed | Duration | Threshold | Status |
|---------------|--------|--------|----------|-----------|--------|
| plugin/test   | 288    | 0      | 6s       | ≥ 261     | PASS   |
| runtime/test  | 147    | 0      | 0s       | ≥ 147     | PASS   |
| example/test  | 578    | 0      | 11s      | ≥ 578     | PASS   |
| **Total**     | **1013**| **0** |          | ≥ 996     | **PASS** |

**GATE-01: PASS** (1013 total tests, all green)

## GATE-03: Generated method count

MilestoneGateTest GATE-03 assertion: >= 1950 generated `def` count across 4-jar pipeline.

```
[info] + GATE-03: generated method count across 4-jar pipeline is >= 1950 (v2.2 target)  0.011s
```

v2.4 is a pure refactor (TypeMapper rule semantically equivalent, boxing cleanup, resource management).
Generated output is byte-identical to v2.3 baseline. Method count unchanged at >= 1950.

**GATE-03: PASS**

## GATE-02: MilestoneGateTest avoidable threshold

All 6 MilestoneGateTest assertions pass including GATE-01a (avoidable <= 41).

**GATE-02: PASS**
