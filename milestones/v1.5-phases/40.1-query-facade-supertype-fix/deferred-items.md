# Deferred Items -- Phase 40.1 (Query$ Facade Supertype Fix)

## `TargetNameSpikeTest`'s `DerivedTastyLoadSweep`-backed flake also reproduces within `:kettle-testkit:test` ALONE -- refines, does not supersede, `40-generic-array-vararg-support/deferred-items.md`'s entry

**Found during:** plan 40.1-03's own Task 2 (non-regression sweep), running `:kettle-testkit:test`
separately from `:kettle-tasty-emitter:test`, exactly as that prior entry's own mitigation recommends.

**Issue:** Phase 40's `deferred-items.md` characterizes this flake (`TargetNameSpikeTest > the TASTY shape
of a targetName annotation on a DEFDEF is captured verbatim`) as reproducing ONLY when
`:kettle-tasty-emitter:test` and `:kettle-testkit:test` run in the SAME Gradle invocation, and passing 100%
of the time when `:kettle-testkit:test` runs alone. This sweep measured it FAILING within
`:kettle-testkit:test` running completely alone -- twice (a normal run and a `--rerun-tasks` clean run on
the default Scala leg), and once on the LTS leg -- with no `kettle-tasty-emitter` invocation anywhere in the
same session. A subsequent clean rerun on each leg then passed, confirming it is still non-deterministic
rather than a hard regression.

**Why not fixed here:** unrelated to this plan's own `Query$` supertype fix -- `TargetNameSpikeTest`/
`DerivedTastyLoadSweep` share no code path with `Http4kConsumerProofTest.kt` (the only file plan 40.1-03's
Task 1 touched). Confirmed pre-existing via direct A/B measurement: `git worktree add
/tmp/kettle-preplan-check 75a01ac5` (the commit immediately before this plan's Task 1) and running
`./gradlew :kettle-testkit:test --rerun-tasks` there reproduced the identical failure with zero changes from
this plan present. Diagnosing/fixing the underlying `DerivedTastyLoadSweep` lazy-singleton cross-test
sensitivity remains a genuine test-infrastructure architectural question (Rule 4), not an auto-fixable bug
within this plan's own task scope.

**Suggested follow-up (not actioned, same as Phase 40's own entry):** make `DerivedTastyLoadSweep`'s reader
non-lazy-singleton (resolve fresh per call, or scope it per-test-class). No requirement ID; route to a
future v1.5/v2 test-infrastructure hardening pass. Full detail: `evidence/40.1-03-nonregression-sweep.md`.
