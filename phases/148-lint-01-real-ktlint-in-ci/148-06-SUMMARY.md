# Phase 148 Plan 06: ktlintCheck in CI, baseline for the residual findings

`ktlintCheck` runs in the `lint` job (one Scala leg only) and is green locally on ktlint 1.8.0 with a 17-entry baseline.
Detail and measurements: `148-06-EVIDENCE.md`.

## What changed

- `a2c77e34` `KettleKtlint.kt`: `ktlintBaseline` wrote one baseline per file chunk, and ktlint only writes a baseline that
  does not exist yet, so only the first chunk survived (2 of 17 entries). It now writes one per chunk and merges them.
- `5ef88382` `ci.yml`: lint job step `Kotlin style (ktlint)`, guarded by
  `matrix.scala3-version == fromJson(needs.matrix.outputs.primary-versions)[0]`. The plan's `scala3-versions[0]` guard
  would never have run, because that value is the 3.3.9 floor, which is not a lint leg.
- `config/ktlint/baseline.xml`: 17 entries (`standard:filename` 2 in `RegistrarCompat.kt`, 15 in `LookupMatchers.kt`).

## Local proof

- `ktlintCheck`: 1251 files checked, 190 unparseable excluded, BUILD SUCCESSFUL; configuration cache stored, then reused.
- `ci.yml` parses as YAML; `test_scala_legs.py` 39 tests OK.

## CI proof

Not on a runner yet at the time of writing: push CI run 43420717375 (commit d19f5271) carries it. The result is recorded in
148-07 once that run ends.

## Superseded in part

Backlog 999.10 (ktlint 2.0 bump, now late in v0.22) will empty the unparseable list and make the 17 baseline entries
obsolete; this plan's baseline is the interim state for 1.8.0.
