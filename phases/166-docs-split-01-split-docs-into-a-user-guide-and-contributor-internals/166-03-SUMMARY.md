# Plan 166-03 summary

Commit `a16ed8a5b` on `docs/split-user-guide-and-internals` (PR #60).

## Done
- `git mv` into `docs/guide/`: ARCHITECTURE to overview (retitled "How Kettle works", intro sentence adjusted because caching and classpath substitution moved to the contributor page), USAGE to usage, SUPPORT to supported, FEATURE_PARITY to feature-parity, UNSUPPORTED_CONSTRUCTS to unsupported-constructs. Relative links in all five were rewritten with a script (siblings, `../contributing/...`, `../COMPATIBILITY.md`, `../../README.md`, `../../examples/...`); links whose anchor is a contributor heading go to `contributing/architecture.md`.
- `docs/README.md`: index with "User guide" and "Contributor part", each entry a link plus one sentence from the page's own opening, COMPATIBILITY linked from both. README.md gets an index bullet and its "Start here" links point at the guide pages; one README bullet about overview.md was reworded because caching moved.
- Source and example comments updated (`build.gradle.kts` x2, `KettlePlugin.scala`, `UnsupportedFeature.kt`, two scala-cli spike tests, `DefaultArgumentGroundTruthTest.kt`, example READMEs and `Main.scala` files, `ARROW-PIN.md`). Only comment text and two assertion-message strings changed.
- CI-safety: helper tests 70 OK; `git diff origin/main --stat -- .github gradle/libs.versions.toml` empty; `ls docs` = README.md, COMPATIBILITY.md, guide, contributing.
- Link check after the plan: `ok: 18 files, 90 links`.

## Deviations
- COMPATIBILITY.md carries two link-path edits (see 166-02).
- No fixture file needed skipping: the fixture READMEs are not read by tests, so their text references were updated.
