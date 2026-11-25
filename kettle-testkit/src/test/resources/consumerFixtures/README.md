# Consumer fixture folders

This is the preferred way to write a new real-library consumer-proof test (derive a real library jar,
compile a Scala consumer against it, run/assert) -- not only a migration target for existing ones. Write new
coverage of this shape as a fixture folder here rather than a new `*ConsumerProofTest.kt` method.

Each subfolder here is one test, discovered and run by `ConsumerFixtureFactoryTest` via
`ConsumerFixtureRunner`. A folder contains:

- `setup.properties` -- required keys:
    - `library`: the fixture-library key the Gradle test task already resolves to either a single
      `kettle.<library>.jar` system property (most of the synthetic, purpose-built "frozen evidence" fixture
      jars, e.g. `a1Fixture`, `coreFixture`, `dataEnumSealedFixture`) or a `kettle.<library>.files` list (most
      real third-party libraries, e.g. `kotlinLoggingJvm`, `arrowCore`, `koinCoreJvm`) -- see
      `kettle-testkit/build.gradle.kts`'s `tasks.test` block for the full list. The singular `.jar` property is
      tried first.
    - `mainJar`: required only when `library` resolves to a `.files` list -- the exact filename (within that
      library's resolved file set) to derive as the `plainJar`; every other resolved file becomes a
      classpath/runtime sibling. Omit it entirely when `library` resolves to a single `.jar` property.
    - `entryPoint`: `fully.qualified.Object.method` -- split at the LAST `.`. Only meaningful for
      `expect=success`.
    - `expect`: one of
        - `success` -- compiles clean, `entryPoint` is invoked, and its return value's `toString()` must equal
          `expected.check`'s content exactly (trimmed).
        - `compile-error` -- compilation must fail on a plain diagnostic (not a crash); `expected.check`'s
          content must appear as a substring of the compiler's output.
        - `crash` -- compilation itself must throw (a real scalac internal-compiler-assertion escaping as
          `InvocationTargetException` wrapping an `AssertionError`); `expected.check`'s content must appear as a
          substring of `"<cause class>: <cause message>"`.
        - `runtime-error` -- compiles clean, but invoking `entryPoint` on a real JVM must throw (e.g. a derived
          facade with no real backing `.class` throwing `NoClassDefFoundError`); `expected.check`'s content must
          appear as a substring of the thrown exception's own cause chain, rendered as `"<class>: <message>"`
          entries joined by `" <- "`. Distinct from `crash`, which is scalac itself throwing during compilation.
    - `scalaOptions` (optional, space-separated, defaults to `-Werror`).
    - `extraJarProperties` (optional, comma-separated system property names, e.g.
      `kettle.koinModuleFixture.jar`) -- extra, already-Gradle-resolved jars appended to both the compile
      classpath and the runtime classpath, for a consumer that needs a classpath-only sibling beyond the
      derived library itself (a plain-kotlinc glue fixture jar, for example). The reserved name
      `kettle.runtime.files` resolves to `kettle-runtime`, `kettle-runtime-reflect` and its derived `kotlin-stdlib-derived.jar`, the
      classpath a real Scala consumer of Kettle output has.
    - `includeKotlinStdlib` (optional, `true`/`false`, defaults `false`) -- set `true` when `library` resolves
      via a singular `.jar` property (a synthetic "frozen evidence" fixture jar), since unlike a real library's
      `.files` list it never transitively bundles kotlin-stdlib on its own, and the original test explicitly
      added it to the derivation/compile classpath.
    - `secondaryLibraries` (optional, comma-separated) -- chained multi-stage derive: `library` is derived
      first (stage 0), then each name here is derived in order as its own stage, with the previous stage's
      derived jar plus its own siblings becoming extra classpath for the next. Every entry is always
      resolved via a singular `kettle.<name>.jar` property, since every observed later stage is a synthetic,
      hand-built glue fixture over an earlier stage's real jar (e.g. `arrowGlueFixture` over `arrowCore`).
      The last stage's derived jar becomes the actual compile/run target that `entryPoint` resolves against;
      every earlier stage's derived jar plus its siblings become extra runtime classpath. A single-entry list
      is the common case today, but the mechanism chains to any number of stages.
    - `description` (required, free text, one line) -- what this fixture proves, replacing the KDoc a
      hand-written `@Test` method used to carry. Shown in the test's own display name and printed in
      diagnostics.
    - `knownGapReason` (optional) -- `<reason>; flips when <condition>` on a fixture that pins non-target behaviour;
      see `docs/contributing/test-pins.md`.
- One or more `*.scala` files -- the real Scala 3 consumer source (s), compiled together against the derived
  jar. Real, syntax-highlighted source files, never a Kotlin string literal.
- `expected.check` -- the expected text, per `expect` above.

Add a new fixture by adding a new folder; no Kotlin test code or Gradle wiring is needed as long as the
fixture's `library` key is already resolved by `kettle-testkit/build.gradle.kts` (most real-library
dependencies used across `halotukozak.kettle.testkit.consumer.*ConsumerProofTest` already are).

**Scope note:** this covers the "derive a real library jar, compile a Scala consumer against it, run/assert"
shape only. Tests that inspect compiler-internal structure directly (TASTy AST flags via
`AstDecoder`/`TastyDump`, reference tables via `ClassFileFacts`) are a different shape -- a flat textual
`.check` file cannot express "this VALDEF carries the MUTABLE flag" -- and are not covered here.
