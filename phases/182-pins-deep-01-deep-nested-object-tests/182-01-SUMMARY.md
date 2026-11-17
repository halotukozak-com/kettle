# 182-01 summary (written 2026-11-17, reconciliation from DESIGN.md and git history, not an executor report)

Plan 182-01 produced `DESIGN.md` (commit 956d29ca5, 2026-11-16 10:44 +0100, the only file it touched). It was not run by the
GSD executor; the file records measurements and the locked decision. This summary covers only what `DESIGN.md` and the git
history show.

## What landed

- A depth sweep for a standalone nested-object chain (250, 500, 1000, 2000, 4000 deep): pickle time and bytes, and `allFor`
  time. At 4000 deep: pickle 10,094 ms and 96,308,626 bytes, `allFor` 4,954 ms. Measured on one local machine; the file
  names the attribution method (in-process stack sampling at depth 4000) but not the JVM flags.
- Attribution to named functions: the cubic term is `Scala3TreePickler.ownerReference` (a buffer concatenation per level)
  and, for `allFor`, `JvmErasure.internalNameOf` (string concatenation per level in the `Nested` branch). `concatPicked`
  and `lengthFramedPicked` are stated to be already a rope, so the plan's assumption that they were the hot spot did not hold.
- The output size is inherent: bytes grow 4x per doubling (about 6*d^2), and depth 20000 cannot fit (about 2.4 GB of pickle,
  past the 2 GiB `ByteArray` limit).
- The locked decision (user, 2026-11-14): do both the fix (one pass over the owner chain into one buffer, `StringBuilder` in
  `internalNameOf`) and a reduced depth, set to 4000, with growth-ratio assertions on bytes and name length.

## Differences from the plan

- DESIGN.md records the decision and the post-fix numbers (pickle at 4000: 589 ms, `allFor`: 142 ms, bytes pinned by a SHA-256
  stability test), which belong to plan 02. The file was therefore written after the fix, not before implementation as the plan
  intended.
- No per-option write-up of (a) and (b) with risk to byte-identical pickles is present beyond the decision paragraph; the plan's
  Task 2 asked for one.
- Residual noted in DESIGN.md: `dottedName` showed a small share at depth 4000 after the fix and was left untouched.

Implementation and closure are in `182-02-SUMMARY.md` (PRs #123 and #132, both merged 2026-11-16).
