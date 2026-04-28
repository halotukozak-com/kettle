---
phase: 25-typemapper-classnamemap-rule
verified: 2026-04-28T00:00:00Z
status: passed
score: 6/6 must-haves verified
evidence_source: "Plan 25-01 SUMMARY + REQUIREMENTS.md + sbt test output"
---

# Phase 25: TypeMapper classNameMap Rule — Verification

**Status:** passed (retroactive)

## Requirements Coverage

| Req | Status | Evidence |
|-----|--------|----------|
| CLEAN-CNM-01 | SATISFIED | `private def deriveCollectionMapping` in TypeMapper.scala covers `kotlin/collections/*` + `kotlin/{Throwable,Exception,Error}` |
| CLEAN-CNM-02 | SATISFIED | Lookup chain: `inlineClassScalaNames orElse classNameMap orElse deriveCollectionMapping` |
| CLEAN-CNM-03 | SATISFIED | classNameMap shrunk by 16 entries — no `kotlin/collections/*` or `kotlin/{Throwable,Exception}` remain |
| CLEAN-CNM-04 | SATISFIED | `TypeMapperCollectionRuleTest` (27 munit cases) — positive + negative all pass |
| CLEAN-CNM-05 | SATISFIED | Pre-existing TypeMapperTest 31/31 byte-identical to v2.3 baseline |
| CLEAN-CNM-06 | SATISFIED | sbt example/clean example/compile 0 errors; generated method count >= 1950 unchanged |

## Observable Truths
- 288 plugin tests pass (was 261 v2.3, +27 new)
- `jvmCollectionNames` allowlist filters Grouping etc. (no java.util equivalent)
- Post-fix `Option.when` refactor (commit 563d6b0) — same semantics

## Gaps
None.
