# Phase 112 deferred items

## docs/version-configuration.md still names `src/compatKt24` as the sole current-line compat seam

`docs/version-configuration.md` lines 94 and 192 describe `src/compatKt24` as the compat seam a
`kettleKotlinVersion` bump can break. After plan 112-01's split, the override-form `pluginId`
registrar moved out of `src/compatKt24` into the shared `src/compatPluginIdOverride`, so a
current-line bump can now also break that shared directory, not only `compatKt24`. Plan 112-01's
scope guard forbids touching `docs/**`, so this correction is left for the CI/docs wrap-up phase
(the same phase deferred-items.md handoffs from Phase 111 already named for `testAllKotlinLines`,
CI grep gates, and `docs/COMPATIBILITY.md`).

## docs/version-configuration.md also names `src/compatPre22` as the 1.9.x/2.0.x registrar seam

After plan 112-02's split, the pre-2.3 (non-override) `pluginId` registrar no longer lives in
`src/compatPre22`; it moved into the shared `src/compatPluginIdDirect`, consumed by lines
19/20/21/22. `compatPre22` now holds only the old `ir/IrCompat.kt` accessors, shared with the
2.3.x line (line 23) despite its name still implying "pre-2.2". Left for the same CI/docs
wrap-up phase. Renaming `compatPre22` to something that does not imply a 2.2 ceiling is a
candidate follow-up, not done here.

## Handed to the CI/docs wrap-up phase (Phase 113)

Inherited unchanged from Phase 111's own hand-off, plus this phase's own additions:

- `testAllKotlinLines` still does not depend on `testKt19`/`testKt20`/`testKt21`/`testKt22`/`testKt23`/
  `testKt24` -- it needs to run the whole now-six-line matrix together.
- CI's existing grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside
  `gradle.properties`", "the compatibility table lists every tested version") do not yet enumerate
  2.1.21/2.2.21/2.3.21/2.4.21.
- `docs/COMPATIBILITY.md` has no row for 2.1.21, 2.2.21, 2.3.21, or 2.4.21 yet -- needs one row per line
  with its own measured pass/exclude count, never estimated.
- The root `printResolvedVersions` Gradle task's `kettleKotlinMatrix` output label omits 2.1.x/2.2.x/2.3.x.
- `docs/version-configuration.md`'s compat-seam paragraph is stale for all three phase-112 splits: the
  current line's seam is now `compatKt24` + `compatPluginIdOverride` (not `compatKt24` alone); the 2.3.x
  line's seam is `compatPre22` (IR accessors only) + `compatKt20` + `compatPluginIdOverride`; and the
  1.9.x-2.2.x lines' seam is `compatPre22` (IR accessors only) + `compatKt19`/`compatKt20` +
  `compatPluginIdDirect` (not the old, now-split `compatPre22` registrar).
- The current-line kctfork/Kotlin version skew (`KTMATRIX-09`) -- kctfork's newest release does not yet
  target `kettleKotlinVersion=2.5.0-Beta2` -- stays disclosed, not fixed, per the milestone's own Out of
  Scope table.

## Candidate follow-up: `holdsInContractNeedFlag = true` on line 22

Phase 111 left line 22's vendored-Arrow `holdsIn`-contract failures (8 `OTHER` entries, 33 testcases)
unthreaded, deferring the `-Xallow-holdsin-contract` decision to Phase 112. Phase 112's own real
measurement on 2.3.21 (and 2.4.21/2.5.0-Beta2) came back `DECISION: NOT NEEDED -- no flag, no mechanism`
-- the construct already compiles unflagged on every version measured. Line 22 (Kotlin 2.2.21) was never
re-measured directly; its own `holdsIn` failures may also turn out to be a flag the real 2.2.21 `kotlinc`
accepts, or may genuinely need a different gate. Re-measuring `-Xallow-holdsin-contract` against a real
2.2.21 `kotlinc` and, if warranted, retrofitting `kt22.txt`'s 8 `OTHER` entries down to zero is a
candidate follow-up -- not done in Phase 112, which is scoped to 2.3.x only.
