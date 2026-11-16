---
phase: 178-pins-iface-01
verified: 2026-11-16
status: passed
---

# Phase 178 verification: PINS-IFACE-01

Goal: lift the NoSuchMethodError pins `abstractdefault-a/-b` and `ifacedelegmeta-a`. Checked against origin/main, read-only.

## Requirement PINS-03: SATISFIED

| Item | Status | Evidence |
|---|---|---|
| Interface `$`-static forwarders | VERIFIED | `kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/InterfaceStaticForwarderRuntimeBacking.kt` on main; commit `05527ceef` (23 files, +392/-15) touches RuntimeBackingPass/Spec/Builders/Codec and `RuntimeBackingPassTest` (+159); `252aed3b6` handles the legacy jvm-default DefaultImpls shape |
| Delegated generic var setter unboxing | VERIFIED | same commit; the fix is in the plain accessor runtime backing, not `FunctionMapping.kt` as planned (deviation documented in 178-02-SUMMARY) |
| Fixtures flipped, plugin and derived-jar mode | VERIFIED | `pluginDeriveFixtures/abstractdefault-...-calls-a`, `-b`, `-a-jar`, `-b-jar` and `ifacedelegmeta-a-...-var-getter` exist; `git grep knownGapReason` over them returns nothing (pins removed) |
| Neighbours green; budget drops | VERIFIED | PR #94 merged 2026-11-15T20:56:08Z (`91ab63656`), 14 checks SUCCESS incl. lint, build, plugin on Kotlin 1.9 to 2.4, test-plugin, test-rest, test-gradle-plugin, showcase. Budget later 62 -> 59 -> 49 -> 48 (`fde1adaa0`, `0f86f772e`, `e0818b850`) |

## Gaps (minor)

- The PR body leaves "Full CI suites" unticked, but the status checks above show the suite green on the merged PR head.
- No completed green run on main after the merge was found (latest main runs were cancelled or in progress).
- I did not run the tests; the red-first claim rests on the summaries.
- ROADMAP shows phase 178 and PINS-03 as `[x]`; consistent.
