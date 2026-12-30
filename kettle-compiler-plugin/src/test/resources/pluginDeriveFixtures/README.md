# Plugin-derive fixture folders

This is the preferred way to write a new test that derives literal, inline Kotlin source through the real
Kettle compiler-plugin pipeline (or through the production `DerivedJarAssembler` metadata path), compiles a
Scala consumer against the result, and asserts the outcome -- not only a migration target for existing
tests. Write new coverage of this shape as a fixture folder here rather than a new hand-written `@Test`
method with its Kotlin/Scala source embedded as triple-quoted strings.

Each subfolder here is one test, discovered and run by `PluginDeriveFixtureFactoryTest` via
`PluginDeriveFixtureRunner`. A folder contains:

- `setup.properties` -- required keys:
    - `mode`: one of
        - `new-plugin-derive` -- the folder's `.kt` source(s) are compiled through the real Kettle
          IR-plugin pipeline (`KettleEmittedClasspath.from`/`.fromFiles`), emitting `.tasty` directly.
        - `new-plugin-derive(derived-jar-mode)` -- the folder's single `.kt` source is first compiled with
          a PLAIN kotlinc (no Kettle registrar attached, `compilePlainFixtureJar`), then derived through the
          production `DerivedJarAssembler.assemble` metadata path, exactly as a real published-jar consumer
          would be. Every real corpus example of this mode is single-file; a folder with 2+ `.kt` files under
          this mode fails fast.
    - `entryPoint`: `fully.qualified.Object.method` -- split at the LAST `.`. Required unless `expect` is
      `compile-error`/`crash` (no JVM invocation happens on either of those two outcomes).
    - `expect`: one of
        - `success` -- compiles clean, `entryPoint` is invoked, and its return value's `toString()` must equal
          `expected.check`'s content exactly (trimmed).
        - `output` -- compiles clean, `entryPoint` is invoked, and what it prints to standard output (trimmed, line
          endings normalised to `\n`) must equal `expected.check`'s content exactly; the return value is ignored. Use
          it for a consumer written with `println`, exercised by `output-println-entry-point`.
        - `compile-error` -- compilation must fail on a plain diagnostic (not a crash); `expected.check`'s
          content must appear as a substring of the compiler's output.
        - `crash` -- compilation itself must throw (a real scalac internal-compiler-assertion escaping as
          `InvocationTargetException` wrapping an `AssertionError`); `expected.check`'s content must appear as a
          substring of `"<cause class>: <cause message>"`.
        - `runtime-error` -- compiles clean, but invoking `entryPoint` on a real JVM must throw;
          `expected.check`'s content must appear as a substring of the thrown exception's own cause chain,
          rendered as `"<class>: <message>"` entries joined by `" <- "`. Distinct from `crash`, which is
          scalac itself throwing during compilation.

        - `compile-success` -- the Scala consumer must compile under its `scalaOptions`; nothing is executed. No
          `entryPoint` and no `expected.check` may exist (both fail fast). For originals that only asserted a
          clean compile.

      `runtime-error` is exercised by `runtime-error-consumer-throws`. `crash` is implemented but not yet
      exercised by any folder in this repo: no existing test expects a real scalac internal-assertion crash,
      and a contrived one would prove nothing about the product.
    - `scalaOptions` (optional, space-separated, defaults to `-Werror`) -- a present-but-blank value
      (`scalaOptions=`) parses to an empty list, distinct from an absent key (which defaults to `-Werror`).
      A negative-compile fixture whose expected diagnostic only appears without `-Werror` needs this.
    - `skipKotlinLines` (optional, comma-separated of `19`..`24`) -- the fixture is skipped
      when the per-line `testKt<line>` task runs it (`-Dkettle.kotlinLine`). Use it where the Kotlin line itself
      cannot compile the fixture, mirroring a `kotlin-line-exclusions/kt<line>.txt` ledger entry of the original test.
    - `minScalaVersion` (optional, `major.minor`) -- the fixture is skipped when the oracle Scala is older,
      because scalac itself lacks the behaviour it exercises (e.g. `3.4` for SIP-54 multi-source extension
      overloads, never backported to 3.3.x).
    - `maxScalaVersion` (optional, `major.minor`) -- the fixture is skipped when the oracle Scala is newer,
      because scalac itself dropped the limitation it pins (e.g. `3.9` for Java statics inherited from a
      superclass, which Scala 3.10 resolves).
    - `skipReason` (required whenever `skipKotlinLines`, `minScalaVersion` or `maxScalaVersion` is set, otherwise
      unused) -- the real, evidence-backed reason the fixture does not apply on the gated leg. A gated fixture is
      not dropped: it is still listed and JUnit reports it as SKIPPED with the message
      `<kind> on <Kotlin line | Scala version>: <skipReason>`. Parsing fails if the reason is blank.
    - `gateKind` (`not-applicable` or `not-supported`; required exactly when `skipKotlinLines` is set, rejected
      otherwise) -- which of the two cases `docs/COMPATIBILITY.md` separates the Kotlin-line gate is. The skip
      message reads `not applicable (construct absent on this line)` for a gate that mirrors a `CONSTRUCT-ABSENT`
      ledger entry, and `not supported (K1 behavioural)` for one that mirrors a `K1-BEHAVIOURAL` entry. A
      Scala-version gate is always reported as not applicable.
    - `arrowCore` (optional, `true`/`false`, defaults `false`) -- when `true`, the folder's `.kt`-source glob
      is skipped entirely and the classpath comes from `ArrowEmittedClasspath.output.classesDir` (the
      JVM-lifetime-cached real vendored-arrow derivation) instead of deriving fresh. Compiling real
      arrow-core source is, by far, the slowest operation in this repository's test suite -- every
      arrow-tagged fixture folder must share the one cached derivation, never trigger its own.
    - Emit-time checks (all optional, opt-in per fixture; an unknown key or token fails fast). They run on the
      derivation step itself, before any Scala consumer is compiled, so a fixture can keep asserting what a
      hand-written acceptance test asserted right after emitting:
        - `emitChecks` -- comma-separated, any of `no-kettle-warnings` (Kettle emitted no diagnostics; not
          available in derived-jar mode) and `no-runtime-backing-skips` (the attribution pass skipped no
          runtime-backing entry).
        - `runtimeBackingSkipScope` -- only with `no-runtime-backing-skips`: restricts that check to skip
          entries containing this text (e.g. `kettle/jvmstatic/Registry`).
        - `noWarningsMentioning` -- comma-separated; no Kettle warning may contain any of these texts. For a
          fixture that is allowed other warnings but must not refuse one specific symbol.
        - `expectClassWithoutTasty` -- comma-separated fully-qualified class names whose `.class` file must be
          emitted while no `.tasty` is (e.g. annotation classes, which Kettle does not derive). Not available
          in derived-jar mode.
        - `expected.warnings` (a sibling file, not a property) -- the exact refusal contract for a fixture
          that is supposed to emit warnings: blank-line separated paragraphs, one per expected Kettle
          warning; every line of a paragraph must be a substring of exactly one distinct warning, and the
          number of warnings must equal the number of paragraphs. Cannot be combined with
          `no-kettle-warnings`.
    - Derivation and classpath keys (all optional; an unknown token or an unsupported combination fails fast):
        - `kotlincArgs` -- space-separated extra kotlinc arguments for the fixture's own compilation; the token
          `@context-parameters` expands to the Test task's context-parameters flag (empty on lines where the
          feature is stable). `jvmTarget` -- `-jvm-target` for the same compilation (for example `1.8`, `17`).
          Both need `mode=new-plugin-derive`, no `arrowCore`, and exactly one `.kt` file.
        - `consumerClasspath` -- comma-separated tokens added to the scalac compile classpath and the invoke
          classpath: `kettle-runtime`, `kettle-runtime-reflect`, `kettle-runtime-derived-stdlib` (needs the `kettle.runtime.derivedStdlibJar`
          system property, which the Test task sets). For consumers that call the Kettle runtime.
        - `invokeClasspath` -- comma-separated tokens added to the invoke classpath only: `kotlin-reflect`
          (the `kettle.kotlinReflect.jar` system property). For consumers that reach kotlin-reflect reflectively
          at run time.
        - `scalaLibrary` -- name of a subfolder of `.scala` sources compiled first against the derived output; the
          consumer sources in the fixture folder then compile against that library as well, and it is on the invoke
          classpath. Covers a Scala library built on a derived jar and consumed by a second compile.
        - `derivedStdlibFirst` -- `true` puts the `consumerClasspath` jars ahead of the real kotlin-stdlib on the
          scalac compile classpath (needs `kettle-runtime-derived-stdlib`). By default the real stdlib wins, so scalac
          reads a class like `kotlin.time.Duration` from its mangled classfile and sees none of its members; set it
          when the consumer calls members of a derived stdlib class.
        - `expectConsumerOutputBlank` -- `true` requires the scalac output of a successful compile to be blank
          (`expect` is `success`, `compile-success` or `runtime-error`). Pair it with `scalaOptions=` or an
          explicit warning flag; it is the shape of an original that asserted no scalac diagnostics at all.
    - More emit-time checks (same rules as above):
        - `emitChecks=no-derived-skips` -- the derived-jar assembler skipped no unit. Derived-jar mode only;
          fails loudly in IR-plugin and `arrowCore` mode, where the channel does not exist.
        - `expectFiles` / `expectNoFiles` -- comma-separated relative emitted paths (for example
          `kettle/sample/Point.tasty`) that must / must not be present, matched exactly against the emitted
          file list. IR-plugin and `arrowCore` only; fail loudly in derived-jar mode.
        - `expectFilesOnKotlinLines` -- comma-separated Kotlin lines (`19`..`24`); when set, `expectFiles` is only
          enforced by the per-line `testKt<line>` task of one of them. A fixture whose `expectFiles` names output
          that exists only where an engine path applies (for example the continuation class of kotlinc's own
          coroutine transformer, which only some lines take) uses it.
        - `expectWarningCount` -- semicolon-separated `min..max=text` entries (either bound may be empty, for
          example `2..=anonymous-class body is dropped`): the number of Kettle warnings containing `text` must
          lie in the range. IR-plugin only. A malformed entry fails fast.
        - `expected.warnings` lines beginning `re:` are regular expressions searched (find semantics) in the
          warning; all other lines stay plain substrings. The one-distinct-warning-per-paragraph rule is unchanged.
        - `runtimeBackingSkipScope` accepts a comma-separated list; a skip entry counts when it contains any of
          the scopes.
    - `description` (required, free text, one line) -- what this fixture proves, replacing the KDoc a
      hand-written `@Test` method used to carry. Shown in the test's own display name and printed in
      diagnostics.
    - `knownGapReason` (optional) -- `<reason>; flips when <condition>` on a fixture that pins non-target behaviour;
      see `docs/contributing/test-pins.md`.
