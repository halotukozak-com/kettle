# Contributing

Kettle turns compiled Kotlin JVM libraries into TASTy that Scala 3 reads natively. This page is the entry point for working on it; the user guide is on the documentation site and in `docs/guide`.

## Build and test

Gradle builds and tests everything except the sbt and Mill plugins.

```bash
./gradlew test                     # every module's tests
./gradlew :kettle-mapper:test      # one module
cd site && npm test                # documentation checks
```

Detekt runs as its own CI job, not as part of `check`. Pull requests are checked by CI; see [CI](docs/contributing/ci.md) for what each job covers and how to reproduce it. The Kotlin lines and Scala 3 versions the repository builds against are described in [Versions](docs/contributing/versions.md).

## Changes

- A fix or a new construct comes with a real-code fixture: a folder with the Kotlin source, the Scala consumer, `setup.properties` and `expected.check`. The folder layouts are described in the READMEs next to `kettle-testkit/src/test/resources/consumerFixtures` and `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures`.
- Tests are deterministic. A flaky test is fixed by removing what makes it flaky, such as a network dependency at test time, never by retrying.
- Do not test that something is absent, such as a removed enum entry.
- A behaviour that is not the target is fixed in the same change or filed as an issue. The one exception is a gap only an upstream project can fix; see [Test pins](docs/contributing/test-pins.md).
- Keep comments to the non-obvious why. Planning ids, phase numbers and requirement ids do not belong in code, commits, pull requests or docs.

## Documentation

Docs describe how Kettle works today: no history, roadmap, dated measurements or hand-copied counts. Each fact has one home, and other pages link to it or are checked against it by a test.

- The category table in `docs/guide/unsupported-constructs.md` is generated from `UnsupportedConstruct`; after changing the enum run `cd site && npm run docs:generate`.
- Versions in install snippets come from `kettleDocsReleaseVersion` in `gradle.properties`; a test checks them.
- `docs/COMPATIBILITY.md` feeds the version matrix on the landing page, so keep its table format.

## Where things are

- [Architecture and modules](docs/contributing/architecture.md): the pipeline and every module.
- [Release](docs/contributing/release.md): coordinates, guards and the release checklist.
- [CI](docs/contributing/ci.md), [Versions](docs/contributing/versions.md), [Test pins](docs/contributing/test-pins.md).
- [Examples](examples/README.md): runnable consumers of Kettle.
