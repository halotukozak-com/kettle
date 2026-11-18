# Plan 227-01 Summary: detekt spike

The spike ran in a throwaway worktree with no tracked change; the full measurement is in 227-SPIKE.md.

- Pin: detekt 2.0.0-alpha.6, plugin id `dev.detekt` (1.23.8 crashes on the Kotlin 2.5 sources).
- One analyzer-crash exclude is needed (`RuntimeBackingSpecCodecParse.kt`, on both the analysis and the baseline task).
- Red path proven with type resolution; detekt-only run about 20 s, with compilation about 45 s locally.
- Real counts: 112 findings, 97 baseline IDs (ROADMAP guessed about 70); `requireNotNull` 28 sites (23 analysed); 4 remaining `shouldBe` imports on main (the spike reported 2, corrected in 227-SPIKE.md).
- All four open questions answered by the user on 2026-11-18: `requireNotNull` is suppressed with a justification (no baseline), the rule covers KNOWN-GAP, detekt gets its own CI job, DETEKT-01 is added to REQUIREMENTS.
