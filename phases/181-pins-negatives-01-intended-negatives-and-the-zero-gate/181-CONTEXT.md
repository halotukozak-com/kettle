# Phase 181: PINS-NEGATIVES-01 - Intended Negatives and the Zero Gate - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed. BLOCKED on Phase 151 (UNSUP-ZERO-01) finishing, on Phase 177 (PR #64, guard and budget file) and on Phases 178-180 and 182.

## Phase Boundary

After the engine fixes, every pin that is left is one of: (a) fixed by Phase 151 (stale, delete), (b) an intended negative (a refusal Kettle means to keep, a JVM-name collision, a visibility rule): it stops being a pin and becomes a documented non-pin, (c) blocked upstream, (d) a real gap that still needs a fix. This phase sorts the leftovers, converts (a) and (b), and closes the gate at zero.

## Open-by-reading rows from the 2026-11-14 census (re-verify in plan 01)

- reified with markers (`is`/`::class`/`typeOf`): ReifiedTypeParameterAcceptanceTest, Koin, Kotest, reified-*, gensig-reified, unsup151-17/19/50-*. Only marker-free reified landed (b95818dce). Owner: Phase 151 or the reified KType macro candidate (deferred by the user 2026-11-12).
- scala/scala3#27176: FBoundAcceptance, ClassLevelFBounded, FBoundedMethodTypeParam, JvmErasureBounds, unsup151-32/33. Upstream-blocked; memory rule: wait for upstream, no workaround facade.
- invariant star projection (IrModuleExtractorTest x3, ktor-client x2), generic value class direct position (Scala3TypeMappingTest x3, ValueClassMappingTest 1070, unsup151-30), value-class member compounds / suspend ref-underlying, vararg disambiguation, default omission (DefaultArgumentMappingTest 404, FidelityReachProofTest 504/597, copypartial-b, unsup151-12-*), naming refusals (unsup151-15, -25, -52-nested-class-name-refused), kotlinx-html x3, intersect-known-limitation, unsignedarith ("never"), SqldelightRuntime QueryResult.Value, DifferentialEquivalenceTest multifile (frozen IR path).

## Decisions (locked by the user, DECISIONS-2026-11-14.md; no waiting)

1. Pins that cannot reach zero by own work: "never" cases (unsignedarith) become documented intended negatives (marker and knownGapReason removed, page entry). Upstream-blocked pins (scala/scala3#27176) stay under a separate marker class `KNOWN-GAP-UPSTREAM:` with its own counter; the own-work count reaches zero without them.
2. Real gaps still open (item d): only small single-place mapper gaps (one mapper site) get a fix phase in v0.25, and only Phases 178-180 are that budget. The budget for own work in plan 02 is 0 and it is met by classifying, not by building: every larger gap is listed in the successor-milestone list in the summary (reified markers, generic value classes, vararg disambiguation, star projection, kotlinx-html curried derivation, suspend value-class returns, and so on) and is converted to a documented limit (intended negative) or an upstream counter row, never left as an own-work pin. No new fix phases are added by this phase.

## Overlaps and blockers

- Phase 151 flips many of these rows; the census must be re-run first (Phase 177 CENSUS.md is a snapshot).
- v0.24 Phase 167 (feature list and not-working register) and the unsupported-constructs page must agree with the classification here; if 167 has landed, this phase edits its pages, if not, it hands the list over.
