# Phase 221: ranked kettle-runtime proposals

Input: `phases/220-runtime-audit-01-interop-audit/AUDIT.md` (gap list, section 10; Scala 3.10.1 re-run, section 12).
User decisions on the dashboard, 2026-11-16: `runtime-v034-build-set` = flow-helpers, `runtime-collection-stance` = add-converters,
`runtime-unit-signature-rule` = investigate. Value below counts real consumer call sites from the audit (section 9), not guesses.

## Constraint that shapes every proposal

`kettle-runtime` compiles in the DERIVED view (derived stdlib first), consumers in the RAW view. A given or conversion that names
the class type `kotlin.Unit` cannot be compiled in `kettle-runtime`. Everything touching `kotlin.Unit` must live in
a module compiled in the RAW view (`kettle-coroutines-runtime` already is) or ship as consumer-side source.

## Ranked list

| # | Proposal | API sketch | Lives in | Cost | Value (sites) | Risk | Verdict |
|---|----------|-----------|----------|------|---------------|------|---------|
| 1 | Flow helpers | `extension [A](f: Flow[A]) def collectAll(using Continuation[Unit]): List[A]`; `foreach(body: A => Unit)`; `fold(z)(op)` hiding `summon[Continuation]` and the cast | `kettle-coroutines-runtime` (RAW view) | S | probes S4-S10 only; no consumer test calls these yet | name clash with a future Kotlin `collect`; terminal ops must keep cancellation semantics | **build** (user decision) |
| 2 | Collection converters | explicit `.toScalaList/.toScalaSet/.toScalaMap` and `.toKotlinList/...` on `java.util.*`; opt-in `given Conversion` behind a separate import `halotukozak.kettle.runtime.collections.given` | `kettle-runtime` (no `kotlin.Unit`) | M | clikt :125, http4k :315 :318 :593, kotlinx-serialization :244, kotest :195 | implicit copies are O(n) and silent, so the givens stay opt-in; overlaps `scala.jdk.CollectionConverters` | **build** (user decision): explicit methods first, givens behind the opt-in import |
| 3 | `Unit => kotlin.Unit` given | `given Conversion[Unit, kotlin.Unit] = _ => kotlin.Unit.INSTANCE` (U11, U13 verified in a consumer file) | RAW-view module or documented snippet | S | mockk :172 :182, coroutines showcase, `SuspendFlowBridgeTest` | cannot sit in `kettle-runtime`; may conflict with a consumer's own given | **build in the RAW-view module, narrowed**: needed only for classfile-read signatures (mockk's `MockKDsl.INSTANCE`), not for derived ones (UNIT-RULE.md) |
| 4 | Function and Pair/Triple conversions | restore T1-T8 from the old `KotlinScalaConversion` (`Pair`, `Triple`, `Function0/1/2`) | `kettle-runtime` | M | none in consumer tests today (L4-L6, N7, N8 are probe rows) | the old design wrapped functions, losing reference identity | **defer** until a consumer site exists |
| 5 | Stdlib facade reach | none; fixed upstream in Scala 3.10.1 | n/a | 0 | C13-C16, N14, N15 | LTS 3.9.0 and floor 3.3.9 still fail | **reject as runtime work**; see dashboard `upstream-27176-unblock` |
| 6 | `Int` vs `Integer` | none; declare `Flow[Int]` | docs only | S | arrow-fx :183-187, kotest, `SuspendFlowBridgeTest` | none | **reject as feature**; fix examples and docs |
| 7 | Nullable key `Job.Key` | derivation question | derivation | n/a | N4 | | **reject for runtime**; route to derivation backlog |
| 8 | `case kotlin.Pair(a, b)` and `case kotlin.Unit()` extractors | `unapply` objects | `kettle-runtime` | S | none in consumers | the existing `kotlin.Unit` extractor is unusable from consumers (U15) | **defer** |

## Unit-rule investigation (done, `UNIT-RULE.md`)

`kotlin.Unit` maps to `scala.Unit` in every position of derived signatures (`Scala3TypeMapping.kt:50`, pinned by `Scala3TypeMappingTest.kt:45`),
so `()` already works against derived code (ktor). mockk needs `kotlin.Unit.INSTANCE` because it goes through the classfile surface.
Unverified: Java-origin generics, the given against real classfile-read signatures, the `BoxedUnit.UNIT` runtime risk for `T = Unit`.

## Hand-off to Phase 222

Build set: proposals 1, 2 and 3 (3 narrowed to classfile-read signatures; verify it against a real jar first in 222). Each starts with a failing test compiled against a derived
real jar on every leg in `kettleScalaPushLegs`. Phase 222 is not planned here.
