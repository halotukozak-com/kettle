# Phase 150 drift check (plan 150-01)

Measured at HEAD e37ead50 in a detached worktree (`census.py --tsv`, `check-lists.py` against `150-tools/batch-lists.tsv`).
The planning census base was HEAD 18537e55. The user's later commit 4bd3dc62 made QualifiedNameTest.kt (and the other
formerly foreign-dirty files) clean; the main tree was clean (`git status --short` empty) when this plan started.

## Census totals vs planning time

| | planning | live | drift |
|---|---|---|---|
| files | 269 | 269 | none |
| calls | 2872 | 2872 | none |
| assertEquals | 2371 | 2371 | none |
| assertNull / assertThrows / assertNotNull | 151 / 120 / 86 | 151 / 120 / 86 | none |
| assertInstanceOf / assertArrayEquals / assertNotEquals | 56 / 46 / 20 | 56 / 46 / 20 | none |
| assertSame / fail / assertDoesNotThrow | 19 / 2 / 1 | 19 / 2 / 1 | none |

Per module (files, calls): kettle-compiler-plugin 44/350, kettle-consumer 9/27, kettle-consumer-support 2/29,
kettle-gradle-plugin 28/104, kettle-mapper 32/597, kettle-metadata-frontend 22/271, kettle-model 8/233,
kettle-tasty-emitter 47/1015, kettle-testkit 72/221, kettle-util 5/25.

QualifiedNameTest.kt is in the 269 files and 2872 calls: the planning census already counted its 4 `assertEquals`; the
commit 4bd3dc62 did not change its JUnit call count, so no total moved. It is simply no longer foreign-dirty.

## check-lists.py output (raw)

```
UNLISTED kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt (4)
```

No MISSING line, no CHANGED line: every listed file of plans 07-21 still has exactly the listed call count.

## Verdict per line

- UNLISTED kettle-util QualifiedNameTest.kt (4 assertEquals): expected at planning time (it was foreign-dirty then and
  deliberately left out of every batch). It is now clean and tracked at HEAD, so it is a normal census file. Proposal: plan
  150-21 (kettle-util) takes it (4 `assertEquals`, one module, no matcher dependency). `batch-lists.tsv` was NOT edited by
  this plan; the orchestrator (or plan 150-21's executor, with its frozen list updated consistently) adds the row
  `21	kettle-util	kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt	4`. Plan 150-22's closing sweep catches
  it anyway if 150-21 does not list it. The other formerly foreign-dirty files (PluginDeriveFixture.kt,
  PluginDeriveFixtureFactoryTest.kt, NestedClassRouting.kt, KotlinDecls.kt, Scala3Tree.kt, MinimalClassDef.kt,
  QualifiedRef.kt, NonEmptyString.kt) contain no JUnit assertion call and need nothing.

## Census definition caveat (affects counts, not scope)

`census.py` counts every JUnit-named call in a file that imports any `org.junit.jupiter.api.Assertions` member. In
`kettle-util/src/test/kotlin/dev/kettle/util/AssertThrowsTest.kt` (listed 10 = assertSame 2 + assertThrows 8) the 8
`assertThrows` calls are the repo helper `dev.kettle.util.assertThrows`, not JUnit (the file imports only `assertSame`).
They stay valid call sites for the helper (its name and signature are kept), so the plan-21 list stands, but the honest JUnit
count of that file is 2. `testFixtures/.../AssertThrows.kt` (2) is the helper body. Both are already in plan 21.

## Dotted-infix hits vs planning expectation

`dotted-infix.py` printed 27 lines. Planning expectation: 18 real + 9 inside compiled-as-input source strings = 27.

Real (to fix, 18): EnumClassCaseAcceptanceTest:62, ValueClassMangledMemberAcceptanceTest:73,
ValueClassMemberBridgeAcceptanceTest:175/234/246, WhenOverSealedAcceptanceTest:64/65/66/67 (compiler-plugin: 9);
KettleKmpGroundTruthDualTargetTest:225/283 (gradle-plugin: 2, safe-call form `?.shouldNotContain`);
ClassFactsMatchersTest:54/56/58/60/62 (one Pair argument each, infix with a parenthesised pair),
ContextReceiverTypesMeasurementTest:63, DerivedJarAssemblyTest:74 (testkit: 7).

Kept (9, compiled-as-input strings): Community2AllEightCollisionTest:216/217,
KotestAssertionsCoreRealLibraryConsumerProofTest:143/144/189/234/266, KotestOkioSqldelightKotlinxIoCollisionTest:124/125.
(KotestAssertionsCore...:189 and :234 sit in Scala source strings (`xs.shouldHaveSize(3)`, `any.shouldBeInstanceOf(kClass)`);
:266 is inside a Kotlin comment that quotes the reified signature. All nine stay as they are.)
DerivedJarAssemblyTest:74 is `uuid.shouldHaveSize(16)` on its own line (a real site). ClassFactsMatchersTest:54-62 are
`facts.shouldHaveMethod("x" to "()I") shouldBe facts` style calls: one Pair argument, so infix needs
`facts shouldHaveMethod ("x" to "()I")`; the Pair overloads in ClassFactsMatchers.kt are already declared `infix`.

Result: identical to the planning expectation. No drift.
