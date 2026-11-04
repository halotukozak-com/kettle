# Phase 108: Stale-Docs Correctness Fix - Research

**Researched:** 2026-11-03
**Domain:** Documentation correctness for a Gradle version-configuration/compatibility doc pair, cross-checked
against `gradle.properties` and two CI grep-assertion gates
**Confidence:** HIGH

## Summary

This phase is a pure documentation-correctness fix with zero code changes. Two files are in scope:
`docs/COMPATIBILITY.md` and `docs/version-configuration.md`. Both currently contain the literal string
`2.4.20` where `gradle.properties`'s `kettleKotlinVersion` is now `2.5.0-Beta2` (bumped in commit `207de244`,
not `5b4be526` as named in the phase brief — `5b4be526` is a later, unrelated `kotlin-metadata-jvm` bump in
the same session; cite the correct commit when the plan references it).

**Critical correction to the phase brief's second claimed defect:** the brief states
`kettleKotlinGradlePluginStdlib` and `kettleKotlinMatrix` are Gradle properties that "no longer exist in
`gradle.properties` at all (renamed to `kettleKotlinLine19Version`/`kettleKotlinLine20Version`/
`kettleKotlinVersion`)". This is factually wrong on direct inspection of `build.gradle.kts`. Those two names
were **never** `gradle.properties` keys — they are output labels of the `printResolvedVersions` Gradle task
(lines 186-209 of `build.gradle.kts`), computed from real `gradle.properties` values and other sources
(`kettleKotlinGradlePluginStdlib` reads `:kettle-model`'s resolved `kotlin-stdlib` version off its
`compileClasspath`; `kettleKotlinMatrix` is a comma-joined echo of the three matrix-leg properties). Both
labels exist unchanged in the current `build.gradle.kts` and the task still runs today exactly as documented.
**The real defect is narrower than the brief claims:** `docs/version-configuration.md`'s worked EXAMPLE OUTPUT
block (showing what `./gradlew -q printResolvedVersions` prints) has stale VALUES — `kettleKotlinVersion=2.4.20`
and `kettleKotlinMatrix=1.9.25,2.0.21,2.4.20` — not stale KEY NAMES. Do not rename or restructure anything in
that table or the task; only update the three literal value occurrences. Flag this correction explicitly in
the plan so no executor wastes effort "fixing" a property rename that never happened.

**Primary recommendation:** Treat this as a literal-value find-and-verify sweep across exactly two files,
driven off the real `gradle.properties` values, not a structural rewrite. Every replacement must be checked
against current repo state (`gradle.properties`, `build.gradle.kts`, `gradle/libs.versions.toml`) before being
written, per this project's standing "verify every factual claim, don't blind find-replace" convention.

## User Constraints

No `CONTEXT.md` exists for this phase (confirmed: `.planning/phases/108-stale-docs-correctness-fix/` had no
files before this research ran). There are no locked user decisions beyond the phase description and
requirement text themselves, reproduced below.

### Locked Decisions (from phase description / REQUIREMENTS.md)
- Standalone, no-dependency phase: pure documentation correctness, **no code changes**.
- Fix `docs/COMPATIBILITY.md`'s "current line" row, currently reading `2.4.20`/kctfork `0.14.0`, superseded by
  the `2.5.0-Beta2` bump.
- Fix `docs/version-configuration.md`'s stale `2.4.20` property values.
- The claimed renamed-property defect (`kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix`) — see the
  Summary correction above. Investigate and resolve honestly rather than accepting the brief's framing at
  face value.

### Claude's Discretion
- Exact wording of any disclosure/footnote added about the current-line kctfork/Kotlin skew (see Open
  Questions — full measurement and disclosure is explicitly KTMATRIX-09's job, assigned to Phase 113, not this
  phase).
- Whether to add a one-line forward-pointer to Phase 113/KTMATRIX-09 in the current-line row, versus leaving
  it for Phase 113 to add when it lands.

### Deferred Ideas (OUT OF SCOPE)
- KTMATRIX-09: measuring and disclosing the current-line kctfork/Kotlin version skew in full (kctfork `0.14.0`
  bundles `kotlin-compiler-embeddable:2.4.20`, not `2.5.0-Beta2`) — tracked separately, Phase 113.
- KTMATRIX-01..07: adding/testing any new Kotlin line (2.1.x/2.2.x/2.3.x/2.4.x-freeze), the Gradle-wiring
  refactor, and the CI/table extension for those lines — Phases 109-113.
