# Phase 113: CI + Docs Wrap-Up - Research

**Researched:** 2026-11-04
**Domain:** Gradle task-graph wiring + GitHub Actions CI gates + Markdown documentation accuracy (Kotlin version-matrix project, no new runtime/language work)
**Confidence:** HIGH

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| KTMATRIX-06 | CI's existing grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside `gradle.properties`" and "the compatibility table lists every tested version") pass for all six Kotlin lines (1.9.25/2.0.21/2.1.21/2.2.21/2.3.21/2.4.21) plus the current line, and `testAllKotlinLines` runs all six line suites together | Exact current gate text and literal lists read from `.github/workflows/ci.yml`; exact current `testAllKotlinLines` wiring read from `kettle-compiler-plugin/build.gradle.kts`. See "Architecture Patterns" and "Code Examples" below. |
| KTMATRIX-07 | `docs/COMPATIBILITY.md`'s table reflects real, measured pass/exclude counts for all four new/frozen lines (never estimated), in the same format as the existing 1.9.25/2.0.21/current-line rows | Every one of the four lines' run/excluded counts is already measured and recorded in Phase 110/111/112 evidence files, re-derived here into the doc's own "N run, M excluded (breakdown), K files not compiled" format. See "Don't Hand-Roll" / "Code Examples" below — this phase computes nothing new, it transcribes. |
| KTMATRIX-09 | The current-line kctfork/Kotlin version skew is measured (confirm the actual resolved test classpath) and disclosed in `docs/COMPATIBILITY.md` as a known, out-of-scope gap | Freshly re-run in this research session: `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` shows `kotlin-compiler:2.5.0-Beta2` and, under `dev.zacsweers.kctfork:core:0.14.0`, an unforced `kotlin-compiler-embeddable:2.4.20` — both coexisting on the same classpath because Gradle does not unify two differently-named artifacts. Exact evidence quoted in "Code Examples". |
</phase_requirements>

## Summary

This phase is genuinely close to mechanical, as the roadmap entry predicts — but it is **wider than the four
bullet points in each deferred-items.md hand-off suggest**. Three concrete, already-measured gaps need wiring/
doc work, plus one real (not hypothetical) CI-architecture gap this research surfaced that the deferred-items
files don't call out explicitly: **CI's own "Build and test" step still only invokes `testKt19`/`testKt20`**,
not all six lines, even though this milestone's own `REQUIREMENTS.md` "Out of Scope" table already describes
the target architecture as "one `build` job per Scala 3 version already covers every Kotlin line via
`--continue` across all `testKtNN` tasks" — a sentence that is not yet true of the actual `ci.yml`. Bringing
CI in line with that already-decided architecture (adding `testKt21`/`testKt22`/`testKt23`/`testKt24` to the
same `./gradlew build :kettle-compiler-plugin:testKt19 ... --continue` command) is the one piece of real,
non-doc-only work this phase does, and it is itself mechanical (four more task names on an existing command),
not a new decision.

Every number this phase needs to put in `docs/COMPATIBILITY.md` is already sitting in Phase 110/111/112's own
evidence files (`evidence/testKt21-counts.txt`, `testKt22-counts.txt`, `testKt23-counts.txt`, and the
GATE-EVIDENCE/VALIDATION tables) — this research transcribes them below so the plan does not need to re-derive
or re-run anything to get the raw counts (though re-running each `testKtNN --rerun` once more immediately
before committing the docs, to catch any drift since those phases closed, is cheap and matches this project's
own "never estimated" discipline — recommended, not required, since nothing in the tree has touched those
lines since).

The KTMATRIX-09 classpath skew was **not** independently confirmed by any prior phase before this research —
Phase 109's measurement was for `testKt24`'s own forced override (`kotlin-compiler-embeddable` forced to
`2.4.21`), a different task from the default `test` task this requirement is actually about. This research ran
`./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` fresh and confirms the
gap directly: the default (current-line) test classpath carries both `kotlin-compiler:2.5.0-Beta2` (explicit
pin) and an unforced, transitively-pulled `kotlin-compiler-embeddable:2.4.20` from `kctfork:core:0.14.0` — they
coexist without conflict because Gradle never unifies two differently-named artifacts, which is exactly why this
gap is invisible to the version-literal grep gate and needed a real dependency-tree read to surface.

