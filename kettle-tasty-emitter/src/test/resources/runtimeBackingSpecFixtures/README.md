# RuntimeBackingSpec declarative fixtures

Each subfolder here is one test, discovered and run by `RuntimeBackingSpecFixtureFactoryTest` via
`RuntimeBackingSpecFixtureRunner`. Covers a "given this declarative spec, `RuntimeBackingSpec.allFor` reports
these fields" check -- no `.scala` source, no real scalac compile, no hand-written ASM. Use
`scalaExecFixtures/` instead when the test needs a real compile + JVM execution, or `tastyDumpFixtures/` when
it inspects a compiled `.tasty`'s whole AST shape. A test whose INPUT is itself hand-written ASM bytecode (an
emitted-instruction-sequence assertion, or a real reflective invocation against a hand-built host class)
stays a regular Kotlin test -- raw bytecode is code, not data, and does not belong in a fixture folder.

A folder contains:

- `setup.properties` -- required key `pipeline`, one of:
    - `kotlin-value-class`: builds a Kotlin value-class `KClassDecl`, routes it through the real
      `KModule.map()` mapper, finds the resulting `RuntimeBackingKind.VALUE_CLASS` spec, and renders its one
      accessor's forwarder descriptor. Required keys: `packageName`, `simpleName`,
      `primaryConstructorParam` (`name:package.Simple` or `name:package.Simple<args>`).
    - `suspend-forwarder`: builds a `Scala3ObjectDef`/`Scala3DefDef` directly (bypassing the mapper), finds the
      resulting `RuntimeBackingKind.MODULE_FACADE` spec, and renders the named suspend forwarder's own fields.
      Required keys: `objectPackageName`, `objectSimpleName`, `jvmFacadeInternalName`, `methodName`,
      `returnType`, `continuationType` (each a `package.Simple` or `package.Simple<args>` type ref). Optional:
      `params` (comma-separated `name:type` entries), `directBridgeReturn` (`true`/`false`, default `false`),
      `directBridgeParamIndices` (comma-separated ints, default empty).
    - optional `description` (free text) -- what this fixture proves. Shown in the test's own display name and
      printed in diagnostics.
- `expected.check` -- the exact `key: value` lines the runner renders (trimmed). Never hand-write this --
  run the fixture once with a `PLACEHOLDER` `expected.check`, copy the REAL printed `actual:` text from the
  test's own diagnostics, and paste that verbatim.

Add a new fixture by adding a new folder; no Kotlin test code or Gradle wiring is needed.
