# Totals reconciliation (cause 11)

Source: `arrow-failures.json` (schema v2), regenerated once for this plan from `origin/feat/widen-smoke-helper` (cut `0391c0c53` plus the helper PR); figures computed by `p235-08/totals.py`, not typed.

| Figure | Emitted / refused | What it covers |
|--------|-------------------|----------------|
| Consumer lanes (headline) | 239 / 122 | consumer lanes that count; the two informational plugin jars are excluded |
| Plugin-source lane | 39 / 50 | vendored arrow-core sources through the compiler plugin |
| All lanes | 278 / 172 | consumer + plugin-source |
| Informational lanes (outside both totals) | 39 / 1 | `arrow-optics-compiler-plugin` 24 / 0, `arrow-optics-ksp-plugin` 15 / 1 |

Before this phase: 239 / 122 and 278 / 172 (previous JSON). After: identical. Emission and refusal counts did not move: the repairs changed what scalac accepts and what the smoke runs, not what is emitted or refused. The raw sum including the two informational lanes is 317 / 173 (278+39, 123+... is not a headline).

Changes between the previous JSON and the new one (per lane, scalac failures / smoke ok / smoke no-candidate):
core 5->0, core-jackson 22->0 (ok 1->2, nc 1->0), core-jackson2 21->0 (same), core-result4k nc 1->0 (ok 0->1), core-retrofit 10->0 (ok 1->2), core-serialization nc 1->0, eval 6->0, functions 1->0, fx 6->0, resilience 4->0, resilience-ktor-client 2->0, suspendapp nc 1->0 (exited:0). Scalac failures are 0 in every consumer lane on Scala 3.10.1 (the leg the script measures).
