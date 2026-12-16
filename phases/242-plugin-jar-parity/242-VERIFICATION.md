# Phase 242 verification

Closed 2026-12-16 by user decision. Evidence is the progress notes in `242-PLAN.md`: the census of
2026-11-28 (every open divergence closed in both modes), the merges of #349, #332, #347 and #348 with
main green on `0180db1f7` (2026-11-29). The census was not re-run on the closing date.

Remaining by-design differences (jar mode derives, plugin mode refuses):

| Difference | Evidence |
|---|---|
| `typeOf` or a reified marker held by a suspend lambda | the IR scan cannot classify the lambda before codegen (#296, census D3/D6b) |
| Reified callee that is a `crossinline` lambda of another function | census D2e; `docs/guide/unsupported-constructs.md`, "Reified type parameter" |
| Delegation to a reified function of another module | census D6a; same docs section (same-module delegation is followed) |
| Arrow `Effect.catch` (suspend crossinline) | state-machine shape unknown before codegen; control fixture added (slice 242-08) |

Refused in both modes, so not a parity gap: census D2c and D3d, and `respondOrRaise` (non-tail suspend calls).

Intended negatives with no work planned: multi-file facade grouping in the oracle, line numbers,
`permittedSubclasses`.