- One or more `*.kt` files (omit entirely when `arrowCore=true`) -- the literal Kotlin fixture source(s).
  Every `*.kt` file physically present in the folder IS the input; no property names it. Exactly one file
  compiles via `KettleEmittedClasspath.from`/`compilePlainFixtureJar` (single-file path); two or more files
  under `mode=new-plugin-derive` compile via `KettleEmittedClasspath.fromFiles` (no explicit multiplatform
  property is needed -- the underlying compilation helper auto-detects a top-level `actual` declaration and
  adds `-Xmulti-platform`/`-Xcommon-sources` itself).
- One or more `*.scala` files -- the real Scala 3 consumer source(s), compiled together against the
  derived classpath. Real, syntax-highlighted source files, never a Kotlin string literal.
- `expected.check` -- the expected text, per `expect` above.

Add a new fixture by adding a new folder; no Kotlin test code or Gradle wiring is needed.

**Never hand-write `expected.check`.** Put a `PLACEHOLDER` line first, run the fixture once, copy the real
`actual: ...` (or diagnostic/cause) text from the test's own diagnostics, and paste it verbatim.

**Scope note:** this covers the "derive literal Kotlin source through the real compiler-plugin pipeline (or
the derived-jar metadata path), compile a Scala consumer against it, run/assert" shape only. A test whose
input is a pre-built, already-published library jar belongs in `kettle-testkit`'s `consumerFixtures/`
instead. Tests that inspect compiler-internal structure directly, or whose input is a typed Kotlin model
object rather than foreign source text, are a different shape and are not covered here.
