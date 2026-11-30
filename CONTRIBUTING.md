# Contributing to Kettle

Thanks for helping out. This page is a short map; the details live in [`docs/contributing/`](docs/contributing/).

## Before you start

- For anything larger than a small fix, open an issue first so the approach can be agreed.
- Security problems are not reported as issues; see the [security policy](https://github.com/halotukozak-com/.github/blob/main/SECURITY.md) and report privately through the Security tab.

## Build and test

Kettle is a Gradle build and needs JDK 21. Start with the [README](README.md) for the first build, then:

- [Module layout and architecture](docs/contributing/modules.md) and [architecture](docs/contributing/architecture.md)
- [Scala and Kotlin version configuration](docs/contributing/version-configuration.md), including how to pass
  `-PscalaTestVersion=<version>`
- [CI layout](docs/contributing/ci.md): what each job runs and how the changed-path selector picks tests
- [Pinned known gaps in tests](docs/contributing/test-pins.md)

Run targeted tests for the modules you changed (for example `./gradlew :kettle-model:test --tests '<TestClass>'`)
and let CI run the full suite.

## Every fix needs a real-code fixture

A bug fix or new feature comes with a fixture folder that reproduces it with real Kotlin code, containing
`.kt` and `.scala` sources, `setup.properties` and `expected.check`. Existing examples are under
`kettle-testkit/src/test/resources/consumerFixtures/`. Write the failing test or fixture first, then the fix.

## Style

- Kotlin is checked by ktlint (`./gradlew ktlintCheck`, fix with `./gradlew ktlintFormat`); Scala by scalafmt
  (`./gradlew scalafmtCheck` / `scalafmtFormat`). See [Kotlin style](docs/contributing/ci.md#kotlin-style-ktlint).
- Everything written into the repository is in English: code comments, documentation, commit messages, and pull
  request and issue text.

## Pull requests

Keep a pull request to one change. Fill in the pull request template, and make sure CI is green before asking for review.
