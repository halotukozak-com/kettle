# Phase 203 Plan 05: Typed JVM descriptors Summary

`Descriptor` value class (kettle-util, `CharSequence`, grammar-validated) replaces `NonEmptyString`/`String` for JVM descriptors across model, metadata-frontend, emitter and testkit. PR #210, branch `typed-jvm-descriptors`.

## Counts versus estimate

- Plan estimate: about 38 sites. Real census was far larger: about 230 descriptor-typed declarations in main (emitter ASM wrapper, runtime backing passes, spec, codec, model erasure table, metadata facts, testkit facts). The plan was not re-cut: the closure through the ASM wrapper made a partial migration impossible without conversions at every call.
- Diff: 99 files, +1659/-1254. `Descriptor`/`toDescriptor` tokens added: 465 in main, 918 in tests.
- Tests before/after: 9 new `DescriptorTest` tests; every other test unchanged in count (type migration only).

## Decisions

- One `Descriptor` type for field and method descriptors; `CharSequence`, no substring/replace mirrors; `toDescriptor`/`toDescriptorOrNull` on `CharSequence`.
- ASM-fixed `Bridge` overrides keep `String`; testkit matchers (`shouldHaveMethod`...) and ASM-node matchers keep `String` parameters.
- Fixed two pre-existing runtime-failing assertions in `ClassFileFactsTest` (`NES` vs `JvmInternalName` keys).
- detekt `CyclomaticComplexMethod` on the parser fixed with local functions inside `fieldTypeEnd`; no suppress.

## Proof status

- P4: ktlint and warnings-as-errors green locally; detekt, lint, build green on CI.
- P1 (`javap` parity): not run; public functions taking or returning `Descriptor` are intentionally name-mangled.
- P2/P3 (test pass sets, fixtures, sidecar bytes): rely on CI; targeted local runs passed. Sidecar text is produced via `toString()` of the raw value.

## Requirements

IDIOM-05 ticked 2026-11-19: all eight plans of phase 203 have a SUMMARY, their PRs are merged, and main runs 44524652767 (e9c922c70) and 44529663196 (91d5bf979) are green apart from the unrelated test-launchers job (HTTP 429).

## Regression (found after merge, 2026-11-18; FIXED by PR #211, merge 476024c0a)

PR #210 was merged (02fdd5ab3) with `test-rest` red: `ConsumerFixtureFactoryTest` fails on `kotlinx-datetime-broader-surface-month-localtime` (`toLocalTime` / `atDate` not a member of `kotlinx.datetime`) and `kotlinx-serialization-core-multifile-descriptors` (`ListSerializer` not a member of `kotlinx.serialization.builtins`). Both passed before the descriptor change (the same module had only the `ClassFileFactsTest` failure at a4ad07089). The plan is not done until a follow-up fix makes these two fixtures green; the P2 claim above ("rely on CI") did not hold.
