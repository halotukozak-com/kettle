# 224-05 summary

The transitional `Scala3SourceUnit(...)` factory is deleted (PR #203, merged by the user). A source unit can now only be built through `Scala3ClassUnit`, `Scala3ObjectUnit` or `Scala3ClassAndObjectUnit`; the two tests that exercised the factory were removed with it.

## Closing census (executor, on a branch off 9215aeba5)
- Remaining `Scala3SourceUnit(` calls: 0 (grep over .kt/.scala/.kts/.sbt/.sc, repo-wide).
- Unwraps of a unit part (`requireNotNull`/`checkNotNull`/`!!` on `classDef`/`objectDef`) in main: 0 (the plan counted 6).
- `ModuleMapping.kt` keeps two `checkNotNull(<unit> as? Variant)` variant re-reads; they check the variant, not a part.
- Variant constructions: about 218 in tests plus 4 production (the roadmap figure of 2750 was wrong).
- Suppress budget unchanged (this plan removed no suppress).

## Verification (honest status)
- `compileKotlin compileTestKotlin` passes locally for all modules.
- PR #203 was merged before a green CI run was seen; the run on its head was later cancelled by the orchestrator as stale, so CI never settled for it. Emitted-bytes preservation is not proven by that PR; main's own run is the evidence.
- The executor's detekt log showed `LongMethod` on `erasePrimarySignature` (82 lines, limit 80), a file the PR did not touch: a likely merge-order effect between the ktlint reformat and the detekt ratchet. A fix PR is in progress.

IDIOM-07 is not marked complete; decided after main's run is green.
