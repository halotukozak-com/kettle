# Pure-Scala execution fixtures

Each subfolder here is one test, discovered and run by `ScalaExecFixtureFactoryTest` via
`ScalaExecFixtureRunner`. Covers a "real scalac accepts and executes this native Scala construct" sanity
check -- no Kettle derivation, no AST inspection, just compile + invoke + compare a returned value. Use
`tastyDumpFixtures/` instead when the test inspects the compiled `.tasty`'s AST shape, or `kettle-testkit`'s
`consumerFixtures/` when it derives a Kotlin library jar and compiles Scala against it.

A folder contains:

- `setup.properties` -- required key:
    - `entryPoint`: `fully.qualified.Object.method` (split at the LAST `.`), invoked via
      `ScalaOracle.invokeObjectMethod` after a successful compile.
    - `description` (free text) -- what this fixture proves. Shown in the test's own display name and
      printed in diagnostics.
    - optional `scalaOptions` (space-separated, defaults to `-Werror`).
- Exactly one `*.scala` file -- the real Scala 3 source, compiled as-is.
- `expected.check` -- the exact `toString()` of the entry point's returned value (trimmed). Never
  hand-write this -- run the fixture once, copy the REAL printed `actual:` line from the test's own
  diagnostics, and paste that verbatim.

Add a new fixture by adding a new folder; no Kotlin test code or Gradle wiring is needed.
