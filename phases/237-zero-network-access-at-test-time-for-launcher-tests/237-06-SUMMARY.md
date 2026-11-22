---
phase: 237-zero-network-access-at-test-time-for-launcher-tests
plan: 06
requirements-completed: []
---

# Phase 237 Plan 06: Network-blocked launcher gate Summary

PR: https://github.com/halotukozak-com/kettle/pull/272 (branch ci/launcher-suites-network-block, head 01fa3b66e). Not merged.

## Measured (macOS, sandbox-exec, seeds from manifests, isolated homes)
- RED (no seed, blocked): ScalaCliExportSbtTest fails, `Operation not permitted ... sbt-1.10.7.pom`. GREEN (seed): passes, self-check lines printed.
- Phase-one gap: with only testClasses + publish tasks, the offline test task failed on testRuntimeClasspath (junit-platform-launcher, kotest, ...). Fixed by resolveTestInputs (inputs.files over the test runtime classpath and the probe configurations). First attempt used tasks.test.map{classpath}, which pulled the test task into phase one (ran tests); replaced with sourceSets.test.runtimeClasspath.
- Whole launcher selection blocked: 27 passed, 2 failed.
  - ScalaCliExportMillTest: scala-cli itself downloads github.com/com-lihaoyi/mill/raw/1.1.7/{mill,mill.bat}; cannot be redirected -> single named exception, own networked step, -PexcludeTests in the blocked step.
  - ScalaCliDerivedJarProbeTest variant B: "Error getting Bloop class path" after 10 min; local scala-cli 1.16.0 vs seed pinned for 1.19.0 -> UNMEASURED (not claimed clean).
- -PexcludeTests exercised only on a one-class run.

## Not measured
Linux unshare mechanism (CI of the PR is the evidence); Kotlin/Native probe; test-gradle-plugin offline (left ungated); full selection rerun after the exception was added.

## scala_legs.py / arrow_modules.py
scala_legs.py: matrix job (ci.yml) and scala-nightly.yml resolve; setup, outside test jobs; contains `time.sleep(2 * (attempt + 1))` retry loop in fetch (line ~138): reported, NOT removed (outside this plan's files). arrow_modules.py: referenced by no workflow or build task, only its own test.

## Update: Linux result
Runner probe (temporary CI step, removed): unprivileged_userns_clone=1, max_user_namespaces=117755, apparmor_restrict_unprivileged_userns=1; `unshare -rn` FAILS (uid_map write not permitted), `unshare -n` FAILS, `sudo -n unshare -n` WORKS, bwrap and docker missing. Mechanism switched to `sudo -n unshare -n` + `ip link set lo up` as root + `setpriv` back to the caller with the original environment (macOS path unchanged). Head 334e6b7c7: helper tests (incl. real Linux mechanism) pass; test-launchers (Scala 3.9.0) job passed with `network block is effective` / `loopback ok` in its log; detekt, lint, build, test-rest, test-plugin, test-gradle-plugin, showcase, plugin on Kotlin 1.9 and 2.0 passed; Kotlin 2.1-2.4 jobs were still queued/pending when last read (not part of the gate).
macOS full launcher selection rerun with -PexcludeTests=ScalaCliExportMillTest: 27 passed, 1 failed (ScalaCliDerivedJarProbeTest variant B, Bloop class path, local scala-cli 1.16 vs pin 1.19: UNMEASURED).
