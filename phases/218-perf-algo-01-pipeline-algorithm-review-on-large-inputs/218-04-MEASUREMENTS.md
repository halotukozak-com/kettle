# 218-04 measurements

Base: origin/main 0c89eedab (contains #234, #235, #237). No batch branch (218-03 rejected), so nothing merged locally. Head under test: f28eea40a (branch perf/derivation-build-tool-verification, PR #238), which only adds two test files.

## Local network limit
Local `./gradlew :kettle-gradle-plugin:test --tests '*ConsumerTransformCachingTest*'` -> BUILD FAILED, 4/4 tests failed: `Received status code 429 from server: Too Many Requests` fetching kotlin-stdlib-2.4.21.pom from repo.maven.apache.org. Local cold Gradle (and sbt/Mill, which also resolve over the network) therefore could not be run. All of Task 1 and 2 are CI-lane results below.

## Task 1 + 2: external-tools.yml run on the branch
Run https://github.com/halotukozak-com/kettle/actions/runs/44620303145 (`gh workflow run external-tools.yml --ref perf/derivation-build-tool-verification`).
Command in the job: `./gradlew :kettle-gradle-plugin:test --continue -PexternalLaunchers=true ...` (the flag enables the `external-launcher` tag; `=only` is not used because it would exclude the untagged MillPluginCacheNoOpTest).
Step "Test launcher suites": `BUILD SUCCESSFUL in 13m 20s`; 113 tests PASSED, 0 FAILED, 0 skipped tests.
Job conclusion is `failure` only because the final step "Upload test reports" failed: `Failed to CreateArtifact: Artifact storage quota has been hit`. Unrelated to the tests.

Gradle (each TestKit scenario uses a fresh Gradle user home = cold; Arrow resolved through the CI mirror):
- ArrowTransformAcceptanceTest PASSED; ArrowSecondModuleTransformAcceptanceTest PASSED; ConsumerTransformAcceptanceTest PASSED.
- ConsumerTransformCachingTest 4/4 PASSED: "a second consecutive build does not re-run the transform" (warm), "touching an unrelated source file does not re-run the transform", "a dependency jar content-hash change re-runs the transform for that jar", "a Scala-version parameter change re-runs the transform".
- Also green on the PR's own test-gradle-plugin job.

sbt (real launcher):
- SbtPluginCacheNoOpTest "a second consecutive real sbt invocation reuses the cached derived jar and never re-derives" PASSED (run 1 cold derives, run 2 is a separate sbt invocation = warm from a second process, derives 0, run 3 with wiped cache re-derives; those assertions are the test's own).
- SbtPluginArrowValidation / ArrowSecondModule / HostileNeighbor / Purity / Substitution PASSED; SpikeHarnessSmokeTest 4/4 PASSED.

Mill (real launcher, `mill --no-daemon`):
- MillPluginCacheNoOpTest "a second consecutive real Mill build reuses the cached derived jar and never re-derives" PASSED, same three-run shape.
- MillPluginArrowValidation / ArrowSecondModule / HostileNeighbor / Purity / Substitution PASSED.

Not done: counting `Kettle: derived` banners vs processes (that was batch-specific; batching was rejected, one process per jar is the shipped behaviour). Derived-output digest comparison against a pre-change build was not needed: no derivation code changed in this branch (tests only).

## Task 3: race proof (local, passes)
- `:kettle-consumer-support:test --tests '*DerivedJarCacheTest*'` BUILD SUCCESSFUL, XML tests=10 failures=0 (new: 8 concurrent stores of one 2 MB payload, 4 polling readers, 0 partial reads, final bytes equal, 0 `.kettle-derived-*` leftovers).
- `:kettle-consumer:test --tests '*ConcurrentSameJarDerivationTest*'` BUILD SUCCESSFUL, tests=1 failures=0 (two simultaneous derivations of the dataEnumSealedFixture jar: byte-identical jars, equal skipped/diagnostics/unsupported, equal relative patched lists). First draft failed because it compared absolute work-dir paths in the report (test bug, fixed; not a product defect).
- Result: proof-only. DerivedJarCache.store is atomic; no production change.

## Gates
- `:kettle-consumer:detektTest` and `:kettle-consumer-support:detektTest` BUILD SUCCESSFUL.
- ktlint has no per-module task here; root `./gradlew ktlintCheck` BUILD SUCCESSFUL (after fixing two wrapping findings in the new tests).
- ci.yml "Assert no Kotlin or Scala 3 version literal..." snippet run verbatim: exit 0.
- Leak scan over `git diff origin/main`, `git log origin/main..` bodies and the PR body: no hits.
- PR #238 CI: build, lint, detekt, test-gradle-plugin, resolve matrix pass; test-rest and showcase: see SUMMARY.
