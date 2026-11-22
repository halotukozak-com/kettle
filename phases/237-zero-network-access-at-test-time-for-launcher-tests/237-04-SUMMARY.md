# 237-04 Summary: pin and prefetch the scala-cli and Bloop closure

Status: delivered in PR #265 (merge ef215bd1c) for the derived-jar probe only. Written after the fact from the PR body and the later plan 237-06 report; nothing here was re-measured.

## What the PR did
- `.github/tool-pins/scala-cli.tsv`: 369 sha256-pinned files (jars, poms, a few sources jars), provenance `mirror-served, NOT independent`, headers for scala-cli 1.19.0, Bloop 2.1.3, Scala 3.9.0. Rows derived by running scala-cli 1.19.0 against an empty cache with Central redirected to the Google mirror (macOS arm64; Linux arm64 CI log is a subset; an x64 runner was not measured).
- `.github/actions/scala-cli-prefetch` (same shape as the sbt prefetch), wired into `test-launchers` and `external-tools.yml`; fails loudly, no retry.
- `ScalaCliDerivedJarProbeTest` passes `ciSeededCoursierEnv` (seed copied into the run's cache, `COURSIER_MODE=offline`); `seedCoursierCache` stores `+` as `%2B`.
- Tests: pin tests (manifest, header, version consistency, required artifacts), selector tests, `CiMirrorTest` for the encoding.
- Verification recorded in the PR: 207 helper tests, 29 `CiMirrorTest` tests, an offline compile/run/BSP session on a seeded fresh cache that gained no file.

## Against the plan's truths
- Derived-jar probe offline: met by the seeded run described above; the probe test itself was not run in the PR (needs the external-launcher job).
- `export --mill` launcher pair downloaded from GitHub: NOT met here. Plan 237-06 later measured that scala-cli downloads `mill` and `mill.bat` itself and cannot be redirected; it is the one named exception, run in its own networked step.
- `scala-cli export --sbt` and the showcase `scala-cli run`: the PR states the export tests still resolve through the mirror and are outside this change; not verified offline here.
- The showcase `maven-metadata.xml` lines: not addressed.

## Not measured
x64 runner; the native scala-cli binary on the runner (the offline check used the JVM distribution).

## Closure note (2026-11-22)
Closed by the user's instruction to close what can be closed. The unmet truths are covered as follows: the `export --mill` launcher pair is the one named exception documented by 237-06 (scala-cli downloads it itself, own networked step); `export --sbt` ran blocked and green in 237-06 (macOS locally, `test-launchers` on the runner in main run 45051933265). The showcase `maven-metadata.xml` lines and an x64 runner measurement remain unaddressed and are not claimed.
