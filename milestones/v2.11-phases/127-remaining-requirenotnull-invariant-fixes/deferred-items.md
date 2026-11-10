# Phase 127 deferred items

## Same-pattern sites observed outside the cited ones, not changed

(a) `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt:42`
(re-measured fresh, not the plan's approximate `~line 41`): `unit.moduleClassPath?.let { modulePath -> val
moduleName = unit.objectDef!!.moduleClassName ... }` — the exact same shape INVARIANT-02 fixed in
`Scala3TastyEmitter.kt` (`moduleClassPath != null` implies `objectDef != null`), but here it is a bare `!!`
with no named reason at all, in test-support code. INVARIANT-02's own text cites only the production site
in `Scala3TastyEmitter.kt`; 127-01-SUMMARY.md recorded this exact observation at plan time and deliberately
left it untouched, since it is out of that requirement's scope. Candidate for a later test-code sweep
(same treatment: a named-reason `requireNotNull`).

(b) The ~30 existing test call sites of `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct`
(`Scala3TypeMappingTest`, `TypeAliasMappingTest`, `AppliedGenericMappingTest`,
`PlatformTypeAliasMappingTest`) still call the two old function names, now thin one-line delegates over the
new merged `unrepresentableInfo`. This is a deliberate scope decision recorded in 127-04-SUMMARY.md (matching
the Phase 125 compatibility-factory precedent), not a leftover defect — recorded here so the delegates are
not later mistaken for abandoned cleanup.

(c) 127-04 took Path A (non-null `UnrepresentableInfo.construct` by construction), not Path B
(nullable-construct-plus-`requireNotNull`), after a dedicated probe on unmodified code (detached worktree,
non-throwing instrumentation markers, a 9-shape `UnrepresentableNullnessProbeTest`) found **zero**
disagreement between the two old functions' nullness across all 9 probed shapes plus the full
`kettle-mapper` suite (446 tests in the probe worktree, 0 marker hits). This closes Phase 127 research's
Open Question 1 with measured evidence rather than assumption — the old KDoc/comment claim that
`unrepresentableConstruct` could be null while `unrepresentableReason` was not was found **stale**, not
accurate, on the code as it existed at `PHASE_BASE`. No open modeling gap remains from this probe; recorded
here only as a closed question, not a deferred item requiring further action.
