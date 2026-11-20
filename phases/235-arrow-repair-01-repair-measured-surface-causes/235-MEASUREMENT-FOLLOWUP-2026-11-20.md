# Measurement follow-up: build-tool lanes and the totals difference

Ref measured: origin/main 72fccf2015d23976a5f2a9519f7f650245d4e65a (2026-11-20).

## 1. Build-tool lanes

Cause of the failures. The script ran the lane with `env -u KETTLE_MAVEN_MIRROR_URL` because the Mill test downloads
`com.lihaoyi:mill-dist:1.0.6` (`mill-dist-1.0.6-mill.sh`) with `java.net.http.HttpClient` that does not follow redirects, and the
default JetBrains mirror answers 307 (verified with curl: 307 to artifacts-caching-proxy.aws.intellij.net). Going straight to Maven
Central (repo1.maven.org) answers HTTP 429 (verified with curl), so Gradle sample, sbt and Mill all failed.

Why mill showed `launcher-missing`: the launcher download (MillPluginFixture.millLauncher) got a non-200 / redirect or 429 and the
recorder maps an unbootstrappable launcher to `launcher-missing`. The homebrew mill is 0.12.5 and is never used as a fallback.

Fix (gsd-dashboard/measure-arrow.sh, backup measure-arrow.sh.bak2): the lane now exports
`KETTLE_MAVEN_MIRROR_URL=https://maven-central.storage-download.googleapis.com/maven2` (override with `KETTLE_BT_MIRROR_URL`), which serves
the artifacts directly (curl: 200, no redirect) and is already used by examples/coroutines-showcase/build.sbt. It also exports
`KETTLE_MAVEN_MIRROR_INIT_SCRIPT` (the init script of the worktree, as CI does) so nested TestKit builds resolve through the mirror, and
wraps the invocation in at most 3 attempts with 60s/120s/180s backoff when the log shows an HTTP 429. The `env -u` is gone.

No install was needed: the launcher is downloaded into `<worktree>/kettle-gradle-plugin/build/kettle-mill-launcher/mill`, inside the
throwaway worktree. Homebrew sbt and mill 0.12.5 are only passed as the pinned external launchers.

Proof run (one leg, Scala 3.10.1, own worktree, `-PscalaTestVersion=3.10.1`, BUILD SUCCESSFUL in 5m 9s, first attempt, no 429):

| Tool | arrow-core 2.3.0 | arrow-fx-coroutines 2.3.0 |
|------|------------------|---------------------------|
| gradle | ok | ok |
| sbt | ok | ok |
| mill (mill-dist 1.0.6) | ok | ok |

## 2. Totals difference

Previous JSON: arrow-failures.json.before-smoke (origin/main 380414222, 2026-11-19), identical lane numbers in arrow-failures.run1-206.json.bak1
(f68dc6b30). New JSON: p235-09/leg-3.10.1.json (72fccf201).

- Lanes added: none. Lanes removed: none (39 lanes both).
- Of the 26 consumer lanes measured in both, none changed emitted or refused.
- Changed lanes (only these):
  - consumer-arrow-optics-compiler-plugin: unmeasured (exempt, "excluded: compiler-plugin") -> measured 24 emitted / 0 refused
  - consumer-arrow-optics-ksp-plugin: unmeasured (exempt, "excluded: ksp-plugin") -> measured 15 emitted / 1 refused
  - build-tool-mill-arrow-core and -fx-coroutines: only the `measured` flag (True -> False, launcher-missing), no emitted/refused.
- Cause: PR commit 8a9fc776f (2026-11-19, "measure the optics plugin jars") changed kettle-testkit/arrow-census-modules.txt from
  `excluded:compiler-plugin|ksp-plugin` to `informational:...`. It is in 72fccf201 and not in 380414222. The JSON now carries
  `informational: true` on those two lanes and drops them from `exempt`.

Arithmetic: 239 + 24 + 15 = 278 emitted and 122 + 0 + 1 = 123 refused. So 278 / 123 equals the old consumer total plus the two
informational jars (28 measured lanes = 26 + 2; the 31 counts all `consumer-*` ids including the three exempt bom/catalog/compose lanes).
All lines: 278 + 39 = 317 emitted, 123 + 50 = 173 refused (plugin-source unchanged 39 / 50). The old 278 / 172 all-lines figure was
239 + 39 / 122 + 50.

Conclusion: a counting change, not new modules measured (the two jars were already census rows, just excluded) and not engine movement
(every lane present in both has identical emitted/refused). The headline consumer figure by the dashboard rule (server.py skips lanes
with `informational`) is still 239 / 122 over 26 lanes, all lines 278 / 172, informational 39 / 1. The 278 / 123 and 317 / 173 in
235-RE-MEASUREMENT-2026-11-20.md come from summing every measured consumer-* lane, informational ones included (p235-09/sum.py does not
filter `informational`), so that table should either exclude the two lanes or label the columns "including informational jars".