- Re-running `:kettle-compiler-plugin:test` or any other Gradle test task to re-measure counts — this phase
  changes docs only; the existing counts were last verified green this session per commit `207de244`'s own
  message ("already the versions the whole repo built and tested green against throughout this session").

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KTMATRIX-08 | Stale version references corrected: `docs/COMPATIBILITY.md`'s current-line row (`2.4.20`/kctfork `0.14.0`) and `docs/version-configuration.md`'s stale `2.4.20` values and the (incorrectly) claimed renamed properties | Exact line numbers and literal strings to change identified below (Code Examples / Don't Hand-Roll sections); the renamed-property claim is corrected — no rename needed, only example-output values |

## Standard Stack

No new library or tool. This is a two-file Markdown edit verified against three existing repo files:
`gradle.properties` (source of truth), `build.gradle.kts` (defines `printResolvedVersions`'s real output
shape), `gradle/libs.versions.toml` (kctfork version pins).

**Verification commands** (read-only, no install needed):
```bash
grep -n '^kettleKotlinVersion=\|^kettleKotlinLine19Version=\|^kettleKotlinLine20Version=' gradle.properties
grep -n 'kctfork = ' gradle/libs.versions.toml
grep -n '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md
```

## Architecture / Exact Edit Targets

### `docs/COMPATIBILITY.md` (1 literal occurrence)

Line 14, the "current line" table row:
```
| `2.4.20` | current line (Kettle's own build version) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0`: full suite (601), nothing excluded; published |
```
Change only the leading version cell `` `2.4.20` `` to `` `2.5.0-Beta2` ``. Leave `` `0.14.0` `` (the kctfork
version) and the test-count prose (`full suite (601), nothing excluded; published`) untouched — those are not
claimed as stale by KTMATRIX-08, and the commit message for the version bump (`207de244`) states the whole
repo already built and tested green at `2.5.0-Beta2` this session, so the counts are not known to be wrong.
Re-running the suite to re-confirm the count is explicitly KTMATRIX-09's job (Phase 113), not this phase's.

**CI gate this satisfies:** `.github/workflows/ci.yml`'s "Assert the compatibility table lists every tested
version" step does `grep -qF "$v" docs/COMPATIBILITY.md` for `kettleKotlinVersion`'s current value
(`2.5.0-Beta2`) among others — this string is currently ABSENT from the file (verified directly), so without
this fix that gate fails the first time this tree's CI runs (the bump commit `207de244` is 56 commits ahead of
`origin/master`, unpushed, so no CI run has exercised this yet — this is a deduction from reading the exact
gate script and the exact doc content, not an observed CI failure).

**Important gate-scope nuance:** that same grep gate only checks that the NEW value is *present* somewhere in
the file — it does not check that the OLD value (`2.4.20`) is *absent*. So leaving a stray `2.4.20` elsewhere
in the table would not be caught by CI. The actual correctness bar is human/requirement-driven (KTMATRIX-08's
own text), not just "make the grep gate pass" — don't stop at satisfying the gate mechanically.

### `docs/version-configuration.md` (3 literal occurrences, 1 table-default-value edit)

1. Line 16, "The knobs" table, `kettleKotlinVersion` row, "Default today" column: `` `2.4.20` `` →
   `` `2.5.0-Beta2` ``. Pure value edit; the rest of that row's prose (the four consumption sites, the
   `-PkotlinVersion` override note) is unaffected and accurate.
2. Lines 47-53, the worked example of `./gradlew -q printResolvedVersions` output:
   ```
   kettleKotlinVersion=2.4.20
   kettleKotlinGradlePluginStdlib=2.4.20
   kettleScalaTestVersion=3.9.0
   kettleScalaLtsVersion=3.9.0
   kettleKotlinMatrix=1.9.25,2.0.21,2.4.20
   ```
   Change the three `2.4.20` occurrences to `2.5.0-Beta2` (lines 1, 2, and the last segment of line 5). Do
   **not** rename `kettleKotlinGradlePluginStdlib` or `kettleKotlinMatrix` — both are real, current, unchanged
   output keys from `build.gradle.kts` (verified lines 204 and 207). The surrounding prose explaining what
   each key means (lines 55-64) is accurate as written and needs no edit.

No CI gate enforces `docs/version-configuration.md`'s accuracy (the "no hardcoded version literal" gate's
file list is `settings.gradle.kts build.gradle.kts gradle/libs.versions.toml .github/workflows/ci.yml
kettle-*/build.gradle.kts` — `docs/*.md` is not scanned by any gate). This means the fix here is purely for
human/requirement correctness, not CI-enforced; do not skip it just because no automated gate depends on it —
KTMATRIX-08's own text names this file explicitly.

### What is NOT stale and must not be touched

- `kctfork` version pins in `gradle/libs.versions.toml` (`0.14.0` current, `0.4.1`/`0.6.0` for kt19/kt20) —
  unaffected by the `kettleKotlinVersion` bump; kctfork is deliberately "permanently frozen per-Kotlin-line"
  (per that file's own comment) and the current line's `0.14.0` pin is itself the subject of KTMATRIX-09, not
  this phase.
- `kettleKotlinLine19Version=1.9.25` / `kettleKotlinLine20Version=2.0.21` and their corresponding
  `COMPATIBILITY.md` rows — unaffected, still accurate.
- The `printResolvedVersions` task's key NAMES, the "Checking what a build resolved" section's prose, the
  "The Kotlin test matrix: what runs where" section, "CI layout and Maven Central rate limits", "Why 3.LTS /
  3.NEXT are not usable", "Bumping the Scala 3 LTS floor", "Bumping the Kotlin version" procedure, and the
  "Known ceiling" paragraph at the end of `docs/version-configuration.md` — all read as accurate against the
  current repo state; none contain a stale `2.4.20` literal or require restructuring.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Finding every stale version literal | A fresh manual re-read of both files from scratch | `grep -n '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md` | This research already ran it and found exactly 4 occurrences across both files (1 + 3); a plan task should re-run it at execution time to confirm nothing drifted since this research, not re-derive the list by eye |
| Checking what the CI gates actually require | Guessing from the phase brief's prose | Read `.github/workflows/ci.yml` directly (already done in this research — two relevant steps named and quoted above) | The brief's own framing of one defect was wrong on inspection; the CI YAML is the ground truth for what's actually enforced |

**Key insight:** The phase brief is a hypothesis, not a spec. One of its two named defects doesn't describe
the real code (property rename). Verify-first was the only way to catch this before it caused wasted edits.

## Common Pitfalls

### Pitfall 1: Trusting the phase brief's "renamed properties" claim without checking `build.gradle.kts`
**What goes wrong:** An executor renames or restructures the `printResolvedVersions` example-output keys in
`docs/version-configuration.md`, since the brief says they "no longer exist."
**Why it happens:** The brief's wording ("Gradle properties `kettleKotlinGradlePluginStdlib` and
`kettleKotlinMatrix` that no longer exist in `gradle.properties`") conflates a task's printed OUTPUT label with
a `gradle.properties` INPUT key — they were never the same kind of thing.
**How to avoid:** Read `build.gradle.kts` lines 186-209 directly; confirm both labels are still emitted
verbatim by `printResolvedVersions`. Only the literal VALUES in the worked example are stale.
**Warning signs:** Any edit that touches a table header, a key name, or prose explaining what a key means in
`docs/version-configuration.md` — this phase should produce value-only diffs.

### Pitfall 2: Over-scoping into KTMATRIX-09's job
**What goes wrong:** While fixing the current-line row, an executor decides to also re-run
`:kettle-compiler-plugin:test` to "confirm" the `601, nothing excluded` count still holds under
`2.5.0-Beta2`, or writes a full skew-disclosure paragraph.
**Why it happens:** The adjacent, pre-existing kctfork/Kotlin skew (kctfork `0.14.0` bundles
`kotlin-compiler-embeddable:2.4.20`, not `2.5.0-Beta2`) is real and well-documented in this milestone's own
research (`SUMMARY.md`), making it tempting to fix "while we're in the file."
**How to avoid:** KTMATRIX-09 and Phase 113 own that measurement and disclosure explicitly, per
REQUIREMENTS.md's traceability table. This phase edits literal values only; no new Gradle runs needed to
satisfy KTMATRIX-08 as written.
**Warning signs:** A plan task that runs `./gradlew` for any reason, or invents new prose describing a skew
measurement this phase never performed.

### Pitfall 3: CI gate passing is mistaken for "fully correct"
**What goes wrong:** An executor adds `2.5.0-Beta2` somewhere in `docs/COMPATIBILITY.md` to satisfy the grep
gate, then stops without removing every stale `2.4.20`/checking `docs/version-configuration.md` at all (since
no CI gate covers that file).
**Why it happens:** `ci.yml`'s gate is a presence check only, and only covers one of the two files.
**How to avoid:** Treat KTMATRIX-08's own requirement text as the actual acceptance bar, not the CI gate. Grep
for `2.4.20` in both files after editing and confirm zero remaining stale occurrences (expect zero matches,
not "gate passes").

## Code Examples

Verification commands to run before and after editing (plain shell, no Gradle needed since no code changes):

```bash
# Ground truth
grep -n '^kettleKotlinVersion=\|^kettleKotlinLine19Version=\|^kettleKotlinLine20Version=\|^kettleScalaLtsVersion=\|^kettleScalaLatestVersion=' gradle.properties

# Before: locate every stale literal
grep -n '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md

# After: confirm zero remain, and the new value is present
grep -c '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md   # expect 0 0
grep -qF '2.5.0-Beta2' docs/COMPATIBILITY.md && echo "COMPATIBILITY.md OK"
grep -qF '2.5.0-Beta2' docs/version-configuration.md && echo "version-configuration.md OK"

# Confirm the two CI gates this phase feeds would pass (same commands ci.yml uses):
for k in kettleKotlinLine19Version kettleKotlinLine20Version kettleKotlinVersion kettleScalaLtsVersion kettleScalaLatestVersion; do
  v=$(grep -E "^$k=" gradle.properties | cut -d= -f2)
  grep -qF "$v" docs/COMPATIBILITY.md || echo "MISSING: $k=$v"
done
grep -qi 'currently maintained' docs/COMPATIBILITY.md && echo "FORBIDDEN PHRASE PRESENT" || echo "no forbidden phrase"
```

Source: `.github/workflows/ci.yml` steps "Assert no Kotlin or Scala 3 version literal is hardcoded outside
gradle.properties" and "Assert the compatibility table lists every tested version" (read directly, quoted
above in Architecture section).

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|--------------|--------|
| `kettleKotlinVersion=2.4.20`, docs matching | `kettleKotlinVersion=2.5.0-Beta2` | commit `207de244`, 2026-11-03 | Docs now disagree with `gradle.properties`; this phase closes that gap |

**Not deprecated, just unread by this phase's brief:** `kettleKotlinGradlePluginStdlib` / `kettleKotlinMatrix`
as `printResolvedVersions` output labels — still fully current, not renamed, not removed.

## Open Questions

1. **Should the current-line row in `docs/COMPATIBILITY.md` carry a forward-pointer to the kctfork/Kotlin
   skew that Phase 113/KTMATRIX-09 will formally measure and disclose?**
   - What we know: the skew is real (kctfork `0.14.0`'s POM pins `kotlin-compiler-embeddable:2.4.20`, not
     `2.5.0-Beta2`), already documented in this milestone's own `SUMMARY.md`, and REQUIREMENTS.md explicitly
     assigns its measurement+disclosure to a later phase (113), "not silently left undocumented" — implying it
     isn't disclosed yet anywhere.
   - What's unclear: whether Phase 108 should pre-empt that with even a one-line forward note, or leave the
     row exactly as previously worded (plus the version-label swap) and let Phase 113 add the disclosure
     clause when it lands.
   - Recommendation: default to the narrower edit (value swap only, no new disclosure prose) since KTMATRIX-08's
     own text names only "stale version references," and KTMATRIX-09's text treats the disclosure as its own
     deliverable ("is measured... and disclosed"). If the planner prefers defense-in-depth, a single short
     clause like "(kctfork's own compiler pin is tracked separately, see KTMATRIX-09)" is low-risk, but is
     Claude's discretion, not a hard requirement.

2. **Are there other files beyond these two with a stale `2.4.20` literal relevant to this phase?**
   - What we know: a repo-wide grep for `2.4.20` was run only against `docs/COMPATIBILITY.md` and
     `docs/version-configuration.md` (the two files named in the phase scope and REQUIREMENTS.md). A broader
     `grep -rn '2\.4\.20' --include=*.md` across all of `docs/` or `.planning/` was not run as part of this
     research, since the phase brief and requirement text name exactly these two files.
   - What's unclear: whether `README.md` or another top-level doc also references the old Kotlin version.
   - Recommendation: the plan should include one verification task that greps the whole `docs/` tree (and
     root `README.md` if present) for `2.4.20` before closing the phase, to confirm no third file was missed,
     without expanding the phase's edit scope beyond what's found.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | None (docs-only change) — verification is shell/grep, mirroring `.github/workflows/ci.yml`'s own gate scripts |
| Config file | N/A |
| Quick run command | `grep -c '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md` (expect `0 0`) |
| Full suite command | The exact two CI gate scripts quoted in "Code Examples" above, run locally against the working tree |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|-------------|
| KTMATRIX-08 | `docs/COMPATIBILITY.md` current-line row matches `gradle.properties`'s `kettleKotlinVersion` | smoke (grep) | `grep -qF '2.5.0-Beta2' docs/COMPATIBILITY.md` | N/A — file exists, no new test file needed |
| KTMATRIX-08 | `docs/version-configuration.md` has no stale `2.4.20` value | smoke (grep) | `grep -c '2\.4\.20' docs/version-configuration.md` (expect `0`) | N/A |
| KTMATRIX-08 | `printResolvedVersions` output-label names are unchanged (no accidental rename) | smoke (grep) | `grep -n 'kettleKotlinGradlePluginStdlib\|kettleKotlinMatrix' build.gradle.kts docs/version-configuration.md` — both files must still show matching key names | N/A |
| KTMATRIX-08 | CI's two grep gates pass against the edited docs | smoke (shell, reproduces ci.yml) | the full loop quoted in "Code Examples" | N/A |

### Sampling Rate
- **Per task commit:** the quick grep count (`expect 0 0`).
- **Per wave merge:** the full CI-gate-reproduction loop from "Code Examples."
- **Phase gate:** both CI gate scripts green locally before `/gsd:verify-work`; since this phase makes no code
  change, no Gradle build is required as part of this phase's own gate (a full `./gradlew build` is unrelated
  to a docs-only change and would only add noise/time).

### Wave 0 Gaps
None — existing grep-based verification (mirroring CI's own gate scripts) covers all phase requirements; no
new test file, fixture, or framework install is needed since this phase touches no code.

## Sources

### Primary (HIGH confidence)
- `gradle.properties` (this repo, read in full) — `kettleKotlinVersion=2.5.0-Beta2`,
  `kettleKotlinLine19Version=1.9.25`, `kettleKotlinLine20Version=2.0.21`,
  `kettleScalaLtsVersion=kettleScalaLatestVersion=3.9.0`
- `build.gradle.kts` lines 90-209 (this repo, read directly) — confirms `printResolvedVersions`'s real output
  shape and that `kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix` are current, unchanged task-output
  labels, not `gradle.properties` keys
- `gradle/libs.versions.toml` lines 42, 66-70 (this repo) — kctfork version pins: `0.14.0` current,
  `0.4.1`/`0.6.0` for kt19/kt20, confirmed "permanently frozen per line" by its own comment
- `.github/workflows/ci.yml` (this repo, read in full) — exact text of both relevant grep-assertion gates
- `docs/COMPATIBILITY.md` and `docs/version-configuration.md` (this repo, read in full) — exact line numbers
  and literal strings needing edit
- `git log`/`git show` on commits `207de244` (the actual `kettleKotlinVersion` bump — not `5b4be526`, a later,
  unrelated `kotlin-metadata-jvm` bump in the same session) and `git merge-base --is-ancestor` /
  `git status -sb` confirming master is 56 commits ahead of unpushed `origin/master` (so no CI run has yet
  observed this state)
- `.planning/REQUIREMENTS.md` and `.planning/research/SUMMARY.md` (this repo) — requirement text and
  milestone-level phase-ordering rationale

### Secondary (MEDIUM confidence)
- None — every factual claim in this research was verified directly against repo files or git history.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new tooling, pure doc edit, every literal verified directly in `gradle.properties`
- Architecture (exact edit targets): HIGH — every line number and literal string quoted was read directly from
  the current files in this repo, not inferred
- Pitfalls: HIGH — Pitfall 1 was caught by directly disproving the phase brief's own claim via
  `build.gradle.kts`; Pitfalls 2-3 follow directly from REQUIREMENTS.md's own traceability table and
  `ci.yml`'s exact gate logic

**Research date:** 2026-11-03
**Valid until:** Until the next `kettleKotlinVersion` or kctfork bump (this is a point-in-time docs-accuracy
fix; no ongoing shelf life beyond that event, since it has no ecosystem/library dependency to go stale)
