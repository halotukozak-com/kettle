# Phase 35 — Gate Evidence

Closing gate document for Phase 35 (Scala 3.9 LTS Matrix Bump), the final phase of v1.4 Engine
Hardening. Five `## Verdict: PASS` sections, one per ROADMAP Phase 35 success criterion, each quoting
real committed evidence — not merely asserting the outcome.

---

## SC1 — version knobs + written tasty-core decision

> `kettleScalaLatestVersion` is `3.9.x` (the newest stable 3.9 patch at phase time); `kettleScalaLtsVersion`
> is still `3.3.8`; a written note records whether `tasty-core` needed bumping and why.

**Real `gradle.properties` (unedited beyond these two lines):**
```
kettleScalaLtsVersion=3.3.8
kettleScalaLatestVersion=3.9.0
```
`kettleScalaLtsVersion` is byte-unchanged.

**Real `./gradlew :kettle-testkit:dependencies` resolution proof** (`evidence/35-01-version-resolution-scala-3.9.0.txt`):
```
$ ./gradlew :kettle-testkit:dependencies --configuration scalaOracle | grep 'scala3-compiler_3:3.9.0'
+--- org.scala-lang:scala3-compiler_3:3.9.0

$ ./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.3.8 | grep 'scala3-compiler_3:3.3.8'
+--- org.scala-lang:scala3-compiler_3:3.3.8
```
CI's own VERSCFG-03 hardcode-guard and matrix-generation step reproduced locally verbatim:
`OFFENDERS=[]`, `scala3-versions=["3.3.8","3.9.0"]`.

