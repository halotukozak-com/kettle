# Phase 112 deferred items

## docs/version-configuration.md still names `src/compatKt24` as the sole current-line compat seam

`docs/version-configuration.md` lines 94 and 192 describe `src/compatKt24` as the compat seam a
`kettleKotlinVersion` bump can break. After plan 112-01's split, the override-form `pluginId`
registrar moved out of `src/compatKt24` into the shared `src/compatPluginIdOverride`, so a
current-line bump can now also break that shared directory, not only `compatKt24`. Plan 112-01's
scope guard forbids touching `docs/**`, so this correction is left for the CI/docs wrap-up phase
(the same phase deferred-items.md handoffs from Phase 111 already named for `testAllKotlinLines`,
CI grep gates, and `docs/COMPATIBILITY.md`).
