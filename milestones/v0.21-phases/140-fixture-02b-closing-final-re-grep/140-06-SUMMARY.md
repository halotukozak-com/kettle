---
phase: 140-fixture-02b-closing-final-re-grep
plan: 06
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, kreflect, nothing-erasure, interface-delegation]
requires:
  - phase: 139-fixture-02b-bulk-migration-wave
    provides: 139-AFTER-plugin.cases parity baseline, runner keys
provides:
  - 19 folder fixtures replacing 15 string-embedded ScalaOracle.compile tests of 4 classes
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{kreflectrich,kreflecttype,nothingerasure,ifacedelegmeta}-*]
  modified: [KReflectRichSurfaceAcceptanceTest.kt, KReflectTypeAcceptanceTest.kt, NothingErasureAcceptanceTest.kt, InterfaceDelegationMetadataPathAcceptanceTest.kt]
metrics:
  completed: 2026-11-10
---

# Phase 140 Plan 06: KReflectRichSurface / KReflectType / NothingErasure / InterfaceDelegationMetadataPath migration

19 folders replace 17 removed `@Test`s; every a-verdict compile site is gone except one named residue.

## Mapping (old class#name -> folder -> expect)

| Old test | Folder | Expect |
|---|---|---|
| KReflectRich#rich surface works with kotlin-reflect | kreflectrich-the-rich-kotlin-reflect-surface-works-on-a (W+S+ij; entry richAndLight folds the original light assertion) | success |
| KReflectRich#same consumer throws when absent | kreflectrich-the-same-consumer-throws (W+S) | runtime-error (KotlinReflectionNotSupportedError) |
| ... (absent-leg light call) | kreflectrich-the-same-consumer-throws-b (W+S) | success (`Box\|true`) |
| KReflectType#KFunction IR / metadata | kreflecttype-kfunction0-kfunction1-and-kfunction2-typed (W+S), ...-typed-2 (S+no-derived-skips) | success |
| KReflectType#KProperty IR / metadata | kreflecttype-kproperty-kmutableproperty-kclass-and-kcallable (W+S), ...-2 (S+no-derived-skips) | success |
| NothingErasure#metadata path (split) | nothingerasure-nothing-returning-top-level-extension-and (S+nds) | success |
| NothingErasure#IR path | nothingerasure-nothing-returning-top-level-extension-and-2 (W+S) | success |
| InterfaceDelegationMetadataPath (9 shapes) | ifacedelegmeta-{a-delegated-user-interface-var-setter-links-and, a-delegated-primitive-bound-generic-property, map-delegation-over-a-classfile-less-built-in, list-delegation-over-a-classfile-less-built-in, list-of-int-delegation-returns-kotlinc-s-boxed, charsequence-delegation-exposes-length-get-and, function1-delegation-invokes-through-kotlinc-s, control-comparator-delegation-java-interface, control-a-function-only-generic-user-interface} | success |
| InterfaceDelegationMetadataPath#generality probe | ifacedelegmeta-a-delegated-primitive-bound-generic-var-getter | runtime-error (NoSuchMethodError `value_$eq(java.lang.Integer)`) |

Counts: manifest rows 21 (migrate 15, split 1, stays-derive-only 3 + remaining), folders 19, FAIL->PASS 0, factory cases added 19, Kotlin cases removed 17.

## Residue / kept in Kotlin (for the closing plan's exception list)

- Residue (compile site kept): `NothingErasureAcceptanceTest#Nothing-returning top-level, extension and object members execute from Scala on the metadata path` -- asserts the consumer's own compiled bytecode references (`ClassFileFacts.referencesFrom(consumerOut)`) and facade methods; needs the consumer output, so the folder covers execution and emit checks and the Kotlin test keeps one `ScalaOracle.compile(`. Remaining Kotlin compile sites in the four files: 1 (that one).
- Kept as derive-only Kotlin (no compile): NothingErasure Void-host test; InterfaceDelegation `no delegated member is dropped as MemberKind DELEGATION` and `ListIterator` diagnostic tests; KReflectRich `the injected kotlin-reflect jar is a real kotlin-reflect file` and `the scalaOracle classpath carries no kotlin-reflect jar of its own` (KEPT-IN-KOTLIN preconditions); KReflectType `the KFunction/KProperty fixture derives with no front-end diagnostics and no mapper-unsupported entries` (runner-key gap: no key for frontEndDiagnostics / mapperUnsupported emptiness; the fixtures are read from the folders' `.kt` via the classpath so there is no duplicated source).

## Disclosures

- Literals: every `success` expected.check was written from the original assertEquals literal and the real run matched; no mismatch. kreflectrich rich folder joins the original rich and light results with `#` into one entry (`...|15|15#Box|true`). Probe expected.check pins the NoSuchMethodError message (original also pinned the InvocationTargetException wrapper class; the runner substring covers the cause).
- Waiver: `REREAD-NOT-IN-ORIGINAL:ij` on the kreflectrich absent-leg row: the original absent classpath had no kotlin-reflect (floor said W+S+ij), so ij is deliberately absent on both absent-leg folders.
- Dual-outcome originals: none. Scalac options: all originals passed `-Werror`, equal to the runner default.
- Added Kotlin cases (4 in KReflectRich/KReflectType) are not factory cases; parity_diff.py was run with `--allow-added-class` for those two classes (plan command has no such flag; script untouched). Result: removed=17 added=23 fail_to_pass=0 unexplained=0. Without the flag unexplained=4 (exactly those four PASS cases).
- skipKotlinLines: none (no kt19..kt24 ledger names these classes). Foreign dirty files in main tree at start: none.
- Interface folders carry the full shared fixture `.kt` (derived-jar mode is single-file); the derive-only Kotlin tests keep their own constant.
- Embedded Scala was converted to brace style in the folders.

## Runs

- Measure run (`./gradlew --no-daemon :kettle-compiler-plugin:test --rerun --continue --tests <factory + 4 classes>` in a detached worktree): 541s, BUILD SUCCESSFUL; factory 335/335 (19 are this plan's), KReflectRich 2/2, KReflectType 2/2, NothingErasure 2/2, InterfaceDelegation 2/2. Literals were written from originals, so no PLACEHOLDER failures occurred and the measure run is the final run: no source changed after it, so the second Gradle run was skipped.
- manifest_check.py --final (by prefix and by class): MANIFEST CHECK OK rows=21 waivers=1.

## Self-Check: PASSED