**`## Decision: tasty-core is NOT bumped`** (`evidence/35-01-tasty-core-decision.txt`, quoted verbatim):
> `org.scala-lang:tasty-core_3:3.9.0` DOES exist on Maven Central — confirmed above against the real
> `maven-metadata.xml` (`<version>3.9.0</version>` present), not a search index. This is a deliberate
> decision not to adopt, not an availability constraint.
>
> TASTY minor stamped by Scala 3.9.0: 28.9-0 (Major 28, Minor 9, Experimental 0 — per 35-RESEARCH.md,
> sourced from `scala/scala3` tag `3.9.0`'s own `tasty/src/dotty/tools/tasty/TastyFormat.scala`).
>
> Kettle emits TASTY 28.3-0 (`TastyVersionTarget.kt`), the 3.3.8 LTS-floor version... `kettle-tasty-emitter`'s
> production code consumes only tasty-core's buffer/tag/hash PRIMITIVES, not any version-specific
> reader/writer API surface. TASTY's own documented compatibility contract is minor-version-monotonic
> readability: values and meanings of tags already defined at 28.3-0 remain stable and readable by every
> later minor. Scala 3.9.0 stamps 28.9-0; nothing Kettle writes (28.3-0) needs a tag introduced after 28.3.

**Real Maven Central check** (same evidence file): `curl -s .../scala3-compiler_3/maven-metadata.xml` and
`.../tasty-core_3/maven-metadata.xml`, both fetched live, `<version>3.9.0</version>` confirmed present in
each.

## Verdict: PASS

---

## SC2 — full suite green on both new legs, zero new failures

> The full engine test suite passes on BOTH new matrix legs (`3.3.8` + `3.9.x`), run strictly
> sequentially, with zero new failures vs. the Phase 30-34 baseline — real `./gradlew` execution.

**Default leg (3.9.0)** (`evidence/35-06-gate-scala-3.9.0.txt`):
```
./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test \
  :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test \
  :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks

BUILD SUCCESSFUL in 8m 56s
TOTAL: 224 classes / 1614 tests / 0 failures / 0 errors / 0 skipped
UNATTRIBUTED DELTAS: 0
```

**LTS leg (3.3.8, run strictly after)** (`evidence/35-06-gate-scala-3.3.8.txt`):
```
./gradlew ... -PscalaTestVersion=3.3.8 --rerun-tasks

BUILD SUCCESSFUL in 8m 45s
TOTAL: 224 classes / 1614 tests / 0 failures / 0 errors / 3 skipped
```
The 3 skips are all `dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest` (confirmed by real
`grep -rlo 'skipped="[1-9]'` against the JUnit XML), the same pre-existing SIP-54 skip reason every
prior v1.4 phase recorded.

**Count comparison against Phase 34.1's closing baseline** (`34.1-GATE-EVIDENCE.md` § SC5):

| | Default leg | LTS leg | Gradle-plugin subset |
|---|---|---|---|
| Phase 34.1 baseline | 224c/1614t/0f | 224c/1614t/0f/3-skip | 10c/30t/0f |
| Phase 35 (new matrix) | 224c/1614t/0f | 224c/1614t/0f/3-skip | 10c/30t/0f |
| Delta | +0c/+0t | +0c/+0t | +0c/+0t |

**Gradle-plugin transform regression subset** (default leg, same evidence file): `10 classes / 30 tests
/ 0 failures`, exact match.

**Guard sites covered by this gate:** the four `kettle-tasty-emitter/src/test` guard sites (35-02: 3
research-catalogued + 3 planning-found in `TastyGroundTruthTest.kt`, one file `TastyDump.kt` rewritten,
6 total sites) and the three `kettle-testkit/src/test` guard sites (35-03: `ScalaOracleSmokeTest`,
`ConsumerJarOracleSmokeTest`, `ConsumerJarProofTest`'s two divergence blocks) are all exercised by
this full-blanket gate, not by a separate targeted `--tests` run — the gate command above runs every
module's complete test class set.

## Verdict: PASS

---

## SC3 — rung-3 real-library proof on 3.9.0

> Kettle's emitted TASTY (28.3-0) is confirmed still loaded without error by real scalac 3.9.x — a real
> derive → real 3.9 `scalac` compile → real JVM execution of at least one derived-jar consumer.

**Rung ladder** (`evidence/35-05-arrow-rung3-scala-3.9.0.txt`, quoted verbatim):
```
RUNG 1 (real Kettle derivation of a real Kotlin jar): PASS -- Step 2 BUILD SUCCESSFUL, real kotlinc +
  the real Kettle compiler plugin produced arrow-showcase-kotlin-lib.jar (carrying .class + .tasty),
  published to ~/.ivy2/local.
RUNG 2 (real scalac 3.9.0 compiled the Scala consumer against it): PASS -- "Compiled project (Scala
  3.9.0, JVM (21))"; the real scala3-compiler_3-3.9.0.jar artifact confirmed above.
RUNG 3 (real JVM executed the result): PASS -- the full stdout above, matching every expected marker
  verbatim ..., ending in "Done."
```

**Compiler version proof** (same file):
```
$ grep -o '"[^"]*scala3-compiler_3[^"]*"' .../.bloop/scala-consumer_088de9e3c3-16fd5e2c3e.json | grep "3.9.0"
"/Users/.../Coursier/v1/.../scala3-compiler_3/3.9.0/scala3-compiler_3-3.9.0.jar"
```

**Two real program-output markers** (same file):
```
=== scala.deriving.Mirror -- typeclass derivation over Kettle-emitted types ===
Point is a Mirror.Product, element labels = (x,y)

=== Real vendored Arrow, with native Scala 3 fidelity ===
  parsePositive(42) = Right(42)
```

**Zero example files edited:** `git status --porcelain examples/` returned nothing for this task, and
`examples/arrow-showcase/scala-consumer/Main.scala`'s `//> using scala 3.3.8` directive is untouched —
the `--scala 3.9.0` CLI flag overrides it, exactly mirroring CI's own already-wired
`scala-cli run ... --scala ${{ matrix.scala3-version }}` step (`35-RESEARCH.md` Pitfall 3: using
`examples/consumer-showcase` instead, which hardcodes its Scala version with no override path, is the
named anti-pattern — Arrow was used instead, correctly).

## Verdict: PASS

---

## SC4 — docs updated, next-LTS wording reconciled

> `docs/version-configuration.md` / `docs/tasty-version-target.md` / any `3.8.4`-naming doc is updated;
> "next LTS" wording is reconciled with 3.9 now being that LTS.

**`docs/version-configuration.md`** (real post-edit line): "Scala 3.9.0 shipped on 2026-09-03 and is now
the CURRENT Scala 3 LTS line" — the "next LTS" claim replaced with a dated fact, not deleted.

**`docs/tasty-version-target.md`** (real post-edit line): "Measured, not assumed: a 28.3-0 file produced
by Kettle compiles clean under `-Werror` with both scalac 3.3.8 and scalac 3.9.0."

**`README.md`'s pinned-versions table** (real current content):
```
| Scala 3 — LTS floor | 3.3.8 |
| Scala 3 — latest    | 3.9.0 |
| tasty-core          | 3.8.4 |
```
"though `Scala 3 — latest` moved to `3.9.0` in Phase 35 — the two rows are independent pins, not a
typo." — the `Scala 3 — latest` row moved, the `tasty-core` row deliberately did not.

**Repo-wide sweep result** (35-04-SUMMARY.md, re-verified):
```
$ grep -rn '3\.8\.4' README.md docs/*.md | grep -vi 'tasty-core\|tastyCore'
(empty)
```
Zero surviving bare `3.8.4` literal outside a tasty-core/tastyCore production-pin line.

## Verdict: PASS

---

## SC5 — residuals routed forward

> Any residual that only reproduces on 3.9 is documented and routed — to a v1.5 candidate if not
> trivially in scope — not silently accepted or silently blocking.

**ROADMAP's own SC5 wording was stale**, citing the pre-existing `Handshake` `APPLIEDtpt`/162
`MatchError` as its example. `Handshake` is **FIXED** (v1.4 Phase 34.1, A1FIX-01) —
`34.1-GATE-EVIDENCE.md` § SC2: "real derive → real scalac → real JVM execution, all three rungs
GREEN." Task 3 of this plan corrects ROADMAP's SC5 text accordingly, replacing the parenthetical
example with the still-open subject below.

**Sorter's cyclic-reference gap** (`unsupported-construct-triage.md` § A9, pinned by
`A1ClassLevelFBoundShapeAcceptanceTest`, re-run as part of 35-02's own sweep — see
`evidence/35-02-measured-3.9.0-divergences.txt`) is SC5's live substitute — real 3.9.0
re-measurement:
```
-- [E046] Cyclic Error: .../UseSorter.scala:8:46
   |                               Cyclic reference involving type T
java.lang.AssertionError: assertion failed: Cyclic reference while unpickling definition at address 9 ...
```
IDENTICAL to the prior 3.8.4 measurement, zero diagnostic-wording drift.

**Wildcard's JVM-execution defect** (§ A8) real 3.9.0 reading, from `Http4kConsumerProofTest`
(re-run as part of 35-03's own sweep — see `evidence/35-03-measured-3.9.0-divergences.txt`):
`MARKER: Wildcard JVM execution -> OK: org.http4k.core.Wildcard$@453ff774` — the same
stale-default-toString shape, no new divergence.

**`okio.ByteString`'s A1 status**: explicitly **UNMEASURED**, deliberately left so — measuring it
requires deriving a real `okio-jvm` jar and probing it, outside this phase's own version-matrix-bump
scope.

**The closing statement, quoted verbatim from both `unsupported-construct-triage.md` and
`post-v1.4-candidates.md`:**
> Phase 35 found 0 residual(s) that reproduce only on Scala 3.9.0.

## Verdict: PASS

---

## Frozen boundary

Full detail in `evidence/35-06-frozen-boundary.txt`. Summary: **ZERO Kettle engine `src/main` files
changed repository-wide across the whole phase** — all ten Kettle modules' `src/main` trees are
byte-unchanged, stricter than Phase 34.1's own "exactly one" result. The unscoped `*/src/main/*` glob
catches `examples/consumer-showcase/src/main/scala/{Describe,Main}.scala` — the user's own separate,
already-committed pair-programming work this session (a `Describe` type-class refactor, unrelated to
this phase's own scope), excluded per the exact precedent Phase 34.1's own frozen-boundary check
established for the same example project.

`.github/workflows/ci.yml` was touched (35-01/35-02's VERSCFG-03 exemption-list extension for
`tastyQuery`) — explicitly authorized by ROADMAP's own "Unfrozen this phase: ... CI matrix config"
clause, a comment-and-exemption-list-only change with zero CI workflow logic altered.

Every other non-`.planning/` file this phase changed is accounted for: `gradle.properties` /
`gradle/libs.versions.toml` (SC1), the five docs (SC4), the four `kettle-tasty-emitter/src/test` files
(35-02) and three `kettle-testkit/src/test` files (35-03). No file outside this set changed. No
STOP-AND-REPORT triggered.

---

## Residuals routed forward

Every still-open v1.5 residual reachable this phase carries a dated Scala 3.9.0 reading (full detail:
`.planning/research/unsupported-construct-triage.md`, `.planning/research/post-v1.4-candidates.md`):

- **A6** (Lens `owner = null`) — emission-side, compiler-version-insensitive by construction, N/A.
- **A7** (`FBOUNDED_METHOD_TYPE_PARAMETER`) — emission-side, compiler-version-insensitive by
  construction, N/A.
- **A8** (Wildcard JVM-execution) — IDENTICAL to 3.8.4.
- **A9** (Sorter cyclic-reference) — IDENTICAL to 3.8.4, zero wording drift. SC5's substitute residual.
- **A10** (AppliedIntRepo `NoSuchMethodError`) — IDENTICAL to 3.8.4.
- **`okio.ByteString`'s A1 status** — UNMEASURED, deliberately, unchanged.

**No NEW (sixth-plus) v1.4 engine gap was found this phase.** Every measurement either confirmed
IDENTICAL behaviour to the prior 3.8.4 baseline or was the expected, intentional consequence of the
matrix bump itself (the TASTY minor stamp, 8 → 9). Zero genuinely 3.9-only residuals exist.

---

## Milestone

SCALA39-01 and SCALA39-02 are v1.4 Engine Hardening's last two outstanding requirements. This plan
(35-06) ticks both Validated in `.planning/REQUIREMENTS.md`. With this gate green, **v1.4 Engine
Hardening reaches 15/15 requirements Validated** across all seven phases (30, 31, 32, 33, 34, 34.1, 35).
