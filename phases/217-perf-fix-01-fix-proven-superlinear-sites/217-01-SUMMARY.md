---
phase: 217-perf-fix-01-fix-proven-superlinear-sites
plan: 01
status: "partial: sites 1-3 of the fix list"
requirements: [PERF-02]
---

# Phase 217 Plan 01: Linear re-copy sites Summary

partial: sites 1-3 of the fix list. PERF-02 stays open; REQUIREMENTS.md, ROADMAP.md and STATE.md were not touched.

Three quadratic re-copy sites fixed test first (PR #218, draft, branch perf/linear-recopy): `Scala3TypeRef.toString` (shared StringBuilder), type-argument pickling (ByteRope), nested runtime backing specs (shared list plus parent-derived names). All recursions stay DeepRecursiveFunction.

Commits: c17323299, cb3e701a6, 3ba9bc39d (tests, red); 0233cf90e, 13d7a9c8b, 430adc5fe, a9023ef47 (fixes).

Results: growth per doubling 3.65-4.00 -> 1.95-2.00 for all growth tests; plain type chain 20000 deep 9.30 GB -> 31.8 MB; object chain 4000 deep floor ratio R0 5.31 -> R1 1.06, K = 2 (unchanged).
Byte proof: 113-unit TASTY snapshot equal, derived-jar SHA-256 equal (ff62d7e6...9ed1), nine SHA-256 pins pass. Details and javap explanation in 217-01-PARITY.txt.

## Deviations / open points
- javap also reports Scala3TypeRef.toString() (the caller of the changed function), outside the plan's allow-list wording; explained in PARITY.
- Test-count diff is not empty: kettle-model and kettle-util reports exist only in AFTER; shared modules (consumer 4, emitter 349) match.
- CI has not run: PR is a draft and ci.yml skips drafts. Coordinator asked to make the PR ready; I kept it draft because the original hard rule says draft only. Needs the user's decision.
- Not done in this plan: KotlinDecls.toStringFunction, allFor, backing pass, parallel emission (217-02).
