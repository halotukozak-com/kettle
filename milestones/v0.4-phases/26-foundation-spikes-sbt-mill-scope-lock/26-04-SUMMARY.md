# 26-04 Summary — Shadow-Maven-Repo Probe + Mill-Line Decision

**Plan:** 26-04 (Wave 4 of Phase 26, Foundation Spikes: sbt/Mill Scope-Lock)
**Status:** Complete — 3/3 tasks
**Duration:** ~66 min execution + a 20m35s full-suite verification run interrupted mid-flight by a weekly
rate limit, completed unattended and confirmed green on resume (see Recovery below).

## Task-by-task result

**Task 1 (FC-2.1 + FC-2.2 — clean-cache shadow resolution + checksum-mismatch variant): PASS.**
`ShadowMavenRepoProbeTest` built two provably byte-divergent `com.example:foo:1.0` marker jars
(`sha256(original) != sha256(shadow)`, asserted first) and published each to its own `file://` repo.
- **FC-2.1 (clean cache, both repos `MATCHING`):** with the shadow repo prepended, a cold-cache sbt resolve
  picked the **SHADOW** bytes. `FC-2.1 winner: SHADOW`. Resolver order (shadow, then original, then
  `Resolver.mavenCentral` appended last so the scratch project's own `scala3-library_3` can still resolve —
  `foo:1.0` is not on Central, so shadow-vs-original ordering stays the sole determinant) genuinely governs
  which coordinate wins on a cold cache.