`docs/version-configuration.md` is independently and more deeply stale than `docs/COMPATIBILITY.md`: it still
describes only three Kotlin lines (19/20/current) and names `compatPre22`/`compatKt24` as the only compat-seam
directories, when the tree actually has six lines and five seam directories today (`compatPre22` — IR
accessors only — `compatKt19`, `compatKt20`, `compatKt24`, `compatPluginIdOverride`, `compatPluginIdDirect`).
Both Phase 112's deferred-items.md entries name this doc explicitly and scope its correction into this phase.

**Primary recommendation:** Treat this as five small, independent, mechanical edits — (1) extend
`testAllKotlinLines`'s `dependsOn`, (2) extend CI's two grep-assertion gates' version-key lists, (3) extend
CI's "Build and test" step's task list to all six lines, (4) rewrite `docs/COMPATIBILITY.md`'s table +
"Not covered" + "How CI runs the matrix" sections using the counts already measured below, (5) rewrite
`docs/version-configuration.md`'s stale "three lines / two seam directories" narrative to the real six
lines / five seam directories — and flag the two found-but-out-of-explicit-scope items (README.md's identical
staleness pattern; the current line's own stale `601`-test count) as Open Questions for the plan to decide,
rather than silently fixing or silently skipping them.

## Standard Stack

Not applicable in the usual sense — this phase touches no new library or language feature. The "stack" here is
the project's own existing Gradle/CI/docs conventions, already fully established by Phases 108-112:

| Mechanism | Already Established By | This Phase's Role |
|-----------|------------------------|---------------------|
| `registerKotlinLineTestTask(...)` parametrized Gradle helper | Phase 110 (KTMATRIX-05) | Read-only — do not edit its body or call sites |
| `kotlin-line-exclusions/kt<N>.txt` ledger format | Phase 110-112 | Read-only — cite counts, do not add entries |
| CI grep-assertion gate pattern (`grep -rnF` version literals / `grep -qF` doc mentions) | Phase 75 / `.github/workflows/ci.yml` | Extend the literal lists only |
| `docs/COMPATIBILITY.md` per-line row format | Phase 77-02, corrected Phase 108 | Replicate the format for 4 new rows |
| `printResolvedVersions` Gradle task | Root `build.gradle.kts` | Extend its `kettleKotlinMatrix` label + add 4 new version `val`s |

No installation step, no version verification against a package registry — nothing in this phase's own scope
pulls in a new dependency.

## Architecture Patterns

### Pattern 1: `testAllKotlinLines` dependency list (mechanical extension)

**What:** `kettle-compiler-plugin/build.gradle.kts` lines 408-412 today:

```kotlin
// A convenience aggregate for running the compiler-plugin suite on every Kotlin line in
// gradle.properties in one invocation. Not wired into `check` -- deliberately left to be invoked
// explicitly by CI or a developer, since running all three lines is slower than the default leg alone.
tasks.register("testAllKotlinLines") {
    group = "verification"
    description = "Runs the compiler-plugin suite on every Kotlin line in gradle.properties"
    dependsOn("test", "testKt19", "testKt20")
}
```

**When to use:** Extend `dependsOn(...)` to list all six: `"test", "testKt19", "testKt20", "testKt21",
"testKt22", "testKt23", "testKt24"`. The comment text above it ("running all three lines", "every Kotlin line
in gradle.properties") must be updated too — it already undercounts (six lines exist today, not three) even
before this fix, since Phase 110-112 added lines 21/22/23 without touching this comment (their own scope
guards forbade touching `testAllKotlinLines`, explicitly handed to this phase).

### Pattern 2: CI grep-assertion gates (mechanical list extension)

**What:** `.github/workflows/ci.yml`, two steps need their version-key lists widened from two older lines to
six:

Step "Assert no Kotlin or Scala 3 version literal is hardcoded outside gradle.properties" (lines 82-101) today
reads only `kettleKotlinLine19Version`/`kettleKotlinLine20Version` into `$KOTLIN19`/`$KOTLIN20` and greps for
those two literals (plus `$KOTLIN`/`$LTS`/`$LATEST`). It needs four more: `kettleKotlinLine21Version` through
`kettleKotlinLine24Version`, each read the same way and added to both the `for v in ...` existence check and
the `grep -rnF -e ...` offender search.

Step "Assert the compatibility table lists every tested version" (lines 104-114) today loops over
`kettleKotlinLine19Version kettleKotlinLine20Version kettleKotlinVersion kettleScalaLtsVersion
kettleScalaLatestVersion` and `grep -qF`s each value into `docs/COMPATIBILITY.md`. It needs the four new keys
added to that `for k in ...` list — this step is also the one that will start FAILING the moment the version
table below is NOT added to `docs/COMPATIBILITY.md`, so it doubles as this phase's own acceptance check for
KTMATRIX-07 (run it locally before considering the docs edit done).

**Anti-pattern to avoid:** Do not special-case the new lines with a different grep pattern or a separate step —
the existing gate's whole point (Phase 75's own rationale, quoted in the file) is one uniform mechanism for
every matrix version; four more `-e "$KOTLINnn"` clauses in the same existing `grep -rnF` call is the correct,
consistent shape, not a new step.

### Pattern 3: CI "Build and test" step task list (the one real, non-doc-only gap found by this research)

**What:** `.github/workflows/ci.yml` line 141 today:

```yaml
- name: Build and test
  run: ./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=${{ matrix.scala3-version }}
```

This is the step the roadmap's Goal statement ("every tested Kotlin line... is uniformly enforced by CI")
is actually about, and it is NOT mentioned by name in any of the three deferred-items.md hand-offs — they only
name the two grep gates, `testAllKotlinLines`, and the docs. But `REQUIREMENTS.md`'s own "Out of Scope" table
already asserts, as settled prior architecture, that "one `build` job per Scala 3 version already covers every
Kotlin line via `--continue` across all `testKtNN` tasks" — which is false of the CURRENT file (it covers only
two of six). Extending this one line to list all six `testKtNN` tasks is mechanical (four more task names,
`--continue` already present so a failure on one line doesn't block the others) and brings the file in line with
what the requirements doc already claims is true. **Flagged explicitly** since it is easy for a plan to read
only the three deferred-items.md files and miss it — none of them name this step.

**When to use:** Add `:kettle-compiler-plugin:testKt21 :kettle-compiler-plugin:testKt22
:kettle-compiler-plugin:testKt23 :kettle-compiler-plugin:testKt24` to the same command.

**Consideration, not a blocker:** this roughly triples the per-leg CI wall-clock time spent on the
compiler-plugin test tasks (six full suites instead of two, each one spinning up a full in-process `kotlinc`
per kctfork's own cost model noted in `configureKettlePluginTest`'s `maxHeapSize = "4g"` comment). The existing
`Stagger Scala legs` / `concurrency` / single-Gradle-invocation mitigations documented in
`docs/version-configuration.md`'s "CI layout and Maven Central rate limits" section already apply unchanged
(nothing about them is line-count-specific), so no new mitigation is needed — just note the time increase is
expected, not a regression to chase.

### Pattern 4: `printResolvedVersions`'s `kettleKotlinMatrix` label

**What:** Root `build.gradle.kts` lines 113-119 declare only two older-line `val`s
(`kettleKotlinLine19Version`/`kettleKotlinLine20Version`); line 207 prints
`kettleKotlinMatrix=$kotlinLine19,$kotlinLine20,$kotlinCurrentConfigured` — a freshly-run
`./gradlew -q printResolvedVersions` in this research session confirms the current literal output:

```
kettleKotlinMatrix=1.9.25,2.0.21,2.5.0-Beta2
```

**When to use:** Add four more `val`s (`kettleKotlinLine21Version` through `kettleKotlinLine24Version`, same
`findTypedProperty<String>(...) ?: error(...)` shape as the existing two) and extend the `println` line to
`kettleKotlinMatrix=$kotlinLine19,$kotlinLine20,$kotlinLine21,$kotlinLine22,$kotlinLine23,$kotlinLine24,$kotlinCurrentConfigured`.
`docs/version-configuration.md`'s own worked example of this command's output (currently showing the stale
3-line matrix) must be updated to match in the same edit — it is literally this project's documented example
of what the command prints.

### Anti-Patterns to Avoid
- **Re-deriving counts by hand from ledger entry counts:** ledger *entries* (e.g., kt22.txt's "8 OTHER"
  lines) do not equal the actual JUnit testcase count they exclude (those 8 entries ledger 33 testcases, per
  Phase 111's own `evidence/testKt22-counts.txt`) — always cite the already-measured `run`/`excluded` totals
  from the phase evidence files (quoted below), never recompute from `wc -l` on the ledger file.
- **Treating "mechanical" as "no verification needed":** the "Assert the compatibility table lists every
  tested version" CI step is a real, automatable check for KTMATRIX-07 — run it locally (or the equivalent
  `grep -qF` one-liners) before calling the docs edit done, not just by eye.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Getting exact run/excluded counts for 2.1.x-2.4.x | A fresh re-derivation from ledger files or a mental count | The already-measured numbers in Phase 110/111/112's own `evidence/testKt2N-counts.txt` and GATE-EVIDENCE/VALIDATION files (transcribed below) | They were produced by real, fresh `--rerun` Gradle executions with cross-checks (`first_run_total - excluded = run`); re-deriving by hand risks a transcription or category-counting error the original measurement already avoided |
| Confirming the kctfork/Kotlin skew | Reasoning about it from the POM/README text alone | A real `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` run (already done in this research, quoted below) | `kotlin-compiler` and `kotlin-compiler-embeddable` are different artifact names, so Gradle's conflict resolution never forces them to agree — only an actual resolved dependency tree proves what kctfork runs in-process, not the version-pin table |

**Key insight:** every piece of "new" information this phase needs already exists in the repository (prior
phase evidence files) or is one `./gradlew` command away (the skew confirmation, now run). There is no
construct-category, compat-seam, or flag decision left open for this phase to make.

## Common Pitfalls

### Pitfall 1: Confusing `testKt24`'s own forced-override skew with the current line's unforced skew
**What goes wrong:** Phase 109's research/summary measured `testKt24`'s dependency tree and found
`kotlin-compiler`/`kotlin-compiler-embeddable` both landing on `2.4.21` (forced, via
`registerKotlinLineTestTask`'s `resolutionStrategy.eachDependency` override) — a DIFFERENT, already-closed gap
(a deliberate 1-patch override that works) from KTMATRIX-09, which is about the DEFAULT `test` task (current
line), which has no such override and genuinely runs a different embeddable-compiler version than its pinned
`kettleKotlinVersion`.
**Why it happens:** Both involve kctfork 0.14.0 and a "2.4.20 vs X" gap, and both are discussed near each other
in Phase 109's docs — easy to cite the wrong one as "the" KTMATRIX-09 evidence.
**How to avoid:** Cite the fresh `testRuntimeClasspath` dependency-tree evidence (quoted in Code Examples
below), not `testKt24`'s evidence, for KTMATRIX-09.
**Warning signs:** If the evidence being quoted mentions `2.4.21` as the resolved `kotlin-compiler-embeddable`
version, it is the wrong (testKt24) evidence — KTMATRIX-09 is specifically about the unforced `2.4.20`.

### Pitfall 2: Trusting the "Out of Scope" table's architecture description as already-implemented fact
**What goes wrong:** `REQUIREMENTS.md`'s "Out of Scope" table states, as a closed prior decision, that CI
already runs every Kotlin line via `--continue` across all `testKtNN` tasks in one `build` job per Scala leg.
A plan that trusts this sentence at face value will not look at `ci.yml`'s actual "Build and test" step and
will miss that it currently only lists two of six lines.
**Why it happens:** The sentence describes the INTENDED, decided architecture (no new CI job axis needed) —
true — but was written before Phases 110-112 added lines 21-23, and nothing has gone back to update the
literal task list since.
**How to avoid:** Always read the actual `ci.yml` file (done in this research, quoted above), not just the
requirements doc's prose description of it.

### Pitfall 3: Format-matching the docs table without format-matching the actual semantics
**What goes wrong:** The existing 1.9.25/2.0.21 rows' "N run, M excluded (A CONSTRUCT-ABSENT, B
K1-BEHAVIOURAL), K files not compiled" format encodes THREE distinct numbers with three distinct meanings:
`N` = JUnit `tests=` attribute on the real filtered run (API-ABSENT files already removed from compilation,
other categories already removed by the test-task filter); `M` = testcases excluded by the runtime filter
(NOT a count of ledger *entries* — see Pitfall/Anti-pattern above); `K` = whole source files never compiled
(API-ABSENT only). Writing a row that conflates "ledger entries" with "excluded testcases" silently
understates or overstates the real number.
**Why it happens:** The per-line evidence files report BOTH numbers (ledger entry counts AND testcase
counts) in the same file, making it easy to transcribe the wrong one.
**How to avoid:** Use only the `run=`/`excluded=`/`not_compiled_files=` (or equivalently-named) fields from
each evidence file's own cross-checked summary, never the "## per-category entry counts" ledger-line tallies,
for the headline N/M/K numbers. (The entry-count breakdown IS useful for the parenthetical "(A
CONSTRUCT-ABSENT, B K1-BEHAVIOURAL, ...)" sub-breakdown, but only once each entry's testcase-count contribution
is confirmed from the same evidence file's own notes, as done in "Code Examples" below.)

## Code Examples

### Already-measured per-line counts (cite verbatim, do not recompute)

Source: `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-counts.txt`,
`.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-counts.txt`,
`.planning/phases/112-kotlin-2-3-line/evidence/testKt23-counts.txt`,
`.planning/phases/109-kotlin-2-4-freeze/109-01-SUMMARY.md`, and `gradle/libs.versions.toml` (kctfork pins).

| Kotlin line | kctfork pin | run | excluded | breakdown | files not compiled |
|---|---|---|---|---|---|
| `2.1.21` (kt21) | `0.7.1` | 598 | 68 | 65 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL | 0 |
| `2.2.21` (kt22, flag ON) | `0.9.0` | 629 | 37 | 1 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL, 33 OTHER (vendored-Arrow `holdsIn`-contract gate, 8 ledger entries) | 0 |
| `2.3.21` (kt23, flag ON) | `0.12.1` | 665 | 1 | 1 CONSTRUCT-ABSENT (`ContextParameterIrProbeTest`'s own deliberately flag-free probe) | 0 |
| `2.4.21` (kt24) | `0.14.0` | 666 | 0 | — (full suite, nothing excluded) | 0 |

Cross-checks already performed and quotable: kt21 `666 (first-run-post-fix total) - 68 (excluded) = 598`; kt22
`666 - 37 = 629`; kt23 `666 (flag-on first run) - 1 = 665`; kt24 `tests=666 failures=0 errors=0 skipped=0`
(from `109-01-SUMMARY.md`, "JUnit XML across 111 test-result files summing to `tests=666, failures=0,
errors=0, skipped=0`").

Context-parameter flag status per line (needed because it changes which category the context-parameter family
falls into): kt21 — no flag, so its 19 context-parameter testcases are CONSTRUCT-ABSENT (part of the 65
above); kt22/kt23 — flag threaded (`contextParametersNeedFlag = true`), recovering all but the one
deliberately-unflagged probe.

### KTMATRIX-09: fresh classpath evidence (run in this research session, 2026-11-04)

```
$ ./gradlew -q :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath | grep -i "kotlin-compiler"
+--- org.jetbrains.kotlin:kotlin-compiler:2.5.0-Beta2
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20
```

```
$ ./gradlew -q :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath | grep -n "kctfork"
42:+--- dev.zacsweers.kctfork:core:0.14.0
```

Fuller excerpt showing `kotlin-compiler-embeddable:2.4.20` resolving unforced under `kctfork:core:0.14.0`,
with its own transitive `kotlin-build-tools-api`/`kotlin-stdlib` entries bumped to the build's current pin
(`2.5.0-Beta2`) by ordinary conflict resolution — ONLY the embeddable-compiler artifact itself stays at
`2.4.20`, because nothing forces it:

```
|    +--- io.github.classgraph:classgraph:4.8.195
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20
|    |    +--- org.jetbrains.kotlin:kotlin-build-tools-api:2.4.20 -> 2.5.0-Beta2
|    |    +--- org.jetbrains.kotlin:kotlin-stdlib:2.4.20 -> 2.5.0-Beta2 (*)
```

`./gradlew -q printResolvedVersions` (run fresh in this research session) confirms the separately-pinned,
also-current `kettleKotlinVersion`:

```
kettleKotlinVersion=2.5.0-Beta2
kettleKotlinGradlePluginStdlib=2.5.0-Beta2
kettleScalaTestVersion=3.9.0
kettleScalaLtsVersion=3.9.0
kettleKotlinMatrix=1.9.25,2.0.21,2.5.0-Beta2
```

**Disclosure text to put in `docs/COMPATIBILITY.md`** (paraphrase, not verbatim requirement, but must name the
measured artifact and versions): "The current line's author-side test run resolves `kotlin-compiler:2.5.0-Beta2`
(the pinned `kettleKotlinVersion`) alongside kctfork `0.14.0`'s own transitively-pulled, unforced
`kotlin-compiler-embeddable:2.4.20` — the newest kctfork release does not yet target `2.5.0-Beta2`/2.5.x at
all, so the in-process compiler kctfork actually drives is one minor behind the nominal pin. No kctfork release
pairs with 2.5.x yet (KTMATRIX-11, deferred); this is disclosed, not fixed, per this milestone's own Out of
Scope table."

### Current compat-seam reality (for `docs/version-configuration.md`'s rewrite)

Confirmed directly from `kettle-compiler-plugin/src/compat*/` and the six `registerKotlinLineTestTask(...)`
call sites in `kettle-compiler-plugin/build.gradle.kts` (lines 358-403):

| Seam directory | Contents | Consumed by |
|---|---|---|
| `compatPre22` | `ir/IrCompat.kt` only (old, pre-parameters-unification IR accessors) | lines 19, 20, 21, 22, 23 (NOT 24, NOT default main) |
| `compatKt19` | `MessageCollectorCompat.kt` | line 19 only |
| `compatKt20` | `MessageCollectorCompat.kt` | lines 20, 21, 22, 23 (2.1.x-2.3.x share 2.0.x's message-collector shape) |
| `compatKt24` | `MessageCollectorCompat.kt` + `ir/IrCompat.kt` (unified IR shape) | line 24 AND the default `main`/`test` (current line) |
| `compatPluginIdDirect` | `RegistrarCompat.kt` (non-override `pluginId`) | lines 19, 20, 21, 22 |
| `compatPluginIdOverride` | `RegistrarCompat.kt` (override-form `pluginId`, abstract from 2.3.0) | line 23, line 24, AND the default `main`/`test` |

This exactly matches what Phase 112's `deferred-items.md` already describes as the target correction for
`docs/version-configuration.md` — confirmed here by direct file listing, not merely cited secondhand.

## State of the Art

| Old doc claim | Current reality | Changed by | Impact |
|---|---|---|---|
| "Kotlin `2.1.x`, `2.2.x`, `2.3.x` are not tested" (`docs/COMPATIBILITY.md` "Not covered") | All of 2.1.x/2.2.x/2.3.x/2.4.x ARE tested, each with its own `testKtNN` task and ledger | Phases 110, 111, 112 | This bullet must be removed or rewritten — it is now simply false |
| `testAllKotlinLines` / CI "Build and test" run only `test`/`testKt19`/`testKt20` | Six `testKtNN` tasks exist (`testKt19`-`testKt24`) plus default `test` | Phases 110-112 added tasks; neither aggregator nor CI step was ever updated (each phase's own scope guard explicitly forbade it) | This phase's core mechanical work |
| `printResolvedVersions`'s `kettleKotlinMatrix` lists 3 lines | 6 frozen lines + current line exist | Same as above | One more `println`/val-set edit |
| `docs/version-configuration.md` names `compatPre22`+`compatKt24` as the only two seam directories | 5 seam directories exist today (table above) | Phase 112 split the `pluginId` registrar out of both `compatPre22` and `compatKt24` into two new shared directories | Full section rewrite, not a value-only edit |
| `docs/COMPATIBILITY.md` current-line row still says kctfork `0.14.0`: "full suite (601), nothing excluded" | Actual current full-suite count is 666 (per every Phase 110-112 gate-evidence `test (default)` row) | Suite grew across Phases 78-112 while only the version NUMBER (not the test COUNT) was corrected by Phase 108 | **Not in this phase's named requirements** (KTMATRIX-07 is scoped to "the four new/frozen lines") — flagged as an Open Question below, not silently fixed or silently left |

**Deprecated/outdated:** Nothing deprecated in the tooling sense — this is purely documentation/CI catching up
to Gradle wiring that already shipped.

## Open Questions

1. **Should this phase also fix the current-line row's stale `601`-test count in `docs/COMPATIBILITY.md`?**
   - What we know: KTMATRIX-07's wording explicitly scopes "real, measured pass/exclude counts" to "the four
     new/frozen lines" only; the current-line row's `601` is a separate, pre-existing staleness (real count is
     666, confirmed by every Phase 110-112 default-`test` gate measurement) that KTMATRIX-08 (Phase 108) did
     not fix because it only corrected version *values*, not counts.
   - What's unclear: whether leaving a visibly-wrong number sitting in the same table the plan is otherwise
     making accurate counts as a silent inconsistency (editing 4 of 5 testable rows to exact truth while
     leaving the 5th row's count visibly wrong) is acceptable, or whether the "same format... as the existing
     ...current-line row" instruction in the success criterion implies the current-line row's own number
     should be corrected too as a drive-by.
   - Recommendation: fix it. It is a one-value edit (`601` -> `666`, "full suite" wording unaffected since it
     is still unexcluded), the number is already sitting in this phase's own evidence (every default `test`
     gate-evidence row across Phases 110-112), and leaving it wrong while fixing the four sibling rows in the
     same table is the kind of silent inconsistency this milestone's own KTMATRIX-09 wording ("not silently
     left undocumented") explicitly treats as the wrong default. Treat as low-risk scope addition, not scope
     creep, given it is a value-only correction using numbers this phase already has in hand.

2. **Should README.md's identical staleness (kctfork row, version-keys table) be corrected too?**
   - What we know: README.md line 65 ("kctfork 0.14.0 (0.4.1 / 0.6.0 for the 1.9 / 2.0 test lines)") and lines
     78-79 (only `kettleKotlinLine19Version`/`kettleKotlinLine20Version` rows) show the exact same
     two-older-lines-only staleness pattern as `docs/version-configuration.md`. Phase 108 (KTMATRIX-08)
     previously included a README.md edit ("toolchain row") in a docs-correctness sweep, establishing
     precedent that README is fair game in these sweeps.
   - What's unclear: README.md is not named in KTMATRIX-06/07/09's wording, nor in any of the three
     deferred-items.md hand-offs — only `docs/COMPATIBILITY.md` and `docs/version-configuration.md` are named.
   - Recommendation: include it if the plan is already touching the kctfork-pin story for the other two docs
     (low marginal cost, same four version-key rows and one kctfork-row value need adding), but treat it as
     discretionary polish, not a phase-gate blocker — do not let it expand into a separate wave.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | Gradle `Test` (JUnit 5) for the six `testKtNN` tasks; plain `grep`/shell assertions for the CI gates (no separate test framework — this is how `.github/workflows/ci.yml` already verifies itself) |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (task wiring); `.github/workflows/ci.yml` (grep gates — embedded directly in the workflow, no separate config file) |
| Quick run command | `grep -qF "2.1.21" docs/COMPATIBILITY.md` style one-liners, reproducing each CI grep-gate step locally (seconds) |
| Full suite command | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --rerun` (after the `dependsOn` extension; several minutes, six full in-process `kotlinc` runs) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| KTMATRIX-06 | `testAllKotlinLines` runs all six line suites | integration | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --dry-run` (task-graph check, seconds) then a real `--rerun` | ✅ task exists today, needs `dependsOn` extension only |
| KTMATRIX-06 | CI's two grep-assertion gates pass for all six lines | smoke | Reproduce each gate's `grep -rnF -e ...` / `grep -qF ...` commands locally against the edited `gradle.properties`/`ci.yml`/`docs/COMPATIBILITY.md` | ✅ gate scripts exist in `ci.yml` today, need literal-list extension only |
| KTMATRIX-07 | `docs/COMPATIBILITY.md` shows real counts for 2.1.x-2.4.x | manual (doc-content check) | `grep -qF "598" docs/COMPATIBILITY.md` etc., one per cited number, cross-referenced against the evidence files quoted in Code Examples above | ✅ no new test needed — numbers already measured by Phases 110-112 |
| KTMATRIX-09 | Current-line skew measured + disclosed | manual (doc-content check), backed by a real command | `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath \| grep kotlin-compiler` (already run in this research; plan should re-run once more immediately before finalizing the doc text, per this project's own discipline of fresh-measurement-before-commit) | ✅ already run successfully in this research session |

### Sampling Rate
- **Per task commit:** the relevant grep one-liner(s) for whichever file was just edited (seconds).
- **Per wave merge:** a fresh `./gradlew :kettle-compiler-plugin:testAllKotlinLines --rerun` plus a fresh
  default `./gradlew :kettle-compiler-plugin:test --rerun`, diffed against the byte-for-byte baselines already
  established in Phase 112's own `112-GATE-EVIDENCE.md` (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0) — a
  non-empty diff on any of the seven numbers means something in THIS phase's edits (almost certainly the
  `testAllKotlinLines`/CI task-list wiring, since no `src/` file is touched) broke a previously-green line.
- **Phase gate:** all seven lines' counts reproduce their established baselines exactly; both CI grep gates
  pass locally against the final `gradle.properties`/`ci.yml`/`docs/COMPATIBILITY.md`; a final
  `./gradlew -q printResolvedVersions` shows the full 7-entry `kettleKotlinMatrix`.

### Wave 0 Gaps
None — every command this phase's own validation needs already exists and runs today (the six `testKtNN`
tasks, the `test` default task, the two CI grep-gate scripts, `printResolvedVersions`). This phase's work IS
the wiring/doc edits themselves; there is no separate test-infrastructure gap to fill before starting, since
nothing in this phase adds new source code or new test cases — only task-graph `dependsOn` lists, CI YAML
literal lists, and three Markdown files' prose/tables.

## Sources

### Primary (HIGH confidence)
- `kettle-compiler-plugin/build.gradle.kts` (read in full) — `testAllKotlinLines` wiring (lines 408-412), all
  six `registerKotlinLineTestTask` call sites (lines 358-403), compat-seam directory lists per line.
- `.github/workflows/ci.yml` (read in full) — both grep-assertion gate steps (lines 82-114), the "Build and
  test" step (line 141).
- `docs/COMPATIBILITY.md`, `docs/version-configuration.md`, `README.md` (read in full/relevant sections) —
  current staleness confirmed by direct read, not assumed.
- `gradle/libs.versions.toml` — kctfork version-catalog aliases per line (`kctfork-core-kt19` through `kt24`,
  `0.4.1`/`0.6.0`/`0.7.1`/`0.9.0`/`0.12.1`/`0.14.0`).
- `build.gradle.kts` (root, read in full) — `printResolvedVersions` task and its two existing older-line `val`s
  (lines 99-119, 186-208).
- Fresh command output, run in this research session (2026-11-04): `./gradlew -q
  :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` (KTMATRIX-09 classpath evidence)
  and `./gradlew -q printResolvedVersions` (current `kettleKotlinMatrix` label).
- `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/testKt21-counts.txt`,
  `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-counts.txt`,
  `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-counts.txt`,
  `.planning/phases/109-kotlin-2-4-freeze/109-01-SUMMARY.md`,
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-GATE-EVIDENCE.md`,
  `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-VALIDATION.md`,
  `.planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md` — all per-line counts transcribed above are
  quoted directly from these files.
- `.planning/phases/110-*/deferred-items.md`, `111-*/deferred-items.md`, `112-*/deferred-items.md` (read in
  full) — the explicit hand-off lists this phase must close.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (relevant sections) — exact requirement wording and
  success criteria.

### Secondary (MEDIUM confidence)
None used — every claim above traces to a direct file read or a command run in this session.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no new library/tooling introduced in this phase.
- Architecture (task-graph/CI wiring): HIGH — every current-state claim verified by direct file read; the
  "Build and test" step gap was independently discovered (not assumed from the deferred-items hand-offs) and
  confirmed by reading `ci.yml` directly.
- Docs accuracy (COMPATIBILITY.md/version-configuration.md counts): HIGH — every count transcribed above is
  quoted from a prior phase's own cross-checked evidence file, not recomputed or estimated.
- KTMATRIX-09 classpath skew: HIGH — freshly re-measured in this research session with a real
  `dependencies` resolution, not inferred from the POM/README alone.

**Research date:** 2026-11-04
**Valid until:** Until the next Gradle/kctfork/Kotlin-pin edit touches `kettle-compiler-plugin/build.gradle.kts`
or `gradle.properties` — this phase's own subject matter is a point-in-time snapshot of already-frozen lines,
so unlike a fast-moving library, there is no natural "staleness" clock here beyond the next deliberate version
bump (which would be its own future phase, not a silent drift risk).
