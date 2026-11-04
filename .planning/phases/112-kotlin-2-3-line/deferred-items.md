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
