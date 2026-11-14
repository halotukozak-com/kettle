# Phase 181: PINS-NEGATIVES-01 - Intended Negatives and the Zero Gate - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed. BLOCKED on Phase 151 (UNSUP-ZERO-01) finishing and on Phases 178-180 and 182.

## Phase Boundary

After the engine fixes, every pin that is left is one of: (a) fixed by Phase 151 (stale, delete), (b) an intended negative (a refusal Kettle means to keep, a JVM-name collision, a visibility rule): it stops being a pin and becomes a documented non-pin, (c) blocked upstream, (d) a real gap that still needs a fix. This phase sorts the leftovers, converts (a) and (b), and closes the gate at zero.

## Open-by-reading rows from the 2026-11-14 census (re-verify in plan 01)

- reified with markers (`is`/`::class`/`typeOf`): ReifiedTypeParameterAcceptanceTest, Koin, Kotest, reified-*, gensig-reified, unsup151-17/19/50-*. Only marker-free reified landed (b95818dce). Owner: Phase 151 or the reified KType macro candidate (deferred by the user 2026-11-12).
- scala/scala3#27176: FBoundAcceptance, ClassLevelFBounded, FBoundedMethodTypeParam, JvmErasureBounds, unsup151-32/33. Upstream-blocked; memory rule: wait for upstream, no workaround facade.
- invariant star projection (IrModuleExtractorTest x3, ktor-client x2), generic value class direct position (Scala3TypeMappingTest x3, ValueClassMappingTest 1070, unsup151-30), value-class member compounds / suspend ref-underlying, vararg disambiguation, default omission (DefaultArgumentMappingTest 404, FidelityReachProofTest 504/597, copypartial-b, unsup151-12-*), naming refusals (unsup151-15, -25, -52-nested-class-name-refused), kotlinx-html x3, intersect-known-limitation, unsignedarith ("never"), SqldelightRuntime QueryResult.Value, DifferentialEquivalenceTest multifile (frozen IR path).

## Decisions needed from the user (asked in the milestone report)

1. Pins that cannot reach zero by our own work (scala/scala3#27176; unsignedarith "never"): either keep a second marker class that the guard counts separately (`KNOWN-GAP-UPSTREAM:`, budget tracked, not part of "zero"), or reclassify them as intended negatives with the upstream issue linked. Plan 02 implements whichever is chosen; default if unanswered: reclassify "never" cases as negatives and keep upstream-blocked ones under a separate counter so the "own-work" count still reaches zero.
2. Which still-open real gaps (item d) get their own fix phase in v0.25 versus a later milestone. Default: only those the census marks small (one mapper site); the rest go to a successor milestone and the budget gate stays above zero until then.

## Overlaps and blockers

- Phase 151 flips many of these rows; the census must be re-run first (Phase 177 CENSUS.md is a snapshot).
- v0.24 Phase 167 (feature list and not-working register) and the unsupported-constructs page must agree with the classification here; if 167 has landed, this phase edits its pages, if not, it hands the list over.
