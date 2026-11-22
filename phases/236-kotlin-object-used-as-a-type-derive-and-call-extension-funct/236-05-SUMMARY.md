# 236-05 Summary: scope shapes and Scala override

PR: https://github.com/halotukozak-com/kettle/pull/266 (non-draft, not merged), branch feat/object-as-type-scope, head 7e319fec9, based on origin/main db94ac816 (contains core PR #259).

## Measurement (Task 1)
Scope fixture pair (nested Outer.Inner, Top.Deep, data object Marker, Loud-typed parameter, interface control, overridden Source.pick) was ALREADY GREEN on main in plugin and -jar mode, Scala 3.3.9, 3.9.0, 3.10.1. All 10 object-as-type fixtures pass on each leg. So Task 2 needed no code: no mapper, emitter or unit-test change.

## Added
- object-as-type-scala-override (+ -jar): Scala class overrides Source.pick(count: Int, r: Loud.type, label: String); green on first run (expected.check value from my own derivation: sc-a-3-11|kt-b-4; the harness passed, so it equals the real actual). It could not be written red: nothing is missing.
- docs/guide/unsupported-constructs.md: one table row with the limitation (AbstractMethodError from Kotlin on the Scala subclass; returned object is the Scala singleton). No category, no refusal.

## Not done
- Parity (tasty hash, jar digests): no src/main change, so output is identical by construction; not measured.
- ktlint/detekt/mapper/emitter tests: no Kotlin source or test change; not run.
- First commit (cherry-picked scope fixtures) has a message saying they fail today; stale, cannot fix without force push.
- Limit claim about AbstractMethodError is taken from the spike, not re-measured here.

differing outside the list: 0 (no src/main change)
legs: 3.3.9 3.9.0 3.10.1 pass
PR jobs: all pass (build, detekt, lint, test-plugin, plugin on Kotlin 1.9 to 2.4, CodeRabbit; test-gradle-plugin, test-launchers, test-rest, showcase, collect-reports skipped by path filter)
