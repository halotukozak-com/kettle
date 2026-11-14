# Plan 166-04 summary

Commit `039b84457` on `docs/split-user-guide-and-internals`; PR https://github.com/halotukozak-com/kettle/pull/60 (not merged).

## Mapping table with outcomes

| Current page | New place | Outcome |
|---|---|---|
| docs/ARCHITECTURE.md | docs/guide/overview.md + docs/contributing/architecture.md | split; headings preserved, one each |
| docs/CI.md | docs/contributing/ci.md | moved (git mv; `--follow` confirmed) |
| docs/COMPATIBILITY.md | docs/COMPATIBILITY.md | stays; two link paths updated |
| docs/FEATURE_PARITY.md | docs/guide/feature-parity.md | moved |
| docs/MODULES.md | docs/contributing/modules.md | moved |
| docs/SUPPORT.md | docs/guide/supported.md | moved |
| docs/tasty-version-target.md | docs/contributing/tasty-version-target.md | moved |
| docs/TEST_PINS.md | docs/contributing/test-pins.md | moved |
| docs/UNSUPPORTED_CONSTRUCTS.md | docs/guide/unsupported-constructs.md | moved |
| docs/USAGE.md | docs/guide/usage.md (+ settings table summarised in configuration.md) | moved, one section copied |
| docs/version-configuration.md | docs/contributing/version-configuration.md | moved |

New pages: docs/README.md, docs/guide/configuration.md, docs/guide/troubleshooting.md.

## Build-claim table (see BUILD-CLAIMS.md next to this file)

## Scrub
`grep -rnE '[Pp]hase [0-9]+|\b[A-Z]{2,}[A-Z0-9]*-[0-9]{2}[a-z]?\b|\.planning|REQUIREMENTS|ROADMAP' docs README.md` is not empty, on purpose:
- `unsupported-constructs.md` (12 hits): `tracked as SUSPEND-02` etc. is the literal text the tool prints (`UnsupportedFeature.kt:158`, `trackedAs`); changing the docs would make them disagree with real output. The page already explains these are historical labels.
- `contributing/ci.md:7`: mentions the `.planning/` mount; left because only path/link fixes are allowed there (other open PRs edit this page).
- `contributing/version-configuration.md:215`: `SIP-54` is a Scala language proposal, a false positive.
- COMPATIBILITY.md (`CONSTRUCT-ABSENT`, `K1-BEHAVIOURAL`) are category names, not planning ids.
Replaced in `feature-parity.md` prose: SEALED-01 (x3), SUSPEND-02 (x3), FUTURE-05, BOUNDS-01/02.

## Claims corrected
- supported.md and feature-parity.md listed a `doctor`/dry-run subcommand as "not attempted"; `kettleDoctor` exists (Gradle `KettleConsumerGradlePlugin.kt:71`, sbt `KettlePlugin.scala:32`, Mill `KettleModule.scala:146`). Rows removed.
- usage.md `scala-cli export --sbt|--mill` commands lack `--power`; the export tests pass `--power` (`ScalaCliExportSbtTest.kt:78`, `ScalaCliExportMillTest.kt:79`). Added.

## Published-artifact grep (`is public|publicly available|published to|on maven central|published`)
Hits are about third-party libraries (Arrow etc.), or honest "not yet published" notes. Pre-existing hits that read as claims about Kettle's own artifacts, left untouched and flagged for the owner: `COMPATIBILITY.md:76-78` and the `published (see the in-...` text in row 18; `contributing/modules.md:15,180,224,249-250` ("built and published only with ... launcher", "so the published artifact is `kettle-mill-plugin_mill1_3`"); `contributing/architecture.md:148` (generic sbt statement).

## Final checks
- Link checker over docs, README.md, examples and fixture dirs: `ok: 24 files, 99 links`.
- Selector helper tests: 70 OK. `./gradlew ktlintCheck`: exit 0.
- Fixture files left untouched: none needed (no test compares them); their text references were updated.
- Full feature list and the not-working register are not part of this work.
