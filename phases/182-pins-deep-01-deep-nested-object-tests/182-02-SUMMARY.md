# 182-02 summary (written 2026-11-16, reconciliation, not an executor report)

Plan 182-02 was carried out outside the GSD executor, as two PRs. The result differs from the plan in two ways: the pickler
fix landed in a different function than DESIGN.md named, and the depth is 4000, not the reduced depth the plan left open.

## What landed

- PR #123 (merged 2026-11-16, 13:14 UTC): removes the cubic cost per owner chain and re-enables all three previously
  disabled deep tests at depth 4000 on a 256 KiB stack.
  - Attribution by in-process stack sampling at depth 4000: pickle, about 1750 of 2000 samples in `Scala3TreePickler.ownerReference`
    (each level copied the whole tail, O(d^2) per call, once per nested object); allFor, about 810 of 930 samples in
    `JvmErasure.internalNameOf`. `concatPicked` and `lengthFramedPicked` were not hot, so DESIGN.md's attribution was wrong
    and the guard-PR marker (blaming `ownerReference`) was right.
  - Byte-equality test first: `OwnerChainPickleStabilityTest` pins SHA-256 of the pickle at several depths, committed
    against the old code, unchanged after the rewrite.
  - Growth-rate assertion: bytes at 2000 over bytes at 1000 deep between 3.5 and 4.5 (measured 3.98), plus time bounds at
    4000 deep (pickle 5 s, allFor 2 s). Pickle at 4000 deep: 10,094 ms before, 589 ms after. allFor: 4,954 ms before, 142 ms after.
  - 20000 deep is out of reach by format (about 2.4 GB of pickle, past the 2 GiB ByteArray limit), so no copy removal can
    make it fit. The tests stay at 4000.
  - The three `KNOWN-GAP` markers are gone; the budget fell by 3 in that PR.
- PR #132 (open, CI pending): the first main run after #123 showed that the local `tailrec fun findOutermost` inside the
  `DeepRecursiveFunction` lambda in `JvmErasure.kt` compiles to a real self-recursive static call (checked with javap on
  `JvmErasure$internalNameOfFunction$1`), so depth 4000 overflowed the 256 KiB stack. The fix is a plain `while` loop.
  Verified locally on the PR head: `DeepRuntimeBackingSpecTest` 4 tests and `DeepTreePicklerTest` 8 tests, 0 failures,
  0 skipped. CI has not run on it (self-hosted runners offline; the `lint` job failed only because the runner died mid-job).

## Open before 182-02 can be closed

- #132 merged with a green `test-rest` and a green main run.
- The `test-rest` duration before and after is not recorded (plan success criterion 2); read it from the first green run.
- PINS-08 stays open until then.

## Budget

`.github/known-gaps-budget.txt` is 45 on main after other merges; no further change comes from the Deep tests.
Do not count the three Deep census rows in CLASSIFICATION.md as pins any more (class `stale`, resolved).
