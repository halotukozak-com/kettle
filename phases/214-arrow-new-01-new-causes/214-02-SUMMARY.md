# 214-02 Summary: new causes classified

Status: complete (planning files only; no repo change, no PR, no arrow-failures.json regeneration).

- Cut: `origin/main` `91d5bf979` (both #225 and #228 merged at measurement time).
- Five causes, 27 failed members on 3.9.0 and 3.10.1, 40 on 3.3.9: nested copy result prefix 19 (generator-bug), Eval.Later copy 3 (generator-bug, probable), property/function `value` 3 (real-kotlin-limit), function vs package `resource` 2 (real-kotlin-limit), bare parameterised alias 13 on 3.3.9 only (measurement-bug).
- 235-03 PARITY "NEW cause" rows: all accounted for; the jackson "Missing type parameter" row is gone on the cut (fixed by #225); tasty-unreadable is 0 (fixed by #228).
- Files: `214-02-DIAGNOSIS.md`, `214-02-CAUSES.md`.
- Intended negatives are proposed only (causes 3 and 4), not approved.
- Scratch worktree removed; evidence kept under the session scratchpad (`214-02-out`, `214-02-jars`).
- Unverified: see the "Unverified" section of `214-02-CAUSES.md`.
