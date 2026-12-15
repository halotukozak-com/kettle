# Working on Kettle

The general rules (formatting, focused pull requests, CI) are in the organization's [contributing guide](https://github.com/halotukozak-com/.github/blob/main/CONTRIBUTING.md). This page is what is specific to this repository.

Kettle turns compiled Kotlin JVM libraries into TASTy that Scala 3 reads natively. This page is the entry point for working on it; the user guide is on the documentation site and in `docs/guide`.

## Build and test

Gradle builds and tests everything except the sbt and Mill plugins.

```bash
./gradlew test                     # every module's tests
./gradlew :kettle-mapper:test      # one module
cd site && npm test                # documentation checks
```

Detekt runs as its own CI job, not as part of `check`. Pull requests are checked by CI; see [CI](ci.md) for what each job covers and how to reproduce it. The Kotlin lines and Scala 3 versions the repository builds against are described in [Versions](versions.md).

## Changes

- A fix or a new construct comes with a real-code fixture: a folder with the Kotlin source, the Scala consumer, `setup.properties` and `expected.check`. The folder layouts are described in the READMEs next to `kettle-testkit/src/test/resources/consumerFixtures` and `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures`.
- Tests are deterministic. A flaky test is fixed by removing what makes it flaky, such as a network dependency at test time, never by retrying.
- Do not test that something is absent, such as a removed enum entry.
- A behaviour that is not the target is fixed in the same change or filed as an issue. The one exception is a gap only an upstream project can fix; see [Test pins](test-pins.md).
- Keep comments to the non-obvious why. Planning ids, phase numbers and requirement ids do not belong in code, commits, pull requests or docs.

## Documentation

Docs describe how Kettle works today: no history, roadmap, dated measurements or hand-copied counts. Each fact has one home, and other pages link to it or are checked against it by a test.

- A new `UnsupportedConstruct` gets a section in `docs/guide/unsupported-constructs.md`, headed by its label.
- Versions in install snippets come from `kettleDocsReleaseVersion` in `gradle.properties`; a test checks them.
- `docs/COMPATIBILITY.md` is not a page of the site. It feeds the version matrix on the landing page, so keep its table format.

## Where things are

- [Architecture and modules](architecture.md): the pipeline and every module.
- [Release](release.md): coordinates, guards and the release checklist.
- [CI](ci.md), [Versions](versions.md), [Test pins](test-pins.md).
- [Reified superclass capture](reified-superclass-capture.md): decision record for reified type arguments captured by an anonymous superclass.
- [Examples](../../examples/README.md): runnable consumers of Kettle.
