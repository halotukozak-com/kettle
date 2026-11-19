# 235-04 SUMMARY

Status: code complete, PR https://github.com/halotukozak-com/kettle/pull/231 (non-draft, head 9d7b3b156bbcd9932fb6358f6a4e60aa65ed04f2), not merged. CI result: see final report / PARITY.

- Merge gate: #224, #225, #228 (and #229) verified MERGED; 91d5bf979 is an ancestor of origin/main.
- Count on the cut is 19 (not the plan's 13): arrow-core 5, arrow-eval 9, arrow-fx-coroutines 5. DIAGNOSIS: VERDICT generator-bug.
- Fix: `mapClassDef(owner: Scala3TypeRef?)` replaces `nested: Boolean`; the self type of a nested class is `Scala3TypeRef(null, name, owner)`, so `CaseClassSynthesis` needs no change. `NestedClassRouting.mapHostedClass` passes the owner. (CaseClassSynthesis.kt and the planned file list entry for it is therefore unchanged.)
- Red before: mapper test 4 of 5 failed (BUILD FAILED); testkit proof test 3 of 3 failed on 3.10.1 ("List should be empty but has 9/5/5 elements").
- Green after: mapper 5/5 (plus 67 related mapper tests green); proof 3/3 on 3.3.9, 3.9.0, 3.10.1, one invocation each.
- Side effect: the 3 `Eval.Later.copy` overloads also pass (same root).
- Local checks: ktlintCheck BUILD SUCCESSFUL; detektMain detektTest detektTestFixtures BUILD SUCCESSFUL; ci.yml version-literal snippet exit 0; ratchet/suppress/known-gaps scripts exit 0.
- Parity: see 235-04-PARITY.txt.
- Unproven: the three `arrow-fx` `CyclicBarrier` classes predicted as changing did not change (no copy failure there); kotlin-stdlib has no nested data class, so no stdlib effect expected and none seen; the PARITY `PR jobs` line awaits CI.
- Scratch files (not committed): scratch dump/digest tests in scratch-tests/.