- **FC-2.2 (shadow jar carrying the ORIGINAL's published `.sha1`, cold cache):** coursier verified the
  shadow's bytes against its own published (deliberately mismatched) checksum and refused.
  `FC-2.2 outcome: CHECKSUM-HARD-FAIL (exit=1)`.
- Deviation: `writeShadowRepoProbe` needed `Resolver.mavenCentral` appended after the two `file://` repos —
  forced by a real `"Error downloading org.scala-lang:scala3-library_3 ... Not found"` sbt
  `ResolveException` (the scratch project's own Scala 3 toolchain has to resolve from somewhere).

**Task 2 (FC-2.3 — warm-cache variant): PASS.** A third `@Test` resolved `com.example:foo:1.0` from the
original repo ONLY into a coursier cache (phase 1, `hashBefore == sha256(originalJar)`, confirming a
genuine warm-up), then re-resolved the SAME project dir against the SAME cache with the shadow now
prepended (phase 2). The resolved hash **never changed**: `FC-2.3 outcome: ORIGINAL-STILL-WINS-WARM`.
Coursier's eager per-coordinate caching silently ignores a newly-added prepended repo once the coordinate
is already cached (26-RESEARCH PITFALLS #4, now measured directly).

**Task 3 (Mill-line decision + real `runClasspath` override): PASS.** Used Context7
(`/websites/mill-build_mill`) before writing the build file, per the plan's requirement.
- **Chosen line: Mill 1.0.6.** `MILL LINE FOR PHASE 28 = 1.0.6`. Reason (measured): STACK/ARCHITECTURE are
  1.x-shaped, and the `repositoriesTask`/`Task {}`+`PathRef(Task.dest)` override idiom compiled and ran
  UNMODIFIED from `MillScratchProject`'s 1.x template on a real bootstrapped 1.0.6 — no fallback to the
  installed 0.12.5 was needed, so the `0.12 → 1.x` authoring delta table is N/A this plan.
- `mill show probe.runClasspath` emitted a non-empty, well-formed JSON array; the derived `foo-1.0` entry's
  `PathRef` points into `runClasspath.dest` (PITFALLS #7 — the override's own task dest, not the coursier
  cache). `probe.compile` succeeded with the override in place. No-daemon flag used: `--no-daemon`.
- **Two real bootstrap corrections, both recorded:**
  1. The Homebrew-installed `/opt/homebrew/bin/mill` (0.12.5) does **not** self-bootstrap other pinned
     versions — it warns `"Mill version 0.12.5 is different than configured for this directory!"` and keeps
     running 0.12.5 (where `mvn"..."` doesn't exist). The genuine self-bootstrapping launcher is
     `com.lihaoyi:mill-dist:1.0.6` (`mill-dist-1.0.6-mill.sh`), fetched from Maven Central by the probe
     itself.
  2. `.mill-version` had to be pinned to `1.0.6-jvm`, not bare `1.0.6` — the default native-image launcher
     (`mac-amd64`) aborts under Rosetta on this Apple-Silicon machine's x86_64 test JVM
     (`"does not support ... CPU features ... [CX8, CMOV, ... AVX2 ...]"`). The `-jvm` suffix selects Mill's
     plain-JVM distribution (same Mill, same API).
- Deferred-to-Phase-28 isolation question recorded verbatim in the evidence file, per the plan.

## Recovery note (rate-limit interruption)

The executing agent hit a weekly API rate limit mid-Task-3-verification, after all three tasks' code and
evidence were already committed (`412e9c5`, `f19cd58`, `206694d`). Its last in-flight action was the plan's
mandatory `./gradlew :kettle-gradle-plugin:test` full-suite verification run (started 11:59:13, backed by
Gradle daemon PID 70172). Recovery: confirmed via the daemon's own log that the build was genuinely still
progressing (not hung — log mtime tracked wall-clock time), so no kill was needed. Watched the daemon to
completion: `BUILD SUCCESSFUL in 20m 35s`, all `dev.kettle.gradle.spike.*` tests green including
`ShadowMavenRepoProbeTest` (3/3) and `MillClasspathOverrideProbeTest` (1/1), zero failures anywhere after
the run converged. The full-suite re-run regenerated the four `26-04-*` evidence files with fresh
(non-deterministic download-progress-line ordering and timestamp) content — substantively identical
outcomes (`FC-2.1 winner: SHADOW`, `FC-2.2 outcome: CHECKSUM-HARD-FAIL (exit=1)`,
`FC-2.3 outcome: ORIGINAL-STILL-WINS-WARM`, `MILL LINE FOR PHASE 28 = 1.0.6`), committed as part of this
closing plan.

## GO / NO-GO verdict for 26-05 §3 (shadow-Maven-repo idea)

**NO-GO**, with the SPECIFIC measured blocker: **coursier's per-coordinate stickiness once resolved.**
- A shadow repo genuinely CAN win on a truly cold cache with self-consistent (matching) checksums (FC-2.1) —
  the substitution mechanism itself is not structurally blocked by resolver ordering.
- But real consumer builds are essentially never cold on repeat builds: once a coordinate is cached,
  coursier ignores a newly-prepended shadow repo entirely (FC-2.3) — the exact scenario every actual
  developer workflow (a second build, a CI cache restore, an IDE re-import) hits.
- And a shadow jar cannot even carry the original's checksum to appear "the same coordinate, refreshed" —
  coursier hard-fails on the mismatch (FC-2.2), so there is no way to make a byte-different derived jar look
  like a benign re-publish of the same GAV.
- **Conclusion: Phases 27 and 28 each need their own classpath-task/target override** (as already assumed
  by 26-02's `config("kettle-tool").hide` pattern for sbt and 26-04 Task 3's `runClasspath` override for
  Mill) — the shadow-repo idea cannot replace that mechanism for either tool.

## Recorded for 26-05

- FC-2.1/2.2/2.3 outcome lines (above) with both source SHA-256s each, resolver lists, and full sbt output
  committed under `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-fc2{1,2,3}-*.txt`.
- Mill-line decision, reason, no-daemon flag, `PathRef` dest segment, and the deferred Phase-28 isolation
  question committed under `evidence/26-04-mill-line-decision.txt` — this file also holds the working
  `build.mill` text Phase 28 starts from (embedded in `MillScratchProject.writeRunClasspathOverride`).
- Every `writeShadowRepoProbe`/`writeRunClasspathOverride` correction and its triggering error, transcribed
  above and in commits `412e9c5`/`f19cd58`/`206694d`.
- Frozen boundary confirmed byte-unchanged (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-support` `src/main`, plus
  `kettle-gradle-plugin/src/main`) after every task and at plan close. `.planning/REQUIREMENTS.md` untouched
  throughout (this plan carries `requirements: []`).

## Commits

- `412e9c5` — test(26-04): FC-2.1 + FC-2.2 — clean-cache shadow resolution and checksum-mismatch variant
- `f19cd58` — test(26-04): FC-2.3 — warm-cache shadow-repo variant
- `206694d` — test(26-04): Task 3 — Mill line decision + real runClasspath override
- (this commit) — docs(26-04): complete plan (SUMMARY.md, refreshed evidence from the completed full-suite
  verification run, STATE.md/ROADMAP.md hand-edited, no `gsd-tools` state mutation)

**Next:** 26-05 (closing plan) — write `26-SPIKE-VERDICT.md` §1-4, run the phase gate, tick TSPIKE-01/
TSPIKE-02 in `.planning/REQUIREMENTS.md`.
