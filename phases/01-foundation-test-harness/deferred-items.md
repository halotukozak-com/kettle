# Deferred Items - Phase 01 (Foundation Test Harness)

## TastyQueryReadBackTest fails on this machine with a JRT-classpath MatchError (out of scope for 01-04)

- **Found during:** 01-04 finalization pass (verifying no regressions from cosmetic diffs in `ConsumerFixtures.kt` / `ScalaInterop.kt`)
- **Owner:** Plan 01-03 (`TastyInspector` / `TastyQueryReadBackTest`, committed at `8364812`)
- **Symptom:** `./gradlew :kettle-testkit:test --tests "*TastyQueryReadBackTest*"` fails with:
  ```
  scala.MatchError: java.base/apple/security/AppleProvider$1.class (of class java.lang.String)
      at tastyquery.jdk.ClasspathLoaders$.$anonfun$6(ClasspathLoaders.scala:87)
      ...
      at dev.kettle.testkit.TastyInspector$Companion.open(TastyInspector.kt:43)
      at dev.kettle.testkit.TastyQueryReadBackTest$Companion.compileFixture(TastyQueryReadBackTest.kt:26)
  ```
- **Why out of scope:** The failure occurs inside `tastyquery`'s own JRT-classpath walker (`ClasspathLoaders.scala`), before any code from 01-04 (`ConsumerFixtures`, `ScalaOracle.compile` options param, `ScalaInterop`) executes. It reproduces identically with or without the uncommitted `ConsumerFixtures.kt`/`ScalaInterop.kt` formatting diffs in place, confirming it is unrelated to this plan's changes. Likely a JDK-version-specific quirk in how `tastyquery` enumerates `java.base` module entries on this machine's JDK (Apple-shipped classes under `apple/security/...`).
- **Action:** Not fixed. Logged here per scope-boundary rule; belongs to whoever finalizes/re-verifies plan 01-03, or a follow-up bug plan if it reproduces in CI.
- **Not fixed by 01-04 finalization.** `RealCompilerRoundTripTest` (01-04's own test) and `ScalaOracleSmokeTest` both pass cleanly (3/3 and 3/3 respectively) on both Scala 3.3.8 and 3.8.4 legs.
