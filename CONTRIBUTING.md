# Contributing to Kettle

Thank you for helping out. This page is the short entry point; the details live in [`docs/contributing/`](docs/contributing/).

## Licence

Kettle is licensed under the Apache License 2.0, see [`LICENSE`](LICENSE). By contributing you agree that your contribution is licensed under the same terms. There is no contributor licence agreement, and new files carry no licence header, matching the rest of the repository.

## Getting set up

You need JDK 21. Clone the repository, then build every module from its root:

```
./gradlew assemble
```

## Running tests

Run the tests of one module, for example:

```
./gradlew :kettle-util:test
```

The full test matrix over the supported Kotlin and Scala versions runs in CI on every pull request, so there is no need to run it locally. See [`docs/contributing/ci.md`](docs/contributing/ci.md) for the jobs and what each one runs.

## Code style

Check Kotlin and Scala style before you push:

```
./gradlew ktlintCheck
./gradlew scalafmtCheck
```

Fix findings automatically with:

```
./gradlew ktlintFormat
./gradlew scalafmtFormat
```

`.editorconfig` is the single source of Kotlin style rules. If you must suppress a rule, suppress it on the narrowest declaration that needs it.

## Pull requests

- Keep each pull request to one concern.
- Write the title, description and commit messages in English.
- Fill in the pull request template (`.github/PULL_REQUEST_TEMPLATE.md`).
- CI must be green. Maintainers merge the pull request.

## Reporting problems

Report a vulnerability as described in [`SECURITY.md`](SECURITY.md), not in a public issue. For bugs and feature requests, open an issue and pick the matching template.

## Where to read more

- [`docs/README.md`](docs/README.md) for the documentation overview
- [`docs/contributing/modules.md`](docs/contributing/modules.md) for the module map
- [`docs/contributing/ci.md`](docs/contributing/ci.md) for the CI layout
